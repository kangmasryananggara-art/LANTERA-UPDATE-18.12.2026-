package com.example.ui.admin

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.data.model.OfficeSettings
import com.example.data.model.StaffRole
import com.example.data.model.UserProfile
import com.example.ui.components.LanteraDropdown
import com.example.ui.components.LoadMoreListFooter
import com.example.ui.theme.LanteraTheme
import com.example.util.NotificationHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSettingsScreen(
    adminEmail: String,
    isPrimaryAdmin: Boolean,
    settings: OfficeSettings,
    allUsers: List<UserProfile>,
    staffRoles: List<StaffRole>,
    totalOfficialsCount: Int,
    soundEnabled: Boolean,
    cachedSqlCount: Int,
    isBusy: Boolean,
    onSaveSettings: (OfficeSettings) -> Unit,
    onSetUserAccessRole: (UserProfile, AppRole) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onOpenOfficials: () -> Unit,
    onOpenExportExcel: () -> Unit,
    onSignOut: () -> Unit,
    hasMoreUsers: Boolean = false,
    isLoadingMoreUsers: Boolean = false,
    onLoadMoreUsers: () -> Unit = {},
) {
    val context = LocalContext.current
    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasNotifPerm = it }

    var officeName by remember { mutableStateOf(settings.officeName) }
    var officeAddress by remember { mutableStateOf(settings.officeAddress) }
    var officePhone by remember { mutableStateOf(settings.officePhone) }
    var officeEmail by remember { mutableStateOf(settings.officeEmail) }
    var officeWebsite by remember { mutableStateOf(settings.officeWebsite) }
    var serviceHours by remember { mutableStateOf(settings.serviceHours) }
    var title1 by remember { mutableStateOf(settings.signerTitleLine1) }
    var title2 by remember { mutableStateOf(settings.signerTitleLine2) }
    var subTitle by remember { mutableStateOf(settings.signerSubTitle) }
    var signerName by remember { mutableStateOf(settings.signerName) }
    var signerNip by remember { mutableStateOf(settings.signerNip) }

    LaunchedEffect(settings) {
        officeName = settings.officeName
        officeAddress = settings.officeAddress
        officePhone = settings.officePhone
        officeEmail = settings.officeEmail
        officeWebsite = settings.officeWebsite
        serviceHours = settings.serviceHours
        title1 = settings.signerTitleLine1
        title2 = settings.signerTitleLine2
        subTitle = settings.signerSubTitle
        signerName = settings.signerName
        signerNip = settings.signerNip
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Pengaturan & Hak Akses", style = MaterialTheme.typography.headlineSmall)

            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (isPrimaryAdmin) "ADMIN UTAMA TERKUNCI" else "OPERATOR ADMIN", style = MaterialTheme.typography.labelSmall, color = LanteraTheme.extended.goldAccent)
                    Text(adminEmail, style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Icon(Icons.Outlined.Storage, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.width(6.dp))
                        Text("Database Cloud + SQL Lokal ($cachedSqlCount berkas tersinkron)", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }

            // Export report shortcut
            Button(
                onClick = onOpenExportExcel,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                Icon(Icons.Outlined.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ekspor Laporan Bulanan ke Excel (.xlsx)")
            }

            // RT/RW Official Directory & Access shortcut
            OutlinedButton(
                onClick = onOpenOfficials,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_manage_officials_button"),
            ) {
                Icon(Icons.Outlined.ManageAccounts, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                val loggedIn = staffRoles.count { it.hasLoggedIn() }
                Text("Rekap & Akun RT/RW ($loggedIn/$totalOfficialsCount login)")
            }

            // Notifications
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Bunyi Notifikasi Pengajuan Baru", style = MaterialTheme.typography.titleSmall)
                            Text("Tampil push-up & berbunyi saat warga mengirim permohonan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = soundEnabled, onCheckedChange = onToggleSound)
                    }
                    if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        HorizontalDivider()
                        OutlinedButton(onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Aktifkan Izin Notifikasi Push-Up")
                        }
                    }
                }
            }

            // Signer & Office profile
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Profil Kantor & Pejabat Penandatangan", style = MaterialTheme.typography.titleMedium)
                    Text("Data ini otomatis dicetak pada Kop Surat dan blok tanda tangan PDF.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = officeName, onValueChange = { officeName = it }, label = { Text("Nama Kantor") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = officeAddress, onValueChange = { officeAddress = it }, label = { Text("Alamat Kantor") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = officePhone, onValueChange = { officePhone = it }, label = { Text("Telepon") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = officeEmail, onValueChange = { officeEmail = it }, label = { Text("Email Resmi") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = officeWebsite, onValueChange = { officeWebsite = it }, label = { Text("Website") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = serviceHours, onValueChange = { serviceHours = it }, label = { Text("Jam Pelayanan") }, minLines = 2, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    val signerPresetLabels = remember { AppConstants.SIGNERS.map { "${it.label} — ${it.name}" } }
                    val matchedPreset = AppConstants.SIGNERS.firstOrNull {
                        it.nip == signerNip.filter { c -> c.isDigit() }
                    }
                    LanteraDropdown(
                        label = "Pejabat Penandatangan Default",
                        value = matchedPreset?.let { "${it.label} — ${it.name}" }.orEmpty(),
                        options = signerPresetLabels,
                        placeholder = "Pilih pejabat default",
                        onSelect = { chosen ->
                            val picked = AppConstants.SIGNERS.firstOrNull { "${it.label} — ${it.name}" == chosen }
                            if (picked != null) {
                                title1 = picked.anLine
                                title2 = picked.roleLines.firstOrNull().orEmpty()
                                subTitle = picked.roleLines.drop(1).joinToString(" ")
                                signerName = picked.name
                                signerNip = picked.nip
                            }
                        },
                        supportingText = "Dapat diubah per permohonan saat proses penandatanganan di halaman detail pengajuan.",
                    )
                    OutlinedTextField(value = title1, onValueChange = { title1 = it }, label = { Text("Baris Jabatan 1 (contoh: a.n. Camat Banjar)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = title2, onValueChange = { title2 = it }, label = { Text("Baris Jabatan 2 (contoh: Lurah Mekarsari / U.b)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subTitle, onValueChange = { subTitle = it }, label = { Text("Sub-Jabatan Opsional (contoh: Seklur)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = signerName, onValueChange = { signerName = it }, label = { Text("Nama Pejabat Penandatangan") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = signerNip, onValueChange = { signerNip = it }, label = { Text("NIP Pejabat") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onSaveSettings(
                                OfficeSettings(
                                    officeName = officeName,
                                    officeAddress = officeAddress,
                                    officePhone = officePhone,
                                    officeEmail = officeEmail,
                                    officeWebsite = officeWebsite,
                                    serviceHours = serviceHours,
                                    signerTitleLine1 = title1,
                                    signerTitleLine2 = title2,
                                    signerSubTitle = subTitle,
                                    signerName = signerName,
                                    signerNip = signerNip,
                                    letterCounter = settings.letterCounter,
                                )
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        else {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Simpan Pengaturan")
                        }
                    }
                }
            }

            // Role & Access Management
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Manajemen Hak Akses Pengguna", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        if (isPrimaryAdmin) {
                            "Anda dapat menetapkan peran Warga, Front Office (verifikasi berkas RT/RW, pengajuan surat ke Supervisor & cetak), Supervisor (verifikasi & persetujuan pengajuan Front Office), atau Operator Admin bagi akun Google yang sudah pernah masuk ke aplikasi."
                        } else {
                            "Hanya Admin Utama (${AppConstants.PRIMARY_ADMIN_EMAIL}) yang dapat mengubah hak akses pengguna."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (allUsers.isEmpty()) {
                        Text("Belum ada pengguna terdaftar lainnya.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        allUsers.forEachIndexed { idx, user ->
                            if (idx > 0) HorizontalDivider()
                            val isPrimary = user.email.equals(AppConstants.PRIMARY_ADMIN_EMAIL, ignoreCase = true)
                            val linkedStaff = staffRoles.firstOrNull { it.userId == user.userId }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(user.displayName.ifBlank { user.email }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            when {
                                                isPrimary -> "Admin Utama (Terkunci)"
                                                user.role == AppRole.ADMIN.key -> "Operator Admin (Akses Penuh)"
                                                user.role == AppRole.SUPERVISOR.key -> "Supervisor (Atasan Front Office)"
                                                user.role == AppRole.FRONT_OFFICE.key -> "Front Office (Verifikasi, Ajuan & Cetak)"
                                                linkedStaff != null -> "${linkedStaff.jabatan} (${linkedStaff.kodeWilayah})"
                                                else -> "Warga"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = when {
                                                isPrimary || user.role == AppRole.ADMIN.key -> MaterialTheme.colorScheme.secondary
                                                user.role == AppRole.SUPERVISOR.key -> MaterialTheme.colorScheme.secondary
                                                user.role == AppRole.FRONT_OFFICE.key -> MaterialTheme.colorScheme.tertiary
                                                linkedStaff != null -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                    if (isPrimary) {
                                        Icon(Icons.Outlined.Lock, contentDescription = "Admin utama terkunci", tint = MaterialTheme.colorScheme.tertiary)
                                    }
                                }
                                if (!isPrimary) {
                                    if (linkedStaff != null && user.role != AppRole.ADMIN.key && user.role != AppRole.SUPERVISOR.key && user.role != AppRole.FRONT_OFFICE.key) {
                                        Text(
                                            "Akun ini aktif sebagai ${linkedStaff.jabatan}. Cabut akses di menu Rekap & Akun RT/RW terlebih dahulu untuk mengubah peran.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        val currentRole = when (user.role) {
                                            AppRole.ADMIN.key -> AppRole.ADMIN
                                            AppRole.SUPERVISOR.key -> AppRole.SUPERVISOR
                                            AppRole.FRONT_OFFICE.key -> AppRole.FRONT_OFFICE
                                            else -> AppRole.WARGA
                                        }
                                        val options = listOf(
                                            AppRole.WARGA to "Warga",
                                            AppRole.FRONT_OFFICE to "Front Office",
                                            AppRole.SUPERVISOR to "Supervisor",
                                            AppRole.ADMIN to "Admin",
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            options.forEach { (roleOpt, label) ->
                                                val selected = currentRole == roleOpt
                                                FilterChip(
                                                    selected = selected,
                                                    enabled = isPrimaryAdmin && !isBusy,
                                                    onClick = {
                                                        if (!selected) onSetUserAccessRole(user, roleOpt)
                                                    },
                                                    label = { Text(label) },
                                                    modifier = Modifier.testTag("user_role_chip_${user.userId}_${roleOpt.key}"),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        LoadMoreListFooter(
                            hasMore = hasMoreUsers,
                            isLoadingMore = isLoadingMoreUsers,
                            onLoadMore = onLoadMoreUsers,
                            testTag = "admin_settings_users_load_more",
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Keluar dari Akun Admin")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
