package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.OfficialRecord
import com.example.data.model.StaffRole
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LanteraDropdown
import com.example.ui.components.LoadMoreListFooter
import com.example.ui.theme.LanteraTheme
import com.example.util.ExcelExporter
import com.example.util.FormatUtils
import kotlinx.coroutines.launch
import java.util.Locale

private enum class OfficialListFilter(val label: String) {
    ALL("Semua"),
    NOT_LOGGED_IN("Belum Login"),
    LOGGED_IN("Sudah Login"),
    RW("Ketua RW"),
    RT("Ketua RT"),
    READY("Sandi Siap"),
    NO_PASSWORD("Belum Ada Sandi"),
}

private enum class BulkPasswordTarget(val label: String) {
    ALL_RT("Semua Ketua RT"),
    RT_NO_PASS("RT Belum Ada Sandi"),
    ALL_RW("Semua Ketua RW"),
    RW_NO_PASS("RW Belum Ada Sandi"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminOfficialsScreen(
    officials: List<OfficialRecord>,
    staffRoles: List<StaffRole>,
    allUsers: List<UserProfile>,
    isBusy: Boolean,
    onSaveOfficial: (official: OfficialRecord, username: String, password: String, onDone: () -> Unit) -> Unit,
    onResetOfficial: (official: OfficialRecord, linkedStaff: StaffRole?, username: String, password: String, onDone: () -> Unit) -> Unit,
    onBulkSetPassword: (targets: List<OfficialRecord>, password: String, onDone: () -> Unit) -> Unit,
    onAssignUser: (official: OfficialRecord, user: UserProfile, previousStaffUid: String?, onDone: () -> Unit) -> Unit,
    onRevokeStaff: (staff: StaffRole, onDone: () -> Unit) -> Unit,
    onToast: (String) -> Unit,
    onBack: () -> Unit,
    hasMoreUsers: Boolean = false,
    isLoadingMoreUsers: Boolean = false,
    onLoadMoreUsers: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ext = LanteraTheme.extended

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(OfficialListFilter.ALL) }
    var editingOfficial by remember { mutableStateOf<OfficialRecord?>(null) }
    var showBulkDialog by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    val staffByCode = remember(staffRoles) {
        staffRoles.associateBy { it.kodeWilayah.uppercase(Locale.ROOT) }
    }
    val assignableUsers = remember(allUsers) {
        allUsers.filter {
            it.role != "admin" && it.role != "supervisor" && it.role != "front_office" && !it.email.equals(AppConstants.PRIMARY_ADMIN_EMAIL, ignoreCase = true)
        }
    }

    val totalCount = officials.size
    val loggedInCount = remember(officials, staffByCode) {
        officials.count { staffByCode[it.kodeWilayah.uppercase(Locale.ROOT)]?.hasLoggedIn() == true }
    }
    val notLoggedInCount = totalCount - loggedInCount
    val readyPasswordCount = remember(officials) { officials.count { it.inviteId.isNotBlank() } }
    val noPasswordCount = totalCount - readyPasswordCount
    val rwTotal = remember(officials) { officials.count { it.role.equals("rw", true) } }
    val rwLogged = remember(officials, staffByCode) {
        officials.count { it.role.equals("rw", true) && staffByCode[it.kodeWilayah.uppercase(Locale.ROOT)]?.hasLoggedIn() == true }
    }
    val rtTotal = remember(officials) { officials.count { it.role.equals("rt", true) } }
    val rtLogged = remember(officials, staffByCode) {
        officials.count { it.role.equals("rt", true) && staffByCode[it.kodeWilayah.uppercase(Locale.ROOT)]?.hasLoggedIn() == true }
    }
    val progress = if (totalCount > 0) loggedInCount.toFloat() / totalCount.toFloat() else 0f
    val progressPct = if (totalCount > 0) (loggedInCount * 100) / totalCount else 0

    val filtered = remember(officials, staffByCode, query, filter) {
        val q = query.trim()
        officials.filter { off ->
            val linked = staffByCode[off.kodeWilayah.uppercase(Locale.ROOT)]
            val hasLogged = linked?.hasLoggedIn() == true
            val fOk = when (filter) {
                OfficialListFilter.ALL -> true
                OfficialListFilter.NOT_LOGGED_IN -> !hasLogged
                OfficialListFilter.LOGGED_IN -> hasLogged
                OfficialListFilter.RW -> off.role.equals("rw", true)
                OfficialListFilter.RT -> off.role.equals("rt", true)
                OfficialListFilter.READY -> off.inviteId.isNotBlank()
                OfficialListFilter.NO_PASSWORD -> off.inviteId.isBlank()
            }
            val qOk = q.isEmpty() ||
                off.name.contains(q, true) ||
                off.jabatan.contains(q, true) ||
                off.kodeWilayah.contains(q, true) ||
                off.lingkungan.contains(q, true) ||
                off.rw.contains(q, true) ||
                off.rt.contains(q, true) ||
                off.phone.contains(q, true) ||
                off.credentialUsername.contains(q, true) ||
                (linked?.email?.contains(q, true) == true)
            fOk && qOk
        }
    }

    val handleExportExcel: () -> Unit = {
        if (!exporting) {
            exporting = true
            scope.launch {
                val res = ExcelExporter.exportOfficialsLoginRecapXlsx(context, officials, staffRoles)
                exporting = false
                res.onSuccess { file ->
                    ExcelExporter.shareFile(
                        context = context,
                        file = file,
                        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        chooserTitle = "Bagikan Rekap Login RT/RW",
                    )
                }.onFailure { err ->
                    onToast(err.localizedMessage ?: "Gagal mengekspor rekap Excel.")
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Rekap & Akun Ketua RT/RW", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "$loggedInCount / $totalCount sudah login • $notLoggedInCount belum",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(
                        onClick = handleExportExcel,
                        enabled = !exporting && officials.isNotEmpty(),
                        modifier = Modifier.testTag("officials_export_excel_button"),
                    ) {
                        if (exporting) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.Outlined.Download, contentDescription = "Ekspor Excel Rekap Login")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            // Rekap Status Login card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).testTag("officials_recap_card"),
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Rekap Status Login", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            RecapKpiBox(
                                label = "Total",
                                value = totalCount.toString(),
                                fg = MaterialTheme.colorScheme.primary,
                                bg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                onClick = { filter = OfficialListFilter.ALL },
                                modifier = Modifier.weight(1f),
                            )
                            RecapKpiBox(
                                label = "Sudah Login",
                                value = loggedInCount.toString(),
                                fg = ext.approved,
                                bg = ext.approvedContainer.copy(alpha = 0.7f),
                                onClick = { filter = OfficialListFilter.LOGGED_IN },
                                modifier = Modifier.weight(1f),
                            )
                            RecapKpiBox(
                                label = "Belum Login",
                                value = notLoggedInCount.toString(),
                                fg = ext.pending,
                                bg = ext.pendingContainer.copy(alpha = 0.7f),
                                onClick = { filter = OfficialListFilter.NOT_LOGGED_IN },
                                modifier = Modifier.weight(1f),
                            )
                            RecapKpiBox(
                                label = "Sandi Siap",
                                value = readyPasswordCount.toString(),
                                fg = MaterialTheme.colorScheme.secondary,
                                bg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                onClick = { filter = OfficialListFilter.READY },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = ext.approved,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                        Text(
                            "$loggedInCount / $totalCount ($progressPct%) sudah login • RW: $rwLogged/$rwTotal • RT: $rtLogged/$rtTotal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Action banner when some accounts don't have a password yet
            if (noPasswordCount > 0) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "$noPasswordCount akun belum memiliki sandi awal. Gunakan Atur Sandi Massal agar Ketua RT & RW bisa langsung masuk memakai Kode Wilayah.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Quick actions row: Bulk password + Export Excel
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                ) {
                    Button(
                        onClick = { showBulkDialog = true },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("officials_bulk_password_button"),
                    ) {
                        Icon(Icons.Outlined.Password, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Atur Sandi Massal", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = handleExportExcel,
                        enabled = !exporting && officials.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Excel", maxLines = 1)
                    }
                }
            }

            // Search & Filter chips
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Cari nama, RW08-RT05, RW25, lingkungan, HP, email...") },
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
                        modifier = Modifier.fillMaxWidth().testTag("officials_search_input"),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OfficialListFilter.entries) { f ->
                            val count = when (f) {
                                OfficialListFilter.ALL -> totalCount
                                OfficialListFilter.NOT_LOGGED_IN -> notLoggedInCount
                                OfficialListFilter.LOGGED_IN -> loggedInCount
                                OfficialListFilter.RW -> rwTotal
                                OfficialListFilter.RT -> rtTotal
                                OfficialListFilter.READY -> readyPasswordCount
                                OfficialListFilter.NO_PASSWORD -> noPasswordCount
                            }
                            FilterChip(
                                selected = filter == f,
                                onClick = { filter = f },
                                label = { Text("${f.label} ($count)") },
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(vertical = 8.dp)) {
                        EmptyStateCard(
                            title = "Tidak ditemukan",
                            subtitle = "Ubah kata kunci pencarian atau pilih filter lainnya.",
                        )
                    }
                }
            } else {
                items(filtered, key = { it.kodeWilayah }) { off ->
                    val linked = staffByCode[off.kodeWilayah.uppercase(Locale.ROOT)]
                    Box(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                        OfficialCard(
                            official = off,
                            linkedStaff = linked,
                            onRemindWhatsApp = {
                                val roleTitle = if (off.role.equals("rw", true)) "Ketua RW" else "Ketua RT"
                                val msg = "Yth. Bapak/Ibu ${off.name} (${off.jabatan}), " +
                                    "mohon segera login ke aplikasi LANTERA MEKARSARI pada tab Ketua ${if (off.role.equals("rw", true)) "RW" else "RT"} " +
                                    "menggunakan Username: ${off.credentialUsername.ifBlank { off.kodeWilayah }} dan sandi yang telah diberikan Admin Kelurahan. " +
                                    "Terima kasih."
                                FormatUtils.openWhatsApp(context, off.phone, msg)
                            },
                            onClick = { editingOfficial = off },
                        )
                    }
                }
            }
        }
    }

    if (showBulkDialog) {
        BulkPasswordDialog(
            officials = officials,
            staffByCode = staffByCode,
            isBusy = isBusy,
            onApply = { targets, password ->
                onBulkSetPassword(targets, password) { showBulkDialog = false }
            },
            onDismiss = { if (!isBusy) showBulkDialog = false },
        )
    }

    val currentEdit = editingOfficial
    if (currentEdit != null) {
        val linked = staffByCode[currentEdit.kodeWilayah.uppercase(Locale.ROOT)]
        EditOfficialDialog(
            official = currentEdit,
            linkedStaff = linked,
            assignableUsers = assignableUsers,
            hasMoreUsers = hasMoreUsers,
            isLoadingMoreUsers = isLoadingMoreUsers,
            onLoadMoreUsers = onLoadMoreUsers,
            isBusy = isBusy,
            onSave = { updated, user, pass ->
                onSaveOfficial(updated, user, pass) { editingOfficial = null }
            },
            onResetAccess = { updated, staff, user, pass ->
                onResetOfficial(updated, staff, user, pass) { editingOfficial = null }
            },
            onAssignUser = { target ->
                onAssignUser(currentEdit, target, linked?.userId) { editingOfficial = null }
            },
            onRevoke = { staff ->
                onRevokeStaff(staff) { editingOfficial = null }
            },
            onDismiss = { if (!isBusy) editingOfficial = null },
        )
    }
}

@Composable
private fun RecapKpiBox(
    label: String,
    value: String,
    fg: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 58.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = fg,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OfficialCard(
    official: OfficialRecord,
    linkedStaff: StaffRole?,
    onRemindWhatsApp: () -> Unit,
    onClick: () -> Unit,
) {
    val ext = LanteraTheme.extended
    val isRw = official.role.equals("rw", true)
    val hasLoggedIn = linkedStaff?.hasLoggedIn() == true
    val (badgeText, badgeFg, badgeBg) = when {
        hasLoggedIn -> Triple("Sudah Login", ext.approved, ext.approvedContainer)
        linkedStaff != null -> Triple("Terhubung (Belum)", ext.processing, ext.processingContainer)
        official.inviteId.isNotBlank() -> Triple("Belum Login (Siap)", ext.pending, ext.pendingContainer)
        else -> Triple("Belum Ada Sandi", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh)
    }
    val displayUsername = official.credentialUsername.ifBlank { official.kodeWilayah }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("official_card_${official.kodeWilayah}"),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = if (isRw) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        official.jabatan,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isRw) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Surface(color = badgeBg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = badgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        official.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        buildString {
                            append(official.territoryLabel())
                            if (official.phone.isNotBlank()) append(" • ${official.phone}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!hasLoggedIn && official.phone.isNotBlank()) {
                    IconButton(
                        onClick = onRemindWhatsApp,
                        modifier = Modifier.testTag("official_remind_wa_${official.kodeWilayah}"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = "Ingatkan via WhatsApp",
                            tint = ext.approved,
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "User: $displayUsername",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (hasLoggedIn) {
                        val last = linkedStaff?.lastLoginAt?.let { FormatUtils.formatDateTime(it) } ?: "-"
                        val cnt = (linkedStaff?.loginCount ?: 1L).coerceAtLeast(1L)
                        "Login terakhir: $last (${cnt}x)"
                    } else if (linkedStaff != null) {
                        "Belum pernah masuk • ${linkedStaff.email}"
                    } else {
                        "Belum pernah login"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasLoggedIn) ext.approved else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BulkPasswordDialog(
    officials: List<OfficialRecord>,
    staffByCode: Map<String, StaffRole>,
    isBusy: Boolean,
    onApply: (targets: List<OfficialRecord>, password: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTarget by remember { mutableStateOf(BulkPasswordTarget.RT_NO_PASS) }
    var password by remember { mutableStateOf("") }
    var passVisible by remember { mutableStateOf(false) }

    val targets = remember(officials, selectedTarget) {
        when (selectedTarget) {
            BulkPasswordTarget.ALL_RT -> officials.filter { it.role.equals("rt", true) }
            BulkPasswordTarget.RT_NO_PASS -> officials.filter { it.role.equals("rt", true) && it.inviteId.isBlank() }
            BulkPasswordTarget.ALL_RW -> officials.filter { it.role.equals("rw", true) }
            BulkPasswordTarget.RW_NO_PASS -> officials.filter { it.role.equals("rw", true) && it.inviteId.isBlank() }
        }
    }
    val overwritingCount = remember(targets, staffByCode) {
        targets.count { it.inviteId.isNotBlank() && staffByCode[it.kodeWilayah.uppercase(Locale.ROOT)] == null }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Sandi Massal", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Username otomatis disetel sesuai Kode Wilayah (contoh: RW08-RT05 untuk RT, RW25 untuk RW). Sandi disimpan terenkripsi hash satu arah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Pilih Kelompok Akun:", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    BulkPasswordTarget.entries.forEach { t ->
                        val cnt = when (t) {
                            BulkPasswordTarget.ALL_RT -> officials.count { it.role.equals("rt", true) }
                            BulkPasswordTarget.RT_NO_PASS -> officials.count { it.role.equals("rt", true) && it.inviteId.isBlank() }
                            BulkPasswordTarget.ALL_RW -> officials.count { it.role.equals("rw", true) }
                            BulkPasswordTarget.RW_NO_PASS -> officials.count { it.role.equals("rw", true) && it.inviteId.isBlank() }
                        }
                        FilterChip(
                            selected = selectedTarget == t,
                            onClick = { selectedTarget = t },
                            label = { Text("${t.label} ($cnt)") },
                            enabled = !isBusy,
                        )
                    }
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Sandi Baru (minimal 4 karakter)") },
                    placeholder = { Text("Ketik sandi yang diinginkan") },
                    visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passVisible = !passVisible }) {
                            Icon(
                                if (passVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passVisible) "Sembunyikan sandi" else "Tampilkan sandi",
                            )
                        }
                    },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("bulk_password_input"),
                )
                if (overwritingCount > 0) {
                    Text(
                        "Catatan: $overwritingCount akun sudah memiliki sandi belum terpakai dan akan diganti dengan sandi baru ini.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(targets, password) },
                enabled = !isBusy && targets.isNotEmpty() && password.trim().length >= 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("bulk_password_apply_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text("Terapkan (${targets.size})")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal")
            }
        },
    )
}

@Composable
private fun EditOfficialDialog(
    official: OfficialRecord,
    linkedStaff: StaffRole?,
    assignableUsers: List<UserProfile>,
    hasMoreUsers: Boolean,
    isLoadingMoreUsers: Boolean,
    onLoadMoreUsers: () -> Unit,
    isBusy: Boolean,
    onSave: (OfficialRecord, String, String) -> Unit,
    onResetAccess: (OfficialRecord, StaffRole?, String, String) -> Unit,
    onAssignUser: (UserProfile) -> Unit,
    onRevoke: (StaffRole) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(official.kodeWilayah) { mutableStateOf(official.name) }
    var phone by remember(official.kodeWilayah) { mutableStateOf(official.phone) }
    var nik by remember(official.kodeWilayah) { mutableStateOf(official.nik) }
    var username by remember(official.kodeWilayah) {
        mutableStateOf(official.credentialUsername.ifBlank { official.kodeWilayah })
    }
    var password by remember(official.kodeWilayah) { mutableStateOf("") }
    var passVisible by remember { mutableStateOf(false) }
    var selectedUserLabel by remember { mutableStateOf("") }

    val userOptions = remember(assignableUsers) {
        assignableUsers.map { "${it.displayName.ifBlank { it.email }} (${it.email})" }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(official.jabatan, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${official.kodeWilayah} • ${official.territoryLabel()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Nomor HP / WhatsApp") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nik,
                    onValueChange = { nik = it.filter { c -> c.isDigit() }.take(16) },
                    label = { Text("NIK (opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider(Modifier.padding(vertical = 2.dp))
                Text("Kredensial Login (Username & Password)", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Sandi disimpan dalam bentuk hash satu arah (tidak tersimpan polos).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AssistChip(
                    onClick = { username = official.kodeWilayah },
                    enabled = !isBusy,
                    leadingIcon = { Icon(Icons.Outlined.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Isi Username = ${official.kodeWilayah}") },
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username (Kode Wilayah)") },
                    placeholder = { Text(official.kodeWilayah) },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (official.inviteId.isNotBlank()) "Password Baru (opsional)" else "Password") },
                    placeholder = { Text(if (official.inviteId.isNotBlank()) "Kosongkan jika tetap" else "Minimal 4 karakter") },
                    visualTransformation = if (passVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passVisible = !passVisible }) {
                            Icon(
                                if (passVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passVisible) "Sembunyikan" else "Tampilkan",
                            )
                        }
                    },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        onSave(
                            official.copy(name = name, phone = phone, nik = nik),
                            username,
                            password,
                        )
                    },
                    enabled = !isBusy && name.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    if (isBusy) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    else {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan Data & Kredensial")
                    }
                }

                if (linkedStaff != null && password.trim().length >= 4) {
                    OutlinedButton(
                        onClick = {
                            onResetAccess(
                                official.copy(name = name, phone = phone, nik = nik),
                                linkedStaff,
                                username,
                                password,
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("official_reset_access_button"),
                    ) {
                        Icon(Icons.Outlined.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Akses & Simpan Sandi Baru")
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 2.dp))
                Text("Riwayat Login & Tautan Akun", style = MaterialTheme.typography.titleSmall)
                if (linkedStaff != null) {
                    Surface(
                        color = LanteraTheme.extended.approvedContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Terhubung ke:", style = MaterialTheme.typography.labelSmall, color = LanteraTheme.extended.approved)
                            Text(linkedStaff.email, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                            val cnt = linkedStaff.loginCount
                            val last = linkedStaff.lastLoginAt?.let { FormatUtils.formatDateTime(it) } ?: "Belum pernah"
                            val first = linkedStaff.firstLoginAt?.let { FormatUtils.formatDateTime(it) } ?: "-"
                            Text(
                                "Jumlah login: ${cnt}x • Pertama: $first • Terakhir: $last",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onRevoke(linkedStaff) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cabut Akses Akun Ini")
                    }
                }
                if (assignableUsers.isEmpty()) {
                    Text(
                        "Belum ada akun Google warga terdaftar untuk ditautkan langsung.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LanteraDropdown(
                        label = "Pilih Akun Google Terdaftar",
                        value = selectedUserLabel,
                        options = userOptions,
                        placeholder = "Pilih akun...",
                        onSelect = { selectedUserLabel = it },
                        enabled = !isBusy,
                    )
                    LoadMoreListFooter(
                        hasMore = hasMoreUsers,
                        isLoadingMore = isLoadingMoreUsers,
                        onLoadMore = onLoadMoreUsers,
                        testTag = "admin_officials_users_load_more",
                    )
                    val pickedUser = assignableUsers.firstOrNull {
                        "${it.displayName.ifBlank { it.email }} (${it.email})" == selectedUserLabel
                    }
                    OutlinedButton(
                        onClick = { if (pickedUser != null) onAssignUser(pickedUser) },
                        enabled = !isBusy && pickedUser != null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tautkan Akun Google")
                    }
                }
                if (assignableUsers.isEmpty() && (hasMoreUsers || isLoadingMoreUsers)) {
                    LoadMoreListFooter(
                        hasMore = hasMoreUsers,
                        isLoadingMore = isLoadingMoreUsers,
                        onLoadMore = onLoadMoreUsers,
                        testTag = "admin_officials_users_load_more",
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Tutup")
            }
        },
    )
}
