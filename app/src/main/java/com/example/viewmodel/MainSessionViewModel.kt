package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.friendlyErrorMessage
import com.example.data.local.NotificationLogEntity
import com.example.data.local.UserPreferences
import com.example.data.model.AppRole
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
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.AdminDashboardCounts
import com.example.data.repository.FrontOfficeCursor
import com.example.data.repository.LanteraRepository
import com.example.data.repository.PendingAttachmentUpload
import com.example.data.repository.SubmissionQueryScope
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.example.util.FormatUtils
import com.example.util.NotificationHelper
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InAppAlert(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val submissionId: String? = null,
)

class MainSessionViewModel(
    private val appContext: Context,
    private val repository: LanteraRepository,
    private val preferences: UserPreferences,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String,
    val role: AppRole,
    val isPrimaryAdmin: Boolean,
    val staffRole: StaffRole? = null,
) : ViewModel() {

    val isAdmin: Boolean get() = role == AppRole.ADMIN
    val isSupervisor: Boolean get() = role == AppRole.SUPERVISOR
    val isFrontOffice: Boolean get() = role == AppRole.FRONT_OFFICE
    val isOfficial: Boolean get() = role == AppRole.RT || role == AppRole.RW

    private var lastKnownStatuses: Map<String, String>? = null
    private var baselineLoaded = false
    private var pendingStatusSnapshot: List<LetterSubmission>? = null

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    private val _inAppAlert = MutableStateFlow<InAppAlert?>(null)
    val inAppAlert: StateFlow<InAppAlert?> = _inAppAlert.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    val soundEnabled: StateFlow<Boolean> = preferences.soundEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), true)

    val notificationLogs: StateFlow<List<NotificationLogEntity>> =
        repository.observeNotificationLogs(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val unreadNotifications: StateFlow<Int> =
        repository.observeUnreadNotificationCount(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), 0)

    val cachedSqlCount: StateFlow<Int> =
        repository.observeCachedSqlCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), 0)

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { err ->
            rethrowPureCancellation(err)
            Log.w(TAG, "observeUserProfile failed", err)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val officeSettings: StateFlow<OfficeSettings> = repository.observeOfficeSettings()
        .catch { err ->
            rethrowPureCancellation(err)
            Log.w(TAG, "observeOfficeSettings failed", err)
            emit(OfficeSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), OfficeSettings())

    private sealed interface SubmissionCursor {
        val hasMore: Boolean

        data class Single(
            val lastDoc: DocumentSnapshot?,
            override val hasMore: Boolean,
        ) : SubmissionCursor

        data class FrontOffice(
            val cursor: FrontOfficeCursor,
        ) : SubmissionCursor {
            override val hasMore: Boolean get() = cursor.hasMore
        }
    }

    private val _dashboardCounts = MutableStateFlow(AdminDashboardCounts())
    val dashboardCounts: StateFlow<AdminDashboardCounts> = _dashboardCounts.asStateFlow()

    private val _extraSubmissions = MutableStateFlow<List<LetterSubmission>>(emptyList())
    private val _submissionsHasMore = MutableStateFlow(false)
    val submissionsHasMore: StateFlow<Boolean> = _submissionsHasMore.asStateFlow()
    private val _submissionsLoadingMore = MutableStateFlow(false)
    val submissionsLoadingMore: StateFlow<Boolean> = _submissionsLoadingMore.asStateFlow()
    private var submissionsHeadCursor: SubmissionCursor? = null
    private var submissionsLoadedMoreCursor: SubmissionCursor? = null
    private var submissionsGeneration = 0

    private val _extraCitizens = MutableStateFlow<List<CitizenRecord>>(emptyList())
    private val _citizensHasMore = MutableStateFlow(false)
    val citizensHasMore: StateFlow<Boolean> = _citizensHasMore.asStateFlow()
    private val _citizensLoadingMore = MutableStateFlow(false)
    val citizensLoadingMore: StateFlow<Boolean> = _citizensLoadingMore.asStateFlow()
    private var citizensHeadCursor: DocumentSnapshot? = null
    private var citizensLoadedMoreCursor: DocumentSnapshot? = null
    private var citizensGeneration = 0

    private val _extraUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    private val _usersHasMore = MutableStateFlow(false)
    val usersHasMore: StateFlow<Boolean> = _usersHasMore.asStateFlow()
    private val _usersLoadingMore = MutableStateFlow(false)
    val usersLoadingMore: StateFlow<Boolean> = _usersLoadingMore.asStateFlow()
    private var usersHeadCursor: DocumentSnapshot? = null
    private var usersLoadedMoreCursor: DocumentSnapshot? = null
    private var usersGeneration = 0

    private fun submissionScopeOrNull(): SubmissionQueryScope? = when (role) {
        AppRole.ADMIN -> SubmissionQueryScope.Admin
        AppRole.SUPERVISOR -> SubmissionQueryScope.Supervisor
        AppRole.RT -> staffRole?.let { SubmissionQueryScope.Rt(it.rw, it.rt) }
        AppRole.RW -> staffRole?.let { SubmissionQueryScope.Rw(it.rw) }
        AppRole.WARGA -> SubmissionQueryScope.Citizen(currentUserId)
        AppRole.FRONT_OFFICE -> null
    }

    private fun submissionsHeadFlow(): Flow<UiState<List<LetterSubmission>>> {
        val rawFlow: Flow<Pair<List<LetterSubmission>, SubmissionCursor>> = when (role) {
            AppRole.FRONT_OFFICE -> repository.observeFrontOfficeSubmissionsHead(currentUserId)
                .map { page -> page.items to SubmissionCursor.FrontOffice(page.cursor) }
            else -> {
                val scope = submissionScopeOrNull()
                if (scope != null) {
                    repository.observeSubmissionsHead(scope)
                        .map { page -> page.items to SubmissionCursor.Single(page.lastDocument, page.hasMore) }
                } else {
                    flowOf(emptyList<LetterSubmission>() to SubmissionCursor.Single(null, false))
                }
            }
        }
        return rawFlow
            .onStart {
                submissionsGeneration++
                _extraSubmissions.value = emptyList()
                submissionsHeadCursor = null
                submissionsLoadedMoreCursor = null
                _submissionsHasMore.value = false
                _submissionsLoadingMore.value = false
            }
            .onEach { (headItems, cursor) ->
                submissionsHeadCursor = cursor
                if (submissionsLoadedMoreCursor == null) {
                    _submissionsHasMore.value = cursor.hasMore
                }
                evaluateStatusChanges(headItems)
                repository.cacheSubmissions(headItems, replace = _extraSubmissions.value.isEmpty())
            }
            .map<Pair<List<LetterSubmission>, SubmissionCursor>, UiState<List<LetterSubmission>>> { (items, _) ->
                UiState.Success(items)
            }
            .catch { err ->
                val root = rethrowPureCancellation(err)
                Log.w(TAG, "observeSubmissions failed", root)
                emit(UiState.Error(friendlyErrorMessage(root, "Gagal memuat daftar pengajuan.")))
            }
    }

    val submissionsState: StateFlow<UiState<List<LetterSubmission>>> =
        combine(submissionsHeadFlow(), _extraSubmissions) { headState, extra ->
            when (headState) {
                is UiState.Success -> {
                    if (extra.isEmpty()) {
                        headState
                    } else {
                        val merged = (extra + headState.data)
                            .associateBy { it.id }
                            .values
                            .sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                        UiState.Success(merged)
                    }
                }
                else -> headState
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    private fun citizensHeadFlow(): Flow<UiState<List<CitizenRecord>>> {
        if (!isAdmin) return flowOf(UiState.Success(emptyList()))
        return repository.observeCitizensHead()
            .onStart {
                citizensGeneration++
                _extraCitizens.value = emptyList()
                citizensHeadCursor = null
                citizensLoadedMoreCursor = null
                _citizensHasMore.value = false
                _citizensLoadingMore.value = false
            }
            .onEach { page ->
                citizensHeadCursor = page.lastDocument
                if (citizensLoadedMoreCursor == null) {
                    _citizensHasMore.value = page.hasMore && page.lastDocument != null
                }
                repository.cacheCitizens(page.items, replace = _extraCitizens.value.isEmpty())
            }
            .map<com.example.data.repository.PageResult<CitizenRecord>, UiState<List<CitizenRecord>>> { page ->
                UiState.Success(page.items)
            }
            .catch { err ->
                val root = rethrowPureCancellation(err)
                Log.w(TAG, "observeCitizens failed", root)
                emit(UiState.Error(friendlyErrorMessage(root, "Gagal memuat data warga.")))
            }
    }

    val citizensState: StateFlow<UiState<List<CitizenRecord>>> =
        combine(citizensHeadFlow(), _extraCitizens) { headState, extra ->
            when (headState) {
                is UiState.Success -> {
                    if (extra.isEmpty()) {
                        headState
                    } else {
                        val merged = (extra + headState.data)
                            .associateBy { it.id }
                            .values
                            .sortedBy { it.fullName.lowercase() }
                        UiState.Success(merged)
                    }
                }
                else -> headState
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    private fun usersHeadFlow(): Flow<List<UserProfile>> {
        if (!isAdmin) return flowOf(emptyList())
        return repository.observeUsersHead()
            .onStart {
                usersGeneration++
                _extraUsers.value = emptyList()
                usersHeadCursor = null
                usersLoadedMoreCursor = null
                _usersHasMore.value = false
                _usersLoadingMore.value = false
            }
            .onEach { page ->
                usersHeadCursor = page.lastDocument
                if (usersLoadedMoreCursor == null) {
                    _usersHasMore.value = page.hasMore && page.lastDocument != null
                }
            }
            .map { it.items }
            .catch { err ->
                rethrowPureCancellation(err)
                Log.w(TAG, "observeAllUsers failed", err)
                emit(emptyList())
            }
    }

    val allUsers: StateFlow<List<UserProfile>> =
        combine(usersHeadFlow(), _extraUsers) { head, extra ->
            if (extra.isEmpty()) {
                head
            } else {
                (extra + head)
                    .associateBy { it.userId.ifBlank { it.id } }
                    .values
                    .sortedBy { it.displayName.lowercase() }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val officials: StateFlow<List<OfficialRecord>> = (
        if (isAdmin) repository.observeOfficials().map { OfficialsCatalog.mergeWithRemote(it) }
        else flowOf(emptyList())
        )
        .catch { err ->
            rethrowPureCancellation(err)
            Log.w(TAG, "observeOfficials failed", err)
            emit(if (isAdmin) OfficialsCatalog.ALL_OFFICIALS else emptyList())
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            if (isAdmin) OfficialsCatalog.ALL_OFFICIALS else emptyList(),
        )

    val staffRoles: StateFlow<List<StaffRole>> = (
        if (isAdmin) repository.observeStaffRoles()
        else flowOf(emptyList())
        )
        .catch { err ->
            rethrowPureCancellation(err)
            Log.w(TAG, "observeStaffRoles failed", err)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    init {
        viewModelScope.launch {
            lastKnownStatuses = preferences.getSeenStatuses(currentUserId)
            baselineLoaded = true
            pendingStatusSnapshot?.let { pending ->
                pendingStatusSnapshot = null
                evaluateStatusChanges(pending)
            }
        }
        if (isAdmin) {
            refreshDashboardCounts()
        }
    }

    fun refreshDashboardCounts() {
        if (!isAdmin) return
        viewModelScope.launch {
            _dashboardCounts.value = repository.fetchAdminDashboardCounts()
        }
    }

    fun loadMoreSubmissions() {
        if (_submissionsLoadingMore.value || !_submissionsHasMore.value) return
        val cursor = submissionsLoadedMoreCursor ?: submissionsHeadCursor ?: return
        if (!cursor.hasMore) {
            _submissionsHasMore.value = false
            return
        }
        val gen = submissionsGeneration
        viewModelScope.launch {
            _submissionsLoadingMore.value = true
            when (cursor) {
                is SubmissionCursor.Single -> {
                    val lastDoc = cursor.lastDoc
                    val scope = submissionScopeOrNull()
                    if (lastDoc == null || scope == null) {
                        if (gen == submissionsGeneration) _submissionsHasMore.value = false
                    } else {
                        repository.fetchMoreSubmissions(scope, lastDoc)
                            .onSuccess { page ->
                                if (gen != submissionsGeneration) return@onSuccess
                                val nextCursor = SubmissionCursor.Single(
                                    lastDoc = page.lastDocument,
                                    hasMore = page.hasMore && page.lastDocument != null,
                                )
                                submissionsLoadedMoreCursor = nextCursor
                                _submissionsHasMore.value = nextCursor.hasMore
                                if (page.items.isNotEmpty()) {
                                    _extraSubmissions.update { prev ->
                                        (prev + page.items).associateBy { it.id }.values.toList()
                                    }
                                    repository.cacheSubmissions(page.items, replace = false)
                                    mergeSeenStatusesSilently(page.items)
                                }
                            }
                            .onFailure { err ->
                                if (gen == submissionsGeneration) {
                                    _toast.tryEmit(friendlyErrorMessage(err, "Gagal memuat pengajuan lainnya."))
                                }
                            }
                    }
                }
                is SubmissionCursor.FrontOffice -> {
                    repository.fetchMoreFrontOfficeSubmissions(currentUserId, cursor.cursor)
                        .onSuccess { page ->
                            if (gen != submissionsGeneration) return@onSuccess
                            val nextCursor = SubmissionCursor.FrontOffice(page.cursor)
                            submissionsLoadedMoreCursor = nextCursor
                            _submissionsHasMore.value = nextCursor.hasMore
                            if (page.items.isNotEmpty()) {
                                _extraSubmissions.update { prev ->
                                    (prev + page.items).associateBy { it.id }.values.toList()
                                }
                                repository.cacheSubmissions(page.items, replace = false)
                                mergeSeenStatusesSilently(page.items)
                            }
                        }
                        .onFailure { err ->
                            if (gen == submissionsGeneration) {
                                _toast.tryEmit(friendlyErrorMessage(err, "Gagal memuat pengajuan lainnya."))
                            }
                        }
                }
            }
            if (gen == submissionsGeneration) {
                _submissionsLoadingMore.value = false
            }
        }
    }

    fun loadMoreCitizens() {
        if (!isAdmin || _citizensLoadingMore.value || !_citizensHasMore.value) return
        val cursor = citizensLoadedMoreCursor ?: citizensHeadCursor
        if (cursor == null) {
            _citizensHasMore.value = false
            return
        }
        val gen = citizensGeneration
        viewModelScope.launch {
            _citizensLoadingMore.value = true
            repository.fetchMoreCitizens(cursor)
                .onSuccess { page ->
                    if (gen != citizensGeneration) return@onSuccess
                    citizensLoadedMoreCursor = page.lastDocument ?: cursor
                    _citizensHasMore.value = page.hasMore && page.lastDocument != null
                    if (page.items.isNotEmpty()) {
                        _extraCitizens.update { prev ->
                            (prev + page.items).associateBy { it.id }.values.toList()
                        }
                        repository.cacheCitizens(page.items, replace = false)
                    }
                }
                .onFailure { err ->
                    if (gen == citizensGeneration) {
                        _toast.tryEmit(friendlyErrorMessage(err, "Gagal memuat data warga lainnya."))
                    }
                }
            if (gen == citizensGeneration) {
                _citizensLoadingMore.value = false
            }
        }
    }

    fun loadMoreUsers() {
        if (!isAdmin || _usersLoadingMore.value || !_usersHasMore.value) return
        val cursor = usersLoadedMoreCursor ?: usersHeadCursor
        if (cursor == null) {
            _usersHasMore.value = false
            return
        }
        val gen = usersGeneration
        viewModelScope.launch {
            _usersLoadingMore.value = true
            repository.fetchMoreUsers(cursor)
                .onSuccess { page ->
                    if (gen != usersGeneration) return@onSuccess
                    usersLoadedMoreCursor = page.lastDocument ?: cursor
                    _usersHasMore.value = page.hasMore && page.lastDocument != null
                    if (page.items.isNotEmpty()) {
                        _extraUsers.update { prev ->
                            (prev + page.items).associateBy { it.userId.ifBlank { it.id } }.values.toList()
                        }
                    }
                }
                .onFailure { err ->
                    if (gen == usersGeneration) {
                        _toast.tryEmit(friendlyErrorMessage(err, "Gagal memuat daftar pengguna lainnya."))
                    }
                }
            if (gen == usersGeneration) {
                _usersLoadingMore.value = false
            }
        }
    }

    private fun patchExtraSubmission(submissionId: String, transform: (LetterSubmission) -> LetterSubmission) {
        _extraSubmissions.update { list ->
            if (list.none { it.id == submissionId }) list
            else list.map { if (it.id == submissionId) transform(it) else it }
        }
    }

    private fun patchExtraCitizen(citizenId: String, transform: (CitizenRecord) -> CitizenRecord) {
        _extraCitizens.update { list ->
            if (list.none { it.id == citizenId }) list
            else list.map { if (it.id == citizenId) transform(it) else it }
        }
    }

    private fun patchExtraUserRole(userId: String, newRoleKey: String) {
        _extraUsers.update { list ->
            if (list.none { it.userId == userId }) list
            else list.map { if (it.userId == userId) it.copy(role = newRoleKey) else it }
        }
    }

    private fun mergeSeenStatusesSilently(items: List<LetterSubmission>) {
        if (items.isEmpty()) return
        val prev = lastKnownStatuses ?: return
        val additions = items.associate { it.id to it.status }
        val merged = (additions + prev).entries.toList().takeLast(MAX_SEEN_STATUSES).associate { it.key to it.value }
        if (merged != prev) {
            lastKnownStatuses = merged
            viewModelScope.launch { preferences.saveSeenStatuses(currentUserId, merged) }
        }
    }

    private fun rethrowPureCancellation(error: Throwable): Throwable {
        val fs = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fs == null && error is CancellationException) throw error
        return fs ?: error
    }

    private fun evaluateStatusChanges(list: List<LetterSubmission>) {
        if (!baselineLoaded) {
            pendingStatusSnapshot = list
            return
        }
        val currentMap = list.associate { it.id to it.status }
        val prev = lastKnownStatuses
        if (prev == null) {
            lastKnownStatuses = currentMap
            viewModelScope.launch { preferences.saveSeenStatuses(currentUserId, currentMap) }
            return
        }
        val playSound = soundEnabled.value
        val changed = mutableListOf<Triple<LetterSubmission, String?, String>>()
        for (sub in list) {
            val oldStatus = prev[sub.id]
            val shouldNotify = when (role) {
                AppRole.RT -> oldStatus == null && sub.status == SubmissionStatus.MENUNGGU_RT.name
                AppRole.RW -> (oldStatus == null || oldStatus != SubmissionStatus.MENUNGGU_RW.name) &&
                    sub.status == SubmissionStatus.MENUNGGU_RW.name
                AppRole.FRONT_OFFICE -> ((oldStatus == null || oldStatus != SubmissionStatus.MENUNGGU.name) &&
                    sub.status == SubmissionStatus.MENUNGGU.name) ||
                    (sub.userId == currentUserId && sub.createdByFrontOffice() && oldStatus != null && oldStatus != sub.status)
                AppRole.SUPERVISOR -> (oldStatus == null || oldStatus != SubmissionStatus.MENUNGGU_SUPERVISOR.name) &&
                    sub.status == SubmissionStatus.MENUNGGU_SUPERVISOR.name
                AppRole.ADMIN -> (oldStatus == null && (sub.status == SubmissionStatus.MENUNGGU_RT.name || sub.status == SubmissionStatus.MENUNGGU.name || sub.status == SubmissionStatus.MENUNGGU_SUPERVISOR.name)) ||
                    (oldStatus != null && oldStatus != sub.status && sub.status == SubmissionStatus.MENUNGGU.name)
                AppRole.WARGA -> oldStatus != null && oldStatus != sub.status
            }
            if (shouldNotify) {
                changed.add(Triple(sub, oldStatus, sub.status))
            }
        }
        val mergedMap = ((prev - currentMap.keys) + currentMap).entries
            .toList()
            .takeLast(MAX_SEEN_STATUSES)
            .associate { it.key to it.value }
        if (mergedMap != prev) {
            lastKnownStatuses = mergedMap
            viewModelScope.launch { preferences.saveSeenStatuses(currentUserId, mergedMap) }
        }
        for ((sub, oldStatus, newStatusRaw) in changed) {
            val newStatus = SubmissionStatus.fromRaw(newStatusRaw)
            val title = when {
                role == AppRole.RT -> "Verifikasi Baru RT • ${sub.serviceCode}"
                role == AppRole.RW -> "Verifikasi Baru RW • ${sub.serviceCode}"
                role == AppRole.SUPERVISOR -> "Pengajuan Front Office • ${sub.serviceCode}"
                role == AppRole.FRONT_OFFICE && sub.createdByFrontOffice() -> "Status Ajuan FO • ${newStatus.shortLabel}"
                role == AppRole.FRONT_OFFICE -> "Berkas Siap Verifikasi • ${sub.serviceCode}"
                role == AppRole.ADMIN && newStatus == SubmissionStatus.MENUNGGU_SUPERVISOR -> "Pengajuan via FO • ${sub.serviceCode}"
                role == AppRole.ADMIN && newStatus == SubmissionStatus.MENUNGGU -> "Verifikasi Admin • ${sub.serviceCode}"
                role == AppRole.ADMIN && oldStatus == null -> "Pengajuan Baru • ${sub.serviceCode}"
                else -> "Status Diperbarui • ${newStatus.shortLabel}"
            }
            val body = when {
                role == AppRole.RT || role == AppRole.RW ->
                    "${sub.applicantName} (RT ${sub.rt}/RW ${sub.rw}) mengajukan ${sub.serviceName} (${sub.trackingCode})."
                role == AppRole.SUPERVISOR ->
                    "Front Office mengajukan ${sub.serviceName} untuk ${sub.applicantName} (${sub.trackingCode}). Menunggu verifikasi Supervisor."
                role == AppRole.FRONT_OFFICE && sub.createdByFrontOffice() -> buildString {
                    append("Pengajuan ${sub.applicantName} (${sub.trackingCode}) kini berstatus ${newStatus.label}.")
                    if (sub.adminNote.isNotBlank()) append(" Catatan: ${sub.adminNote}")
                }
                role == AppRole.FRONT_OFFICE ->
                    "Pengajuan ${sub.applicantName} (${sub.trackingCode}) sudah diverifikasi RT & RW dan siap diproses Front Office."
                role == AppRole.ADMIN && newStatus == SubmissionStatus.MENUNGGU_SUPERVISOR ->
                    "Front Office mengajukan ${sub.serviceName} untuk ${sub.applicantName} (${sub.trackingCode}). Menunggu Supervisor."
                role == AppRole.ADMIN && newStatus == SubmissionStatus.MENUNGGU ->
                    "Pengajuan ${sub.applicantName} (${sub.trackingCode}) sudah diverifikasi RT & RW."
                role == AppRole.ADMIN && oldStatus == null ->
                    "${sub.applicantName} mengajukan ${sub.serviceName} (${sub.trackingCode})."
                else -> buildString {
                    append("${sub.serviceName} (${sub.trackingCode}) kini berstatus ${newStatus.label}.")
                    if (sub.adminNote.isNotBlank()) append(" Catatan: ${sub.adminNote}")
                }
            }
            NotificationHelper.showStatusNotification(
                context = appContext,
                notificationId = sub.id.hashCode(),
                title = title,
                body = body,
                playSound = playSound,
            )
            _inAppAlert.value = InAppAlert(
                title = title,
                message = body,
                submissionId = sub.id,
            )
            viewModelScope.launch {
                repository.recordNotification(
                    NotificationLogEntity(
                        userId = currentUserId,
                        submissionId = sub.id,
                        title = title,
                        message = body,
                        status = newStatusRaw,
                        createdAtMillis = System.currentTimeMillis(),
                        readFlag = false,
                    )
                )
            }
        }
    }

    fun dismissInAppAlert() {
        _inAppAlert.value = null
    }

    fun emitToast(message: String) {
        _toast.tryEmit(message)
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setSoundEnabled(enabled) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead(currentUserId) }
    }

    fun submitApplication(
        service: ServiceDefinition,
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
        onSuccess: (String) -> Unit,
    ) {
        if (isSupervisor || isOfficial) return
        viewModelScope.launch {
            _busy.value = true
            val trackingCode = FormatUtils.generateTrackingCode(service.code)
            val creatorName = if (isFrontOffice) {
                userProfile.value?.displayName?.ifBlank { currentUserName } ?: currentUserName
            } else {
                ""
            }
            val result = repository.createSubmission(
                service = service,
                trackingCode = trackingCode,
                domicileSubtype = domicileSubtype,
                applicantName = applicantName,
                applicantWhatsapp = applicantWhatsapp,
                nik = nik,
                lingkungan = lingkungan,
                rw = rw,
                rt = rt,
                purpose = purpose,
                formData = formData,
                attachments = attachments,
                createdByRole = if (isFrontOffice) AppRole.FRONT_OFFICE.key else AppRole.WARGA.key,
                createdByName = creatorName,
            )
            _busy.value = false
            result.onSuccess {
                val msg = if (isFrontOffice) {
                    "Pengajuan dikirim ke Supervisor! Kode: $trackingCode"
                } else {
                    "Pengajuan berhasil dikirim! Kode: $trackingCode"
                }
                _toast.tryEmit(msg)
                onSuccess(trackingCode)
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal mengirim pengajuan."))
            }
        }
    }

    suspend fun loadAttachments(submissionId: String): Result<List<SubmissionAttachment>> =
        repository.loadAttachments(submissionId, role != AppRole.WARGA)

    fun updateSubmissionAdmin(
        submission: LetterSubmission,
        newStatus: SubmissionStatus,
        adminNote: String,
        letterNumber: String,
        updatedApplicantName: String = submission.applicantName,
        updatedWhatsapp: String = submission.applicantWhatsapp,
        updatedNik: String = submission.nik,
        updatedLingkungan: String = submission.lingkungan,
        updatedRw: String = submission.rw,
        updatedRt: String = submission.rt,
        updatedPurpose: String = submission.purpose,
        updatedFormData: Map<String, String> = submission.formData,
        statusChangedNote: String? = null,
        onDone: () -> Unit = {},
    ) {
        if (!isAdmin && !isFrontOffice && !isSupervisor) return
        if (isFrontOffice && submission.createdByFrontOffice()) return
        if (isSupervisor && !submission.createdByFrontOffice()) return
        viewModelScope.launch {
            _busy.value = true
            val actor = userProfile.value?.displayName?.ifBlank { currentUserName } ?: currentUserName
            val actorRole = when {
                isSupervisor -> AppRole.SUPERVISOR.key
                isFrontOffice -> AppRole.FRONT_OFFICE.key
                else -> AppRole.ADMIN.key
            }
            val finalLetterNumber = letterNumber.trim()
            val result = repository.updateSubmissionStatusAndData(
                submission = submission,
                newStatus = newStatus,
                adminNote = adminNote,
                letterNumber = finalLetterNumber,
                actorName = actor,
                actorRole = actorRole,
                updatedApplicantName = updatedApplicantName,
                updatedWhatsapp = updatedWhatsapp,
                updatedNik = updatedNik,
                updatedLingkungan = updatedLingkungan,
                updatedRw = updatedRw,
                updatedRt = updatedRt,
                updatedPurpose = updatedPurpose,
                updatedFormData = updatedFormData,
                statusChangedNote = statusChangedNote,
            )
            _busy.value = false
            result.onSuccess {
                val now = Timestamp.now()
                val isStatusChanged = newStatus.name != submission.status
                val noteForHistory = statusChangedNote ?: when {
                    isStatusChanged && adminNote.isNotBlank() -> adminNote.trim()
                    isStatusChanged -> "Status diperbarui menjadi ${newStatus.label}."
                    isSupervisor -> "Data pengajuan diperbarui oleh Supervisor."
                    isFrontOffice -> "Data pengajuan diperbarui oleh Front Office."
                    else -> "Data pengajuan diperbarui oleh admin."
                }
                val cleanRw = OfficialsCatalog.normalizeTerritoryCode(updatedRw).ifBlank { updatedRw.trim() }.take(10)
                val cleanRt = OfficialsCatalog.normalizeTerritoryCode(updatedRt).ifBlank { updatedRt.trim() }.take(10)
                val cleanedForm = updatedFormData.entries
                    .filter { it.key.isNotBlank() && it.value.isNotBlank() }
                    .take(48)
                    .associate { it.key.take(60) to it.value.trim().take(400) }
                patchExtraSubmission(submission.id) { current ->
                    val nextHistory = (current.statusHistory + StatusHistoryEntry(
                        status = newStatus.name,
                        note = noteForHistory.take(300),
                        actorName = actor.ifBlank { "Admin Kelurahan" }.take(100),
                        actorRole = actorRole,
                        timestampMillis = System.currentTimeMillis(),
                    ).toMap()).takeLast(34)
                    current.copy(
                        status = newStatus.name,
                        adminNote = adminNote.trim().take(500),
                        letterNumber = finalLetterNumber.take(80),
                        applicantName = updatedApplicantName.trim().ifBlank { current.applicantName }.take(120),
                        applicantWhatsapp = updatedWhatsapp.trim().ifBlank { current.applicantWhatsapp }.take(30),
                        nik = updatedNik.trim().take(20),
                        lingkungan = updatedLingkungan.trim().take(40),
                        rw = cleanRw,
                        rt = cleanRt,
                        purpose = updatedPurpose.trim().take(300),
                        formData = cleanedForm,
                        statusHistory = nextHistory,
                        updatedAt = now,
                    )
                }
                _toast.tryEmit("Pengajuan berhasil diperbarui.")
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal memperbarui pengajuan."))
            }
        }
    }

    fun recordPrint(submissionId: String) {
        if (!isAdmin && !isFrontOffice && !isSupervisor) return
        viewModelScope.launch {
            repository.incrementPrintCount(submissionId)
                .onSuccess {
                    val now = Timestamp.now()
                    patchExtraSubmission(submissionId) { current ->
                        current.copy(printCount = current.printCount + 1L, lastPrintedAt = now, updatedAt = now)
                    }
                }
                .onFailure { err ->
                    _toast.tryEmit(friendlyErrorMessage(err, "Gagal mencatat riwayat cetak."))
                }
        }
    }

    fun deleteSubmission(submissionId: String, onDone: () -> Unit) {
        if (!isAdmin) return
        val knownSlots = (submissionsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == submissionId }
            ?.attachmentSlots
        viewModelScope.launch {
            _busy.value = true
            val res = repository.deleteSubmission(submissionId, knownSlots)
            _busy.value = false
            res.onSuccess {
                _extraSubmissions.update { list -> list.filterNot { it.id == submissionId } }
                _toast.tryEmit("Pengajuan dihapus.")
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal menghapus pengajuan."))
            }
        }
    }

    fun saveCitizen(record: CitizenRecord, onDone: () -> Unit = {}) {
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveCitizen(record)
            _busy.value = false
            res.onSuccess { savedId ->
                val normRw = OfficialsCatalog.normalizeTerritoryCode(record.rw)
                    .ifBlank { record.rw.trim() }
                    .ifBlank { "001" }
                    .take(10)
                val normRt = OfficialsCatalog.normalizeTerritoryCode(record.rt)
                    .ifBlank { record.rt.trim() }
                    .ifBlank { "001" }
                    .take(10)
                patchExtraCitizen(savedId) {
                    record.copy(
                        id = savedId,
                        nik = record.nik.trim().take(20),
                        fullName = record.fullName.trim().take(120),
                        rw = normRw,
                        rt = normRt,
                        updatedAt = Timestamp.now(),
                    )
                }
                refreshDashboardCounts()
                _toast.tryEmit("Data warga berhasil disimpan.")
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal menyimpan data warga."))
            }
        }
    }

    fun saveCitizenFromSubmission(sub: LetterSubmission) {
        if (!isAdmin) return
        val nik = sub.nik.trim()
        if (nik.length < 8) {
            _toast.tryEmit("NIK pemohon belum lengkap untuk disimpan ke Database Warga.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val lookup = repository.findCitizenByNik(nik)
            if (lookup.isFailure) {
                _busy.value = false
                _toast.tryEmit(friendlyErrorMessage(lookup.exceptionOrNull()!!, "Gagal memeriksa NIK di Database Warga."))
                return@launch
            }
            val existing = lookup.getOrNull()
            val record = CitizenRecord(
                id = existing?.id.orEmpty(),
                nik = nik,
                kkNumber = sub.field("no_kk").ifBlank { existing?.kkNumber.orEmpty() },
                fullName = sub.applicantName,
                birthPlace = sub.field("tempat_lahir").ifBlank { existing?.birthPlace.orEmpty() },
                birthDate = sub.field("tanggal_lahir").ifBlank { existing?.birthDate.orEmpty() },
                gender = sub.field("jenis_kelamin").ifBlank { existing?.gender ?: "Laki-laki" },
                religion = sub.field("agama").ifBlank { existing?.religion ?: "Islam" },
                maritalStatus = sub.field("status_perkawinan").ifBlank { existing?.maritalStatus ?: "Kawin" },
                occupation = sub.field("pekerjaan").ifBlank { existing?.occupation.orEmpty() },
                phone = sub.applicantWhatsapp.ifBlank { existing?.phone.orEmpty() },
                lingkungan = sub.lingkungan.ifBlank { existing?.lingkungan ?: "Cimenyan I" },
                rw = sub.rw.ifBlank { existing?.rw ?: "001" },
                rt = sub.rt.ifBlank { existing?.rt ?: "001" },
                addressDetail = sub.field("alamat_detail").ifBlank { existing?.addressDetail.orEmpty() },
                notes = "Disinkronkan dari pengajuan ${sub.trackingCode}",
            )
            val res = repository.saveCitizen(record)
            _busy.value = false
            res.onSuccess { savedId ->
                patchExtraCitizen(savedId) { record.copy(id = savedId, updatedAt = Timestamp.now()) }
                refreshDashboardCounts()
                _toast.tryEmit("Data warga berhasil disimpan.")
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal menyimpan data warga."))
            }
        }
    }

    fun deleteCitizen(citizenId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.deleteCitizen(citizenId)
            _busy.value = false
            res.onSuccess {
                _extraCitizens.update { list -> list.filterNot { it.id == citizenId } }
                refreshDashboardCounts()
                _toast.tryEmit("Data warga dihapus.")
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal menghapus data warga."))
            }
        }
    }

    fun saveOfficeSettings(settings: OfficeSettings) {
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveOfficeSettings(settings)
            _busy.value = false
            res.onSuccess { _toast.tryEmit("Pengaturan kantor & penandatangan disimpan.") }
                .onFailure { err -> _toast.tryEmit(friendlyErrorMessage(err, "Gagal menyimpan pengaturan.")) }
        }
    }

    fun setUserAccessRole(target: UserProfile, targetRole: AppRole) {
        if (!isPrimaryAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.setUserAccessRole(target, targetRole)
            _busy.value = false
            res.onSuccess {
                val resolvedRoleKey = when (targetRole) {
                    AppRole.ADMIN -> AppRole.ADMIN.key
                    AppRole.SUPERVISOR -> AppRole.SUPERVISOR.key
                    AppRole.FRONT_OFFICE -> AppRole.FRONT_OFFICE.key
                    else -> AppRole.WARGA.key
                }
                patchExtraUserRole(target.userId, resolvedRoleKey)
                val msg = when (targetRole) {
                    AppRole.ADMIN -> "Akses Operator Admin diberikan kepada ${target.displayName}."
                    AppRole.SUPERVISOR -> "Akses Supervisor diberikan kepada ${target.displayName}."
                    AppRole.FRONT_OFFICE -> "Akses Front Office diberikan kepada ${target.displayName}."
                    else -> "Akses ${target.displayName} dikembalikan menjadi Warga."
                }
                _toast.tryEmit(msg)
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal mengubah hak akses."))
            }
        }
    }

    fun updateBiodata(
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
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.updateUserBiodata(
                displayName, phone, nik, birthPlace, birthDate, gender, religion,
                maritalStatus, occupation, lingkungan, rw, rt, addressDetail,
            )
            _busy.value = false
            res.onSuccess { _toast.tryEmit("Biodata tersimpan untuk pengisian otomatis.") }
                .onFailure { err -> _toast.tryEmit(friendlyErrorMessage(err, "Gagal menyimpan biodata.")) }
        }
    }

    fun verifyAsRt(
        submission: LetterSubmission,
        approve: Boolean,
        note: String,
        statementAccepted: Boolean,
        onDone: () -> Unit = {},
    ) {
        val staff = staffRole ?: return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.verifySubmissionAsRt(submission, staff, approve, note, statementAccepted)
            _busy.value = false
            res.onSuccess {
                val now = Timestamp.now()
                val actorLabel = "${staff.name} (${staff.jabatan})".take(120)
                val trimmedNote = note.trim().take(400)
                val nextStatus = if (approve) SubmissionStatus.MENUNGGU_RW else SubmissionStatus.DITOLAK
                val historyNote = when {
                    approve && trimmedNote.isNotBlank() -> "Diverifikasi ${staff.jabatan}. Catatan: $trimmedNote"
                    approve -> "Diverifikasi dan diteruskan ke Ketua RW oleh ${staff.jabatan}."
                    else -> "Ditolak oleh ${staff.jabatan}. Alasan: $trimmedNote"
                }
                patchExtraSubmission(submission.id) { current ->
                    current.copy(
                        status = nextStatus.name,
                        rtVerified = approve,
                        rtVerifiedBy = actorLabel,
                        rtVerifiedAt = now,
                        rtNote = trimmedNote,
                        rtStatementAccepted = if (approve) true else current.rtStatementAccepted,
                        adminNote = if (approve) current.adminNote else "[${staff.jabatan}] $trimmedNote".take(500),
                        statusHistory = (current.statusHistory + StatusHistoryEntry(
                            status = nextStatus.name,
                            note = historyNote.take(300),
                            actorName = actorLabel,
                            actorRole = "rt",
                            timestampMillis = System.currentTimeMillis(),
                        ).toMap()).takeLast(38),
                        updatedAt = now,
                    )
                }
                _toast.tryEmit(
                    if (approve) "Berkas diverifikasi dan diteruskan ke Ketua RW."
                    else "Pengajuan ditolak dan catatan dikirim ke pemohon."
                )
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal memverifikasi berkas."))
            }
        }
    }

    fun verifyAsRw(
        submission: LetterSubmission,
        approve: Boolean,
        note: String,
        statementAccepted: Boolean,
        onDone: () -> Unit = {},
    ) {
        val staff = staffRole ?: return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.verifySubmissionAsRw(submission, staff, approve, note, statementAccepted)
            _busy.value = false
            res.onSuccess {
                val now = Timestamp.now()
                val actorLabel = "${staff.name} (${staff.jabatan})".take(120)
                val trimmedNote = note.trim().take(400)
                val nextStatus = if (approve) SubmissionStatus.MENUNGGU else SubmissionStatus.DITOLAK
                val historyNote = when {
                    approve && trimmedNote.isNotBlank() -> "Diverifikasi ${staff.jabatan}. Catatan: $trimmedNote"
                    approve -> "Diverifikasi dan diteruskan ke Front Office / Admin Kelurahan oleh ${staff.jabatan}."
                    else -> "Ditolak oleh ${staff.jabatan}. Alasan: $trimmedNote"
                }
                patchExtraSubmission(submission.id) { current ->
                    current.copy(
                        status = nextStatus.name,
                        rwVerified = approve,
                        rwVerifiedBy = actorLabel,
                        rwVerifiedAt = now,
                        rwNote = trimmedNote,
                        rwStatementAccepted = if (approve) true else current.rwStatementAccepted,
                        adminNote = if (approve) current.adminNote else "[${staff.jabatan}] $trimmedNote".take(500),
                        statusHistory = (current.statusHistory + StatusHistoryEntry(
                            status = nextStatus.name,
                            note = historyNote.take(300),
                            actorName = actorLabel,
                            actorRole = "rw",
                            timestampMillis = System.currentTimeMillis(),
                        ).toMap()).takeLast(38),
                        updatedAt = now,
                    )
                }
                _toast.tryEmit(
                    if (approve) "Berkas diverifikasi dan diteruskan ke Front Office / Admin Kelurahan."
                    else "Pengajuan ditolak dan catatan dikirim ke pemohon."
                )
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal memverifikasi berkas."))
            }
        }
    }

    fun bypassAsAdmin(
        submission: LetterSubmission,
        reason: String,
        onDone: () -> Unit = {},
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val actor = userProfile.value?.displayName?.ifBlank { currentUserName } ?: currentUserName
            val res = repository.bypassSubmissionVerificationAsAdmin(submission, actor, reason)
            _busy.value = false
            res.onSuccess {
                val now = Timestamp.now()
                val cleanActor = actor.trim().ifBlank { "Admin Kelurahan" }.take(100)
                val trimmedReason = reason.trim().take(400)
                val bypassLabel = "Bypass Admin ($cleanActor)".take(120)
                val stageLabel = if (!submission.rtVerified) "RT & RW" else "RW"
                patchExtraSubmission(submission.id) { current ->
                    current.copy(
                        status = SubmissionStatus.MENUNGGU.name,
                        rtVerified = true,
                        rtVerifiedBy = if (!current.rtVerified) bypassLabel else current.rtVerifiedBy,
                        rtVerifiedAt = if (!current.rtVerified) now else current.rtVerifiedAt,
                        rtNote = if (!current.rtVerified) "Dibantu verifikasi oleh Admin: $trimmedReason".take(400) else current.rtNote,
                        rtStatementAccepted = true,
                        rwVerified = true,
                        rwVerifiedBy = bypassLabel,
                        rwVerifiedAt = now,
                        rwNote = "Dibantu verifikasi oleh Admin: $trimmedReason".take(400),
                        rwStatementAccepted = true,
                        bypassedByAdmin = true,
                        bypassReason = trimmedReason,
                        bypassedBy = cleanActor,
                        bypassedAt = now,
                        statusHistory = (current.statusHistory + StatusHistoryEntry(
                            status = SubmissionStatus.MENUNGGU.name,
                            note = "Verifikasi $stageLabel dibantu (bypass) oleh Admin Kelurahan. Alasan: $trimmedReason".take(300),
                            actorName = cleanActor,
                            actorRole = "admin",
                            timestampMillis = System.currentTimeMillis(),
                        ).toMap()).takeLast(38),
                        updatedAt = now,
                    )
                }
                _toast.tryEmit("Bypass verifikasi RT/RW berhasil. Permohonan siap diproses Front Office / Admin.")
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal melakukan bypass verifikasi."))
            }
        }
    }

    fun saveOfficial(
        official: OfficialRecord,
        newUsername: String,
        newPassword: String,
        onDone: () -> Unit = {},
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.saveOfficialWithCredential(official, newUsername, newPassword)
            _busy.value = false
            res.onSuccess {
                val msg = if (newPassword.isNotBlank()) {
                    "Data ${official.jabatan} & kredensial aktivasi berhasil disimpan."
                } else {
                    "Data ${official.jabatan} berhasil diperbarui."
                }
                _toast.tryEmit(msg)
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal menyimpan data Ketua RT/RW."))
            }
        }
    }

    fun assignOfficialToUser(
        official: OfficialRecord,
        targetUser: UserProfile,
        previousStaffUid: String?,
        onDone: () -> Unit = {},
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.assignOfficialToUser(official, targetUser, previousStaffUid)
            _busy.value = false
            res.onSuccess {
                val normRole = if (official.role.equals("rw", ignoreCase = true)) "rw" else "rt"
                if (!previousStaffUid.isNullOrBlank() && previousStaffUid != targetUser.userId) {
                    patchExtraUserRole(previousStaffUid, AppRole.WARGA.key)
                }
                patchExtraUserRole(targetUser.userId, normRole)
                refreshDashboardCounts()
                _toast.tryEmit("Akun ${targetUser.email} ditautkan ke ${official.jabatan}.")
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal menautkan akun Ketua RT/RW."))
            }
        }
    }

    fun revokeStaffRole(staff: StaffRole, onDone: () -> Unit = {}) {
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.revokeStaffRole(staff)
            _busy.value = false
            res.onSuccess {
                patchExtraUserRole(staff.userId, AppRole.WARGA.key)
                refreshDashboardCounts()
                _toast.tryEmit("Akses ${staff.jabatan} dicabut dari ${staff.email}.")
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal mencabut akses Ketua RT/RW."))
            }
        }
    }

    fun bulkSetOfficialCredentials(
        targets: List<OfficialRecord>,
        password: String,
        onDone: () -> Unit = {},
    ) {
        if (!isAdmin) return
        if (targets.isEmpty()) {
            _toast.tryEmit("Tidak ada akun Ketua RT/RW yang cocok dengan pilihan ini.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repository.bulkSetOfficialCredentials(targets, password)
            _busy.value = false
            res.onSuccess { count ->
                _toast.tryEmit("Sandi berhasil diatur untuk $count akun (username sesuai Kode Wilayah).")
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal mengatur sandi massal."))
            }
        }
    }

    fun resetOfficialAccessAndPassword(
        official: OfficialRecord,
        linkedStaff: StaffRole?,
        newUsername: String,
        newPassword: String,
        onDone: () -> Unit = {},
    ) {
        if (!isAdmin) return
        viewModelScope.launch {
            _busy.value = true
            val res = repository.resetOfficialAccessAndPassword(official, linkedStaff, newUsername, newPassword)
            _busy.value = false
            res.onSuccess {
                if (linkedStaff != null) {
                    patchExtraUserRole(linkedStaff.userId, AppRole.WARGA.key)
                }
                refreshDashboardCounts()
                _toast.tryEmit("Akses ${official.jabatan} direset & sandi baru siap digunakan.")
                onDone()
            }.onFailure { err ->
                _toast.tryEmit(friendlyErrorMessage(err, "Gagal mereset akses & sandi Ketua RT/RW."))
            }
        }
    }

    fun claimOfficialInvite(
        username: String,
        password: String,
        onSuccess: (StaffRole) -> Unit,
        onError: (String) -> Unit,
    ) {
        val user = Firebase.auth.currentUser
        if (user == null) {
            onError("Silakan masuk dengan Akun Google terlebih dahulu.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val res = repository.claimOfficialInvite(user, username, password)
            _busy.value = false
            res.onSuccess { staff ->
                _toast.tryEmit("Akses ${staff.jabatan} berhasil diaktifkan!")
                onSuccess(staff)
            }.onFailure { err ->
                onError(friendlyErrorMessage(err, "Gagal mengaktifkan akses Ketua RT/RW."))
            }
        }
    }

    suspend fun clearLocalSessionData() {
        repository.clearLocalCache()
        preferences.clearSeenStatuses()
    }

    private companion object {
        const val TAG = "MainSessionVM"
        const val STOP_TIMEOUT = 5000L
        const val MAX_SEEN_STATUSES = 200
    }
}
