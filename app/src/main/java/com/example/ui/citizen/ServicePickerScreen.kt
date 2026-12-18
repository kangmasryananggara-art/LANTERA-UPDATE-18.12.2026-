package com.example.ui.citizen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppConstants
import com.example.data.model.ServiceCategory
import com.example.data.model.ServiceDefinition
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.serviceIconFor
import com.example.ui.theme.LanteraTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicePickerScreen(
    onSelectService: (ServiceDefinition, String) -> Unit,
    onBack: () -> Unit,
    isFrontOfficeMode: Boolean = false,
) {
    BackHandler(onBack = onBack)

    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf(ServiceCategory.ALL.name) }
    val selectedCategory = ServiceCategory.entries.firstOrNull { it.name == selectedCategoryName }
        ?: ServiceCategory.ALL

    val filteredServices = remember(query, selectedCategory) {
        AppConstants.SERVICES.filter { svc ->
            val catOk = selectedCategory == ServiceCategory.ALL || svc.category == selectedCategory
            val q = query.trim()
            val qOk = q.isEmpty() ||
                svc.code.contains(q, true) ||
                svc.title.contains(q, true) ||
                svc.shortTitle.contains(q, true) ||
                svc.description.contains(q, true)
            catOk && qOk
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Ajukan Layanan", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (isFrontOfficeMode) {
                                "Pengajuan atas nama pemohon • diteruskan ke Supervisor"
                            } else {
                                "Pilih jenis surat yang ingin diajukan"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("service_picker_back")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .padding(top = 8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari surat (Domisili, SKU, SKTM, Kematian...)") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("service_search_input"),
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(ServiceCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategoryName = cat.name },
                            label = { Text(cat.label) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            if (filteredServices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(16.dp),
                ) {
                    EmptyStateCard(
                        title = "Layanan tidak ditemukan",
                        subtitle = "Coba kata kunci lain atau ubah kategori pencarian.",
                        actionLabel = "Reset Pencarian",
                        onAction = {
                            query = ""
                            selectedCategoryName = ServiceCategory.ALL.name
                        },
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 158.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                ) {
                    items(filteredServices, key = { it.code }) { svc ->
                        ServicePickerSquareCard(
                            service = svc,
                            onClick = {
                                val defaultSub = if (svc.code == "F.13") "Lembaga" else ""
                                onSelectService(svc, defaultSub)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServicePickerSquareCard(
    service: ServiceDefinition,
    onClick: () -> Unit,
) {
    val ext = LanteraTheme.extended
    val cs = MaterialTheme.colorScheme
    val (accentFg, accentBg) = when (service.category) {
        ServiceCategory.DOMISILI -> cs.primary to cs.primaryContainer
        ServiceCategory.KEPENDUDUKAN -> cs.tertiary to cs.tertiaryContainer
        ServiceCategory.EKONOMI -> ext.processing to ext.processingContainer
        ServiceCategory.SOSIAL -> ext.approved to ext.approvedContainer
        ServiceCategory.ALL -> cs.primary to cs.primaryContainer
    }

    Surface(
        color = cs.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, cs.outlineVariant),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("service_card_${service.code.replace(".", "_")}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = accentBg.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = serviceIconFor(service.code),
                            contentDescription = null,
                            tint = accentFg,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                Surface(
                    color = accentBg,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = service.code,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = service.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = service.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
