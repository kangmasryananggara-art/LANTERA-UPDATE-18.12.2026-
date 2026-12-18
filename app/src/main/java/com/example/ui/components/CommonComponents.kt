package com.example.ui.components

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WorkOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.NotificationLogEntity
import com.example.data.model.AppConstants
import com.example.data.model.OfficialsCatalog
import com.example.data.model.SubmissionStatus
import com.example.ui.theme.LanteraTheme
import com.example.util.FormatUtils
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.lanternRaysBackdrop(rayColor: Color): Modifier = drawBehind {
    val origin = Offset(size.width * 0.88f, size.height * 0.12f)
    val maxR = size.maxDimension * 1.15f
    drawCircle(color = rayColor.copy(alpha = 0.10f), radius = maxR * 0.28f, center = origin)
    drawCircle(color = rayColor.copy(alpha = 0.05f), radius = maxR * 0.52f, center = origin)
    val rays = 9
    for (i in 0 until rays) {
        val angleDeg = 110.0 + i * 16.0
        val rad = Math.toRadians(angleDeg)
        val end = Offset(
            origin.x + (cos(rad) * maxR * 0.85f).toFloat(),
            origin.y + (sin(rad) * maxR * 0.85f).toFloat(),
        )
        drawLine(
            color = rayColor.copy(alpha = 0.08f),
            start = origin,
            end = end,
            strokeWidth = 2.dp.toPx(),
        )
    }
}

fun serviceIconFor(code: String): ImageVector = when (code) {
    "F.07" -> Icons.Outlined.HealthAndSafety
    "F.09" -> Icons.Outlined.PersonOff
    "F.11" -> Icons.Outlined.Home
    "F.13" -> Icons.Outlined.AccountBalance
    "F.19" -> Icons.Outlined.FavoriteBorder
    "F.20" -> Icons.Outlined.Badge
    "F.22" -> Icons.Outlined.School
    "F.23" -> Icons.Outlined.AttachMoney
    "F.24" -> Icons.Outlined.Storefront
    "F.27" -> Icons.Outlined.HomeWork
    "F.28" -> Icons.Outlined.Business
    "F.38" -> Icons.Outlined.WorkOff
    else -> Icons.Outlined.Description
}

@Composable
fun statusColors(status: SubmissionStatus): Pair<Color, Color> {
    val ext = LanteraTheme.extended
    val cs = MaterialTheme.colorScheme
    return when (status) {
        SubmissionStatus.MENUNGGU_RT -> ext.pending to ext.pendingContainer
        SubmissionStatus.MENUNGGU_RW -> cs.primary to cs.primaryContainer
        SubmissionStatus.MENUNGGU_SUPERVISOR -> cs.secondary to cs.secondaryContainer
        SubmissionStatus.MENUNGGU -> cs.tertiary to cs.tertiaryContainer
        SubmissionStatus.DIPROSES -> ext.processing to ext.processingContainer
        SubmissionStatus.DISETUJUI -> ext.approved to ext.approvedContainer
        SubmissionStatus.SELESAI -> ext.completed to ext.completedContainer
        SubmissionStatus.DITOLAK -> ext.rejected to ext.rejectedContainer
    }
}

@Composable
fun StatusBadge(
    status: SubmissionStatus,
    modifier: Modifier = Modifier,
    short: Boolean = true,
) {
    val (fg, bg) = statusColors(status)
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (short) status.shortLabel else status.label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanteraDropdown(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih...",
    enabled: Boolean = true,
    supportingText: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            supportingText = supportingText?.let { { Text(it) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled),
        )
        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt, style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        onSelect(opt)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun AddressCascadeSection(
    lingkungan: String,
    rw: String,
    rt: String,
    addressDetail: String,
    onLingkunganChange: (String) -> Unit,
    onRwChange: (String) -> Unit,
    onRtChange: (String) -> Unit,
    onAddressDetailChange: (String) -> Unit,
    detailLabel: String = "Jalan / Blok / No. Rumah (Opsional)",
    showDetailField: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val rwOptions = AppConstants.RW_BY_LINGKUNGAN[lingkungan].orEmpty()
    val rtOptions = remember(rw) {
        if (rw.isNotBlank()) OfficialsCatalog.rtOptionsForRw(rw) else AppConstants.RT_OPTIONS
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LanteraDropdown(
            label = "Lingkungan *",
            value = lingkungan,
            options = AppConstants.LINGKUNGAN_LIST,
            onSelect = { selected ->
                onLingkunganChange(selected)
                val validRws = AppConstants.RW_BY_LINGKUNGAN[selected].orEmpty()
                if (rw !in validRws) {
                    val nextRw = validRws.firstOrNull().orEmpty()
                    onRwChange(nextRw)
                    val validRts = if (nextRw.isNotBlank()) OfficialsCatalog.rtOptionsForRw(nextRw) else emptyList()
                    if (rt.isNotBlank() && rt !in validRts) {
                        onRtChange("")
                    }
                }
            },
            placeholder = "Pilih Lingkungan",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            LanteraDropdown(
                label = "RT *",
                value = rt,
                options = rtOptions,
                onSelect = onRtChange,
                placeholder = if (rw.isBlank()) "Pilih RT / RW" else "Pilih RT",
                modifier = Modifier.weight(1f),
            )
            LanteraDropdown(
                label = "RW *",
                value = rw,
                options = rwOptions,
                onSelect = { selectedRw ->
                    onRwChange(selectedRw)
                    val validRts = OfficialsCatalog.rtOptionsForRw(selectedRw)
                    if (rt.isNotBlank() && rt !in validRts) {
                        onRtChange("")
                    }
                },
                enabled = lingkungan.isNotBlank(),
                placeholder = if (lingkungan.isBlank()) "Pilih Lingkungan" else "Pilih RW",
                modifier = Modifier.weight(1f),
            )
        }
        if (showDetailField) {
            OutlinedTextField(
                value = addressDetail,
                onValueChange = onAddressDetailChange,
                label = { Text(detailLabel) },
                placeholder = { Text("Contoh: Jl. Tentara Pelajar No. 12") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    "Output Alamat Domisili di surat:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    AppConstants.formatFullAddress(if (showDetailField) addressDetail else "", rt, rw, lingkungan),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun KtpAddressSection(
    dusun: String,
    rt: String,
    rw: String,
    desaKelurahan: String,
    kecamatan: String,
    kabKota: String,
    onDusunChange: (String) -> Unit,
    onRtChange: (String) -> Unit,
    onRwChange: (String) -> Unit,
    onDesaKelurahanChange: (String) -> Unit,
    onKecamatanChange: (String) -> Unit,
    onKabKotaChange: (String) -> Unit,
    required: Boolean,
    emptyPreviewHint: String,
    modifier: Modifier = Modifier,
) {
    val combined = AppConstants.formatKtpAddress(
        dusun = dusun,
        rt = rt,
        rw = rw,
        desaKelurahan = desaKelurahan,
        kecamatan = kecamatan,
        kabKota = kabKota,
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (required) "Alamat KTP *" else "Alamat KTP",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (required) {
                    "Isi kolom terpisah sesuai e-KTP; output di surat digabung otomatis."
                } else {
                    "Isi kolom terpisah sesuai e-KTP, atau kosongkan jika sama dengan domisili."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    KtpAddressCompactField(
                        label = "Dusun/Lingkungan",
                        value = dusun,
                        placeholder = "Dusun Babaran",
                        imeAction = ImeAction.Next,
                        onValueChange = onDusunChange,
                        modifier = Modifier.weight(1.7f),
                        testTag = "input_ktp_dusun",
                    )
                    KtpAddressCompactField(
                        label = "RT",
                        value = rt,
                        placeholder = "016",
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                        onValueChange = { onRtChange(it.take(5)) },
                        modifier = Modifier.weight(0.65f),
                        testTag = "input_ktp_rt",
                    )
                    KtpAddressCompactField(
                        label = "RW",
                        value = rw,
                        placeholder = "22",
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                        onValueChange = { onRwChange(it.take(5)) },
                        modifier = Modifier.weight(0.65f),
                        testTag = "input_ktp_rw",
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    KtpAddressCompactField(
                        label = "Desa/Kelurahan",
                        value = desaKelurahan,
                        placeholder = "Desa Madura",
                        imeAction = ImeAction.Next,
                        onValueChange = onDesaKelurahanChange,
                        modifier = Modifier.weight(1.05f),
                        testTag = "input_ktp_desa",
                    )
                    KtpAddressCompactField(
                        label = "Kecamatan",
                        value = kecamatan,
                        placeholder = "Kec. Muludan",
                        imeAction = ImeAction.Next,
                        onValueChange = onKecamatanChange,
                        modifier = Modifier.weight(0.9f),
                        testTag = "input_ktp_kecamatan",
                    )
                    KtpAddressCompactField(
                        label = "Kabupaten/Kota",
                        value = kabKota,
                        placeholder = "Kab. Ciamis",
                        imeAction = ImeAction.Done,
                        onValueChange = onKabKotaChange,
                        modifier = Modifier.weight(1.05f),
                        testTag = "input_ktp_kabkota",
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            "Output Alamat KTP di surat:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = combined.ifBlank { emptyPreviewHint },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (combined.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                            ),
                            color = if (combined.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KtpAddressCompactField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    testTag: String,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                capitalization = if (keyboardType == KeyboardType.Number) KeyboardCapitalization.None else KeyboardCapitalization.Words,
                imeAction = imeAction,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun InAppAlertBanner(
    title: String?,
    message: String?,
    onDismiss: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = !title.isNullOrBlank(),
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clickable(onClick = onClick),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            ) {
                Surface(
                    color = LanteraTheme.extended.goldAccent.copy(alpha = 0.22f),
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.NotificationsActive,
                            contentDescription = "Notifikasi",
                            tint = LanteraTheme.extended.goldAccent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title.orEmpty(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(message.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup notifikasi", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsBottomSheet(
    logs: List<NotificationLogEntity>,
    onDismiss: () -> Unit,
    onSelectSubmission: (String) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Text("Riwayat Notifikasi", style = MaterialTheme.typography.titleLarge)
            Text(
                "Notifikasi otomatis tersimpan di basis data lokal perangkat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            if (logs.isEmpty()) {
                EmptyStateCard(
                    title = "Belum ada notifikasi",
                    subtitle = "Pembaruan status surat atau pengajuan baru akan muncul di sini secara real-time.",
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.height(360.dp),
                ) {
                    items(logs, key = { it.id }) { log ->
                        Surface(
                            color = if (log.readFlag) MaterialTheme.colorScheme.surfaceContainerLow
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    if (log.submissionId.isNotBlank()) onSelectSubmission(log.submissionId)
                                },
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(log.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text(
                                        FormatUtils.formatDateTime(log.createdAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(log.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageZoomDialog(
    title: String,
    bitmap: Bitmap,
    onDismiss: () -> Unit,
) {
    var scale by remember(bitmap) { mutableFloatStateOf(1f) }
    var offset by remember(bitmap) { mutableStateOf(Offset.Zero) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true,
            dismissOnClickOutside = true,
        ),
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            val imageMaxHeight = if (maxHeight != Dp.Infinity) {
                (maxHeight * 0.56f).coerceIn(200.dp, 480.dp)
            } else {
                340.dp
            }

            Surface(
                color = Color(0xFF111827),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 16.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState(), enabled = scale <= 1.05f)
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Tutup gambar", tint = Color.White)
                        }
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = imageMaxHeight)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF070A0E))
                            .clipToBounds()
                            .pointerInput(bitmap) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 5f)
                                    scale = nextScale
                                    offset = if (nextScale > 1f) offset + pan else Offset.Zero
                                }
                            }
                            .pointerInput(bitmap) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.2f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2.5f
                                        }
                                    },
                                )
                            }
                            .padding(6.dp),
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                ),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Cubit atau ketuk 2x untuk memperbesar",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Tutup")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = CircleShape,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Inbox,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun ErrorStateCard(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(12.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@Composable
fun LoadMoreListFooter(
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    testTag: String,
    @StringRes labelRes: Int = R.string.load_more_items,
    modifier: Modifier = Modifier,
) {
    if (!hasMore && !isLoadingMore) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        OutlinedButton(
            onClick = onLoadMore,
            enabled = !isLoadingMore,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(testTag),
        ) {
            if (isLoadingMore) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.loading_more_items))
            } else {
                Text(stringResource(labelRes))
            }
        }
    }
}
