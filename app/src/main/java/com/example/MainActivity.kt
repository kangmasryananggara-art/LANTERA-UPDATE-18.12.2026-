package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.attemptSilentAutoSignIn
import com.example.auth.launchGoogleSignIn
import com.example.auth.performSignOut
import com.example.data.friendlyErrorMessage
import com.example.data.local.LanteraLocalDatabase
import com.example.data.local.SavedLoginPrefs
import com.example.data.local.UserPreferences
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.data.model.StaffRole
import com.example.data.model.SubmissionStatus
import com.example.data.model.UiState
import com.example.data.repository.LanteraRepository
import com.example.ui.admin.AdminCitizensScreen
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminOfficialsScreen
import com.example.ui.admin.AdminRequestsScreen
import com.example.ui.admin.AdminSettingsScreen
import com.example.ui.admin.AdminSubmissionDetailScreen
import com.example.ui.admin.ExcelExportBottomSheet
import com.example.ui.admin.FrontOfficeProfileScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.WelcomeIntroDialog
import com.example.ui.citizen.CitizenContactsScreen
import com.example.ui.citizen.CitizenDetailScreen
import com.example.ui.citizen.CitizenHistoryScreen
import com.example.ui.citizen.CitizenHomeScreen
import com.example.ui.citizen.CitizenProfileScreen
import com.example.ui.citizen.LiveChatScreen
import com.example.ui.citizen.ServicePickerScreen
import com.example.ui.citizen.SubmissionFormScreen
import com.example.ui.components.InAppAlertBanner
import com.example.ui.components.NotificationsBottomSheet
import com.example.ui.official.OfficialDashboardScreen
import com.example.ui.official.OfficialFilter
import com.example.ui.official.OfficialProfileScreen
import com.example.ui.official.OfficialRequestsScreen
import com.example.ui.official.OfficialSubmissionDetailScreen
import com.example.ui.theme.LanteraMekarsariTheme
import com.example.util.NotificationHelper
import com.example.viewmodel.LiveChatViewModel
import com.example.viewmodel.MainSessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        setContent {
            LanteraMekarsariTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    LanteraRootApp(onExitApp = { finish() })
                }
            }
        }
    }
}

private data class ResolvedSession(
    val user: FirebaseUser,
    val role: AppRole,
    val isPrimaryAdmin: Boolean,
    val staffRole: StaffRole?,
) {
    val isAdmin: Boolean get() = role == AppRole.ADMIN
    val isSupervisor: Boolean get() = role == AppRole.SUPERVISOR
    val isFrontOffice: Boolean get() = role == AppRole.FRONT_OFFICE
    val isOfficial: Boolean get() = role == AppRole.RT || role == AppRole.RW
}

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private sealed interface PendingAuthIntent {
    data object None : PendingAuthIntent
    data object Warga : PendingAuthIntent
    data object FrontOffice : PendingAuthIntent
    data object Supervisor : PendingAuthIntent
    data object Admin : PendingAuthIntent
    data class StaffReturning(val role: AppRole) : PendingAuthIntent
    data class StaffCredential(val role: AppRole, val username: String, val password: String) : PendingAuthIntent
}

@Composable
private fun LanteraRootApp(onExitApp: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val rootRepo = remember(context) { LanteraRepository(context.applicationContext) }
    val userPrefs = remember(context) { UserPreferences(context.applicationContext) }
    val savedLoginPrefs by userPrefs.savedLoginPrefs.collectAsStateWithLifecycle(initialValue = SavedLoginPrefs())

    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var resolvedSession by remember { mutableStateOf<ResolvedSession?>(null) }
    var showWelcomeDialog by rememberSaveable { mutableStateOf(true) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    var pendingAuthIntent by remember { mutableStateOf<PendingAuthIntent>(PendingAuthIntent.None) }
    var authAttemptNonce by remember { mutableIntStateOf(0) }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var silentChecked by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val u = auth.currentUser
            firebaseUser = u
            if (u == null) {
                resolvedSession = null
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (!silentChecked && firebaseUser == null && pendingAuthIntent == PendingAuthIntent.None) {
            silentChecked = true
            attemptSilentAutoSignIn(context, credentialManager, scope) { user ->
                if (user != null) firebaseUser = user
            }
        }
    }

    // Resolve user role, validate pending role intent, claim invites, and record staff login telemetry
    LaunchedEffect(firebaseUser?.uid, authAttemptNonce) {
        val user = firebaseUser
        if (user == null) {
            resolvedSession = null
            return@LaunchedEffect
        }
        val intent = pendingAuthIntent
        pendingAuthIntent = PendingAuthIntent.None
        authLoading = true

        val isPrimary = rootRepo.isPrimaryAdminEmail(user.email) && user.isEmailVerified
        val isAdmin = rootRepo.resolveIsAdmin(user)
        val isSupervisor = if (isAdmin) false else rootRepo.resolveIsSupervisor(user)
        val isFrontOffice = if (isAdmin || isSupervisor) false else rootRepo.resolveIsFrontOffice(user)
        val existingStaff = if (isAdmin || isSupervisor || isFrontOffice) null else rootRepo.resolveStaffRole(user)

        fun rejectAndSignOut(message: String) {
            authError = message
            authLoading = false
            resolvedSession = null
            performSignOut(credentialManager, scope)
        }

        suspend fun recordAndEnrichStaff(staff: StaffRole): StaffRole {
            rootRepo.recordStaffLogin(user.uid, staff.firstLoginAt != null)
            val nowTs = Timestamp.now()
            return staff.copy(
                firstLoginAt = staff.firstLoginAt ?: nowTs,
                lastLoginAt = nowTs,
                loginCount = staff.loginCount + 1L,
            )
        }

        when (intent) {
            is PendingAuthIntent.Admin -> {
                if (!isAdmin) {
                    val msg = when {
                        isSupervisor -> "Akun Google ini memiliki akses Supervisor (atasan Front Office), bukan Admin. Silakan masuk melalui tab Supervisor."
                        isFrontOffice -> "Akun Google ini memiliki akses Front Office (terbatas), bukan Admin. Silakan masuk melalui tab Front Office."
                        else -> "Akun Google ini belum memiliki akses Admin Kelurahan. Gunakan ${AppConstants.PRIMARY_ADMIN_EMAIL} atau minta Admin utama menugaskan Anda."
                    }
                    rejectAndSignOut(msg)
                    return@LaunchedEffect
                }
                rootRepo.ensureUserProfile(user, isPrimary)
                resolvedSession = ResolvedSession(user, AppRole.ADMIN, isPrimary, null)
            }

            is PendingAuthIntent.Supervisor -> {
                when {
                    isAdmin -> {
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, AppRole.ADMIN, isPrimary, null)
                    }
                    isSupervisor -> {
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, AppRole.SUPERVISOR, false, null)
                    }
                    isFrontOffice -> {
                        rejectAndSignOut(
                            "Akun Google ini memiliki akses Front Office, bukan Supervisor. Silakan masuk melalui tab Front Office."
                        )
                        return@LaunchedEffect
                    }
                    else -> {
                        rejectAndSignOut(
                            "Akun Google ini belum memiliki akses Supervisor. Minta Admin Utama memberikan akses Supervisor di menu Pengaturan setelah akun ini masuk minimal sekali."
                        )
                        return@LaunchedEffect
                    }
                }
            }

            is PendingAuthIntent.FrontOffice -> {
                when {
                    isAdmin -> {
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, AppRole.ADMIN, isPrimary, null)
                    }
                    isFrontOffice -> {
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, AppRole.FRONT_OFFICE, false, null)
                    }
                    isSupervisor -> {
                        rejectAndSignOut(
                            "Akun Google ini terdaftar sebagai Supervisor. Silakan masuk melalui tab Supervisor."
                        )
                        return@LaunchedEffect
                    }
                    else -> {
                        rejectAndSignOut(
                            "Akun Google ini belum memiliki akses Front Office. Minta Admin Utama memberikan akses Front Office di menu Pengaturan setelah akun ini masuk minimal sekali."
                        )
                        return@LaunchedEffect
                    }
                }
            }

            is PendingAuthIntent.StaffCredential -> {
                when {
                    isAdmin -> {
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, AppRole.ADMIN, isPrimary, null)
                    }
                    isSupervisor -> {
                        rejectAndSignOut(
                            "Akun Google ini terdaftar sebagai Supervisor. Silakan masuk melalui tab Supervisor."
                        )
                        return@LaunchedEffect
                    }
                    isFrontOffice -> {
                        rejectAndSignOut(
                            "Akun Google ini terdaftar sebagai Front Office. Silakan masuk melalui tab Front Office."
                        )
                        return@LaunchedEffect
                    }
                    existingStaff != null -> {
                        if (!existingStaff.role.equals(intent.role.key, ignoreCase = true)) {
                            rejectAndSignOut(
                                "Akun Google ini sudah terhubung sebagai ${existingStaff.jabatan} (${existingStaff.kodeWilayah}). Silakan masuk melalui tab yang sesuai."
                            )
                            return@LaunchedEffect
                        }
                        val updatedStaff = recordAndEnrichStaff(existingStaff)
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, updatedStaff.roleEnum(), isPrimary, updatedStaff)
                    }
                    else -> {
                        val claimRes = rootRepo.claimOfficialInvite(
                            user = user,
                            username = intent.username,
                            password = intent.password,
                            expectedRole = intent.role.key,
                        )
                        val claimed = claimRes.getOrNull()
                        if (claimed == null) {
                            val errMsg = friendlyErrorMessage(
                                claimRes.exceptionOrNull() ?: IllegalArgumentException("Gagal masuk."),
                                "Username atau password salah, atau akses belum diatur oleh Admin.",
                            )
                            rejectAndSignOut(errMsg)
                            return@LaunchedEffect
                        }
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, claimed.roleEnum(), isPrimary, claimed)
                    }
                }
            }

            is PendingAuthIntent.StaffReturning -> {
                when {
                    isAdmin -> {
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, AppRole.ADMIN, isPrimary, null)
                    }
                    isSupervisor -> {
                        rejectAndSignOut(
                            "Akun Google ini terdaftar sebagai Supervisor. Silakan masuk melalui tab Supervisor."
                        )
                        return@LaunchedEffect
                    }
                    isFrontOffice -> {
                        rejectAndSignOut(
                            "Akun Google ini terdaftar sebagai Front Office. Silakan masuk melalui tab Front Office."
                        )
                        return@LaunchedEffect
                    }
                    existingStaff != null -> {
                        if (!existingStaff.role.equals(intent.role.key, ignoreCase = true)) {
                            rejectAndSignOut(
                                "Akun Google ini terhubung sebagai ${existingStaff.jabatan} (${existingStaff.kodeWilayah}). Silakan pindah tab yang sesuai."
                            )
                            return@LaunchedEffect
                        }
                        val updatedStaff = recordAndEnrichStaff(existingStaff)
                        rootRepo.ensureUserProfile(user, isPrimary)
                        resolvedSession = ResolvedSession(user, updatedStaff.roleEnum(), isPrimary, updatedStaff)
                    }
                    else -> {
                        rejectAndSignOut(
                            "Akun Google ini belum terhubung ke jabatan Ketua RT/RW. Masukkan Username (Kode Wilayah) dan Password terlebih dahulu."
                        )
                        return@LaunchedEffect
                    }
                }
            }

            PendingAuthIntent.Warga, PendingAuthIntent.None -> {
                val (role, finalStaff) = when {
                    isAdmin -> AppRole.ADMIN to null
                    isSupervisor -> AppRole.SUPERVISOR to null
                    isFrontOffice -> AppRole.FRONT_OFFICE to null
                    existingStaff != null -> existingStaff.roleEnum() to recordAndEnrichStaff(existingStaff)
                    else -> AppRole.WARGA to null
                }
                rootRepo.ensureUserProfile(user, isPrimary)
                resolvedSession = ResolvedSession(user, role, isPrimary, finalStaff)
            }
        }

        authError = null
        authLoading = false
    }

    val startGoogleSignInWithIntent: (PendingAuthIntent) -> Unit = { intent ->
        pendingAuthIntent = intent
        authError = null
        authLoading = true
        launchGoogleSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onSuccess = { user ->
                firebaseUser = user
                authAttemptNonce++
            },
            onCancelled = {
                authLoading = false
                pendingAuthIntent = PendingAuthIntent.None
            },
            onError = { msg ->
                authLoading = false
                pendingAuthIntent = PendingAuthIntent.None
                authError = msg
            },
        )
    }

    val currentUser = firebaseUser
    val session = resolvedSession
    val keepAuthScreenVisible = currentUser == null ||
        ((session == null || session.user.uid != currentUser.uid) &&
            (authLoading || pendingAuthIntent != PendingAuthIntent.None || !authError.isNullOrBlank()))

    if (keepAuthScreenVisible) {
        BackHandler(enabled = !showWelcomeDialog && !showExitConfirmDialog) {
            showExitConfirmDialog = true
        }
        AuthScreen(
            isLoading = authLoading || (currentUser != null && session == null && authError.isNullOrBlank()),
            errorMessage = authError,
            initialPrefs = savedLoginPrefs,
            onWargaGoogleSignIn = {
                scope.launch { userPrefs.saveLoginPrefs(savedLoginPrefs.rememberMe, AppRole.WARGA.key, "") }
                startGoogleSignInWithIntent(PendingAuthIntent.Warga)
            },
            onStaffCredentialSignIn = { role, username, password, rememberMe ->
                scope.launch { userPrefs.saveLoginPrefs(rememberMe, role.key, username) }
                startGoogleSignInWithIntent(PendingAuthIntent.StaffCredential(role, username, password))
            },
            onStaffReturningGoogleSignIn = { role ->
                startGoogleSignInWithIntent(PendingAuthIntent.StaffReturning(role))
            },
            onFrontOfficeGoogleSignIn = {
                scope.launch { userPrefs.saveLoginPrefs(savedLoginPrefs.rememberMe, AppRole.FRONT_OFFICE.key, "") }
                startGoogleSignInWithIntent(PendingAuthIntent.FrontOffice)
            },
            onSupervisorGoogleSignIn = {
                scope.launch { userPrefs.saveLoginPrefs(savedLoginPrefs.rememberMe, AppRole.SUPERVISOR.key, "") }
                startGoogleSignInWithIntent(PendingAuthIntent.Supervisor)
            },
            onAdminGoogleSignIn = {
                scope.launch { userPrefs.saveLoginPrefs(savedLoginPrefs.rememberMe, AppRole.ADMIN.key, "") }
                startGoogleSignInWithIntent(PendingAuthIntent.Admin)
            },
            onClearError = { authError = null },
        )
    } else if (session == null || session.user.uid != currentUser.uid) {
        BackHandler(enabled = !showWelcomeDialog && !showExitConfirmDialog) {
            showExitConfirmDialog = true
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        val sessionKey = "${session.user.uid}_${session.role.key}_${session.staffRole?.kodeWilayah.orEmpty()}"
        key(sessionKey) {
            AuthenticatedShell(
                session = session,
                credentialManager = credentialManager,
                isExitDialogVisible = showExitConfirmDialog,
                onRequestExit = { showExitConfirmDialog = true },
            )
        }
    }

    if (showWelcomeDialog) {
        WelcomeIntroDialog(onDismiss = { showWelcomeDialog = false })
    }

    if (showExitConfirmDialog) {
        ExitAppConfirmationDialog(
            onConfirmExit = {
                showExitConfirmDialog = false
                onExitApp()
            },
            onDismiss = { showExitConfirmDialog = false },
        )
    }
}

@Composable
private fun ExitAppConfirmationDialog(
    onConfirmExit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ExitToApp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = stringResource(R.string.exit_app_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.exit_app_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmExit,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("exit_confirm_button"),
            ) {
                Text(stringResource(R.string.exit_app_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("exit_cancel_button"),
            ) {
                Text(stringResource(R.string.exit_app_cancel))
            }
        },
        modifier = Modifier.testTag("exit_app_dialog"),
    )
}

@Composable
private fun AuthenticatedShell(
    session: ResolvedSession,
    credentialManager: CredentialManager,
    isExitDialogVisible: Boolean,
    onRequestExit: () -> Unit,
) {
    val uid = session.user.uid
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val vmKey = "${uid}_${session.role.key}_${session.staffRole?.kodeWilayah.orEmpty()}"

    val vm: MainSessionViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val localDb = LanteraLocalDatabase.getInstance(app)
                val repo = LanteraRepository(app, localDb.dao())
                val prefs = UserPreferences(app)
                MainSessionViewModel(
                    appContext = app,
                    repository = repo,
                    preferences = prefs,
                    currentUserId = uid,
                    currentUserEmail = session.user.email.orEmpty(),
                    currentUserName = session.user.displayName.orEmpty().ifBlank {
                        session.user.email?.substringBefore("@") ?: "Pengguna"
                    },
                    role = session.role,
                    isPrimaryAdmin = session.isPrimaryAdmin,
                    staffRole = session.staffRole,
                )
            }
        },
    )

    val submissionsState by vm.submissionsState.collectAsStateWithLifecycle()
    val userProfile by vm.userProfile.collectAsStateWithLifecycle()
    val officeSettings by vm.officeSettings.collectAsStateWithLifecycle()
    val citizensState by vm.citizensState.collectAsStateWithLifecycle()
    val allUsers by vm.allUsers.collectAsStateWithLifecycle()
    val officials by vm.officials.collectAsStateWithLifecycle()
    val staffRoles by vm.staffRoles.collectAsStateWithLifecycle()
    val notificationLogs by vm.notificationLogs.collectAsStateWithLifecycle()
    val unreadCount by vm.unreadNotifications.collectAsStateWithLifecycle()
    val cachedSqlCount by vm.cachedSqlCount.collectAsStateWithLifecycle()
    val soundEnabled by vm.soundEnabled.collectAsStateWithLifecycle()
    val inAppAlert by vm.inAppAlert.collectAsStateWithLifecycle()
    val isBusy by vm.busy.collectAsStateWithLifecycle()

    LaunchedEffect(vm) {
        vm.toast.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }
    LaunchedEffect(inAppAlert?.id) {
        if (inAppAlert != null) {
            delay(5000L)
            vm.dismissInAppAlert()
        }
    }

    val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
    val citizensCount = (citizensState as? UiState.Success)?.data?.size ?: 0
    val isWarga = session.role == AppRole.WARGA
    val canCreateSubmission = isWarga || session.isFrontOffice

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeFormCode by rememberSaveable { mutableStateOf<String?>(null) }
    var activeFormSubtype by rememberSaveable { mutableStateOf("") }
    var showServicePicker by rememberSaveable { mutableStateOf(false) }
    var showLiveChat by rememberSaveable { mutableStateOf(false) }
    var showAdminOfficials by rememberSaveable { mutableStateOf(false) }
    var activeSubmissionId by rememberSaveable { mutableStateOf<String?>(null) }
    var adminStatusFilter by remember { mutableStateOf<SubmissionStatus?>(null) }
    var officialFilter by remember { mutableStateOf(OfficialFilter.PENDING) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    val handleSignOut: () -> Unit = {
        performSignOut(
            credentialManager = credentialManager,
            scope = scope,
            beforeSignOut = { vm.clearLocalSessionData() },
        )
    }

    val activeSubmission = remember(activeSubmissionId, submissions) {
        activeSubmissionId?.let { id -> submissions.firstOrNull { it.id == id } }
    }

    val currentFormCode = activeFormCode
    val activeStaffRole = session.staffRole
    Box(modifier = Modifier.fillMaxSize()) {
        // Sub-screens (full-screen overlays with BackHandler)
        when {
            canCreateSubmission && currentFormCode != null -> {
                val svc = AppConstants.serviceByCode(currentFormCode)
                SubmissionFormScreen(
                    initialService = svc,
                    initialDomicileSubtype = activeFormSubtype,
                    userProfile = if (session.isFrontOffice) null else userProfile,
                    fallbackName = if (session.isFrontOffice) "" else vm.currentUserName,
                    isBusy = isBusy,
                    isFrontOfficeMode = session.isFrontOffice,
                    onBack = {
                        activeFormCode = null
                        activeFormSubtype = ""
                        showServicePicker = true
                    },
                    onSubmit = { service, subType, name, wa, nik, ling, rw, rt, purpose, data, atts, onOk ->
                        vm.submitApplication(service, subType, name, wa, nik, ling, rw, rt, purpose, data, atts, onOk)
                    },
                    onGoToHistory = {
                        activeFormCode = null
                        activeFormSubtype = ""
                        showServicePicker = false
                        selectedTab = 1
                    },
                    onBackHome = {
                        activeFormCode = null
                        activeFormSubtype = ""
                        showServicePicker = false
                        selectedTab = 0
                    },
                )
            }
            isWarga && showLiveChat -> {
                val liveChatVm: LiveChatViewModel = viewModel(key = "live_chat_$uid")
                val liveChatState by liveChatVm.uiState.collectAsStateWithLifecycle()
                LiveChatScreen(
                    senderName = userProfile?.displayName?.ifBlank { vm.currentUserName } ?: vm.currentUserName,
                    uiState = liveChatState,
                    onSendMessage = { liveChatVm.sendMessage(it) },
                    onRetryLast = { liveChatVm.retryLastMessage() },
                    onDismissError = { liveChatVm.dismissError() },
                    onBack = { showLiveChat = false },
                )
            }
            canCreateSubmission && showServicePicker -> {
                ServicePickerScreen(
                    isFrontOfficeMode = session.isFrontOffice,
                    onSelectService = { svc, subtype ->
                        showServicePicker = true
                        activeFormCode = svc.code
                        activeFormSubtype = subtype
                    },
                    onBack = { showServicePicker = false },
                )
            }
            session.isAdmin && showAdminOfficials -> {
                AdminOfficialsScreen(
                    officials = officials,
                    staffRoles = staffRoles,
                    allUsers = allUsers,
                    isBusy = isBusy,
                    onSaveOfficial = { official, username, password, done ->
                        vm.saveOfficial(official, username, password, done)
                    },
                    onResetOfficial = { official, linkedStaff, username, password, done ->
                        vm.resetOfficialAccessAndPassword(official, linkedStaff, username, password, done)
                    },
                    onBulkSetPassword = { targets, password, done ->
                        vm.bulkSetOfficialCredentials(targets, password, done)
                    },
                    onAssignUser = { official, user, prevUid, done ->
                        vm.assignOfficialToUser(official, user, prevUid, done)
                    },
                    onRevokeStaff = { staff, done ->
                        vm.revokeStaffRole(staff, done)
                    },
                    onToast = { vm.emitToast(it) },
                    onBack = { showAdminOfficials = false },
                )
            }
            activeSubmission != null && (session.isAdmin || session.isFrontOffice || session.isSupervisor) -> {
                AdminSubmissionDetailScreen(
                    submission = activeSubmission,
                    officeSettings = officeSettings,
                    isBusy = isBusy,
                    viewerRole = session.role,
                    onLoadAttachments = { id -> vm.loadAttachments(id) },
                    onUpdateSubmission = { st, note, num, name, wa, nik, ling, rw, rt, purpose, data ->
                        vm.updateSubmissionAdmin(
                            submission = activeSubmission,
                            newStatus = st,
                            adminNote = note,
                            letterNumber = num,
                            updatedApplicantName = name,
                            updatedWhatsapp = wa,
                            updatedNik = nik,
                            updatedLingkungan = ling,
                            updatedRw = rw,
                            updatedRt = rt,
                            updatedPurpose = purpose,
                            updatedFormData = data,
                        )
                    },
                    onBypassVerification = { reason, done ->
                        if (session.isAdmin) vm.bypassAsAdmin(activeSubmission, reason, done)
                    },
                    onRecordPrint = { vm.recordPrint(it) },
                    onSaveToCitizens = { if (session.isAdmin) vm.saveCitizenFromSubmission(it) },
                    onDeleteSubmission = { id ->
                        if (session.isAdmin) vm.deleteSubmission(id) { activeSubmissionId = null }
                    },
                    onToast = { vm.emitToast(it) },
                    onBack = { activeSubmissionId = null },
                )
            }
            activeSubmission != null && session.isOfficial && activeStaffRole != null -> {
                OfficialSubmissionDetailScreen(
                    staffRole = activeStaffRole,
                    submission = activeSubmission,
                    isBusy = isBusy,
                    onLoadAttachments = { id -> vm.loadAttachments(id) },
                    onVerify = { approve, note, accepted, done ->
                        if (session.role == AppRole.RT) {
                            vm.verifyAsRt(activeSubmission, approve, note, accepted, done)
                        } else {
                            vm.verifyAsRw(activeSubmission, approve, note, accepted, done)
                        }
                    },
                    onBack = { activeSubmissionId = null },
                )
            }
            activeSubmission != null && isWarga -> {
                CitizenDetailScreen(
                    submission = activeSubmission,
                    onLoadAttachments = { id -> vm.loadAttachments(id) },
                    onBack = { activeSubmissionId = null },
                )
            }
            else -> {
                BackHandler(enabled = !showNotificationsSheet && !showExportSheet && !isExitDialogVisible) {
                    if (selectedTab != 0) {
                        selectedTab = 0
                    } else {
                        onRequestExit()
                    }
                }
                val tabs = when {
                    session.isAdmin -> listOf(
                        NavTab("Beranda", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
                        NavTab("Permohonan", Icons.Filled.Description, Icons.Outlined.Description),
                        NavTab("Data Warga", Icons.Filled.Group, Icons.Outlined.Group),
                        NavTab("Pengaturan", Icons.Filled.Settings, Icons.Outlined.Settings),
                    )
                    session.isFrontOffice || session.isSupervisor -> listOf(
                        NavTab("Beranda", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
                        NavTab("Permohonan", Icons.Filled.Description, Icons.Outlined.Description),
                        NavTab("Akun", Icons.Filled.Person, Icons.Outlined.Person),
                    )
                    session.isOfficial -> listOf(
                        NavTab("Beranda", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
                        NavTab("Verifikasi", Icons.Filled.AssignmentTurnedIn, Icons.Outlined.AssignmentTurnedIn),
                        NavTab("Akun", Icons.Filled.Person, Icons.Outlined.Person),
                    )
                    else -> listOf(
                        NavTab("Beranda", Icons.Filled.Home, Icons.Outlined.Home),
                        NavTab("Lacak", Icons.Filled.FindInPage, Icons.Outlined.FindInPage),
                        NavTab("Kontak", Icons.Filled.SupportAgent, Icons.Outlined.SupportAgent),
                        NavTab("Profil", Icons.Filled.Person, Icons.Outlined.Person),
                    )
                }

                val openNotifications: () -> Unit = {
                    showNotificationsSheet = true
                    vm.markAllNotificationsRead()
                }

                val tabContent: @Composable (Modifier) -> Unit = { mod ->
                    Box(mod) {
                        when {
                            session.isAdmin -> when (selectedTab) {
                                0 -> AdminDashboardScreen(
                                    adminEmail = vm.currentUserEmail,
                                    isPrimaryAdmin = session.isPrimaryAdmin,
                                    submissions = submissions,
                                    citizenCount = citizensCount,
                                    activeStaffCount = staffRoles.count { it.hasLoggedIn() },
                                    totalOfficialsCount = officials.size,
                                    unreadCount = unreadCount,
                                    onOpenNotifications = openNotifications,
                                    onOpenExportExcel = { showExportSheet = true },
                                    onOpenOfficials = { showAdminOfficials = true },
                                    onOpenAllRequests = { filter ->
                                        adminStatusFilter = filter
                                        selectedTab = 1
                                    },
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                )
                                1 -> AdminRequestsScreen(
                                    submissionsState = submissionsState,
                                    initialStatusFilter = adminStatusFilter,
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                    onOpenExportExcel = { showExportSheet = true },
                                )
                                2 -> AdminCitizensScreen(
                                    citizensState = citizensState,
                                    submissions = submissions,
                                    isBusy = isBusy,
                                    onSaveCitizen = { rec, done -> vm.saveCitizen(rec, done) },
                                    onDeleteCitizen = { vm.deleteCitizen(it) },
                                )
                                else -> AdminSettingsScreen(
                                    adminEmail = vm.currentUserEmail,
                                    isPrimaryAdmin = session.isPrimaryAdmin,
                                    settings = officeSettings,
                                    allUsers = allUsers,
                                    staffRoles = staffRoles,
                                    totalOfficialsCount = officials.size,
                                    soundEnabled = soundEnabled,
                                    cachedSqlCount = cachedSqlCount,
                                    isBusy = isBusy,
                                    onSaveSettings = { vm.saveOfficeSettings(it) },
                                    onSetUserAccessRole = { u, targetRole -> vm.setUserAccessRole(u, targetRole) },
                                    onToggleSound = { vm.setSoundEnabled(it) },
                                    onOpenOfficials = { showAdminOfficials = true },
                                    onOpenExportExcel = { showExportSheet = true },
                                    onSignOut = handleSignOut,
                                )
                            }
                            session.isFrontOffice -> when (selectedTab) {
                                0 -> AdminDashboardScreen(
                                    adminEmail = vm.currentUserEmail,
                                    isPrimaryAdmin = false,
                                    viewerRole = AppRole.FRONT_OFFICE,
                                    submissions = submissions,
                                    citizenCount = 0,
                                    activeStaffCount = 0,
                                    totalOfficialsCount = 0,
                                    unreadCount = unreadCount,
                                    onOpenNotifications = openNotifications,
                                    onOpenExportExcel = {},
                                    onOpenOfficials = {},
                                    onOpenNewSubmission = { showServicePicker = true },
                                    onOpenAllRequests = { filter ->
                                        adminStatusFilter = filter
                                        selectedTab = 1
                                    },
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                )
                                1 -> AdminRequestsScreen(
                                    submissionsState = submissionsState,
                                    initialStatusFilter = adminStatusFilter,
                                    viewerRole = AppRole.FRONT_OFFICE,
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                    onOpenExportExcel = {},
                                    onOpenNewSubmission = { showServicePicker = true },
                                )
                                else -> FrontOfficeProfileScreen(
                                    displayName = userProfile?.displayName?.ifBlank { vm.currentUserName } ?: vm.currentUserName,
                                    email = vm.currentUserEmail,
                                    soundEnabled = soundEnabled,
                                    onToggleSound = { vm.setSoundEnabled(it) },
                                    onSignOut = handleSignOut,
                                )
                            }
                            session.isSupervisor -> when (selectedTab) {
                                0 -> AdminDashboardScreen(
                                    adminEmail = vm.currentUserEmail,
                                    isPrimaryAdmin = false,
                                    viewerRole = AppRole.SUPERVISOR,
                                    submissions = submissions,
                                    citizenCount = 0,
                                    activeStaffCount = 0,
                                    totalOfficialsCount = 0,
                                    unreadCount = unreadCount,
                                    onOpenNotifications = openNotifications,
                                    onOpenExportExcel = {},
                                    onOpenOfficials = {},
                                    onOpenAllRequests = { filter ->
                                        adminStatusFilter = filter
                                        selectedTab = 1
                                    },
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                )
                                1 -> AdminRequestsScreen(
                                    submissionsState = submissionsState,
                                    initialStatusFilter = adminStatusFilter,
                                    viewerRole = AppRole.SUPERVISOR,
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                    onOpenExportExcel = {},
                                )
                                else -> FrontOfficeProfileScreen(
                                    displayName = userProfile?.displayName?.ifBlank { vm.currentUserName } ?: vm.currentUserName,
                                    email = vm.currentUserEmail,
                                    soundEnabled = soundEnabled,
                                    isSupervisor = true,
                                    onToggleSound = { vm.setSoundEnabled(it) },
                                    onSignOut = handleSignOut,
                                )
                            }
                            session.isOfficial && activeStaffRole != null -> when (selectedTab) {
                                0 -> OfficialDashboardScreen(
                                    staffRole = activeStaffRole,
                                    submissions = submissions,
                                    unreadCount = unreadCount,
                                    onOpenNotifications = openNotifications,
                                    onOpenQueue = { filter ->
                                        officialFilter = filter
                                        selectedTab = 1
                                    },
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                )
                                1 -> OfficialRequestsScreen(
                                    staffRole = activeStaffRole,
                                    submissionsState = submissionsState,
                                    initialFilter = officialFilter,
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                )
                                else -> OfficialProfileScreen(
                                    staffRole = activeStaffRole,
                                    email = vm.currentUserEmail,
                                    soundEnabled = soundEnabled,
                                    onToggleSound = { vm.setSoundEnabled(it) },
                                    onSignOut = handleSignOut,
                                )
                            }
                            else -> when (selectedTab) {
                                0 -> CitizenHomeScreen(
                                    displayName = userProfile?.displayName?.ifBlank { vm.currentUserName } ?: vm.currentUserName,
                                    submissions = submissions,
                                    unreadCount = unreadCount,
                                    onOpenNotifications = openNotifications,
                                    onOpenServicePicker = { showServicePicker = true },
                                    onOpenHistory = { selectedTab = 1 },
                                    onOpenLiveChat = { showLiveChat = true },
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                )
                                1 -> CitizenHistoryScreen(
                                    submissionsState = submissionsState,
                                    onSelectSubmission = { activeSubmissionId = it.id },
                                    onStartNew = { showServicePicker = true },
                                )
                                2 -> CitizenContactsScreen(
                                    senderName = userProfile?.displayName?.ifBlank { vm.currentUserName } ?: vm.currentUserName,
                                    officeSettings = officeSettings,
                                    onOpenLiveChat = { showLiveChat = true },
                                )
                                else -> CitizenProfileScreen(
                                    email = vm.currentUserEmail,
                                    profile = userProfile,
                                    soundEnabled = soundEnabled,
                                    cachedSqlCount = cachedSqlCount,
                                    isBusy = isBusy,
                                    onToggleSound = { vm.setSoundEnabled(it) },
                                    onSaveBiodata = { n, p, nik, bp, bd, g, r, m, o, l, rw, rt, ad ->
                                        vm.updateBiodata(n, p, nik, bp, bd, g, r, m, o, l, rw, rt, ad)
                                    },
                                    onSignOut = handleSignOut,
                                )
                            }
                        }
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp
                    if (useRail) {
                        Row(Modifier.fillMaxSize()) {
                            NavigationRail(modifier = Modifier.statusBarsPadding()) {
                                tabs.forEachIndexed { idx, tab ->
                                    NavigationRailItem(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        icon = { Icon(if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                        label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    )
                                }
                            }
                            tabContent(Modifier.weight(1f).fillMaxSize())
                        }
                    } else {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                NavigationBar {
                                    tabs.forEachIndexed { idx, tab ->
                                        NavigationBarItem(
                                            selected = selectedTab == idx,
                                            onClick = { selectedTab = idx },
                                            icon = { Icon(if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                            label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        )
                                    }
                                }
                            },
                        ) { innerPadding ->
                            tabContent(Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding()))
                        }
                    }
                }
            }
        }

        // Real-time in-app push-up alert banner
        InAppAlertBanner(
            title = inAppAlert?.title,
            message = inAppAlert?.message,
            onDismiss = { vm.dismissInAppAlert() },
            onClick = {
                val targetId = inAppAlert?.submissionId
                vm.dismissInAppAlert()
                if (!targetId.isNullOrBlank()) {
                    activeFormCode = null
                    showServicePicker = false
                    showLiveChat = false
                    showAdminOfficials = false
                    activeSubmissionId = targetId
                }
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding(),
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 80.dp),
        )
    }

    if (showNotificationsSheet) {
        NotificationsBottomSheet(
            logs = notificationLogs,
            onDismiss = { showNotificationsSheet = false },
            onSelectSubmission = { id ->
                activeFormCode = null
                showServicePicker = false
                showLiveChat = false
                showAdminOfficials = false
                activeSubmissionId = id
            },
        )
    }

    if (showExportSheet && session.isAdmin) {
        ExcelExportBottomSheet(
            submissions = submissions,
            onDismiss = { showExportSheet = false },
            onToast = { vm.emitToast(it) },
        )
    }
}
