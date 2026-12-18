package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.local.CachedCitizenEntity
import com.example.data.local.CachedSubmissionEntity
import com.example.data.local.LocalCacheDao
import com.example.data.local.NotificationLogEntity
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.data.model.AttachmentSlot
import com.example.data.model.CitizenRecord
import com.example.data.model.LetterSubmission
import com.example.data.model.OfficeSettings
import com.example.data.model.OfficialRecord
import com.example.data.model.OfficialsCatalog
import com.example.data.model.ServiceDefinition
import com.example.data.model.StaffRole
import com.example.data.model.StatusHistoryEntry
import com.example.data.model.SubmissionAttachment
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserProfile
import com.example.util.CredentialHash
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class PendingAttachmentUpload(
    val slotId: String,
    val label: String,
    val base64Data: String,
)

data class PageResult<T>(
    val items: List<T>,
    val lastDocument: DocumentSnapshot?,
    val hasMore: Boolean,
)

data class FrontOfficeCursor(
    val verifiedLast: DocumentSnapshot? = null,
    val verifiedHasMore: Boolean = false,
    val ownLast: DocumentSnapshot? = null,
    val ownHasMore: Boolean = false,
) {
    val hasMore: Boolean get() = (verifiedHasMore && verifiedLast != null) || (ownHasMore && ownLast != null)
}

data class FrontOfficePageResult(
    val items: List<LetterSubmission>,
    val cursor: FrontOfficeCursor,
)

data class ResolvedRoleGrants(
    val isPrimaryAdmin: Boolean,
    val isAdmin: Boolean,
    val isSupervisor: Boolean,
    val isFrontOffice: Boolean,
    val staffRole: StaffRole?,
)

data class AdminDashboardCounts(
    val citizenCount: Int = 0,
    val activeStaffCount: Int = 0,
    val totalOfficialsCount: Int = OfficialsCatalog.ALL_OFFICIALS.size,
)

sealed interface SubmissionQueryScope {
    data object Admin : SubmissionQueryScope
    data object Supervisor : SubmissionQueryScope
    data class Citizen(val userId: String) : SubmissionQueryScope
    data class Rt(val rw: String, val rt: String) : SubmissionQueryScope
    data class Rw(val rw: String) : SubmissionQueryScope
}

class LanteraRepository(
    private val db: FirebaseFirestore,
    private val localDao: LocalCacheDao? = null,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context, localDao: LocalCacheDao? = null) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDao = localDao,
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Akun Google terlebih dahulu.")

    private fun isFirestoreCancellation(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun <T> Flow<T>.logFirestoreErrors(
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ): Flow<T> = catch { error ->
        val firestoreError = isFirestoreCancellation(error)
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, operationType, path)
        }
        throw error
    }

    fun isPrimaryAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(AppConstants.PRIMARY_ADMIN_EMAIL, ignoreCase = true) == true

    private fun safeUserEmail(user: FirebaseUser, fallback: String): String =
        user.email?.trim()?.takeIf { it.length >= 3 }?.take(150) ?: fallback

    private suspend fun checkIsAdmin(user: FirebaseUser): Boolean {
        if (isPrimaryAdminEmail(user.email) && user.isEmailVerified) return true
        val path = "admins/${user.uid}"
        return try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw e
        }
    }

    private suspend fun checkIsFrontOffice(user: FirebaseUser): Boolean {
        val path = "frontOffices/${user.uid}"
        return try {
            db.collection("frontOffices").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw e
        }
    }

    private suspend fun checkIsSupervisor(user: FirebaseUser): Boolean {
        val path = "supervisors/${user.uid}"
        return try {
            db.collection("supervisors").document(user.uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw e
        }
    }

    private suspend fun checkStaffRole(user: FirebaseUser): StaffRole? {
        val path = "staffRoles/${user.uid}"
        return try {
            val doc = db.collection("staffRoles").document(user.uid).get().await()
            if (!doc.exists()) return null
            val role = doc.toObject(StaffRole::class.java, ServerTimestampBehavior.ESTIMATE)
            val isValidActive = role != null && role.active && role.rw.isNotBlank() && (
                role.role.equals("rw", ignoreCase = true) ||
                    (role.role.equals("rt", ignoreCase = true) && role.rt.isNotBlank())
                )
            if (isValidActive) role else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            throw e
        }
    }

    suspend fun resolveIsAdmin(user: FirebaseUser): Boolean =
        try { checkIsAdmin(user) } catch (e: CancellationException) { throw e } catch (_: Exception) { false }

    suspend fun resolveIsFrontOffice(user: FirebaseUser): Boolean =
        try { checkIsFrontOffice(user) } catch (e: CancellationException) { throw e } catch (_: Exception) { false }

    suspend fun resolveIsSupervisor(user: FirebaseUser): Boolean =
        try { checkIsSupervisor(user) } catch (e: CancellationException) { throw e } catch (_: Exception) { false }

    private fun isValidInviteIdFormat(id: String): Boolean =
        id.length == 64 && id.all { it in '0'..'9' || it in 'a'..'f' }

    private fun <T : Any> QuerySnapshot.toPageResult(
        pageSize: Int,
        clazz: Class<T>,
    ): PageResult<T> {
        val hasMore = documents.size > pageSize
        val pageDocs = if (hasMore) documents.take(pageSize) else documents
        val items = pageDocs.mapNotNull { doc ->
            doc.toObject(clazz, ServerTimestampBehavior.ESTIMATE)
        }
        return PageResult(
            items = items,
            lastDocument = pageDocs.lastOrNull(),
            hasMore = hasMore,
        )
    }

    suspend fun fetchSessionRoles(user: FirebaseUser): Result<ResolvedRoleGrants> {
        val isPrimary = isPrimaryAdminEmail(user.email) && user.isEmailVerified
        if (isPrimary) {
            return Result.success(
                ResolvedRoleGrants(
                    isPrimaryAdmin = true,
                    isAdmin = true,
                    isSupervisor = false,
                    isFrontOffice = false,
                    staffRole = null,
                )
            )
        }
        return try {
            val grants = coroutineScope {
                val adminDef = async { checkIsAdmin(user) }
                val supervisorDef = async { checkIsSupervisor(user) }
                val frontOfficeDef = async { checkIsFrontOffice(user) }
                val staffDef = async { checkStaffRole(user) }
                val isAdmin = adminDef.await()
                val isSupervisor = if (isAdmin) false else supervisorDef.await()
                val isFrontOffice = if (isAdmin || isSupervisor) false else frontOfficeDef.await()
                val staff = if (isAdmin || isSupervisor || isFrontOffice) null else staffDef.await()
                ResolvedRoleGrants(
                    isPrimaryAdmin = false,
                    isAdmin = isAdmin,
                    isSupervisor = isSupervisor,
                    isFrontOffice = isFrontOffice,
                    staffRole = staff,
                )
            }
            Result.success(grants)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resolveSessionRoles(user: FirebaseUser): ResolvedRoleGrants =
        fetchSessionRoles(user).getOrElse {
            ResolvedRoleGrants(
                isPrimaryAdmin = false,
                isAdmin = false,
                isSupervisor = false,
                isFrontOffice = false,
                staffRole = null,
            )
        }

    suspend fun fetchAdminDashboardCounts(): AdminDashboardCounts = coroutineScope {
        val citizensDef = async {
            try {
                db.collection("citizens").count().get(AggregateSource.SERVER).await().count.toInt()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, "citizens")
                0
            }
        }
        val activeStaffDef = async {
            try {
                db.collection("staffRoles")
                    .whereGreaterThan("loginCount", 0L)
                    .count()
                    .get(AggregateSource.SERVER)
                    .await()
                    .count
                    .toInt()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, "staffRoles")
                0
            }
        }
        AdminDashboardCounts(
            citizenCount = citizensDef.await(),
            activeStaffCount = activeStaffDef.await(),
            totalOfficialsCount = OfficialsCatalog.ALL_OFFICIALS.size,
        )
    }

    suspend fun resolveStaffRole(user: FirebaseUser): StaffRole? =
        try { checkStaffRole(user) } catch (e: CancellationException) { throw e } catch (_: Exception) { null }

    suspend fun ensureUserProfile(user: FirebaseUser, isPrimaryAdmin: Boolean): Result<UserProfile> {
        val path = "users/${user.uid}"
        return try {
            val docRef = db.collection("users").document(user.uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = user.uid, userId = user.uid, email = user.email.orEmpty())
                Result.success(existing)
            } else {
                val role = if (isPrimaryAdmin) "admin" else "warga"
                val displayName = (user.displayName?.trim()?.takeIf { it.isNotBlank() }
                    ?: user.email?.trim()?.substringBefore("@")?.takeIf { it.isNotBlank() }
                    ?: "Pengguna").take(120)
                val email = safeUserEmail(user, "user@example.com")
                val payload = mapOf(
                    "userId" to user.uid,
                    "email" to email,
                    "displayName" to displayName,
                    "role" to role,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                Result.success(
                    UserProfile(
                        id = user.uid,
                        userId = user.uid,
                        email = email,
                        displayName = displayName,
                        role = role,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun updateUserBiodata(
        displayName: String,
        phone: String,
        nik: String,
        birthPlace: String,
        birthDate: String,
        gender: String,
        religion: String,
        maritalStatus: String,
        occupation: String,
        lingkungan: String,
        rw: String,
        rt: String,
        addressDetail: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Belum masuk."))
        val path = "users/$uid"
        return try {
            val payload = mapOf<String, Any>(
                "displayName" to displayName.trim().ifBlank { "Warga" }.take(120),
                "phone" to phone.trim().take(30),
                "nik" to nik.trim().take(20),
                "birthPlace" to birthPlace.trim().take(80),
                "birthDate" to birthDate.trim().take(30),
                "gender" to gender.trim().take(20),
                "religion" to religion.trim().take(30),
                "maritalStatus" to maritalStatus.trim().take(30),
                "occupation" to occupation.trim().take(80),
                "lingkungan" to lingkungan.trim().take(40),
                "rw" to rw.trim().take(10),
                "rt" to rt.trim().take(10),
                "addressDetail" to addressDetail.trim().take(200),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun usersQuery(): Query =
        db.collection("users").orderBy("displayName", Query.Direction.ASCENDING)

    fun observeUsersHead(pageSize: Int = DEFAULT_PAGE_SIZE): Flow<PageResult<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            usersQuery()
                .limit((pageSize + 1).toLong())
                .snapshots()
                .map { snap -> snap.toPageResult(pageSize, UserProfile::class.java) }
                .distinctUntilChanged { a, b -> a.items == b.items && a.hasMore == b.hasMore }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun fetchMoreUsers(
        afterDocument: DocumentSnapshot,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): Result<PageResult<UserProfile>> {
        val path = "users"
        return try {
            requireUserId()
            val snap = usersQuery()
                .startAfter(afterDocument)
                .limit((pageSize + 1).toLong())
                .get()
                .await()
            Result.success(snap.toPageResult(pageSize, UserProfile::class.java))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun setUserAccessRole(target: UserProfile, targetRole: AppRole): Result<Unit> {
        val actorUid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Belum masuk."))
        if (isPrimaryAdminEmail(target.email)) {
            return Result.failure(IllegalArgumentException("Admin utama tidak dapat diubah."))
        }
        val path = "users/${target.userId}"
        return try {
            val adminRef = db.collection("admins").document(target.userId)
            val supervisorRef = db.collection("supervisors").document(target.userId)
            val frontOfficeRef = db.collection("frontOffices").document(target.userId)
            val staffRef = db.collection("staffRoles").document(target.userId)
            val userRef = db.collection("users").document(target.userId)
            val grantPayload = mapOf(
                "userId" to target.userId,
                "email" to target.email.take(150),
                "displayName" to target.displayName.ifBlank { target.email }.take(120),
                "addedBy" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            when (targetRole) {
                AppRole.ADMIN -> {
                    batch.set(adminRef, grantPayload)
                    batch.delete(supervisorRef)
                    batch.delete(frontOfficeRef)
                    batch.delete(staffRef)
                    batch.update(userRef, mapOf("role" to AppRole.ADMIN.key, "updatedAt" to FieldValue.serverTimestamp()))
                }
                AppRole.SUPERVISOR -> {
                    batch.set(supervisorRef, grantPayload)
                    batch.delete(adminRef)
                    batch.delete(frontOfficeRef)
                    batch.delete(staffRef)
                    batch.update(userRef, mapOf("role" to AppRole.SUPERVISOR.key, "updatedAt" to FieldValue.serverTimestamp()))
                }
                AppRole.FRONT_OFFICE -> {
                    batch.set(frontOfficeRef, grantPayload)
                    batch.delete(adminRef)
                    batch.delete(supervisorRef)
                    batch.delete(staffRef)
                    batch.update(userRef, mapOf("role" to AppRole.FRONT_OFFICE.key, "updatedAt" to FieldValue.serverTimestamp()))
                }
                else -> {
                    batch.delete(adminRef)
                    batch.delete(supervisorRef)
                    batch.delete(frontOfficeRef)
                    batch.delete(staffRef)
                    batch.update(userRef, mapOf("role" to AppRole.WARGA.key, "updatedAt" to FieldValue.serverTimestamp()))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeOfficeSettings(): Flow<OfficeSettings> = flow {
        val uid = requireUserId()
        val path = "settings/office"
        emitAll(
            db.collection("settings").document("office")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(OfficeSettings::class.java, ServerTimestampBehavior.ESTIMATE)
                            ?: OfficeSettings()
                    } else {
                        OfficeSettings()
                    }
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun saveOfficeSettings(settings: OfficeSettings): Result<Unit> {
        val path = "settings/office"
        return try {
            requireUserId()
            val payload = mapOf<String, Any>(
                "officeName" to settings.officeName.trim().ifBlank { AppConstants.DEFAULT_OFFICE_NAME }.take(120),
                "officeAddress" to settings.officeAddress.trim().ifBlank { AppConstants.DEFAULT_OFFICE_ADDRESS }.take(240),
                "officePhone" to settings.officePhone.trim().ifBlank { AppConstants.DEFAULT_OFFICE_PHONE }.take(40),
                "officeEmail" to settings.officeEmail.trim().ifBlank { AppConstants.DEFAULT_OFFICE_EMAIL }.take(150),
                "officeWebsite" to settings.officeWebsite.trim().take(150),
                "serviceHours" to settings.serviceHours.trim().take(200),
                "signerTitleLine1" to settings.signerTitleLine1.trim().take(100),
                "signerTitleLine2" to settings.signerTitleLine2.trim().take(100),
                "signerSubTitle" to settings.signerSubTitle.trim().take(100),
                "signerName" to settings.signerName.trim().take(120),
                "signerNip" to settings.signerNip.trim().take(60),
                "letterCounter" to settings.letterCounter.coerceIn(0L, 1_000_000L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("settings").document("office").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Submissions ---
    private fun submissionQueryFor(scope: SubmissionQueryScope): Query {
        val base = db.collection("submissions")
        return when (scope) {
            SubmissionQueryScope.Admin -> base
            SubmissionQueryScope.Supervisor -> base
                .whereEqualTo("createdByRole", AppRole.FRONT_OFFICE.key)
            is SubmissionQueryScope.Citizen -> base
                .whereEqualTo("userId", scope.userId)
                .whereEqualTo("createdByRole", AppRole.WARGA.key)
            is SubmissionQueryScope.Rt -> {
                val normRw = OfficialsCatalog.normalizeTerritoryCode(scope.rw).ifBlank { scope.rw.trim() }
                val normRt = OfficialsCatalog.normalizeTerritoryCode(scope.rt).ifBlank { scope.rt.trim() }
                base
                    .whereEqualTo("rw", normRw)
                    .whereEqualTo("rt", normRt)
                    .whereEqualTo("createdByRole", AppRole.WARGA.key)
            }
            is SubmissionQueryScope.Rw -> {
                val normRw = OfficialsCatalog.normalizeTerritoryCode(scope.rw).ifBlank { scope.rw.trim() }
                base
                    .whereEqualTo("rw", normRw)
                    .whereEqualTo("rtVerified", true)
            }
        }.orderBy("createdAt", Query.Direction.DESCENDING)
    }

    private fun frontOfficeVerifiedQuery(): Query = db.collection("submissions")
        .whereEqualTo("rtVerified", true)
        .whereEqualTo("rwVerified", true)
        .orderBy("createdAt", Query.Direction.DESCENDING)

    private fun frontOfficeOwnQuery(userId: String): Query = db.collection("submissions")
        .whereEqualTo("userId", userId)
        .orderBy("createdAt", Query.Direction.DESCENDING)

    private fun List<LetterSubmission>.sortedNewestFirst(): List<LetterSubmission> =
        sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }

    fun observeSubmissionsHead(
        scope: SubmissionQueryScope,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): Flow<PageResult<LetterSubmission>> = flow {
        val uid = requireUserId()
        val path = "submissions"
        emitAll(
            submissionQueryFor(scope)
                .limit((pageSize + 1).toLong())
                .snapshots()
                .map { snap -> snap.toPageResult(pageSize, LetterSubmission::class.java) }
                .distinctUntilChanged { a, b -> a.items == b.items && a.hasMore == b.hasMore }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun fetchMoreSubmissions(
        scope: SubmissionQueryScope,
        afterDocument: DocumentSnapshot,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): Result<PageResult<LetterSubmission>> {
        val path = "submissions"
        return try {
            requireUserId()
            val snap = submissionQueryFor(scope)
                .startAfter(afterDocument)
                .limit((pageSize + 1).toLong())
                .get()
                .await()
            Result.success(snap.toPageResult(pageSize, LetterSubmission::class.java))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeFrontOfficeSubmissionsHead(
        userId: String,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): Flow<FrontOfficePageResult> = flow {
        val uid = requireUserId()
        val path = "submissions"
        val limit = (pageSize + 1).toLong()
        val verifiedFlow = frontOfficeVerifiedQuery()
            .limit(limit)
            .snapshots()
            .map { snap -> snap.toPageResult(pageSize, LetterSubmission::class.java) }
        val ownFlow = frontOfficeOwnQuery(userId)
            .limit(limit)
            .snapshots()
            .map { snap -> snap.toPageResult(pageSize, LetterSubmission::class.java) }
        emitAll(
            combine(verifiedFlow, ownFlow) { verified, own ->
                val merged = (verified.items.filterNot { it.createdByFrontOffice() } + own.items)
                    .associateBy { it.id }
                    .values
                    .toList()
                    .sortedNewestFirst()
                FrontOfficePageResult(
                    items = merged,
                    cursor = FrontOfficeCursor(
                        verifiedLast = verified.lastDocument,
                        verifiedHasMore = verified.hasMore,
                        ownLast = own.lastDocument,
                        ownHasMore = own.hasMore,
                    ),
                )
            }
                .distinctUntilChanged { a, b ->
                    a.items == b.items &&
                        a.cursor.verifiedHasMore == b.cursor.verifiedHasMore &&
                        a.cursor.ownHasMore == b.cursor.ownHasMore
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun fetchMoreFrontOfficeSubmissions(
        userId: String,
        cursor: FrontOfficeCursor,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): Result<FrontOfficePageResult> {
        val path = "submissions"
        return try {
            requireUserId()
            val limit = (pageSize + 1).toLong()
            coroutineScope {
                val verifiedDef = if (cursor.verifiedHasMore && cursor.verifiedLast != null) {
                    async {
                        frontOfficeVerifiedQuery()
                            .startAfter(cursor.verifiedLast)
                            .limit(limit)
                            .get()
                            .await()
                            .toPageResult(pageSize, LetterSubmission::class.java)
                    }
                } else null
                val ownDef = if (cursor.ownHasMore && cursor.ownLast != null) {
                    async {
                        frontOfficeOwnQuery(userId)
                            .startAfter(cursor.ownLast)
                            .limit(limit)
                            .get()
                            .await()
                            .toPageResult(pageSize, LetterSubmission::class.java)
                    }
                } else null
                val verified = verifiedDef?.await()
                val own = ownDef?.await()
                val merged = ((verified?.items.orEmpty().filterNot { it.createdByFrontOffice() }) + own?.items.orEmpty())
                    .associateBy { it.id }
                    .values
                    .toList()
                    .sortedNewestFirst()
                Result.success(
                    FrontOfficePageResult(
                        items = merged,
                        cursor = FrontOfficeCursor(
                            verifiedLast = verified?.lastDocument ?: cursor.verifiedLast,
                            verifiedHasMore = verified?.hasMore ?: false,
                            ownLast = own?.lastDocument ?: cursor.ownLast,
                            ownHasMore = own?.hasMore ?: false,
                        ),
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun cacheSubmissions(items: List<LetterSubmission>, replace: Boolean) {
        val dao = localDao ?: return
        try {
            val entities = items.map { sub ->
                CachedSubmissionEntity(
                    id = sub.id,
                    ownerUid = sub.userId,
                    trackingCode = sub.trackingCode,
                    serviceCode = sub.serviceCode,
                    serviceName = sub.serviceName,
                    status = sub.status,
                    applicantName = sub.applicantName,
                    nik = sub.nik,
                    lingkungan = sub.lingkungan,
                    rw = sub.rw,
                    rt = sub.rt,
                    purpose = sub.purpose,
                    letterNumber = sub.letterNumber,
                    adminNote = sub.adminNote,
                    printCount = sub.printCount,
                    createdAtMillis = sub.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                    updatedAtMillis = sub.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                )
            }
            if (replace) {
                dao.replaceSubmissions(entities)
            } else if (entities.isNotEmpty()) {
                dao.upsertSubmissions(entities)
            }
        } catch (_: Exception) {
            // Local SQL cache is best-effort
        }
    }

    suspend fun createSubmission(
        service: ServiceDefinition,
        trackingCode: String,
        domicileSubtype: String,
        applicantName: String,
        applicantWhatsapp: String,
        nik: String,
        lingkungan: String,
        rw: String,
        rt: String,
        purpose: String,
        formData: Map<String, String>,
        attachments: List<PendingAttachmentUpload>,
        createdByRole: String = AppRole.WARGA.key,
        createdByName: String = "",
    ): Result<String> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Pengguna belum masuk."))
        val uid = user.uid
        val docRef = db.collection("submissions").document()
        val path = docRef.path
        return try {
            val cleanedForm = formData.entries
                .filter { it.key.isNotBlank() && it.value.isNotBlank() && !it.key.startsWith("penandatangan_") }
                .take(48)
                .associate { it.key.take(60) to it.value.trim().take(400) }
            val uniqueAttachments = attachments
                .filter { AttachmentSlot.fromId(it.slotId) != null }
                .distinctBy { it.slotId }
                .take(8)
            val invalidAttachment = uniqueAttachments.firstOrNull { it.base64Data.length < 16 }
            if (invalidAttachment != null) {
                return Result.failure(
                    IllegalArgumentException(
                        "Foto ${invalidAttachment.label.ifBlank { invalidAttachment.slotId }} tidak valid atau kosong. Silakan unggah ulang."
                    )
                )
            }
            val slots = uniqueAttachments.map { it.slotId }
            val normRw = OfficialsCatalog.normalizeTerritoryCode(rw).ifBlank { rw.trim() }.take(10)
            val normRt = OfficialsCatalog.normalizeTerritoryCode(rt).ifBlank { rt.trim() }.take(10)
            val isFo = createdByRole == AppRole.FRONT_OFFICE.key
            val resolvedCreatorRole = if (isFo) AppRole.FRONT_OFFICE.key else AppRole.WARGA.key
            val initialStatus = if (isFo) SubmissionStatus.MENUNGGU_SUPERVISOR else SubmissionStatus.MENUNGGU_RT
            val cleanCreatorName = createdByName.trim().ifBlank { "Front Office" }.take(120)
            val initialHistory = listOf(
                if (isFo) {
                    StatusHistoryEntry(
                        status = initialStatus.name,
                        note = "Permohonan surat diajukan oleh Front Office untuk ${applicantName.trim()}. Menunggu verifikasi dan persetujuan Supervisor.",
                        actorName = cleanCreatorName,
                        actorRole = AppRole.FRONT_OFFICE.key,
                        timestampMillis = System.currentTimeMillis(),
                    ).toMap()
                } else {
                    StatusHistoryEntry(
                        status = initialStatus.name,
                        note = "Permohonan surat dikirim oleh pemohon. Menunggu verifikasi Ketua RT setempat.",
                        actorName = applicantName.trim().take(120),
                        actorRole = AppRole.WARGA.key,
                        timestampMillis = System.currentTimeMillis(),
                    ).toMap()
                }
            )
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("trackingCode", trackingCode.take(40))
                put("serviceCode", service.code)
                put("serviceName", service.title.take(140))
                if (domicileSubtype.isNotBlank()) put("domicileSubtype", domicileSubtype.take(30))
                put("status", initialStatus.name)
                put("createdByRole", resolvedCreatorRole)
                if (isFo && createdByName.isNotBlank()) {
                    put("createdByName", createdByName.trim().take(120))
                }
                put("applicantName", applicantName.trim().take(120))
                put("applicantEmail", safeUserEmail(user, "warga@example.com"))
                put("applicantWhatsapp", applicantWhatsapp.trim().take(30))
                put("nik", nik.trim().take(20))
                put("lingkungan", lingkungan.trim().take(40))
                put("rw", normRw)
                put("rt", normRt)
                put("purpose", purpose.trim().take(300))
                put("formData", cleanedForm)
                put("attachmentSlots", slots)
                put("statusHistory", initialHistory)
                put("statementAccepted", true)
                put("printCount", 0L)
                put("rtVerified", false)
                put("rwVerified", false)
                put("rtStatementAccepted", false)
                put("rwStatementAccepted", false)
                put("bypassedByAdmin", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            // Write the parent submission first so attachment rules verify an already-committed parent
            // without relying on cross-document getAfter() or hitting batch access limits.
            docRef.set(payload).await()
            if (uniqueAttachments.isNotEmpty()) {
                try {
                    for (chunk in uniqueAttachments.chunked(5)) {
                        val attBatch = db.batch()
                        for (att in chunk) {
                            val attRef = docRef.collection("attachments").document(att.slotId)
                            val attPayload = mapOf<String, Any>(
                                "userId" to uid,
                                "slotId" to att.slotId,
                                "label" to att.label.trim().ifBlank { att.slotId }.take(100),
                                "mimeType" to "image/jpeg",
                                "base64Data" to att.base64Data.take(470000),
                                "createdAt" to FieldValue.serverTimestamp(),
                            )
                            attBatch.set(attRef, attPayload)
                        }
                        attBatch.commit().await()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.CREATE, "$path/attachments")
                    return Result.failure(e)
                }
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun loadAttachments(submissionId: String, allowStaffRead: Boolean): Result<List<SubmissionAttachment>> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Belum masuk."))
        val path = "submissions/$submissionId/attachments"
        return try {
            val baseRef = db.collection("submissions").document(submissionId).collection("attachments")
            val query = if (allowStaffRead) baseRef else baseRef.whereEqualTo("userId", uid)
            val snap = query.get().await()
            val items = snap.toObjects(SubmissionAttachment::class.java, ServerTimestampBehavior.ESTIMATE)
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubmissionStatusAndData(
        submission: LetterSubmission,
        newStatus: SubmissionStatus,
        adminNote: String,
        letterNumber: String,
        actorName: String,
        actorRole: String = AppRole.ADMIN.key,
        updatedApplicantName: String = submission.applicantName,
        updatedWhatsapp: String = submission.applicantWhatsapp,
        updatedNik: String = submission.nik,
        updatedLingkungan: String = submission.lingkungan,
        updatedRw: String = submission.rw,
        updatedRt: String = submission.rt,
        updatedPurpose: String = submission.purpose,
        updatedFormData: Map<String, String> = submission.formData,
        statusChangedNote: String? = null,
    ): Result<Unit> {
        val path = "submissions/${submission.id}"
        return try {
            requireUserId()
            require(submission.id.isNotBlank()) { "ID pengajuan kosong." }
            val existingHistory = submission.statusHistory.toMutableList()
            val isStatusChanged = newStatus.name != submission.status
            val isFo = actorRole == AppRole.FRONT_OFFICE.key
            val isSupervisor = actorRole == AppRole.SUPERVISOR.key
            val defaultActorName = when {
                isSupervisor -> "Supervisor"
                isFo -> "Front Office"
                else -> "Admin Kelurahan"
            }
            val resolvedActorRole = when {
                isSupervisor -> AppRole.SUPERVISOR.key
                isFo -> AppRole.FRONT_OFFICE.key
                else -> AppRole.ADMIN.key
            }
            val noteForHistory = statusChangedNote ?: when {
                isStatusChanged && adminNote.isNotBlank() -> adminNote.trim()
                isStatusChanged -> "Status diperbarui menjadi ${newStatus.label}."
                isSupervisor -> "Data pengajuan diperbarui oleh Supervisor."
                isFo -> "Data pengajuan diperbarui oleh Front Office."
                else -> "Data pengajuan diperbarui oleh admin."
            }
            val cleanNote = adminNote.trim().take(500)
            val cleanLetterNumber = letterNumber.trim().take(80)
            val cleanName = updatedApplicantName.trim().ifBlank { submission.applicantName }.take(120)
            val cleanWa = updatedWhatsapp.trim().ifBlank { submission.applicantWhatsapp }.take(30)
            val cleanNik = updatedNik.trim().take(20)
            val cleanLing = updatedLingkungan.trim().take(40)
            val cleanRw = OfficialsCatalog.normalizeTerritoryCode(updatedRw).ifBlank { updatedRw.trim() }.take(10)
            val cleanRt = OfficialsCatalog.normalizeTerritoryCode(updatedRt).ifBlank { updatedRt.trim() }.take(10)
            val cleanPurpose = updatedPurpose.trim().take(300)
            val cleanedForm = updatedFormData.entries
                .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                .take(48)
                .associate { it.key.take(60) to it.value.trim().take(400) }
            val diff = mutableMapOf<String, Any>()
            if (isStatusChanged) diff["status"] = newStatus.name
            if (cleanNote != submission.adminNote.trim()) diff["adminNote"] = cleanNote
            if (cleanLetterNumber != submission.letterNumber.trim()) diff["letterNumber"] = cleanLetterNumber
            if (cleanName != submission.applicantName) diff["applicantName"] = cleanName
            if (cleanWa != submission.applicantWhatsapp) diff["applicantWhatsapp"] = cleanWa
            if (cleanNik != submission.nik) diff["nik"] = cleanNik
            if (cleanLing != submission.lingkungan) diff["lingkungan"] = cleanLing
            if (cleanRw != submission.rw) diff["rw"] = cleanRw
            if (cleanRt != submission.rt) diff["rt"] = cleanRt
            if (cleanPurpose != submission.purpose) diff["purpose"] = cleanPurpose
            if (cleanedForm != submission.formData) diff["formData"] = cleanedForm

            if (diff.isEmpty() && statusChangedNote == null) {
                return Result.success(Unit)
            }
            existingHistory.add(
                StatusHistoryEntry(
                    status = newStatus.name,
                    note = noteForHistory.take(300),
                    actorName = actorName.ifBlank { defaultActorName }.take(100),
                    actorRole = resolvedActorRole,
                    timestampMillis = System.currentTimeMillis(),
                ).toMap()
            )
            diff["statusHistory"] = existingHistory.takeLast(34)
            diff["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("submissions").document(submission.id).update(diff).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifySubmissionAsRt(
        submission: LetterSubmission,
        staff: StaffRole,
        approve: Boolean,
        note: String,
        statementAccepted: Boolean,
    ): Result<Unit> {
        val path = "submissions/${submission.id}"
        return try {
            requireUserId()
            require(submission.id.isNotBlank()) { "ID pengajuan kosong." }
            val trimmedNote = note.trim().take(400)
            if (approve) {
                require(statementAccepted) { "Pernyataan pertanggungjawaban wajib disetujui." }
            } else {
                require(trimmedNote.length >= 3) { "Alasan penolakan minimal 3 karakter." }
            }
            val actorLabel = "${staff.name} (${staff.jabatan})".take(120)
            val nextStatus = if (approve) SubmissionStatus.MENUNGGU_RW else SubmissionStatus.DITOLAK
            val historyNote = when {
                approve && trimmedNote.isNotBlank() -> "Diverifikasi ${staff.jabatan}. Catatan: $trimmedNote"
                approve -> "Diverifikasi dan diteruskan ke Ketua RW oleh ${staff.jabatan}."
                else -> "Ditolak oleh ${staff.jabatan}. Alasan: $trimmedNote"
            }
            val nextHistory = (submission.statusHistory + StatusHistoryEntry(
                status = nextStatus.name,
                note = historyNote.take(300),
                actorName = actorLabel,
                actorRole = "rt",
                timestampMillis = System.currentTimeMillis(),
            ).toMap()).takeLast(38)
            val payload = if (approve) {
                mapOf<String, Any>(
                    "status" to nextStatus.name,
                    "rtVerified" to true,
                    "rtVerifiedBy" to actorLabel,
                    "rtVerifiedAt" to FieldValue.serverTimestamp(),
                    "rtNote" to trimmedNote,
                    "rtStatementAccepted" to true,
                    "statusHistory" to nextHistory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            } else {
                mapOf<String, Any>(
                    "status" to nextStatus.name,
                    "rtVerified" to false,
                    "rtVerifiedBy" to actorLabel,
                    "rtVerifiedAt" to FieldValue.serverTimestamp(),
                    "rtNote" to trimmedNote,
                    "adminNote" to "[${staff.jabatan}] $trimmedNote".take(500),
                    "statusHistory" to nextHistory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            db.collection("submissions").document(submission.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifySubmissionAsRw(
        submission: LetterSubmission,
        staff: StaffRole,
        approve: Boolean,
        note: String,
        statementAccepted: Boolean,
    ): Result<Unit> {
        val path = "submissions/${submission.id}"
        return try {
            requireUserId()
            require(submission.id.isNotBlank()) { "ID pengajuan kosong." }
            val trimmedNote = note.trim().take(400)
            if (approve) {
                require(statementAccepted) { "Pernyataan pertanggungjawaban wajib disetujui." }
            } else {
                require(trimmedNote.length >= 3) { "Alasan penolakan minimal 3 karakter." }
            }
            val actorLabel = "${staff.name} (${staff.jabatan})".take(120)
            val nextStatus = if (approve) SubmissionStatus.MENUNGGU else SubmissionStatus.DITOLAK
            val historyNote = when {
                approve && trimmedNote.isNotBlank() -> "Diverifikasi ${staff.jabatan}. Catatan: $trimmedNote"
                approve -> "Diverifikasi dan diteruskan ke Front Office / Admin Kelurahan oleh ${staff.jabatan}."
                else -> "Ditolak oleh ${staff.jabatan}. Alasan: $trimmedNote"
            }
            val nextHistory = (submission.statusHistory + StatusHistoryEntry(
                status = nextStatus.name,
                note = historyNote.take(300),
                actorName = actorLabel,
                actorRole = "rw",
                timestampMillis = System.currentTimeMillis(),
            ).toMap()).takeLast(38)
            val payload = if (approve) {
                mapOf<String, Any>(
                    "status" to nextStatus.name,
                    "rwVerified" to true,
                    "rwVerifiedBy" to actorLabel,
                    "rwVerifiedAt" to FieldValue.serverTimestamp(),
                    "rwNote" to trimmedNote,
                    "rwStatementAccepted" to true,
                    "statusHistory" to nextHistory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            } else {
                mapOf<String, Any>(
                    "status" to nextStatus.name,
                    "rwVerified" to false,
                    "rwVerifiedBy" to actorLabel,
                    "rwVerifiedAt" to FieldValue.serverTimestamp(),
                    "rwNote" to trimmedNote,
                    "adminNote" to "[${staff.jabatan}] $trimmedNote".take(500),
                    "statusHistory" to nextHistory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            db.collection("submissions").document(submission.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun bypassSubmissionVerificationAsAdmin(
        submission: LetterSubmission,
        actorName: String,
        reason: String,
    ): Result<Unit> {
        val path = "submissions/${submission.id}"
        return try {
            requireUserId()
            require(submission.id.isNotBlank()) { "ID pengajuan kosong." }
            val trimmedReason = reason.trim().take(400)
            require(trimmedReason.length >= 3) { "Alasan bypass minimal 3 karakter." }
            val actor = actorName.trim().ifBlank { "Admin Kelurahan" }.take(100)
            val bypassLabel = "Bypass Admin ($actor)".take(120)
            val stageLabel = if (!submission.rtVerified) "RT & RW" else "RW"
            val nextHistory = (submission.statusHistory + StatusHistoryEntry(
                status = SubmissionStatus.MENUNGGU.name,
                note = "Verifikasi $stageLabel dibantu (bypass) oleh Admin Kelurahan. Alasan: $trimmedReason".take(300),
                actorName = actor,
                actorRole = "admin",
                timestampMillis = System.currentTimeMillis(),
            ).toMap()).takeLast(38)
            val payload = buildMap<String, Any> {
                put("status", SubmissionStatus.MENUNGGU.name)
                if (!submission.rtVerified) {
                    put("rtVerified", true)
                    put("rtVerifiedBy", bypassLabel)
                    put("rtVerifiedAt", FieldValue.serverTimestamp())
                    put("rtNote", "Dibantu verifikasi oleh Admin: $trimmedReason".take(400))
                    put("rtStatementAccepted", true)
                }
                put("rwVerified", true)
                put("rwVerifiedBy", bypassLabel)
                put("rwVerifiedAt", FieldValue.serverTimestamp())
                put("rwNote", "Dibantu verifikasi oleh Admin: $trimmedReason".take(400))
                put("rwStatementAccepted", true)
                put("bypassedByAdmin", true)
                put("bypassReason", trimmedReason)
                put("bypassedBy", actor)
                put("bypassedAt", FieldValue.serverTimestamp())
                put("statusHistory", nextHistory)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("submissions").document(submission.id).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- RT/RW Official Directory, Invites & Staff Roles ---
    fun observeOfficials(): Flow<List<OfficialRecord>> = flow {
        val uid = requireUserId()
        val path = "officials"
        emitAll(
            db.collection(path)
                .orderBy("kodeWilayah", Query.Direction.ASCENDING)
                .limit(OFFICIALS_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(OfficialRecord::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeStaffRoles(): Flow<List<StaffRole>> = flow {
        val uid = requireUserId()
        val path = "staffRoles"
        emitAll(
            db.collection(path)
                .orderBy("kodeWilayah", Query.Direction.ASCENDING)
                .limit(OFFICIALS_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(StaffRole::class.java, ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    private fun enqueueOfficialCredentialWrites(
        batch: WriteBatch,
        actorUid: String,
        official: OfficialRecord,
        newUsername: String,
        newPassword: String,
    ) {
        val normRole = if (official.role.equals("rw", ignoreCase = true)) "rw" else "rt"
        val normRw = OfficialsCatalog.normalizeTerritoryCode(official.rw).ifBlank { official.rw.trim() }
        val normRt = if (normRole == "rt") {
            OfficialsCatalog.normalizeTerritoryCode(official.rt).ifBlank { official.rt.trim() }
        } else {
            ""
        }
        val cleanName = official.name.trim().take(120)
        require(cleanName.isNotBlank()) { "Nama Ketua ${normRole.uppercase()} wajib diisi." }
        val cleanJabatan = official.jabatan.trim().ifBlank { "KETUA ${normRole.uppercase()}" }.take(60)
        val cleanLing = official.lingkungan.trim().ifBlank { OfficialsCatalog.lingkunganForRw(normRw) }.take(40)
        val cleanNik = official.nik.filter { it.isDigit() }.take(20)
        val cleanPhone = official.phone.trim().take(30)
        val trimmedUser = newUsername.trim().take(60)
        val trimmedPass = newPassword.trim()

        var targetInviteId = official.inviteId
        var targetUsername = official.credentialUsername

        if (trimmedPass.isNotBlank()) {
            require(trimmedUser.length >= 3) { "Username minimal 3 karakter (contoh: RW08-RT05 atau RW25)." }
            require(trimmedPass.length >= 4) { "Password minimal 4 karakter." }
            val computedId = CredentialHash.computeInviteId(trimmedUser, trimmedPass)
            if (isValidInviteIdFormat(official.inviteId) && official.inviteId != computedId) {
                batch.delete(db.collection("officialInvites").document(official.inviteId))
            }
            val invitePayload = mapOf<String, Any>(
                "role" to normRole,
                "kodeWilayah" to official.kodeWilayah.take(30),
                "lingkungan" to cleanLing,
                "rw" to normRw,
                "rt" to normRt,
                "name" to cleanName,
                "jabatan" to cleanJabatan,
                "claimed" to false,
                "createdBy" to actorUid,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            batch.set(db.collection("officialInvites").document(computedId), invitePayload)
            targetInviteId = computedId
            targetUsername = trimmedUser
        } else if (trimmedUser.isNotBlank() && official.credentialUsername.isBlank()) {
            targetUsername = trimmedUser
        }

        val officialPayload = mapOf<String, Any>(
            "kodeWilayah" to official.kodeWilayah.take(30),
            "role" to normRole,
            "rw" to normRw,
            "rt" to normRt,
            "lingkungan" to cleanLing,
            "name" to cleanName,
            "phone" to cleanPhone,
            "jabatan" to cleanJabatan,
            "nik" to cleanNik,
            "credentialUsername" to targetUsername,
            "inviteId" to targetInviteId,
            "active" to official.active,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        batch.set(db.collection("officials").document(official.kodeWilayah), officialPayload)
    }

    suspend fun saveOfficialWithCredential(
        official: OfficialRecord,
        newUsername: String,
        newPassword: String,
    ): Result<Unit> {
        val path = "officials/${official.kodeWilayah}"
        return try {
            val actorUid = requireUserId()
            val batch = db.batch()
            enqueueOfficialCredentialWrites(batch, actorUid, official, newUsername, newPassword)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun assignOfficialToUser(
        official: OfficialRecord,
        targetUser: UserProfile,
        previousStaffUid: String?,
    ): Result<Unit> {
        val path = "staffRoles/${targetUser.userId}"
        return try {
            val actorUid = requireUserId()
            require(
                !isPrimaryAdminEmail(targetUser.email) &&
                    targetUser.role != AppRole.ADMIN.key &&
                    targetUser.role != AppRole.SUPERVISOR.key &&
                    targetUser.role != AppRole.FRONT_OFFICE.key
            ) {
                "Akun Admin, Supervisor, atau Front Office tidak dapat ditugaskan sebagai Ketua RT/RW."
            }
            val normRole = if (official.role.equals("rw", ignoreCase = true)) "rw" else "rt"
            val normRw = OfficialsCatalog.normalizeTerritoryCode(official.rw).ifBlank { official.rw.trim() }
            val normRt = if (normRole == "rt") {
                OfficialsCatalog.normalizeTerritoryCode(official.rt).ifBlank { official.rt.trim() }
            } else {
                ""
            }
            val staffPayload = mapOf<String, Any>(
                "userId" to targetUser.userId,
                "email" to targetUser.email.take(150),
                "role" to normRole,
                "kodeWilayah" to official.kodeWilayah.take(30),
                "lingkungan" to official.lingkungan.ifBlank { OfficialsCatalog.lingkunganForRw(normRw) }.take(40),
                "rw" to normRw,
                "rt" to normRt,
                "name" to official.name.ifBlank { targetUser.displayName }.take(120),
                "jabatan" to official.jabatan.ifBlank { "KETUA ${normRole.uppercase()}" }.take(60),
                "active" to true,
                "assignedBy" to actorUid,
                "username" to official.credentialUsername.ifBlank { official.kodeWilayah }.take(60),
                "loginCount" to 0L,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            if (!previousStaffUid.isNullOrBlank() && previousStaffUid != targetUser.userId) {
                batch.delete(db.collection("staffRoles").document(previousStaffUid))
                batch.update(
                    db.collection("users").document(previousStaffUid),
                    mapOf("role" to AppRole.WARGA.key, "updatedAt" to FieldValue.serverTimestamp()),
                )
            }
            batch.set(db.collection("staffRoles").document(targetUser.userId), staffPayload)
            batch.update(
                db.collection("users").document(targetUser.userId),
                mapOf("role" to normRole, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeStaffRole(staffRole: StaffRole): Result<Unit> {
        val path = "staffRoles/${staffRole.userId}"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("staffRoles").document(staffRole.userId))
            batch.update(
                db.collection("users").document(staffRole.userId),
                mapOf("role" to AppRole.WARGA.key, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun bulkSetOfficialCredentials(
        targets: List<OfficialRecord>,
        password: String,
    ): Result<Int> {
        val trimmedPass = password.trim()
        if (trimmedPass.length < 4) {
            return Result.failure(IllegalArgumentException("Password minimal 4 karakter."))
        }
        if (targets.isEmpty()) {
            return Result.success(0)
        }
        return try {
            val actorUid = requireUserId()
            var updated = 0
            // At most 3 writes per official (new invite + official record + optional stale invite delete) => <= 300 writes (< 500 batch limit)
            for (chunk in targets.chunked(100)) {
                val batch = db.batch()
                for (official in chunk) {
                    val normRole = if (official.role.equals("rw", ignoreCase = true)) "rw" else "rt"
                    val normRw = OfficialsCatalog.normalizeTerritoryCode(official.rw).ifBlank { official.rw.trim() }
                    val normRt = if (normRole == "rt") {
                        OfficialsCatalog.normalizeTerritoryCode(official.rt).ifBlank { official.rt.trim() }
                    } else {
                        ""
                    }
                    val code = official.kodeWilayah.trim().take(30)
                    if (code.isBlank()) continue
                    val cleanName = official.name.trim().ifBlank { official.jabatan.ifBlank { code } }.take(120)
                    val cleanJabatan = official.jabatan.trim().ifBlank { "KETUA ${normRole.uppercase(Locale.ROOT)}" }.take(60)
                    val cleanLing = official.lingkungan.trim().ifBlank { OfficialsCatalog.lingkunganForRw(normRw) }.take(40)
                    val cleanNik = official.nik.filter { it.isDigit() }.take(20)
                    val cleanPhone = official.phone.trim().take(30)
                    val username = code
                    val computedId = CredentialHash.computeInviteId(username, trimmedPass)
                    if (isValidInviteIdFormat(official.inviteId) && official.inviteId != computedId) {
                        batch.delete(db.collection("officialInvites").document(official.inviteId))
                    }
                    val invitePayload = mapOf<String, Any>(
                        "role" to normRole,
                        "kodeWilayah" to code,
                        "lingkungan" to cleanLing,
                        "rw" to normRw,
                        "rt" to normRt,
                        "name" to cleanName,
                        "jabatan" to cleanJabatan,
                        "claimed" to false,
                        "createdBy" to actorUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(db.collection("officialInvites").document(computedId), invitePayload)

                    val officialPayload = mapOf<String, Any>(
                        "kodeWilayah" to code,
                        "role" to normRole,
                        "rw" to normRw,
                        "rt" to normRt,
                        "lingkungan" to cleanLing,
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "jabatan" to cleanJabatan,
                        "nik" to cleanNik,
                        "credentialUsername" to username,
                        "inviteId" to computedId,
                        "active" to official.active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    batch.set(db.collection("officials").document(code), officialPayload)
                    updated++
                }
                batch.commit().await()
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "officialInvites")
            Result.failure(e)
        }
    }

    suspend fun resetOfficialAccessAndPassword(
        official: OfficialRecord,
        linkedStaff: StaffRole?,
        newUsername: String,
        newPassword: String,
    ): Result<Unit> {
        val trimmedPass = newPassword.trim()
        if (trimmedPass.length < 4) {
            return Result.failure(IllegalArgumentException("Password baru minimal 4 karakter."))
        }
        val effectiveUser = newUsername.trim().ifBlank { official.kodeWilayah }
        val path = "officials/${official.kodeWilayah}"
        return try {
            val actorUid = requireUserId()
            val batch = db.batch()
            if (linkedStaff != null) {
                batch.delete(db.collection("staffRoles").document(linkedStaff.userId))
                batch.update(
                    db.collection("users").document(linkedStaff.userId),
                    mapOf("role" to AppRole.WARGA.key, "updatedAt" to FieldValue.serverTimestamp()),
                )
            }
            enqueueOfficialCredentialWrites(batch, actorUid, official, effectiveUser, trimmedPass)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordStaffLogin(userId: String, hasFirstLogin: Boolean): Result<Unit> {
        val path = "staffRoles/$userId"
        return try {
            requireUserId()
            val payload = buildMap<String, Any> {
                if (!hasFirstLogin) put("firstLoginAt", FieldValue.serverTimestamp())
                put("lastLoginAt", FieldValue.serverTimestamp())
                put("loginCount", FieldValue.increment(1L))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("staffRoles").document(userId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimOfficialInvite(
        user: FirebaseUser,
        username: String,
        password: String,
        expectedRole: String? = null,
    ): Result<StaffRole> {
        val u = username.trim()
        val p = password.trim()
        if (u.isBlank() || p.isBlank()) {
            return Result.failure(IllegalArgumentException("Username dan password wajib diisi."))
        }
        val inviteId = CredentialHash.computeInviteId(u, p)
        val invRef = db.collection("officialInvites").document(inviteId)
        val staffRef = db.collection("staffRoles").document(user.uid)
        return try {
            val snap = try {
                invRef.get().await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return Result.failure(
                        IllegalArgumentException("Username atau password salah, atau akses sudah digunakan.")
                    )
                }
                throw e
            }
            if (!snap.exists()) {
                return Result.failure(
                    IllegalArgumentException("Username atau password salah, atau akses belum diatur oleh Admin.")
                )
            }
            if (snap.getBoolean("claimed") == true) {
                return Result.failure(
                    IllegalArgumentException("Kredensial ini sudah digunakan. Hubungi Admin Kelurahan untuk mengatur ulang.")
                )
            }
            val role = snap.getString("role").orEmpty()
            val kodeWilayah = snap.getString("kodeWilayah").orEmpty()
            val lingkungan = snap.getString("lingkungan").orEmpty()
            val rw = snap.getString("rw").orEmpty()
            val rt = snap.getString("rt").orEmpty()
            val name = snap.getString("name").orEmpty()
            val jabatan = snap.getString("jabatan").orEmpty()
            if (role !in listOf("rt", "rw") || kodeWilayah.isBlank() || rw.isBlank()) {
                return Result.failure(IllegalStateException("Data undangan Ketua RT/RW tidak lengkap."))
            }
            if (!expectedRole.isNullOrBlank() && !role.equals(expectedRole, ignoreCase = true)) {
                val actualLabel = if (role == "rw") "Ketua RW" else "Ketua RT"
                val tabLabel = if (expectedRole.equals("rw", true)) "Ketua RW" else "Ketua RT"
                return Result.failure(
                    IllegalArgumentException("Kode wilayah $kodeWilayah terdaftar sebagai $actualLabel, bukan $tabLabel. Silakan gunakan akun yang sesuai.")
                )
            }
            val email = safeUserEmail(user, "petugas@example.com")
            val normalizedDisplayUser = CredentialHash.normalizeUsername(u).uppercase(Locale.ROOT).take(60)
            val batch = db.batch()
            batch.update(
                invRef,
                mapOf(
                    "claimed" to true,
                    "claimedBy" to user.uid,
                    "claimedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                staffRef,
                mapOf<String, Any>(
                    "userId" to user.uid,
                    "email" to email,
                    "role" to role,
                    "kodeWilayah" to kodeWilayah,
                    "lingkungan" to lingkungan,
                    "rw" to rw,
                    "rt" to rt,
                    "name" to name,
                    "jabatan" to jabatan,
                    "active" to true,
                    "assignedBy" to user.uid,
                    "inviteId" to inviteId,
                    "username" to normalizedDisplayUser,
                    "firstLoginAt" to FieldValue.serverTimestamp(),
                    "lastLoginAt" to FieldValue.serverTimestamp(),
                    "loginCount" to 1L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            val nowTs = com.google.firebase.Timestamp.now()
            Result.success(
                StaffRole(
                    id = user.uid,
                    userId = user.uid,
                    email = email,
                    role = role,
                    kodeWilayah = kodeWilayah,
                    lingkungan = lingkungan,
                    rw = rw,
                    rt = rt,
                    name = name,
                    jabatan = jabatan,
                    active = true,
                    assignedBy = user.uid,
                    inviteId = inviteId,
                    username = normalizedDisplayUser,
                    firstLoginAt = nowTs,
                    lastLoginAt = nowTs,
                    loginCount = 1L,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "staffRoles/${user.uid}")
            Result.failure(e)
        }
    }

    suspend fun incrementPrintCount(submissionId: String): Result<Unit> {
        val path = "submissions/$submissionId"
        return try {
            requireUserId()
            db.collection("submissions").document(submissionId).update(
                mapOf(
                    "printCount" to FieldValue.increment(1L),
                    "lastPrintedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubmission(
        submissionId: String,
        attachmentSlots: List<String>? = null,
    ): Result<Unit> {
        val path = "submissions/$submissionId"
        return try {
            requireUserId()
            val subRef = db.collection("submissions").document(submissionId)
            val batch = db.batch()
            if (attachmentSlots != null) {
                for (slot in attachmentSlots.distinct().take(8)) {
                    if (slot.isNotBlank()) {
                        batch.delete(subRef.collection("attachments").document(slot))
                    }
                }
            } else {
                val attSnap = subRef.collection("attachments").get().await()
                for (doc in attSnap.documents) {
                    batch.delete(doc.reference)
                }
            }
            batch.delete(subRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Centralized Citizen Registry (Admin only) ---
    private fun citizensQuery(): Query =
        db.collection("citizens").orderBy("fullName", Query.Direction.ASCENDING)

    fun observeCitizensHead(pageSize: Int = DEFAULT_PAGE_SIZE): Flow<PageResult<CitizenRecord>> = flow {
        val uid = requireUserId()
        val path = "citizens"
        emitAll(
            citizensQuery()
                .limit((pageSize + 1).toLong())
                .snapshots()
                .map { snap -> snap.toPageResult(pageSize, CitizenRecord::class.java) }
                .distinctUntilChanged { a, b -> a.items == b.items && a.hasMore == b.hasMore }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun fetchMoreCitizens(
        afterDocument: DocumentSnapshot,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): Result<PageResult<CitizenRecord>> {
        val path = "citizens"
        return try {
            requireUserId()
            val snap = citizensQuery()
                .startAfter(afterDocument)
                .limit((pageSize + 1).toLong())
                .get()
                .await()
            Result.success(snap.toPageResult(pageSize, CitizenRecord::class.java))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun findCitizenByNik(nik: String): Result<CitizenRecord?> {
        val path = "citizens"
        return try {
            requireUserId()
            val cleanNik = nik.trim().take(20)
            if (cleanNik.isBlank()) return Result.success(null)
            val snap = db.collection(path)
                .whereEqualTo("nik", cleanNik)
                .limit(1)
                .get()
                .await()
            val found = snap.documents.firstOrNull()
                ?.toObject(CitizenRecord::class.java, ServerTimestampBehavior.ESTIMATE)
            Result.success(found)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun cacheCitizens(items: List<CitizenRecord>, replace: Boolean) {
        val dao = localDao ?: return
        try {
            val entities = items.map { c ->
                CachedCitizenEntity(
                    id = c.id,
                    nik = c.nik,
                    fullName = c.fullName,
                    gender = c.gender,
                    lingkungan = c.lingkungan,
                    rw = c.rw,
                    rt = c.rt,
                    phone = c.phone,
                    updatedAtMillis = c.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                )
            }
            if (replace) {
                dao.replaceCitizens(entities)
            } else if (entities.isNotEmpty()) {
                dao.upsertCitizens(entities)
            }
        } catch (_: Exception) {
            // Best-effort local SQL sync
        }
    }

    suspend fun saveCitizen(record: CitizenRecord): Result<String> {
        val isNew = record.id.isBlank()
        val docRef = if (isNew) db.collection("citizens").document()
        else db.collection("citizens").document(record.id)
        val path = docRef.path
        return try {
            requireUserId()
            val nik = record.nik.trim().take(20)
            require(nik.length >= 8) { "NIK minimal 8 digit (disarankan 16 digit)." }
            val name = record.fullName.trim().take(120)
            require(name.length >= 2) { "Nama lengkap wajib diisi." }
            val base = buildMap<String, Any> {
                put("nik", nik)
                put("kkNumber", record.kkNumber.trim().take(20))
                put("fullName", name)
                put("birthPlace", record.birthPlace.trim().take(80))
                put("birthDate", record.birthDate.trim().take(30))
                put("gender", record.gender.trim().ifBlank { "Laki-laki" }.take(20))
                put("religion", record.religion.trim().ifBlank { "Islam" }.take(30))
                put("maritalStatus", record.maritalStatus.trim().ifBlank { "Kawin" }.take(30))
                put("occupation", record.occupation.trim().take(80))
                put("phone", record.phone.trim().take(30))
                put("lingkungan", record.lingkungan.trim().ifBlank { "Cimenyan I" }.take(40))
                val normRw = OfficialsCatalog.normalizeTerritoryCode(record.rw)
                    .ifBlank { record.rw.trim() }
                    .ifBlank { "001" }
                    .take(10)
                val normRt = OfficialsCatalog.normalizeTerritoryCode(record.rt)
                    .ifBlank { record.rt.trim() }
                    .ifBlank { "001" }
                    .take(10)
                put("rw", normRw)
                put("rt", normRt)
                put("addressDetail", record.addressDetail.trim().take(200))
                put("notes", record.notes.trim().take(400))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (isNew) {
                docRef.set(base + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(base).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCitizen(citizenId: String): Result<Unit> {
        val path = "citizens/$citizenId"
        return try {
            requireUserId()
            db.collection("citizens").document(citizenId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Local SQL Notification Logs ---
    fun observeNotificationLogs(userId: String): Flow<List<NotificationLogEntity>> =
        localDao?.observeNotifications(userId) ?: flow { emit(emptyList()) }

    fun observeUnreadNotificationCount(userId: String): Flow<Int> =
        localDao?.observeUnreadCount(userId) ?: flow { emit(0) }

    fun observeCachedSqlCount(): Flow<Int> =
        localDao?.observeSubmissionCount() ?: flow { emit(0) }

    suspend fun recordNotification(log: NotificationLogEntity) {
        try { localDao?.insertNotification(log) } catch (_: Exception) {}
    }

    suspend fun markAllNotificationsRead(userId: String) {
        try { localDao?.markAllNotificationsRead(userId) } catch (_: Exception) {}
    }

    suspend fun clearLocalCache() {
        try {
            localDao?.clearSubmissions()
            localDao?.clearCitizens()
            localDao?.clearNotifications()
        } catch (_: Exception) {}
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 25
        const val OFFICIALS_LIMIT = 200L
    }
}
