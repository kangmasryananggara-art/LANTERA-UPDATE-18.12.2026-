package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.data.model.LetterSubmission
import com.example.data.model.SubmissionStatus
import com.example.ui.citizen.SubmissionSummaryCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.lanternRaysBackdrop
import com.example.ui.theme.LanteraTheme
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max

private enum class ChartMode(val label: String) {
    BY_SERVICE("Per Layanan"),
    MONTHLY("Tren 6 Bulan"),
}

private data class ChartBarDatum(
    val shortLabel: String,
    val fullLabel: String,
    val submissions: Int,
    val prints: Int,
)

@Composable
fun AdminDashboardScreen(
    adminEmail: String,
    isPrimaryAdmin: Boolean,
    submissions: List<LetterSubmission>,
    citizenCount: Int,
    activeStaffCount: Int,
    totalOfficialsCount: Int = 124,
    viewerRole: AppRole = AppRole.ADMIN,
    unreadCount: Int,
    onOpenNotifications: () -> Unit,
    onOpenExportExcel: () -> Unit,
    onOpenOfficials: () -> Unit,
    onOpenNewSubmission: () -> Unit = {},
    onOpenAllRequests: (SubmissionStatus?) -> Unit,
    onSelectSubmission: (LetterSubmission) -> Unit,
) {
    val ext = LanteraTheme.extended
    val isFrontOffice = viewerRole == AppRole.FRONT_OFFICE
    val isSupervisor = viewerRole == AppRole.SUPERVISOR
    val isAdmin = viewerRole == AppRole.ADMIN
    var chartMode by remember { mutableStateOf(ChartMode.BY_SERVICE) }

    val siapAdmin = remember(submissions) { submissions.filter { it.status == SubmissionStatus.MENUNGGU.name } }
    val siapSupervisor = remember(submissions) { submissions.filter { it.status == SubmissionStatus.MENUNGGU_SUPERVISOR.name } }
    val diRtRw = remember(submissions) { submissions.count { it.lockedForAdmin() } }
    val diproses = remember(submissions) { submissions.count { it.status == SubmissionStatus.DIPROSES.name } }
    val disetujui = remember(submissions) {
        submissions.count { it.status == SubmissionStatus.DISETUJUI.name || it.status == SubmissionStatus.SELESAI.name }
    }
    val ditolak = remember(submissions) { submissions.count { it.status == SubmissionStatus.DITOLAK.name } }
    val totalPrints = remember(submissions) { submissions.sumOf { it.printCount }.toInt() }
    val queueItems = if (isSupervisor) siapSupervisor else siapAdmin

    val byLingkungan = remember(submissions) {
        AppConstants.LINGKUNGAN_LIST.map { ling ->
            ling to submissions.count { it.lingkungan.equals(ling, ignoreCase = true) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Hero header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(Brush.linearGradient(listOf(ext.heroStart, ext.heroEnd)))
                    .lanternRaysBackdrop(ext.goldAccent)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .align(Alignment.Center),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Surface(color = Color.White, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(44.dp)) {
                            Image(painter = painterResource(R.drawable.logo_kota_banjar_app), contentDescription = "Logo Kota Banjar", modifier = Modifier.padding(5.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    when {
                                        isSupervisor -> Icons.Outlined.SupervisorAccount
                                        isFrontOffice -> Icons.Outlined.SupportAgent
                                        else -> Icons.Outlined.AdminPanelSettings
                                    },
                                    contentDescription = null,
                                    tint = ext.goldAccent,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    when {
                                        isSupervisor -> "SUPERVISOR FRONT OFFICE"
                                        isFrontOffice -> "FRONT OFFICE KELURAHAN"
                                        isPrimaryAdmin -> "ADMIN UTAMA KELURAHAN"
                                        else -> "OPERATOR ADMIN"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ext.goldAccent,
                                )
                            }
                            Text(
                                when {
                                    isSupervisor -> "Panel Persetujuan Layanan"
                                    isFrontOffice -> "Panel Verifikasi & Cetak"
                                    else -> "Panel Verifikasi & Eksekusi"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                            Text(adminEmail, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("admin_notifications_button")) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge(containerColor = ext.goldAccent, contentColor = ext.heroStart) {
                                            Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                                        }
                                    }
                                },
                            ) {
                                Icon(Icons.Outlined.Notifications, contentDescription = "Notifikasi", tint = Color.White)
                            }
                        }
                    }

                    // KPI 2x2 Grid
                    if (isSupervisor) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            AdminKpiTile(
                                title = "Perlu Verifikasi",
                                value = siapSupervisor.size.toString(),
                                icon = Icons.Outlined.HourglassTop,
                                tint = ext.goldAccent,
                                onClick = { onOpenAllRequests(SubmissionStatus.MENUNGGU_SUPERVISOR) },
                                modifier = Modifier.weight(1f),
                            )
                            AdminKpiTile(
                                title = "Diproses",
                                value = diproses.toString(),
                                icon = Icons.Outlined.PendingActions,
                                tint = Color(0xFF93C5FD),
                                onClick = { onOpenAllRequests(SubmissionStatus.DIPROSES) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            AdminKpiTile(
                                title = "Disetujui / Selesai",
                                value = disetujui.toString(),
                                icon = Icons.Outlined.AssignmentTurnedIn,
                                tint = Color(0xFF6EE7B7),
                                onClick = { onOpenAllRequests(SubmissionStatus.DISETUJUI) },
                                modifier = Modifier.weight(1f),
                            )
                            AdminKpiTile(
                                title = "Ditolak",
                                value = ditolak.toString(),
                                icon = Icons.Outlined.Cancel,
                                tint = Color(0xFFFCA5A5),
                                onClick = { onOpenAllRequests(SubmissionStatus.DITOLAK) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else if (isFrontOffice) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            AdminKpiTile(
                                title = "Siap Verifikasi",
                                value = siapAdmin.size.toString(),
                                icon = Icons.Outlined.HourglassTop,
                                tint = ext.goldAccent,
                                onClick = { onOpenAllRequests(SubmissionStatus.MENUNGGU) },
                                modifier = Modifier.weight(1f),
                            )
                            AdminKpiTile(
                                title = "Tunggu Supervisor",
                                value = siapSupervisor.size.toString(),
                                icon = Icons.Outlined.Schedule,
                                tint = Color(0xFFFDE68A),
                                onClick = { onOpenAllRequests(SubmissionStatus.MENUNGGU_SUPERVISOR) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            AdminKpiTile(
                                title = "Diproses",
                                value = diproses.toString(),
                                icon = Icons.Outlined.PendingActions,
                                tint = Color(0xFF93C5FD),
                                onClick = { onOpenAllRequests(SubmissionStatus.DIPROSES) },
                                modifier = Modifier.weight(1f),
                            )
                            AdminKpiTile(
                                title = "Disetujui / Selesai",
                                value = disetujui.toString(),
                                icon = Icons.Outlined.AssignmentTurnedIn,
                                tint = Color(0xFF6EE7B7),
                                onClick = { onOpenAllRequests(SubmissionStatus.DISETUJUI) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            AdminKpiTile(
                                title = "Siap Verifikasi",
                                value = siapAdmin.size.toString(),
                                icon = Icons.Outlined.HourglassTop,
                                tint = ext.goldAccent,
                                onClick = { onOpenAllRequests(SubmissionStatus.MENUNGGU) },
                                modifier = Modifier.weight(1f),
                            )
                            AdminKpiTile(
                                title = "Di RT / RW",
                                value = diRtRw.toString(),
                                icon = Icons.Outlined.Schedule,
                                tint = Color(0xFFFDE68A),
                                onClick = { onOpenAllRequests(SubmissionStatus.MENUNGGU_RT) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            AdminKpiTile(
                                title = "Diproses",
                                value = diproses.toString(),
                                icon = Icons.Outlined.PendingActions,
                                tint = Color(0xFF93C5FD),
                                onClick = { onOpenAllRequests(SubmissionStatus.DIPROSES) },
                                modifier = Modifier.weight(1f),
                            )
                            AdminKpiTile(
                                title = "Disetujui / Selesai",
                                value = disetujui.toString(),
                                icon = Icons.Outlined.AssignmentTurnedIn,
                                tint = Color(0xFF6EE7B7),
                                onClick = { onOpenAllRequests(SubmissionStatus.DISETUJUI) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Quick action bar / scope info banner per role
        item {
            if (isFrontOffice) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp),
                ) {
                    Button(
                        onClick = onOpenNewSubmission,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("front_office_new_submission_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Buat Pengajuan Surat", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Anda dapat memverifikasi & mencetak berkas warga yang sudah disetujui Ketua RT & RW, serta membuat pengajuan surat baru atas nama pemohon. Setiap pengajuan yang dibuat Front Office wajib melalui persetujuan Supervisor sebelum dapat dicetak.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (isSupervisor) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Anda melihat seluruh permohonan layanan yang dibuat oleh Front Office secara real-time. Supervisor berwenang memverifikasi, memproses, menyetujui, menandai selesai, atau menolak permohonan tersebut.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp)
                        .padding(top = 16.dp),
                ) {
                    Button(
                        onClick = onOpenExportExcel,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("dashboard_export_excel_button"),
                    ) {
                        Icon(Icons.Outlined.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ekspor Excel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onOpenOfficials,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("dashboard_manage_officials_button"),
                    ) {
                        Icon(Icons.Outlined.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("RT/RW ($activeStaffCount/$totalOfficialsCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Interactive statistics chart
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp)
                    .padding(top = 16.dp),
            ) {
                InteractiveStatsCard(
                    submissions = submissions,
                    totalPrints = totalPrints,
                    mode = chartMode,
                    onModeChange = { chartMode = it },
                )
            }
        }

        // Sebaran per Lingkungan
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp)
                    .padding(top = 14.dp),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Sebaran Pengajuan per Lingkungan", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (isAdmin) "$citizenCount warga" else "${submissions.size} berkas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    val maxVal = max(1, byLingkungan.maxOf { it.second })
                    byLingkungan.forEach { (ling, count) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(ling, style = MaterialTheme.typography.bodySmall)
                                Text("$count surat", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { count.toFloat() / maxVal.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                            )
                        }
                    }
                }
            }
        }

        // Incoming queue
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp)
                    .padding(top = 18.dp, bottom = 6.dp),
            ) {
                SectionHeader(
                    title = when {
                        isSupervisor -> "Antrean Persetujuan Supervisor"
                        isFrontOffice -> "Antrean Verifikasi Front Office"
                        else -> "Antrean Verifikasi Akhir"
                    },
                    subtitle = when {
                        isSupervisor -> "${siapSupervisor.size} permohonan Front Office menunggu verifikasi"
                        isFrontOffice -> "${siapAdmin.size} berkas RT/RW siap • ${siapSupervisor.size} tunggu Supervisor"
                        else -> "${siapAdmin.size} siap verifikasi akhir • $diRtRw menunggu RT/RW"
                    },
                    actionLabel = "Lihat Semua",
                    onAction = {
                        onOpenAllRequests(if (isSupervisor) SubmissionStatus.MENUNGGU_SUPERVISOR else SubmissionStatus.MENUNGGU)
                    },
                )
            }
        }

        if (queueItems.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(horizontal = 16.dp)) {
                    EmptyStateCard(
                        title = when {
                            isSupervisor -> "Tidak ada antrean persetujuan"
                            isFrontOffice -> "Tidak ada antrean verifikasi"
                            else -> "Tidak ada antrean verifikasi akhir"
                        },
                        subtitle = when {
                            isSupervisor -> "Belum ada permohonan baru dari Front Office yang menunggu verifikasi. Pengajuan baru akan muncul otomatis secara real-time."
                            isFrontOffice -> "Belum ada berkas baru yang selesai diverifikasi Ketua RT & Ketua RW. Anda juga dapat menekan Buat Pengajuan Surat untuk membantu pemohon."
                            diRtRw > 0 -> "Saat ini ada $diRtRw permohonan yang masih menunggu verifikasi Ketua RT/RW. Buka tab Permohonan jika perlu membantu bypass."
                            else -> "Semua permohonan warga telah diperiksa. Pengajuan baru akan masuk melalui verifikasi RT & RW terlebih dahulu."
                        },
                        actionLabel = if (isAdmin && diRtRw > 0) "Lihat di RT/RW" else null,
                        onAction = if (isAdmin && diRtRw > 0) { { onOpenAllRequests(SubmissionStatus.MENUNGGU_RT) } } else null,
                    )
                }
            }
        } else {
            items(queueItems.take(5), key = { it.id }) { sub ->
                Box(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(horizontal = 16.dp, vertical = 5.dp)) {
                    SubmissionSummaryCard(sub = sub, showApplicant = true, onClick = { onSelectSubmission(sub) })
                }
            }
        }
    }
}

@Composable
private fun AdminKpiTile(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.13f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Surface(color = tint.copy(alpha = 0.2f), shape = CircleShape, modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Text(title, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun InteractiveStatsCard(
    submissions: List<LetterSubmission>,
    totalPrints: Int,
    mode: ChartMode,
    onModeChange: (ChartMode) -> Unit,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val data = remember(submissions, mode) {
        when (mode) {
            ChartMode.BY_SERVICE -> {
                val counts = AppConstants.SERVICES.map { svc ->
                    val matching = submissions.filter { it.serviceCode == svc.code }
                    ChartBarDatum(
                        shortLabel = svc.code,
                        fullLabel = "${svc.code} — ${svc.shortTitle}",
                        submissions = matching.size,
                        prints = matching.sumOf { it.printCount }.toInt(),
                    )
                }.sortedByDescending { it.submissions * 10 + it.prints }
                val active = counts.filter { it.submissions > 0 || it.prints > 0 }
                (if (active.size >= 4) active.take(7) else counts.take(7))
            }
            ChartMode.MONTHLY -> {
                val wib = TimeZone.getTimeZone("Asia/Jakarta")
                val now = Calendar.getInstance(wib)
                (5 downTo 0).map { offset ->
                    val cal = (now.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
                    val m = cal.get(Calendar.MONTH)
                    val y = cal.get(Calendar.YEAR)
                    val matching = submissions.filter { sub ->
                        val d = sub.createdAt?.toDate() ?: return@filter false
                        val sc = Calendar.getInstance(wib).apply { time = d }
                        sc.get(Calendar.MONTH) == m && sc.get(Calendar.YEAR) == y
                    }
                    val monthShort = AppConstants.MONTHS_ID[m].take(3)
                    ChartBarDatum(
                        shortLabel = monthShort,
                        fullLabel = "${AppConstants.MONTHS_ID[m]} $y",
                        submissions = matching.size,
                        prints = matching.sumOf { it.printCount }.toInt(),
                    )
                }
            }
        }
    }

    var selectedIndex by remember(mode, data.size) {
        mutableIntStateOf(data.indices.maxByOrNull { data[it].submissions + data[it].prints } ?: 0)
    }
    val selected = data.getOrNull(selectedIndex)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Statistik Layanan & Unduh PDF", style = MaterialTheme.typography.titleMedium)
                    Text("Total $totalPrints cetak PDF • Ketuk batang untuk detail.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.Download, contentDescription = null, tint = secondaryColor)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { onModeChange(m) },
                        label = { Text(m.label) },
                    )
                }
            }

            // Legend + selected tooltip pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LegendDot(primaryColor, "Pengajuan")
                LegendDot(secondaryColor, "Cetak / Unduh PDF")
            }

            if (selected != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(selected.fullLabel, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${selected.submissions} ajuan • ${selected.prints} cetak",
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryColor,
                        )
                    }
                }
            }

            val maxVal = max(1, data.maxOfOrNull { max(it.submissions, it.prints) } ?: 1)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .pointerInput(data) {
                        detectTapGestures { offset ->
                            if (data.isNotEmpty()) {
                                val slotW = size.width.toFloat() / data.size
                                val idx = (offset.x / slotW).toInt().coerceIn(0, data.lastIndex)
                                selectedIndex = idx
                            }
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val chartH = size.height - 8.dp.toPx()
                    // Horizontal guide lines
                    for (i in 0..3) {
                        val y = chartH - (chartH * i / 3f)
                        drawLine(gridColor.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                    if (data.isEmpty()) return@Canvas
                    val slotW = size.width / data.size
                    val barW = (slotW * 0.28f).coerceIn(8.dp.toPx(), 18.dp.toPx())
                    val gap = 4.dp.toPx()
                    data.forEachIndexed { idx, d ->
                        val cx = slotW * idx + slotW / 2f
                        val isSel = idx == selectedIndex
                        if (isSel) {
                            drawRoundRect(
                                color = primaryColor.copy(alpha = 0.08f),
                                topLeft = Offset(slotW * idx + 2.dp.toPx(), 0f),
                                size = Size(slotW - 4.dp.toPx(), chartH),
                                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            )
                        }
                        val hSub = (d.submissions.toFloat() / maxVal) * (chartH - 10.dp.toPx())
                        val hPrt = (d.prints.toFloat() / maxVal) * (chartH - 10.dp.toPx())
                        drawRoundRect(
                            color = if (isSel) primaryColor else primaryColor.copy(alpha = 0.65f),
                            topLeft = Offset(cx - barW - gap / 2f, chartH - hSub.coerceAtLeast(if (d.submissions > 0) 6.dp.toPx() else 2.dp.toPx())),
                            size = Size(barW, hSub.coerceAtLeast(if (d.submissions > 0) 6.dp.toPx() else 2.dp.toPx())),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        )
                        drawRoundRect(
                            color = if (isSel) secondaryColor else secondaryColor.copy(alpha = 0.65f),
                            topLeft = Offset(cx + gap / 2f, chartH - hPrt.coerceAtLeast(if (d.prints > 0) 6.dp.toPx() else 2.dp.toPx())),
                            size = Size(barW, hPrt.coerceAtLeast(if (d.prints > 0) 6.dp.toPx() else 2.dp.toPx())),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        )
                    }
                }
            }

            // X-axis labels
            Row(modifier = Modifier.fillMaxWidth()) {
                data.forEachIndexed { idx, d ->
                    Text(
                        text = d.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (idx == selectedIndex) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedIndex = idx },
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
