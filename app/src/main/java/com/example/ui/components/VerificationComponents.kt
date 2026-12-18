package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppRole
import com.example.data.model.LetterSubmission
import com.example.data.model.SubmissionStatus
import com.example.ui.theme.LanteraTheme
import com.example.util.FormatUtils

private enum class StepState { DONE, ACTIVE, REJECTED, UPCOMING }

private data class VerificationStageUi(
    val number: Int,
    val shortLabel: String,
    val title: String,
    val subtitle: String,
    val note: String?,
    val state: StepState,
    val pillLabel: String,
)

@Composable
fun VerificationProgressCard(
    submission: LetterSubmission,
    modifier: Modifier = Modifier,
) {
    val ext = LanteraTheme.extended
    val status = submission.statusEnum()
    val isFoCreated = submission.createdByFrontOffice()
    val stages = if (isFoCreated) {
        val lastReviewer = submission.parsedHistory().firstOrNull {
            it.actorRole.equals("supervisor", ignoreCase = true) ||
                it.actorRole.equals("admin", ignoreCase = true)
        }
        val reviewerSuffix = lastReviewer?.actorName?.takeIf { it.isNotBlank() }?.let { name ->
            val r = if (lastReviewer.actorRole.equals("supervisor", true)) "Supervisor" else "Admin"
            " • $name ($r)"
        }.orEmpty()
        val supervisorState = when {
            status == SubmissionStatus.DISETUJUI || status == SubmissionStatus.SELESAI -> StepState.DONE
            status == SubmissionStatus.DITOLAK -> StepState.REJECTED
            status == SubmissionStatus.MENUNGGU_SUPERVISOR ||
                status == SubmissionStatus.DIPROSES ||
                status == SubmissionStatus.MENUNGGU -> StepState.ACTIVE
            else -> StepState.UPCOMING
        }
        val finishState = when (status) {
            SubmissionStatus.SELESAI -> StepState.DONE
            SubmissionStatus.DISETUJUI -> StepState.ACTIVE
            else -> StepState.UPCOMING
        }
        listOf(
            VerificationStageUi(
                number = 1,
                shortLabel = "Front Office",
                title = "1. Front Office (Pengaju)",
                subtitle = buildString {
                    append(submission.createdByName.ifBlank { "Petugas Front Office" })
                    append(" • Pemohon: ${submission.applicantName.ifBlank { "-" }}")
                    submission.createdAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                },
                note = null,
                state = StepState.DONE,
                pillLabel = "Terkirim",
            ),
            VerificationStageUi(
                number = 2,
                shortLabel = "Supervisor",
                title = "2. Supervisor (Verifikasi & Persetujuan)",
                subtitle = when (supervisorState) {
                    StepState.DONE -> buildString {
                        append("Disetujui Supervisor")
                        append(reviewerSuffix)
                        submission.updatedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                    }
                    StepState.REJECTED -> buildString {
                        val rejector = if (lastReviewer?.actorRole.equals("admin", true)) "Admin Kelurahan" else "Supervisor"
                        append("Ditolak oleh $rejector")
                        append(reviewerSuffix)
                        submission.updatedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                    }
                    StepState.ACTIVE -> buildString {
                        append(
                            if (status == SubmissionStatus.DIPROSES) "Sedang diproses Supervisor"
                            else "Menunggu verifikasi & persetujuan Supervisor"
                        )
                        append(reviewerSuffix)
                        submission.updatedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                    }
                    StepState.UPCOMING -> "Menunggu tahap sebelumnya"
                },
                note = submission.adminNote.takeIf { it.isNotBlank() && supervisorState != StepState.UPCOMING },
                state = supervisorState,
                pillLabel = when (supervisorState) {
                    StepState.DONE -> "Disetujui"
                    StepState.ACTIVE -> if (status == SubmissionStatus.DIPROSES) "Diproses" else "Menunggu"
                    StepState.REJECTED -> "Ditolak"
                    StepState.UPCOMING -> "Terkunci"
                },
            ),
            VerificationStageUi(
                number = 3,
                shortLabel = "Selesai",
                title = "3. Penerbitan & Selesai",
                subtitle = when (finishState) {
                    StepState.DONE -> buildString {
                        append("Permohonan selesai")
                        if (submission.printCount > 0) append(" • Dicetak ${submission.printCount}x")
                        submission.updatedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                    }
                    StepState.ACTIVE -> "Disetujui Supervisor • Surat PDF siap dicetak oleh Front Office"
                    else -> if (status == SubmissionStatus.DITOLAK) {
                        "Tidak dilanjutkan karena permohonan ditolak"
                    } else {
                        "Terbuka setelah disetujui Supervisor"
                    }
                },
                note = null,
                state = finishState,
                pillLabel = when (finishState) {
                    StepState.DONE -> "Selesai"
                    StepState.ACTIVE -> "Siap Cetak"
                    else -> "Terkunci"
                },
            ),
        )
    } else {
        val rejectedAtRt = status == SubmissionStatus.DITOLAK && !submission.rtVerified && submission.rtVerifiedBy.isNotBlank()
        val rejectedAtRw = status == SubmissionStatus.DITOLAK && submission.rtVerified && !submission.rwVerified && submission.rwVerifiedBy.isNotBlank()
        val rejectedAtAdmin = status == SubmissionStatus.DITOLAK && !rejectedAtRt && !rejectedAtRw

        val wargaState = StepState.DONE
        val rtState = when {
            submission.rtVerified -> StepState.DONE
            rejectedAtRt -> StepState.REJECTED
            status == SubmissionStatus.MENUNGGU_RT -> StepState.ACTIVE
            else -> StepState.DONE // legacy submission
        }
        val rwState = when {
            submission.rwVerified -> StepState.DONE
            rejectedAtRw -> StepState.REJECTED
            status == SubmissionStatus.MENUNGGU_RW -> StepState.ACTIVE
            status == SubmissionStatus.MENUNGGU_RT || rejectedAtRt -> StepState.UPCOMING
            else -> StepState.DONE // legacy submission
        }
        val adminState = when {
            status == SubmissionStatus.DISETUJUI || status == SubmissionStatus.SELESAI -> StepState.DONE
            rejectedAtAdmin -> StepState.REJECTED
            status == SubmissionStatus.MENUNGGU || status == SubmissionStatus.DIPROSES -> StepState.ACTIVE
            else -> StepState.UPCOMING
        }

        listOf(
            VerificationStageUi(
                number = 1,
                shortLabel = "Warga",
                title = "1. Warga (Pemohon)",
                subtitle = buildString {
                    append(submission.applicantName.ifBlank { "Pemohon" })
                    submission.createdAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                },
                note = null,
                state = wargaState,
                pillLabel = "Terkirim",
            ),
            VerificationStageUi(
                number = 2,
                shortLabel = "Ketua RT",
                title = "2. Ketua RT ${submission.rt.ifBlank { "-" }} / RW ${submission.rw.ifBlank { "-" }}",
                subtitle = when (rtState) {
                    StepState.DONE -> buildString {
                        append(submission.rtVerifiedBy.ifBlank { "Diverifikasi" })
                        submission.rtVerifiedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                    }
                    StepState.REJECTED -> "Ditolak${if (submission.rtVerifiedBy.isNotBlank()) " oleh ${submission.rtVerifiedBy}" else ""}"
                    StepState.ACTIVE -> "Menunggu pemeriksaan Ketua RT setempat"
                    StepState.UPCOMING -> "Menunggu tahap sebelumnya"
                },
                note = submission.rtNote.takeIf { it.isNotBlank() && (rtState == StepState.DONE || rtState == StepState.REJECTED) },
                state = rtState,
                pillLabel = when {
                    submission.bypassedByAdmin && submission.rtVerifiedBy.contains("Bypass", ignoreCase = true) -> "Bypass"
                    rtState == StepState.DONE -> "Selesai"
                    rtState == StepState.ACTIVE -> "Proses"
                    rtState == StepState.REJECTED -> "Ditolak"
                    else -> "Terkunci"
                },
            ),
            VerificationStageUi(
                number = 3,
                shortLabel = "Ketua RW",
                title = "3. Ketua RW ${submission.rw.ifBlank { "-" }}",
                subtitle = when (rwState) {
                    StepState.DONE -> buildString {
                        append(submission.rwVerifiedBy.ifBlank { "Diverifikasi" })
                        submission.rwVerifiedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                    }
                    StepState.REJECTED -> "Ditolak${if (submission.rwVerifiedBy.isNotBlank()) " oleh ${submission.rwVerifiedBy}" else ""}"
                    StepState.ACTIVE -> "Menunggu pemeriksaan Ketua RW setempat"
                    StepState.UPCOMING -> "Terbuka setelah diverifikasi Ketua RT"
                },
                note = submission.rwNote.takeIf { it.isNotBlank() && (rwState == StepState.DONE || rwState == StepState.REJECTED) },
                state = rwState,
                pillLabel = when {
                    submission.bypassedByAdmin && submission.rwVerifiedBy.contains("Bypass", ignoreCase = true) -> "Bypass"
                    rwState == StepState.DONE -> "Selesai"
                    rwState == StepState.ACTIVE -> "Proses"
                    rwState == StepState.REJECTED -> "Ditolak"
                    else -> "Terkunci"
                },
            ),
            VerificationStageUi(
                number = 4,
                shortLabel = "Front Office",
                title = "4. Front Office / Admin Kelurahan",
                subtitle = run {
                    val lastFinal = submission.parsedHistory().firstOrNull {
                        it.actorRole.equals("supervisor", ignoreCase = true) ||
                            it.actorRole.equals("front_office", ignoreCase = true) ||
                            it.actorRole.equals("admin", ignoreCase = true)
                    }
                    val actorSuffix = lastFinal?.actorName?.takeIf { it.isNotBlank() }?.let { name ->
                        val r = when {
                            lastFinal.actorRole.equals("supervisor", true) -> "Supervisor"
                            lastFinal.actorRole.equals("front_office", true) -> "Front Office"
                            else -> "Admin"
                        }
                        " • $name ($r)"
                    }.orEmpty()
                    when (adminState) {
                        StepState.DONE -> buildString {
                            append(status.label)
                            append(actorSuffix)
                            submission.updatedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                        }
                        StepState.REJECTED -> buildString {
                            val rejector = when {
                                lastFinal?.actorRole.equals("supervisor", true) -> "Supervisor"
                                lastFinal?.actorRole.equals("front_office", true) -> "Front Office"
                                else -> "Admin Kelurahan"
                            }
                            append("Ditolak oleh $rejector")
                            append(actorSuffix)
                            submission.updatedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                        }
                        StepState.ACTIVE -> buildString {
                            append(status.label)
                            append(actorSuffix)
                            submission.updatedAt?.let { append(" • ${FormatUtils.formatDateTime(it)}") }
                        }
                        StepState.UPCOMING -> "Menunggu verifikasi RT & RW selesai"
                    }
                },
                note = submission.adminNote.takeIf { it.isNotBlank() && (adminState == StepState.DONE || adminState == StepState.REJECTED || adminState == StepState.ACTIVE) },
                state = adminState,
                pillLabel = when (adminState) {
                    StepState.DONE -> "Selesai"
                    StepState.ACTIVE -> "Proses"
                    StepState.REJECTED -> "Ditolak"
                    StepState.UPCOMING -> "Terkunci"
                },
            ),
        )
    }

    val defaultSelected = stages.indexOfFirst { it.state == StepState.ACTIVE || it.state == StepState.REJECTED }
        .let { if (it >= 0) it else stages.lastIndex }
    var focusedIndex by remember(submission.id, submission.status, isFoCreated) { mutableIntStateOf(defaultSelected) }
    val safeFocusedIndex = focusedIndex.coerceIn(0, stages.lastIndex)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("verification_progress_card"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isFoCreated) "Tahapan Persetujuan Supervisor" else "Tahapan Verifikasi Berjenjang",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        buildString {
                            append(
                                if (isFoCreated) "Front Office → Supervisor → Selesai"
                                else "Warga → Ketua RT → Ketua RW → Front Office / Admin"
                            )
                            submission.updatedAt?.let { append(" • Update ${FormatUtils.formatDateTime(it)}") }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LiveSyncPill()
                if (submission.bypassedByAdmin) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Bypass Admin",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                }
            }

            // Connected 4-node horizontal stepper
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth(),
            ) {
                stages.forEachIndexed { idx, stage ->
                    val isFocused = safeFocusedIndex == idx
                    val circleBg = when (stage.state) {
                        StepState.DONE -> ext.approved
                        StepState.ACTIVE -> MaterialTheme.colorScheme.primary
                        StepState.REJECTED -> MaterialTheme.colorScheme.error
                        StepState.UPCOMING -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val circleFg = when (stage.state) {
                        StepState.DONE, StepState.ACTIVE, StepState.REJECTED -> Color.White
                        StepState.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val leftBarColor = when {
                        idx == 0 -> Color.Transparent
                        stages[idx - 1].state == StepState.DONE -> ext.approved
                        stages[idx - 1].state == StepState.REJECTED -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    val rightBarColor = when {
                        idx == stages.lastIndex -> Color.Transparent
                        stage.state == StepState.DONE -> ext.approved
                        stage.state == StepState.REJECTED -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = { focusedIndex = idx })
                            .heightIn(min = 56.dp)
                            .padding(vertical = 4.dp)
                            .testTag("verification_stage_node_${stage.number}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .background(leftBarColor),
                            )
                            Surface(
                                color = circleBg,
                                contentColor = circleFg,
                                shape = CircleShape,
                                border = if (isFocused) BorderStroke(2.dp, ext.goldAccent) else null,
                                shadowElevation = if (stage.state == StepState.ACTIVE || isFocused) 2.dp else 0.dp,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (stage.state) {
                                        StepState.DONE -> Icon(Icons.Filled.Check, contentDescription = stage.shortLabel, modifier = Modifier.size(16.dp))
                                        StepState.REJECTED -> Icon(Icons.Filled.Close, contentDescription = stage.shortLabel, modifier = Modifier.size(16.dp))
                                        StepState.UPCOMING -> Icon(Icons.Outlined.Lock, contentDescription = stage.shortLabel, modifier = Modifier.size(13.dp))
                                        StepState.ACTIVE -> Text(
                                            stage.number.toString(),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .background(rightBarColor),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stage.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isFocused || stage.state == StepState.ACTIVE) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = when (stage.state) {
                                StepState.DONE -> ext.approved
                                StepState.ACTIVE -> MaterialTheme.colorScheme.primary
                                StepState.REJECTED -> MaterialTheme.colorScheme.error
                                StepState.UPCOMING -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // 4-row vertical breakdown
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                stages.forEachIndexed { idx, stage ->
                    VerificationStepRow(
                        stage = stage,
                        isHighlighted = safeFocusedIndex == idx,
                        showConnector = idx < stages.lastIndex,
                        onClick = { focusedIndex = idx },
                    )
                }
            }

            if (submission.bypassedByAdmin && submission.bypassReason.isNotBlank()) {
                Surface(
                    color = ext.pendingContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Alasan Bypass Admin (${submission.bypassedBy.ifBlank { "Admin" }})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ext.pending,
                        )
                        Text(
                            submission.bypassReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveSyncPill(
    label: String = "Real-Time",
    modifier: Modifier = Modifier,
) {
    val ext = LanteraTheme.extended
    val transition = rememberInfiniteTransition(label = "live_dot")
    val dotAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "live_dot_alpha",
    )
    Surface(
        color = ext.approvedContainer,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(ext.approved.copy(alpha = dotAlpha)),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ext.approved,
            )
        }
    }
}

@Composable
fun RealTimeStatusHistoryCard(
    submission: LetterSubmission,
    modifier: Modifier = Modifier,
    title: String = "Log Status Tahapan Verifikasi",
) {
    val ext = LanteraTheme.extended
    val history = submission.parsedHistory()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("realtime_status_history_card"),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        submission.updatedAt?.let { "Sinkronisasi terakhir: ${FormatUtils.formatDateTime(it)}" }
                            ?: "Pembaruan status otomatis tersinkronisasi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LiveSyncPill()
            }

            if (history.isEmpty()) {
                Text(
                    "Belum ada log perubahan status.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                history.forEachIndexed { idx, entry ->
                    val st = SubmissionStatus.fromRaw(entry.status)
                    val isLatest = idx == 0
                    val roleLabel = when (entry.actorRole.lowercase()) {
                        "rt" -> "Ketua RT"
                        "rw" -> "Ketua RW"
                        "front_office" -> "Front Office"
                        "supervisor" -> "Supervisor"
                        "admin" -> "Admin"
                        "warga" -> "Warga"
                        else -> entry.actorRole
                    }
                    val timeLabel = when {
                        entry.timestampMillis > 0L -> FormatUtils.formatDateTime(entry.timestampMillis)
                        isLatest && submission.updatedAt != null -> FormatUtils.formatDateTime(submission.updatedAt)
                        submission.createdAt != null -> FormatUtils.formatDateTime(submission.createdAt)
                        else -> "Baru saja"
                    }
                    Surface(
                        color = if (isLatest) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = if (isLatest) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isLatest) 10.dp else 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(top = 5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isLatest) ext.approved else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = st.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = timeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (entry.note.isNotBlank()) {
                                    Text(
                                        text = entry.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                if (entry.actorName.isNotBlank() || roleLabel.isNotBlank()) {
                                    Text(
                                        text = listOfNotNull(
                                            entry.actorName.takeIf { it.isNotBlank() },
                                            roleLabel.takeIf { it.isNotBlank() }?.let { "($it)" },
                                        ).joinToString(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    if (idx < history.lastIndex && !isLatest) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
private fun VerificationStepRow(
    stage: VerificationStageUi,
    isHighlighted: Boolean,
    showConnector: Boolean,
    onClick: () -> Unit,
) {
    val ext = LanteraTheme.extended
    val state = stage.state
    val (icon, tint) = when (state) {
        StepState.DONE -> Icons.Filled.CheckCircle to ext.approved
        StepState.ACTIVE -> Icons.Outlined.HourglassTop to MaterialTheme.colorScheme.primary
        StepState.REJECTED -> Icons.Filled.Cancel to MaterialTheme.colorScheme.error
        StepState.UPCOMING -> Icons.Outlined.RadioButtonUnchecked to MaterialTheme.colorScheme.outline
    }
    val (pillBg, pillFg) = when {
        stage.pillLabel == "Bypass" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
        state == StepState.DONE -> ext.approvedContainer to ext.approved
        state == StepState.ACTIVE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        state == StepState.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isHighlighted) MaterialTheme.colorScheme.surfaceContainerLow else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(24.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            if (showConnector) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(if (!stage.note.isNullOrBlank()) 34.dp else 20.dp)
                        .background(
                            if (state == StepState.DONE) ext.approved.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stage.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (state == StepState.ACTIVE || state == StepState.DONE) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (state == StepState.UPCOMING) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(color = pillBg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = stage.pillLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pillFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = stage.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = when (state) {
                    StepState.REJECTED -> MaterialTheme.colorScheme.error
                    StepState.ACTIVE -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (!stage.note.isNullOrBlank()) {
                Text(
                    text = "Catatan: ${stage.note}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
fun VerificationStatementDialog(
    role: AppRole,
    submission: LetterSubmission,
    isBusy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = LanteraTheme.extended
    var accepted by remember { mutableStateOf(false) }
    val roleTitle = if (role == AppRole.RW) "Ketua RW" else "Ketua RT"
    val nextStage = if (role == AppRole.RW) "Front Office / Admin Kelurahan Mekarsari" else "Ketua RW setempat"

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Surface(
                color = ext.approvedContainer,
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = ext.approved,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        },
        title = {
            Text(
                "Pernyataan Pertanggungjawaban",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Dengan ini saya selaku $roleTitle menyatakan telah memeriksa data dan berkas permohonan ${submission.serviceName} atas nama ${submission.applicantName} (${submission.trackingCode}), serta bertanggung jawab penuh atas kebenaran hasil verifikasi ini sesuai kondisi warga di wilayah saya.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Setelah disetujui, permohonan otomatis diteruskan ke $nextStage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (accepted) ext.approved else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            enabled = !isBusy,
                            role = Role.Checkbox,
                            onClick = { accepted = !accepted },
                        )
                        .testTag("verification_statement_checkbox"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Checkbox(
                            checked = accepted,
                            onCheckedChange = null,
                            enabled = !isBusy,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Saya menyetujui pernyataan pertanggungjawaban di atas.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = accepted && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ext.approved),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_verification_statement_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text("Ya, Verifikasi")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Batal")
            }
        },
    )
}

@Composable
fun StaffActivationDialog(
    isBusy: Boolean,
    errorMessage: String?,
    onSubmit: (username: String, password: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.VpnKey,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        title = { Text("Aktivasi Akses RT / RW") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Masukkan Username (Kode Wilayah, contoh: RW08-RT05 atau RW25) dan Password yang diatur oleh Admin Kelurahan untuk menautkan akun ini sebagai Ketua RT atau Ketua RW.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username (Kode Wilayah)") },
                    placeholder = { Text("Contoh: RW08-RT05 atau RW25") },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    singleLine = true,
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_activation_username_input"),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "Sembunyikan password" else "Tampilkan password",
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_activation_password_input"),
                )
                Text(
                    "Aktivasi hanya perlu dilakukan sekali per akun Google. Jika belum memiliki akses, hubungi Admin Kelurahan Mekarsari.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(username.trim(), password.trim()) },
                enabled = !isBusy && username.trim().length >= 3 && password.trim().length >= 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("staff_activation_submit_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text("Aktifkan Akses")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Nanti Saja")
            }
        },
    )
}
