package com.example.ui.auth

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.SavedLoginPrefs
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.ui.components.lanternRaysBackdrop
import com.example.ui.theme.CivicCrimson
import com.example.ui.theme.LanteraTheme
import com.example.util.FormatUtils

enum class AuthLoginTab(val key: String) {
    WARGA("warga"),
    RT("rt"),
    RW("rw"),
    FRONT_OFFICE("front_office"),
    SUPERVISOR("supervisor"),
    ADMIN("admin"),
    ;

    companion object {
        fun fromKey(raw: String): AuthLoginTab =
            entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) } ?: WARGA
    }
}

@Composable
fun AuthScreen(
    isLoading: Boolean,
    errorMessage: String?,
    initialPrefs: SavedLoginPrefs,
    onWargaGoogleSignIn: () -> Unit,
    onStaffCredentialSignIn: (role: AppRole, username: String, password: String, rememberMe: Boolean) -> Unit,
    onStaffReturningGoogleSignIn: (role: AppRole) -> Unit,
    onFrontOfficeGoogleSignIn: () -> Unit,
    onSupervisorGoogleSignIn: () -> Unit,
    onAdminGoogleSignIn: () -> Unit,
    onClearError: () -> Unit = {},
) {
    val ext = LanteraTheme.extended
    val context = LocalContext.current
    val emptyCredError = stringResource(R.string.auth_error_empty_credentials)

    var selectedTab by rememberSaveable { mutableStateOf(AuthLoginTab.WARGA) }
    var rtUsername by rememberSaveable { mutableStateOf("") }
    var rwUsername by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by rememberSaveable { mutableStateOf(false) }
    var prefsApplied by rememberSaveable { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialPrefs.loaded) {
        if (initialPrefs.loaded && !prefsApplied) {
            prefsApplied = true
            rememberMe = initialPrefs.rememberMe
            selectedTab = AuthLoginTab.fromKey(initialPrefs.lastTab)
            if (initialPrefs.rememberMe) {
                if (rtUsername.isBlank()) rtUsername = initialPrefs.rtUsername
                if (rwUsername.isBlank()) rwUsername = initialPrefs.rwUsername
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Hero civic header (Lantera logo only)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(ext.heroStart, ext.heroEnd))
                    )
                    .lanternRaysBackdrop(ext.goldAccent)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .align(Alignment.Center),
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 8.dp,
                        modifier = Modifier.size(84.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.logo_kota_banjar_app),
                            contentDescription = stringResource(R.string.auth_logo_lantera_desc),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = AppConstants.APP_BRAND_SHORT,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = AppConstants.APP_BRAND_FULL,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.86f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = ext.goldAccent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, ext.goldAccent.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = stringResource(R.string.auth_tagline),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Body: photo card on top, sign-in card below
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = 24.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Authentic Kelurahan staff showcase card (top)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.height(196.dp)) {
                        Image(
                            painter = painterResource(R.drawable.hero_kelurahan_mekarsari),
                            contentDescription = stringResource(R.string.auth_photo_desc),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.48f to Color.Black.copy(alpha = 0.22f),
                                        1f to Color.Black.copy(alpha = 0.78f),
                                    )
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.auth_photo_caption),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                            Spacer(Modifier.height(3.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = ext.goldAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.auth_service_hours),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                )
                            }
                        }
                    }
                }

                // 4-tab role sign-in card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val activeUsername = if (selectedTab == AuthLoginTab.RW) rwUsername else rtUsername
                    val onUsernameChange: (String) -> Unit = { v ->
                        localError = null
                        if (selectedTab == AuthLoginTab.RW) rwUsername = v else rtUsername = v
                    }
                    val activeStaffRole = if (selectedTab == AuthLoginTab.RW) AppRole.RW else AppRole.RT
                    val displayedError = localError?.takeIf { it.isNotBlank() } ?: errorMessage
                    val switchTab: (AuthLoginTab) -> Unit = { target ->
                        if (selectedTab != target) {
                            selectedTab = target
                            password = ""
                            passwordVisible = false
                            localError = null
                            onClearError()
                        }
                    }

                    val submitStaffForm: () -> Unit = {
                        val u = activeUsername.trim()
                        val p = password.trim()
                        if (u.isBlank() || p.isBlank()) {
                            localError = emptyCredError
                        } else {
                            localError = null
                            onStaffCredentialSignIn(activeStaffRole, u, p, rememberMe)
                        }
                    }

                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.auth_sign_in_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when (selectedTab) {
                                    AuthLoginTab.WARGA -> stringResource(R.string.auth_sign_in_subtitle)
                                    AuthLoginTab.RT -> stringResource(R.string.auth_rt_subtitle)
                                    AuthLoginTab.RW -> stringResource(R.string.auth_rw_subtitle)
                                    AuthLoginTab.FRONT_OFFICE -> stringResource(R.string.auth_front_office_subtitle)
                                    AuthLoginTab.SUPERVISOR -> stringResource(R.string.auth_supervisor_subtitle)
                                    AuthLoginTab.ADMIN -> stringResource(R.string.auth_admin_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }

                        // Crisp 2x2 role selector grid (all >= 48.dp touch targets)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth().padding(6.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    AuthRoleTabButton(
                                        label = stringResource(R.string.auth_tab_warga),
                                        icon = Icons.Outlined.Person,
                                        selected = selectedTab == AuthLoginTab.WARGA,
                                        enabled = !isLoading,
                                        selectedColor = MaterialTheme.colorScheme.primary,
                                        selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                                        onClick = { switchTab(AuthLoginTab.WARGA) },
                                        modifier = Modifier.weight(1f).testTag("auth_tab_warga"),
                                    )
                                    AuthRoleTabButton(
                                        label = stringResource(R.string.auth_tab_rt),
                                        icon = Icons.Outlined.Badge,
                                        selected = selectedTab == AuthLoginTab.RT,
                                        enabled = !isLoading,
                                        selectedColor = MaterialTheme.colorScheme.secondary,
                                        selectedContentColor = MaterialTheme.colorScheme.onSecondary,
                                        onClick = { switchTab(AuthLoginTab.RT) },
                                        modifier = Modifier.weight(1f).testTag("auth_tab_rt"),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    AuthRoleTabButton(
                                        label = stringResource(R.string.auth_tab_rw),
                                        icon = Icons.Outlined.Groups,
                                        selected = selectedTab == AuthLoginTab.RW,
                                        enabled = !isLoading,
                                        selectedColor = MaterialTheme.colorScheme.secondary,
                                        selectedContentColor = MaterialTheme.colorScheme.onSecondary,
                                        onClick = { switchTab(AuthLoginTab.RW) },
                                        modifier = Modifier.weight(1f).testTag("auth_tab_rw"),
                                    )
                                    AuthRoleTabButton(
                                        label = stringResource(R.string.auth_tab_front_office),
                                        icon = Icons.Outlined.SupportAgent,
                                        selected = selectedTab == AuthLoginTab.FRONT_OFFICE,
                                        enabled = !isLoading,
                                        selectedColor = MaterialTheme.colorScheme.secondary,
                                        selectedContentColor = MaterialTheme.colorScheme.onSecondary,
                                        onClick = { switchTab(AuthLoginTab.FRONT_OFFICE) },
                                        modifier = Modifier.weight(1f).testTag("auth_tab_front_office"),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    AuthRoleTabButton(
                                        label = stringResource(R.string.auth_tab_supervisor),
                                        icon = Icons.Outlined.SupervisorAccount,
                                        selected = selectedTab == AuthLoginTab.SUPERVISOR,
                                        enabled = !isLoading,
                                        selectedColor = MaterialTheme.colorScheme.secondary,
                                        selectedContentColor = MaterialTheme.colorScheme.onSecondary,
                                        onClick = { switchTab(AuthLoginTab.SUPERVISOR) },
                                        modifier = Modifier.weight(1f).testTag("auth_tab_supervisor"),
                                    )
                                    AuthRoleTabButton(
                                        label = stringResource(R.string.auth_tab_admin),
                                        icon = Icons.Outlined.AdminPanelSettings,
                                        selected = selectedTab == AuthLoginTab.ADMIN,
                                        enabled = !isLoading,
                                        selectedColor = MaterialTheme.colorScheme.tertiary,
                                        selectedContentColor = MaterialTheme.colorScheme.onTertiary,
                                        onClick = { switchTab(AuthLoginTab.ADMIN) },
                                        modifier = Modifier.weight(1f).testTag("auth_tab_admin"),
                                    )
                                }
                            }
                        }

                        if (!displayedError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("auth_error_banner"),
                            ) {
                                Text(
                                    text = displayedError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        when (selectedTab) {
                            AuthLoginTab.WARGA -> {
                                Button(
                                    onClick = onWargaGoogleSignIn,
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("google_sign_in_button"),
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(stringResource(R.string.auth_verifying))
                                    } else {
                                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.auth_sign_in_button),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }

                            AuthLoginTab.RT, AuthLoginTab.RW -> {
                                OutlinedTextField(
                                    value = activeUsername,
                                    onValueChange = onUsernameChange,
                                    label = { Text(stringResource(R.string.auth_username_label)) },
                                    placeholder = {
                                        Text(
                                            stringResource(
                                                if (selectedTab == AuthLoginTab.RW) R.string.auth_username_hint_rw
                                                else R.string.auth_username_hint_rt
                                            )
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                                    singleLine = true,
                                    enabled = !isLoading,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Next,
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_username_input"),
                                )
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = {
                                        localError = null
                                        password = it
                                    },
                                    label = { Text(stringResource(R.string.auth_password_label)) },
                                    placeholder = { Text(stringResource(R.string.auth_password_hint)) },
                                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Icon(
                                                if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = if (passwordVisible) "Sembunyikan sandi" else "Tampilkan sandi",
                                            )
                                        }
                                    },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    enabled = !isLoading,
                                    keyboardOptions = KeyboardOptions(
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done,
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { if (!isLoading) submitStaffForm() }),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_password_input"),
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(
                                                enabled = !isLoading,
                                                role = Role.Checkbox,
                                                onClick = { rememberMe = !rememberMe },
                                            )
                                            .heightIn(min = 48.dp)
                                            .padding(end = 8.dp)
                                            .testTag("auth_remember_me_checkbox"),
                                    ) {
                                        Checkbox(
                                            checked = rememberMe,
                                            onCheckedChange = null,
                                            enabled = !isLoading,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.auth_remember_me),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    TextButton(
                                        onClick = { showForgotDialog = true },
                                        enabled = !isLoading,
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("auth_forgot_password_button"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.auth_forgot_password),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                    }
                                }

                                Button(
                                    onClick = submitStaffForm,
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("auth_staff_login_button"),
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onSecondary,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(stringResource(R.string.auth_verifying))
                                    } else {
                                        Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(
                                                if (selectedTab == AuthLoginTab.RW) R.string.auth_login_rw_button
                                                else R.string.auth_login_rt_button
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onStaffReturningGoogleSignIn(activeStaffRole) },
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_staff_returning_google_button"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.auth_returning_google_button),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.auth_staff_google_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            AuthLoginTab.FRONT_OFFICE -> {
                                Button(
                                    onClick = onFrontOfficeGoogleSignIn,
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("auth_front_office_sign_in_button"),
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onSecondary,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(stringResource(R.string.auth_verifying))
                                    } else {
                                        Icon(Icons.Outlined.SupportAgent, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.auth_front_office_sign_in_button),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            AuthLoginTab.SUPERVISOR -> {
                                Button(
                                    onClick = onSupervisorGoogleSignIn,
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("auth_supervisor_sign_in_button"),
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onSecondary,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(stringResource(R.string.auth_verifying))
                                    } else {
                                        Icon(Icons.Outlined.SupervisorAccount, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.auth_supervisor_sign_in_button),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            AuthLoginTab.ADMIN -> {
                                Button(
                                    onClick = onAdminGoogleSignIn,
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("auth_admin_sign_in_button"),
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.onTertiary,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Text(stringResource(R.string.auth_verifying))
                                    } else {
                                        Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.auth_admin_sign_in_button),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                Text(
                    text = "${AppConstants.DEFAULT_OFFICE_NAME}\n${AppConstants.DEFAULT_OFFICE_ADDRESS}\nTelp. ${AppConstants.DEFAULT_OFFICE_PHONE}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .padding(horizontal = 48.dp)
                        .fillMaxWidth(),
                )

                // App version & attribution footer
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_version_footer"),
                ) {
                    Text(
                        text = stringResource(R.string.auth_version_label),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.auth_made_with_prefix),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = stringResource(R.string.auth_made_with_love_desc),
                            tint = CivicCrimson,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.auth_made_with_suffix),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        val role = if (selectedTab == AuthLoginTab.RW) AppRole.RW else AppRole.RT
        val initialCode = if (selectedTab == AuthLoginTab.RW) rwUsername else rtUsername
        ForgotPasswordDialog(
            role = role,
            initialUsername = initialCode,
            onSendWhatsApp = { code ->
                showForgotDialog = false
                val roleName = if (role == AppRole.RW) "Ketua RW" else "Ketua RT"
                val codePart = code.trim().ifBlank { "(belum diisi)" }
                val msg = "Halo Admin Kelurahan Mekarsari, saya $roleName (Kode Wilayah: $codePart) lupa sandi akun LANTERA MEKARSARI. Mohon bantuan untuk mereset sandi/akses akun saya."
                FormatUtils.openWhatsApp(context, AppConstants.WHATSAPP_ADMIN_NUMBER, msg)
            },
            onDismiss = { showForgotDialog = false },
        )
    }
}

@Composable
private fun AuthRoleTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    selectedColor: Color,
    selectedContentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (selected) selectedColor else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ForgotPasswordDialog(
    role: AppRole,
    initialUsername: String,
    onSendWhatsApp: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var kodeWilayah by remember { mutableStateOf(initialUsername) }
    val hint = stringResource(if (role == AppRole.RW) R.string.auth_username_hint_rw else R.string.auth_username_hint_rt)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auth_forgot_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.auth_forgot_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = kodeWilayah,
                    onValueChange = { kodeWilayah = it },
                    label = { Text(stringResource(R.string.auth_username_label)) },
                    placeholder = { Text(hint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("forgot_password_code_input"),
                )
                Text(
                    text = "WhatsApp Admin: ${AppConstants.WHATSAPP_ADMIN_DISPLAY}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendWhatsApp(kodeWilayah) },
                colors = ButtonDefaults.buttonColors(containerColor = LanteraTheme.extended.approved),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("forgot_password_wa_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.auth_forgot_send_wa), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeIntroDialog(
    onDismiss: () -> Unit,
) {
    val ext = LanteraTheme.extended
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val scale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.9f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "welcome_scale",
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .testTag("welcome_intro_dialog"),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                // Decorative header banner with Lantera logo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(ext.heroStart, ext.heroEnd)))
                        .lanternRaysBackdrop(ext.goldAccent)
                        .padding(top = 24.dp, bottom = 22.dp, start = 24.dp, end = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            color = ext.goldAccent.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, ext.goldAccent.copy(alpha = 0.65f)),
                        ) {
                            Text(
                                text = stringResource(R.string.welcome_badge),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp,
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(24.dp),
                            shadowElevation = 10.dp,
                            modifier = Modifier.size(82.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.logo_kota_banjar_app),
                                contentDescription = stringResource(R.string.auth_logo_lantera_desc),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                ) {
                    Text(
                        text = stringResource(R.string.welcome_headline),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.welcome_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        WelcomeValuePill(
                            icon = Icons.Outlined.Speed,
                            label = stringResource(R.string.welcome_pill_fast),
                            tint = ext.goldAccent,
                        )
                        WelcomeValuePill(
                            icon = Icons.Outlined.Visibility,
                            label = stringResource(R.string.welcome_pill_transparent),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        WelcomeValuePill(
                            icon = Icons.Outlined.VerifiedUser,
                            label = stringResource(R.string.welcome_pill_trusted),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("welcome_dialog_continue_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_cta),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeValuePill(
    icon: ImageVector,
    label: String,
    tint: Color,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
