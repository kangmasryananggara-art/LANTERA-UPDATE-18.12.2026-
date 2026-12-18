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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LanteraTheme
import com.example.util.NotificationHelper

@Composable
fun FrontOfficeProfileScreen(
    displayName: String,
    email: String,
    soundEnabled: Boolean,
    onToggleSound: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    isSupervisor: Boolean = false,
) {
    val context = LocalContext.current
    val ext = LanteraTheme.extended
    var hasNotifPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasNotifPerm = it }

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
            Text(if (isSupervisor) "Akun Supervisor" else "Akun Front Office", style = MaterialTheme.typography.headlineSmall)

            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            if (isSupervisor) Icons.Outlined.SupervisorAccount else Icons.Outlined.SupportAgent,
                            contentDescription = null,
                            tint = ext.goldAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            if (isSupervisor) "SUPERVISOR • ATASAN FRONT OFFICE" else "FRONT OFFICE • PENANGGUNG JAWAB AKHIR",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ext.goldAccent,
                        )
                    }
                    Text(
                        displayName.ifBlank { if (isSupervisor) "Supervisor Front Office" else "Petugas Front Office" },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(email, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
                    Text(
                        "Kelurahan Mekarsari • Hak Akses Terbatas",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
            }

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
                            Text("Bunyi Notifikasi Berkas Masuk", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (isSupervisor) {
                                    "Berbunyi saat permohonan layanan baru dari Front Office masuk secara real-time."
                                } else {
                                    "Berbunyi saat berkas terverifikasi RT & RW masuk atau status ajuan Anda diperbarui Supervisor."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = soundEnabled,
                            onCheckedChange = onToggleSound,
                            modifier = Modifier.testTag(if (isSupervisor) "supervisor_sound_switch" else "front_office_sound_switch"),
                        )
                    }
                    if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        HorizontalDivider()
                        OutlinedButton(
                            onClick = { permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text("Aktifkan Izin Notifikasi Push-Up")
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Wewenang & Batasan Hak Akses", style = MaterialTheme.typography.titleMedium)
                    if (isSupervisor) {
                        AccessScopeRow(
                            allowed = true,
                            text = "Melihat permohonan layanan surat yang diajukan oleh petugas Front Office secara real-time.",
                        )
                        AccessScopeRow(
                            allowed = true,
                            text = "Memverifikasi, memproses, menyetujui, menyelesaikan, atau menolak permohonan yang dibuat oleh Front Office.",
                        )
                        AccessScopeRow(
                            allowed = true,
                            text = "Mengatur nomor surat, pejabat penandatangan, catatan, koreksi data, serta mencetak / mencetak ulang surat PDF setelah disetujui.",
                        )
                        HorizontalDivider(Modifier.padding(vertical = 2.dp))
                        AccessScopeRow(
                            allowed = false,
                            text = "Tidak dapat melihat atau mengubah pengajuan mandiri warga, maupun membuat pengajuan surat baru.",
                        )
                        AccessScopeRow(
                            allowed = false,
                            text = "Tidak dapat mengakses Database Warga, data atau hak akses Ketua RT & Ketua RW, maupun pengaturan pengguna.",
                        )
                        AccessScopeRow(
                            allowed = false,
                            text = "Tidak dapat melakukan bypass RT/RW, menghapus pengajuan, mengekspor Excel, atau mengubah pengaturan kantor.",
                        )
                    } else {
                        AccessScopeRow(
                            allowed = true,
                            text = "Melihat dan memverifikasi berkas pengajuan warga yang sudah diverifikasi Ketua RT & Ketua RW secara real-time.",
                        )
                        AccessScopeRow(
                            allowed = true,
                            text = "Mengajukan dan mengisi formulir layanan surat atas nama pemohon (wajib melalui persetujuan Supervisor).",
                        )
                        AccessScopeRow(
                            allowed = true,
                            text = "Mengatur nomor surat, pejabat penandatangan, catatan, koreksi data, serta mencetak / mencetak ulang surat PDF (untuk ajuan sendiri setelah disetujui Supervisor).",
                        )
                        AccessScopeRow(
                            allowed = true,
                            text = "Tercatat sebagai penanggung jawab terakhir pada riwayat verifikasi berkas warga.",
                        )
                        HorizontalDivider(Modifier.padding(vertical = 2.dp))
                        AccessScopeRow(
                            allowed = false,
                            text = "Tidak dapat menyetujui, menolak, atau mengubah status/data pada permohonan yang diajukan sendiri sebelum ditindaklanjuti Supervisor.",
                        )
                        AccessScopeRow(
                            allowed = false,
                            text = "Tidak dapat mengakses atau menyimpan data ke Database Warga.",
                        )
                        AccessScopeRow(
                            allowed = false,
                            text = "Tidak dapat mengakses data, rekap, atau hak akses Ketua RT & Ketua RW.",
                        )
                        AccessScopeRow(
                            allowed = false,
                            text = "Tidak dapat melakukan bypass RT/RW, menghapus pengajuan, mengekspor Excel, atau mengubah pengaturan kantor dan peran pengguna.",
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag(if (isSupervisor) "supervisor_sign_out_button" else "front_office_sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Keluar dari Akun")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AccessScopeRow(
    allowed: Boolean,
    text: String,
) {
    val ext = LanteraTheme.extended
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Icon(
            imageVector = if (allowed) Icons.Outlined.CheckCircle else Icons.Outlined.Block,
            contentDescription = null,
            tint = if (allowed) ext.approved else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 1.dp).size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (allowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
