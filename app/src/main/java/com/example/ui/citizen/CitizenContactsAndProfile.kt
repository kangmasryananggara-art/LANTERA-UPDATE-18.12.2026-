package com.example.ui.citizen

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Emergency
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppConstants
import com.example.data.model.EmergencyContact
import com.example.data.model.OfficeSettings
import com.example.data.model.UserProfile
import com.example.ui.components.AddressCascadeSection
import com.example.ui.components.LanteraDatePickerField
import com.example.ui.components.LanteraDropdown
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LanteraTheme
import com.example.util.FormatUtils
import com.example.util.NotificationHelper

@Composable
fun CitizenContactsScreen(
    senderName: String,
    officeSettings: OfficeSettings,
    onOpenLiveChat: () -> Unit,
) {
    val context = LocalContext.current
    val ext = LanteraTheme.extended

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                Text("Bantuan & Kontak Darurat", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Gunakan Live Chat untuk bantuan cepat atau hubungi kontak penting di bawah ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Live Chat card (replaces Aduan WA form)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape, modifier = Modifier.size(46.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Live Chat dengan Tera", style = MaterialTheme.typography.titleMedium)
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(16.dp))
                            }
                            Text(
                                "Tanya Tera seputar syarat surat, jam layanan, atau kendala—jika perlu, Anda dapat langsung beralih ke WhatsApp Admin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Button(
                        onClick = onOpenLiveChat,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("contacts_open_live_chat_button"),
                    ) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Chat dengan Tera")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Kontak Penting & Darurat",
                subtitle = "Ketuk tombol telepon atau WhatsApp untuk menghubungi langsung",
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
            )
        }

        items(AppConstants.EMERGENCY_CONTACTS, key = { it.id }) { contact ->
            Box(Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                EmergencyContactCard(
                    contact = contact,
                    onCall = { FormatUtils.openDialer(context, contact.dialNumber) },
                    onWhatsApp = contact.whatsappNumber?.let { wa ->
                        { FormatUtils.openWhatsApp(context, wa, "Halo ${contact.name}, saya warga Kelurahan Mekarsari.") }
                    },
                )
            }
        }

        // Office info card with real photo
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(bottom = 16.dp),
            ) {
                Column {
                    Image(
                        painter = painterResource(R.drawable.hero_kelurahan_mekarsari),
                        contentDescription = "Kantor Kelurahan Mekarsari",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1280f / 781f).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
                    )
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(officeSettings.officeName, style = MaterialTheme.typography.titleMedium)
                        OfficeInfoRow(Icons.Outlined.LocationOn, officeSettings.officeAddress)
                        OfficeInfoRow(Icons.Outlined.Phone, officeSettings.officePhone)
                        OfficeInfoRow(Icons.Outlined.Email, officeSettings.officeEmail)
                        OfficeInfoRow(Icons.Outlined.Schedule, officeSettings.serviceHours)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmergencyContactCard(
    contact: EmergencyContact,
    onCall: () -> Unit,
    onWhatsApp: (() -> Unit)?,
) {
    val ext = LanteraTheme.extended
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (contact.urgent) MaterialTheme.colorScheme.error.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Surface(
                color = if (contact.urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (contact.urgent) Icons.Outlined.Emergency else Icons.Outlined.Call,
                        contentDescription = null,
                        tint = if (contact.urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(contact.name, style = MaterialTheme.typography.titleSmall)
                Text(contact.role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(contact.displayPhone, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (onWhatsApp != null) {
                FilledTonalIconButton(
                    onClick = onWhatsApp,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = ext.whatsApp.copy(alpha = 0.14f), contentColor = ext.whatsApp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = "WhatsApp ${contact.name}", modifier = Modifier.size(20.dp))
                }
            }
            FilledTonalIconButton(onClick = onCall) {
                Icon(Icons.Outlined.Call, contentDescription = "Telepon ${contact.name}", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun OfficeInfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun CitizenProfileScreen(
    email: String,
    profile: UserProfile?,
    soundEnabled: Boolean,
    cachedSqlCount: Int,
    isBusy: Boolean,
    onToggleSound: (Boolean) -> Unit,
    onSaveBiodata: (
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
    ) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPerm = granted
    }

    var displayName by remember { mutableStateOf(profile?.displayName.orEmpty()) }
    var phone by remember { mutableStateOf(profile?.phone.orEmpty()) }
    var nik by remember { mutableStateOf(profile?.nik.orEmpty()) }
    var birthPlace by remember { mutableStateOf(profile?.birthPlace.orEmpty()) }
    var birthDate by remember { mutableStateOf(profile?.birthDate.orEmpty()) }
    var gender by remember { mutableStateOf(profile?.gender?.ifBlank { "Laki-laki" } ?: "Laki-laki") }
    var religion by remember { mutableStateOf(profile?.religion?.ifBlank { "Islam" } ?: "Islam") }
    var maritalStatus by remember { mutableStateOf(profile?.maritalStatus?.ifBlank { "Belum Kawin" } ?: "Belum Kawin") }
    var occupation by remember { mutableStateOf(profile?.occupation.orEmpty()) }
    var lingkungan by remember { mutableStateOf(profile?.lingkungan.orEmpty()) }
    var rw by remember { mutableStateOf(profile?.rw.orEmpty()) }
    var rt by remember { mutableStateOf(profile?.rt.orEmpty()) }
    var addressDetail by remember { mutableStateOf(profile?.addressDetail.orEmpty()) }

    LaunchedEffect(profile?.userId, profile?.updatedAt) {
        if (profile != null) {
            if (displayName.isBlank()) displayName = profile.displayName
            if (phone.isBlank()) phone = profile.phone
            if (nik.isBlank()) nik = profile.nik
            if (birthPlace.isBlank()) birthPlace = profile.birthPlace
            if (birthDate.isBlank()) birthDate = profile.birthDate
            if (profile.gender.isNotBlank()) gender = profile.gender
            if (profile.religion.isNotBlank()) religion = profile.religion
            if (profile.maritalStatus.isNotBlank()) maritalStatus = profile.maritalStatus
            if (occupation.isBlank()) occupation = profile.occupation
            if (lingkungan.isBlank()) lingkungan = profile.lingkungan
            if (rw.isBlank()) rw = profile.rw
            if (rt.isBlank()) rt = profile.rt
            if (addressDetail.isBlank()) addressDetail = profile.addressDetail
        }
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
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Profil Warga", style = MaterialTheme.typography.headlineSmall)

            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                    Surface(color = Color.White, shape = CircleShape, modifier = Modifier.size(54.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                (displayName.firstOrNull() ?: 'W').uppercase(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(displayName.ifBlank { "Warga Mekarsari" }, style = MaterialTheme.typography.titleMedium)
                        Text(email, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.height(4.dp))
                        Text("Akun Warga • Tersinkronisasi SQL lokal ($cachedSqlCount riwayat)", style = MaterialTheme.typography.labelSmall, color = LanteraTheme.extended.goldAccent)
                    }
                }
            }

            // Notifications card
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
                            Text("Bunyi Notifikasi Status", style = MaterialTheme.typography.titleSmall)
                            Text("Berbunyi saat status surat diperbarui RT, RW, atau admin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = soundEnabled, onCheckedChange = onToggleSound)
                    }
                    if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        HorizontalDivider()
                        OutlinedButton(
                            onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Aktifkan Izin Notifikasi Push-Up") }
                    }
                }
            }

            // Biodata autofill card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Biodata Pengisian Otomatis", style = MaterialTheme.typography.titleMedium)
                    Text("Lengkapi sekali agar formulir pengajuan surat terisi otomatis.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Nama Lengkap") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("No. WhatsApp Aktif") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nik, onValueChange = { nik = it.filter { c -> c.isDigit() }.take(16) }, label = { Text("NIK (16 digit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = birthPlace, onValueChange = { birthPlace = it }, label = { Text("Tempat Lahir") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f))
                        LanteraDatePickerField(
                            label = "Tgl. Lahir",
                            value = birthDate,
                            onDateSelected = { birthDate = it },
                            modifier = Modifier.weight(1f),
                            testTag = "profile_birth_date",
                        )
                    }
                    LanteraDropdown("Jenis Kelamin", gender, AppConstants.GENDER_OPTIONS, { gender = it })
                    LanteraDropdown("Agama", religion, AppConstants.RELIGION_OPTIONS, { religion = it })
                    LanteraDropdown("Status Perkawinan", maritalStatus, AppConstants.MARITAL_STATUS_OPTIONS, { maritalStatus = it })
                    OutlinedTextField(value = occupation, onValueChange = { occupation = it }, label = { Text("Pekerjaan") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    AddressCascadeSection(
                        lingkungan = lingkungan,
                        rw = rw,
                        rt = rt,
                        addressDetail = addressDetail,
                        onLingkunganChange = { lingkungan = it },
                        onRwChange = { rw = it },
                        onRtChange = { rt = it },
                        onAddressDetailChange = { addressDetail = it },
                    )
                    Button(
                        onClick = {
                            onSaveBiodata(displayName, phone, nik, birthPlace, birthDate, gender, religion, maritalStatus, occupation, lingkungan, rw, rt, addressDetail)
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        else {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Simpan Biodata")
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Keluar dari Akun")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
