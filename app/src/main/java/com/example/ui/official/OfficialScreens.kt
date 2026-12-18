package com.example.ui.official

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppConstants
import com.example.data.model.AppRole
import com.example.data.model.LetterSubmission
import com.example.data.model.StaffRole
import com.example.data.model.SubmissionStatus
import com.example.data.model.UiState
import com.example.ui.citizen.SubmissionSummaryCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LoadMoreListFooter
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.lanternRaysBackdrop
import com.example.ui.theme.LanteraTheme
import com.example.util.FormatUtils
import com.example.util.NotificationHelper

enum class OfficialFilter(val label: String) {
    PENDING("Perlu Verifikasi"),
    VERIFIED("Sudah Diverifikasi"),
    REJECTED("Ditolak"),
    ALL("Semua"),
}

internal fun LetterSubmission.isPendingFor(role: AppRole): Boolean = when (role) {
    AppRole.RT -> awaitingRt()
    AppRole.RW -> awaitingRw() && rtVerified
    else -> false
}

internal fun LetterSubmission.isVerifiedBy(role: AppRole): Boolean = when (role) {
    AppRole.RT -> rtVerified
    AppRole.RW -> rwVerified
    else -> false
}

internal fun LetterSubmission.isRejectedFor(role: AppRole): Boolean {
    if (status != SubmissionStatus.DITOLAK.name) return false
    return when (role) {
        AppRole.RT -> !rtVerified
        AppRole.RW -> rtVerified && !rwVerified
        else -> false
    }
}

@Composable
fun OfficialDashboardScreen(
    staffRole: StaffRole,
    submissions: List<LetterSubmission>,
    unreadCount: Int,
    onOpenNotifications: () -> Unit,
    onOpenQueue: (OfficialFilter) -> Unit,
    onSelectSubmission: (LetterSubmission) -> Unit,
) {
    val ext = LanteraTheme.extended
    val role = staffRole.roleEnum()
    val pendingList = remember(submissions, role) { submissions.filter { it.isPendingFor(role) } }
    val verifiedCount = remember(submissions, role) { submissions.count { it.isVerifiedBy(role) } }
    val rejectedCount = remember(submissions, role) { submissions.count { it.isRejectedFor(role) } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
                            Image(
                                painter = painterResource(R.drawable.logo_kota_banjar_app),
                                contentDescription = "Logo Kota Banjar",
                                modifier = Modifier.padding(5.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = ext.goldAccent, modifier = Modifier.size(15.dp))
                                Text(
                                    staffRole.jabatan.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = ext.goldAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                staffRole.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                staffRole.territoryLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("official_notifications_button")) {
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

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OfficialKpiTile(
                            title = "Perlu Verifikasi",
                            value = pendingList.size.toString(),
                            icon = Icons.Outlined.HourglassTop,
                            tint = ext.goldAccent,
                            onClick = { onOpenQueue(OfficialFilter.PENDING) },
                            modifier = Modifier.weight(1f),
                        )
                        OfficialKpiTile(
                            title = "Sudah Diverifikasi",
                            value = verifiedCount.toString(),
                            icon = Icons.Outlined.AssignmentTurnedIn,
                            tint = Color(0xFF6EE7B7),
                            onClick = { onOpenQueue(OfficialFilter.VERIFIED) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OfficialKpiTile(
                            title = "Ditolak",
                            value = rejectedCount.toString(),
                            icon = Icons.Outlined.Cancel,
                            tint = Color(0xFFFCA5A5),
                            onClick = { onOpenQueue(OfficialFilter.REJECTED) },
                            modifier = Modifier.weight(1f),
                        )
                        OfficialKpiTile(
                            title = "Total Wilayah",
                            value = submissions.size.toString(),
                            icon = Icons.Outlined.FolderCopy,
                            tint = Color(0xFF93C5FD),
                            onClick = { onOpenQueue(OfficialFilter.ALL) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Scope banner
        item {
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
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (role == AppRole.RT) {
                            "Anda hanya melihat permohonan warga di RT ${staffRole.rt} / RW ${staffRole.rw}. Periksa data dan lampiran, lalu verifikasi agar diteruskan ke Ketua RW."
                        } else {
                            "Anda hanya melihat permohonan di RW ${staffRole.rw} yang sudah diverifikasi Ketua RT. Verifikasi Anda akan meneruskan berkas ke Front Office / Admin Kelurahan Mekarsari."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp)
                    .padding(top = 18.dp, bottom = 6.dp),
            ) {
                SectionHeader(
                    title = "Antrean Verifikasi ${role.label}",
                    subtitle = "${pendingList.size} permohonan menunggu pemeriksaan Anda",
                    actionLabel = "Lihat Semua",
                    onAction = { onOpenQueue(OfficialFilter.PENDING) },
                )
            }
        }

        if (pendingList.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(horizontal = 16.dp)) {
                    EmptyStateCard(
                        title = "Tidak ada berkas menunggu",
                        subtitle = if (role == AppRole.RT) {
                            "Semua pengajuan warga RT ${staffRole.rt}/RW ${staffRole.rw} telah diperiksa."
                        } else {
                            "Belum ada pengajuan yang diteruskan oleh Ketua RT di RW ${staffRole.rw}."
                        },
                    )
                }
            }
        } else {
            items(pendingList.take(8), key = { it.id }) { sub ->
                Box(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(horizontal = 16.dp, vertical = 5.dp)) {
                    SubmissionSummaryCard(sub = sub, showApplicant = true, onClick = { onSelectSubmission(sub) })
                }
            }
        }
    }
}

@Composable
private fun OfficialKpiTile(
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
        modifier = modifier
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick),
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
                Text(title, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun OfficialRequestsScreen(
    staffRole: StaffRole,
    submissionsState: UiState<List<LetterSubmission>>,
    initialFilter: OfficialFilter,
    onSelectSubmission: (LetterSubmission) -> Unit,
    hasMore: Boolean = false,
    isLoadingMore: Boolean = false,
    onLoadMore: () -> Unit = {},
) {
    val role = staffRole.roleEnum()
    var query by remember { mutableStateOf("") }
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Daftar Verifikasi ${role.label}", style = MaterialTheme.typography.headlineSmall)
            Text(
                staffRole.territoryLabel(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari nama pemohon, NIK, kode tracking...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Hapus")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("official_search_input"),
            )
            val all = (submissionsState as? UiState.Success)?.data.orEmpty()
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(OfficialFilter.entries) { f ->
                    val count = when (f) {
                        OfficialFilter.PENDING -> all.count { it.isPendingFor(role) }
                        OfficialFilter.VERIFIED -> all.count { it.isVerifiedBy(role) }
                        OfficialFilter.REJECTED -> all.count { it.isRejectedFor(role) }
                        OfficialFilter.ALL -> all.size
                    }
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text("${f.label} ($count)") },
                    )
                }
            }
        }

        when (submissionsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Box(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(16.dp)) { ErrorStateCard(submissionsState.message) }
            is UiState.Success -> {
                val filtered = remember(submissionsState.data, query, filter, role) {
                    val q = query.trim()
                    submissionsState.data.filter { sub ->
                        val fOk = when (filter) {
                            OfficialFilter.PENDING -> sub.isPendingFor(role)
                            OfficialFilter.VERIFIED -> sub.isVerifiedBy(role)
                            OfficialFilter.REJECTED -> sub.isRejectedFor(role)
                            OfficialFilter.ALL -> true
                        }
                        val qOk = q.isEmpty() ||
                            sub.applicantName.contains(q, true) ||
                            sub.nik.contains(q, true) ||
                            sub.trackingCode.contains(q, true) ||
                            sub.serviceCode.contains(q, true) ||
                            sub.serviceName.contains(q, true)
                        fOk && qOk
                    }
                }
                if (filtered.isEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(16.dp),
                    ) {
                        EmptyStateCard(
                            title = "Tidak ada permohonan",
                            subtitle = "Ubah filter atau kata kunci pencarian untuk melihat daftar lainnya.",
                        )
                        if (submissionsState.data.isNotEmpty()) {
                            LoadMoreListFooter(
                                hasMore = hasMore,
                                isLoadingMore = isLoadingMore,
                                onLoadMore = onLoadMore,
                                testTag = "official_requests_load_more",
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filtered, key = { it.id }) { sub ->
                            Box(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                                SubmissionSummaryCard(sub = sub, showApplicant = true, onClick = { onSelectSubmission(sub) })
                            }
                        }
                        if (hasMore || isLoadingMore) {
                            item(key = "load_more_footer") {
                                Box(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                                    LoadMoreListFooter(
                                        hasMore = hasMore,
                                        isLoadingMore = isLoadingMore,
                                        onLoadMore = onLoadMore,
                                        testTag = "official_requests_load_more",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OfficialProfileScreen(
    staffRole: StaffRole,
    email: String,
    soundEnabled: Boolean,
    onToggleSound: (Boolean) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val role = staffRole.roleEnum()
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
            Text("Akun ${role.label}", style = MaterialTheme.typography.headlineSmall)

            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        staffRole.jabatan.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = LanteraTheme.extended.goldAccent,
                    )
                    Text(staffRole.name, style = MaterialTheme.typography.titleLarge)
                    Text(staffRole.territoryLabel(), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                    Text("Kode Wilayah: ${staffRole.kodeWilayah} • $email", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                    if (staffRole.hasLoggedIn()) {
                        val last = staffRole.lastLoginAt?.let { FormatUtils.formatDateTime(it) } ?: "-"
                        val cnt = staffRole.loginCount.coerceAtLeast(1L)
                        Text(
                            "Login: ${cnt}x • Terakhir $last",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Bunyi Notifikasi Permohonan Baru", style = MaterialTheme.typography.titleSmall)
                            Text("Berbunyi saat ada berkas baru masuk untuk Anda verifikasi.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = soundEnabled, onCheckedChange = onToggleSound)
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
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Batasan Hak Akses", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (role == AppRole.RT) {
                            "• Melihat dan memeriksa berkas warga khusus RT ${staffRole.rt} / RW ${staffRole.rw}.\n• Memverifikasi (diteruskan ke Ketua RW) atau menolak dengan alasan.\n• Tidak dapat mengubah data pemohon, mencetak PDF, atau menghapus pengajuan."
                        } else {
                            "• Melihat dan memeriksa berkas di RW ${staffRole.rw} yang sudah diverifikasi Ketua RT.\n• Memverifikasi (diteruskan ke Front Office / Admin Kelurahan) atau menolak dengan alasan.\n• Tidak dapat mengubah data pemohon, mencetak PDF, atau menghapus pengajuan."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    val msg = "Halo Admin Kelurahan Mekarsari, saya ${staffRole.name} (${staffRole.jabatan}, Kode Wilayah: ${staffRole.kodeWilayah}) memohon bantuan reset sandi/akses akun LANTERA MEKARSARI."
                    FormatUtils.openWhatsApp(context, AppConstants.WHATSAPP_ADMIN_NUMBER, msg)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("official_reset_password_wa_button"),
            ) {
                Icon(Icons.Outlined.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Lupa / Reset Sandi (Hubungi Admin)")
            }

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("official_sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Keluar dari Akun")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
