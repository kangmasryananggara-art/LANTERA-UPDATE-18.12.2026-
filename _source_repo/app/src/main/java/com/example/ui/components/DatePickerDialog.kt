package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppConstants
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

private const val DEFAULT_MIN_YEAR = 1900
private const val DEFAULT_MAX_YEAR = 2500

private val DAY_HEADERS_ID = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
private val DAY_NAMES_FULL_ID = listOf("Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")

private data class SimpleDate(
    val year: Int,
    val month: Int, // 0-based (0 = Januari, 11 = Desember)
    val day: Int,   // 1-based
)

private fun daysInMonth(year: Int, month: Int): Int {
    val cal = GregorianCalendar(year, month, 1)
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

private fun todayWib(minYear: Int, maxYear: Int): SimpleDate {
    val cal = GregorianCalendar(TimeZone.getTimeZone("Asia/Jakarta"))
    val y = cal.get(Calendar.YEAR).coerceIn(minYear, maxYear)
    val m = cal.get(Calendar.MONTH)
    val d = cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth(y, m))
    return SimpleDate(y, m, d)
}

private fun formatSimpleDate(date: SimpleDate): String {
    val monthName = AppConstants.MONTHS_ID.getOrElse(date.month) { AppConstants.MONTHS_ID.first() }
    return "${date.day} $monthName ${date.year}"
}

private fun formatDayOfWeek(date: SimpleDate): String {
    val cal = GregorianCalendar(date.year, date.month, date.day)
    val idx = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
    return DAY_NAMES_FULL_ID[idx]
}

private val LOCALE_ID: Locale = Locale.forLanguageTag("id-ID")

private fun matchMonthIndex(token: String): Int? {
    val clean = token.trim().lowercase(LOCALE_ID)
    val exact = AppConstants.MONTHS_ID.indexOfFirst { it.lowercase(LOCALE_ID) == clean }
    if (exact >= 0) return exact
    return when {
        clean.startsWith("jan") -> 0
        clean.startsWith("feb") -> 1
        clean.startsWith("mar") -> 2
        clean.startsWith("apr") -> 3
        clean.startsWith("mei") || clean.startsWith("may") -> 4
        clean.startsWith("jun") -> 5
        clean.startsWith("jul") -> 6
        clean.startsWith("agu") || clean.startsWith("aug") -> 7
        clean.startsWith("sep") -> 8
        clean.startsWith("okt") || clean.startsWith("oct") -> 9
        clean.startsWith("nov") -> 10
        clean.startsWith("des") || clean.startsWith("dec") -> 11
        else -> null
    }
}

private fun parseIndonesianDate(raw: String, minYear: Int, maxYear: Int): SimpleDate? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    // Numeric formats: yyyy-MM-dd, dd-MM-yyyy, dd/MM/yyyy, dd.MM.yyyy
    val numeric = Regex("^(\\d{1,4})[-/.](\\d{1,2})[-/.](\\d{1,4})$").matchEntire(trimmed)
    if (numeric != null) {
        val a = numeric.groupValues[1].toIntOrNull() ?: return null
        val b = numeric.groupValues[2].toIntOrNull() ?: return null
        val c = numeric.groupValues[3].toIntOrNull() ?: return null
        val (y, m, d) = if (numeric.groupValues[1].length == 4) {
            Triple(a, b - 1, c)
        } else {
            Triple(c, b - 1, a)
        }
        if (m in 0..11 && y in minYear..maxYear) {
            val safeDay = d.coerceIn(1, daysInMonth(y, m))
            return SimpleDate(y, m, safeDay)
        }
        return null
    }

    // Text formats: "12 Mei 1995" or "12 Mei, 1995"
    val parts = trimmed.replace(",", " ").split(Regex("\\s+")).filter { it.isNotBlank() }
    if (parts.size >= 3) {
        val day = parts[0].toIntOrNull()
        val month = matchMonthIndex(parts[1])
        val year = parts[2].toIntOrNull()
        if (day != null && month != null && year != null) {
            val clampedY = year.coerceIn(minYear, maxYear)
            val safeDay = day.coerceIn(1, daysInMonth(clampedY, month))
            return SimpleDate(clampedY, month, safeDay)
        }
    }
    return null
}

/**
 * Read-only date input field that opens [LanteraDatePickerDialog] when tapped.
 * Supports Gregorian calendar dates from [minYear] to [maxYear] (default 1900–2500 M).
 */
@Composable
fun LanteraDatePickerField(
    label: String,
    value: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih tanggal",
    dialogTitle: String = "Pilih Tanggal Lahir",
    minYear: Int = DEFAULT_MIN_YEAR,
    maxYear: Int = DEFAULT_MAX_YEAR,
    defaultYear: Int = 1995,
    testTag: String? = null,
) {
    var showDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            trailingIcon = {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = "Pilih $label",
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(12.dp))
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Pilih $label",
                ) { showDialog = true },
        )
    }

    if (showDialog) {
        LanteraDatePickerDialog(
            initialValue = value,
            title = dialogTitle,
            minYear = minYear,
            maxYear = maxYear,
            defaultYear = defaultYear,
            onDismiss = { showDialog = false },
            onConfirm = { formatted ->
                showDialog = false
                onDateSelected(formatted)
            },
        )
    }
}

/**
 * Splits a combined "Tempat, Tanggal Lahir" string into a text field for birth place
 * and a [LanteraDatePickerField] for birth date, while keeping the stored string compatible.
 */
@Composable
fun TtlSplitField(
    placeLabel: String,
    dateLabel: String,
    combinedValue: String,
    onCombinedChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placePlaceholder: String = "Banjar",
    dialogTitle: String = "Pilih Tanggal Lahir",
    defaultYear: Int = 1975,
) {
    fun splitCombined(raw: String): Pair<String, String> {
        val commaIdx = raw.indexOf(',')
        return if (commaIdx >= 0) {
            raw.substring(0, commaIdx).trim() to raw.substring(commaIdx + 1).trim()
        } else if (parseIndonesianDate(raw, DEFAULT_MIN_YEAR, DEFAULT_MAX_YEAR) != null) {
            "" to raw.trim()
        } else {
            raw.trim() to ""
        }
    }

    fun joinParts(place: String, date: String): String =
        listOf(place.trim(), date.trim()).filter { it.isNotBlank() }.joinToString(", ")

    var placeText by remember { mutableStateOf(splitCombined(combinedValue).first) }
    var dateText by remember { mutableStateOf(splitCombined(combinedValue).second) }

    LaunchedEffect(combinedValue) {
        if (combinedValue != joinParts(placeText, dateText)) {
            val (p, d) = splitCombined(combinedValue)
            placeText = p
            dateText = d
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = placeText,
            onValueChange = { raw ->
                val cleaned = raw.replace(",", "")
                placeText = cleaned
                onCombinedChange(joinParts(cleaned, dateText))
            },
            label = { Text(placeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            placeholder = { Text(placePlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
        )
        LanteraDatePickerField(
            label = dateLabel,
            value = dateText,
            onDateSelected = { selected ->
                dateText = selected
                onCombinedChange(joinParts(placeText, selected))
            },
            dialogTitle = dialogTitle,
            defaultYear = defaultYear,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Indonesian Material 3 calendar popup supporting Gregorian dates from [minYear] to [maxYear] M,
 * with a month dropdown, a quick-search/scrollable year grid, and a full 7-column calendar grid.
 */
@Composable
fun LanteraDatePickerDialog(
    initialValue: String,
    title: String = "Pilih Tanggal Lahir",
    minYear: Int = DEFAULT_MIN_YEAR,
    maxYear: Int = DEFAULT_MAX_YEAR,
    defaultYear: Int = 1995,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val today = remember(minYear, maxYear) { todayWib(minYear, maxYear) }
    val initialDate = remember(initialValue, minYear, maxYear, defaultYear) {
        parseIndonesianDate(initialValue, minYear, maxYear)
            ?: SimpleDate(defaultYear.coerceIn(minYear, maxYear), 0, 1)
    }

    var selectedDate by remember { mutableStateOf(initialDate) }
    var displayedYear by remember { mutableIntStateOf(initialDate.year) }
    var displayedMonth by remember { mutableIntStateOf(initialDate.month) }
    var showMonthMenu by remember { mutableStateOf(false) }
    var showYearPicker by remember { mutableStateOf(false) }
    var yearQuery by remember { mutableStateOf("") }

    val allYears = remember(minYear, maxYear) { (minYear..maxYear).toList() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 390.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                // Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "$title • $minYear–$maxYear M",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                    Text(
                        text = formatSimpleDate(selectedDate),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = formatDayOfWeek(selectedDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }

                // Month & Year bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    val canPrev = displayedYear > minYear || displayedMonth > 0
                    IconButton(
                        onClick = {
                            showYearPicker = false
                            if (displayedMonth == 0) {
                                displayedYear -= 1
                                displayedMonth = 11
                            } else {
                                displayedMonth -= 1
                            }
                        },
                        enabled = canPrev,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Bulan sebelumnya",
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        // Month selector dropdown
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showYearPicker = false
                                        showMonthMenu = true
                                    },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                ) {
                                    Text(
                                        text = AppConstants.MONTHS_ID.getOrElse(displayedMonth) { "" },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Icon(
                                        Icons.Outlined.ArrowDropDown,
                                        contentDescription = "Pilih bulan",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showMonthMenu,
                                onDismissRequest = { showMonthMenu = false },
                            ) {
                                AppConstants.MONTHS_ID.forEachIndexed { idx, monthName ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = monthName,
                                                fontWeight = if (idx == displayedMonth) FontWeight.Bold else FontWeight.Normal,
                                                color = if (idx == displayedMonth) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        },
                                        onClick = {
                                            displayedMonth = idx
                                            showMonthMenu = false
                                        },
                                    )
                                }
                            }
                        }

                        // Year selector toggle
                        Surface(
                            color = if (showYearPicker) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (showYearPicker) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showYearPicker = !showYearPicker
                                    yearQuery = ""
                                }
                                .testTag("date_picker_year_toggle"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = displayedYear.toString(),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (showYearPicker) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Icon(
                                    Icons.Outlined.ArrowDropDown,
                                    contentDescription = "Pilih tahun",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    val canNext = displayedYear < maxYear || displayedMonth < 11
                    IconButton(
                        onClick = {
                            showYearPicker = false
                            if (displayedMonth == 11) {
                                displayedYear += 1
                                displayedMonth = 0
                            } else {
                                displayedMonth += 1
                            }
                        },
                        enabled = canNext,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Bulan berikutnya",
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                if (showYearPicker) {
                    val filteredYears = remember(yearQuery, allYears) {
                        val q = yearQuery.trim()
                        if (q.isEmpty()) allYears else allYears.filter { it.toString().contains(q) }
                    }
                    val gridState = rememberLazyGridState()

                    LaunchedEffect(showYearPicker, filteredYears.size) {
                        if (yearQuery.isEmpty()) {
                            val idx = (displayedYear - minYear - 8).coerceAtLeast(0)
                            gridState.scrollToItem(idx)
                        }
                    }

                    fun selectYear(year: Int) {
                        val clamped = year.coerceIn(minYear, maxYear)
                        displayedYear = clamped
                        val maxDay = daysInMonth(clamped, displayedMonth)
                        selectedDate = SimpleDate(
                            year = clamped,
                            month = displayedMonth,
                            day = selectedDate.day.coerceIn(1, maxDay),
                        )
                        showYearPicker = false
                        yearQuery = ""
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = yearQuery,
                            onValueChange = { raw -> yearQuery = raw.filter { it.isDigit() }.take(4) },
                            label = { Text("Cari / ketik tahun ($minYear–$maxYear)") },
                            placeholder = { Text("Contoh: 1995") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    val typed = yearQuery.toIntOrNull()
                                    if (typed != null && typed in minYear..maxYear) {
                                        selectYear(typed)
                                    }
                                },
                            ),
                            trailingIcon = if (yearQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { yearQuery = "" }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Hapus pencarian tahun")
                                    }
                                }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("date_picker_year_search"),
                        )

                        if (filteredYears.isEmpty()) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp),
                            ) {
                                Text(
                                    text = "Masukkan tahun antara $minYear sampai $maxYear.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(4),
                                state = gridState,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(228.dp),
                            ) {
                                items(filteredYears, key = { it }) { year ->
                                    val isCurrent = year == displayedYear
                                    Surface(
                                        color = if (isCurrent) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { selectYear(year) },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = year.toString(),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (isCurrent) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Calendar Grid
                    val totalDays = remember(displayedYear, displayedMonth) {
                        daysInMonth(displayedYear, displayedMonth)
                    }
                    val firstDayOffset = remember(displayedYear, displayedMonth) {
                        val cal = GregorianCalendar(displayedYear, displayedMonth, 1)
                        (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
                    }
                    val weekCount = ((firstDayOffset + totalDays) + 6) / 7

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        // Weekday labels
                        Row(modifier = Modifier.fillMaxWidth()) {
                            DAY_HEADERS_ID.forEachIndexed { idx, label ->
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (idx == 0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        for (week in 0 until weekCount) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (dow in 0..6) {
                                    val dayNum = week * 7 + dow - firstDayOffset + 1
                                    if (dayNum in 1..totalDays) {
                                        val isSelected = selectedDate.year == displayedYear &&
                                            selectedDate.month == displayedMonth &&
                                            selectedDate.day == dayNum
                                        val isToday = today.year == displayedYear &&
                                            today.month == displayedMonth &&
                                            today.day == dayNum
                                        val isSunday = dow == 0

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .clickable(
                                                    role = Role.Button,
                                                    onClickLabel = "$dayNum ${AppConstants.MONTHS_ID[displayedMonth]} $displayedYear",
                                                ) {
                                                    selectedDate = SimpleDate(displayedYear, displayedMonth, dayNum)
                                                },
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.surface
                                                        },
                                                    )
                                                    .then(
                                                        if (isToday && !isSelected) {
                                                            Modifier.border(
                                                                1.5.dp,
                                                                MaterialTheme.colorScheme.primary,
                                                                CircleShape,
                                                            )
                                                        } else {
                                                            Modifier
                                                        },
                                                    ),
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                                    ),
                                                    color = when {
                                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                                        isToday -> MaterialTheme.colorScheme.primary
                                                        isSunday -> MaterialTheme.colorScheme.error
                                                        else -> MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Footer actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    TextButton(
                        onClick = {
                            selectedDate = today
                            displayedYear = today.year
                            displayedMonth = today.month
                            showYearPicker = false
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Hari Ini")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Batal")
                        }
                        Button(
                            onClick = { onConfirm(formatSimpleDate(selectedDate)) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("date_picker_confirm"),
                        ) {
                            Spacer(Modifier.width(4.dp))
                            Text("Pilih")
                            Spacer(Modifier.width(4.dp))
                        }
                    }
                }
            }
        }
    }
}
