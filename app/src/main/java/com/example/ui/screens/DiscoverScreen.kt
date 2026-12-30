package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DirectoryCatalog
import com.example.data.model.SearchFilters
import com.example.data.model.SearchHistoryEntry
import com.example.data.model.SortOption
import com.example.data.model.TelegramGroup
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryBanner
import com.example.ui.components.GroupCard
import com.example.ui.components.RecommendedGroupCard

@Composable
fun DiscoverScreen(
    approvedState: UiState<List<TelegramGroup>>,
    filteredGroups: List<TelegramGroup>,
    recommendedGroups: List<TelegramGroup>,
    recentHistory: List<SearchHistoryEntry>,
    favoriteIds: Set<String>,
    filters: SearchFilters,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onCategoryChange: (String) -> Unit,
    onCountryChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onApplyHistory: (SearchHistoryEntry) -> Unit,
    onResetFilters: () -> Unit,
    onOpenFiltersSheet: () -> Unit,
    onGroupClick: (TelegramGroup) -> Unit,
    onOpenTelegram: (TelegramGroup) -> Unit,
    onToggleFavorite: (TelegramGroup) -> Unit,
    onShare: (TelegramGroup) -> Unit,
    onNavigateToPublish: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_banner_1798598091751)
    } else {
        null
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useTwoColumns = maxWidth >= 700.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Banner
            item(key = "hero") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .clip(RoundedCornerShape(26.dp)),
                ) {
                    AsyncImage(
                        model = R.drawable.img_hero_banner_1798598091751,
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE8040C1B),
                                        Color(0xA6040C1B),
                                        Color(0x22040C1B),
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x3300D4FF),
                            border = BorderStroke(1.dp, Color(0x8800D4FF)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = Color(0xFF7BE8FF),
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.discover_hero_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCCF6FF),
                                )
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth(0.84f)) {
                            Text(
                                text = stringResource(R.string.discover_hero_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.discover_hero_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6E4FF),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Smart Search Bar + Advanced Filter Button
            item(key = "search") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedTextField(
                        value = filters.query,
                        onValueChange = onQueryChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.discover_search_hint),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (filters.query.isNotEmpty()) {
                                IconButton(
                                    onClick = { onQueryChange("") },
                                    modifier = Modifier.testTag("clear_search_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                onSearchSubmit()
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("search_input"),
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (filters.activeFilterCount > 0) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (filters.activeFilterCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                    ) {
                        IconButton(
                            onClick = onOpenFiltersSheet,
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("open_filters_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (filters.activeFilterCount > 0) {
                                        Badge {
                                            Text(filters.activeFilterCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = stringResource(R.string.cd_open_filters),
                                    tint = if (filters.activeFilterCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Recent Search Suggestions Strip
            item(key = "history_strip") {
                AnimatedVisibility(visible = recentHistory.isNotEmpty() && filters.query.isBlank()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            items = recentHistory.filter { it.query.isNotBlank() }.distinctBy { it.query.lowercase() }.take(5),
                            key = { "h_${it.id}" },
                        ) { entry ->
                            FilterChip(
                                selected = false,
                                onClick = { onApplyHistory(entry) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(entry.query, maxLines = 1) },
                            )
                        }
                    }
                }
            }

            // Category Pills
            item(key = "categories") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "cat_all") {
                        FilterChip(
                            selected = filters.category == DirectoryCatalog.ALL,
                            onClick = { onCategoryChange(DirectoryCatalog.ALL) },
                            label = { Text("Todas") },
                            modifier = Modifier.testTag("category_chip_all"),
                        )
                    }
                    items(DirectoryCatalog.categories, key = { "cat_${it.id}" }) { cat ->
                        FilterChip(
                            selected = filters.category == cat.id,
                            onClick = { onCategoryChange(cat.id) },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(cat.shortLabel) },
                            modifier = Modifier.testTag("category_chip_${cat.id}"),
                        )
                    }
                }
            }

            // Featured Countries Quick Strip
            item(key = "countries") {
                val quickCountries = DirectoryCatalog.countries.take(9)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "c_all") {
                        FilterChip(
                            selected = filters.country == DirectoryCatalog.ALL,
                            onClick = { onCountryChange(DirectoryCatalog.ALL) },
                            label = { Text("Todos los países") },
                        )
                    }
                    items(quickCountries, key = { "c_${it.code}" }) { c ->
                        FilterChip(
                            selected = filters.country == c.code,
                            onClick = { onCountryChange(c.code) },
                            label = { Text("${c.badge} · ${c.name}") },
                        )
                    }
                }
            }

            // Recommended Carousel
            if (recommendedGroups.isNotEmpty() && filters.query.isBlank() && filters.activeFilterCount == 0) {
                item(key = "recommended_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.discover_recommended),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recommendedGroups, key = { "rec_${it.id}" }) { group ->
                                RecommendedGroupCard(
                                    group = group,
                                    onClick = { onGroupClick(group) },
                                )
                            }
                        }
                    }
                }
            }

            // Directory Header + Sort Controls
            item(key = "dir_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${stringResource(R.string.discover_directory_title)} (${filteredGroups.size})",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (filters.activeFilterCount > 0 || filters.query.isNotBlank()) {
                            TextButton(onClick = onResetFilters) {
                                Text("Limpiar filtros")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SortOption.entries.forEach { option ->
                            FilterChip(
                                selected = filters.sortBy == option,
                                onClick = { onSortChange(option) },
                                label = { Text(option.label) },
                            )
                        }
                    }
                }
            }

            // State Content
            when (approvedState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "error") {
                        ErrorRetryBanner(message = approvedState.message)
                    }
                }

                is UiState.Success -> {
                    if (filteredGroups.isEmpty()) {
                        item(key = "empty") {
                            EmptyStateCard(
                                icon = Icons.Rounded.Public,
                                title = stringResource(R.string.discover_empty_title),
                                description = stringResource(R.string.discover_empty_desc),
                                primaryActionLabel = "Publicar un grupo real",
                                onPrimaryAction = onNavigateToPublish,
                                secondaryActionLabel = if (filters.activeFilterCount > 0 || filters.query.isNotBlank()) {
                                    "Mostrar todos"
                                } else null,
                                onSecondaryAction = if (filters.activeFilterCount > 0 || filters.query.isNotBlank()) {
                                    onResetFilters
                                } else null,
                            )
                        }
                    } else if (useTwoColumns) {
                        val rows = filteredGroups.chunked(2)
                        items(rows, key = { pair -> "row_${pair.joinToString("_") { it.id }}" }) { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEach { group ->
                                    GroupCard(
                                        group = group,
                                        isFavorite = group.id in favoriteIds,
                                        onCardClick = { onGroupClick(group) },
                                        onOpenTelegram = { onOpenTelegram(group) },
                                        onToggleFavorite = { onToggleFavorite(group) },
                                        onShare = { onShare(group) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(filteredGroups, key = { it.id }) { group ->
                            GroupCard(
                                group = group,
                                isFavorite = group.id in favoriteIds,
                                onCardClick = { onGroupClick(group) },
                                onOpenTelegram = { onOpenTelegram(group) },
                                onToggleFavorite = { onToggleFavorite(group) },
                                onShare = { onShare(group) },
                            )
                        }
                    }
                }
            }
        }
    }
}
