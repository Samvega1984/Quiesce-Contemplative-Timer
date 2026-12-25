package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.PersonalQuote
import com.example.data.quotes.QuoteResolver
import com.example.data.quotes.QuoteResolver.toSanctuaryQuote
import com.example.data.quotes.QuoteSourceMode
import com.example.data.quotes.QuoteTradition
import com.example.data.quotes.SanctuaryQuote
import com.example.ui.StillnessUiState
import com.example.ui.theme.AppIcons
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.LocalHighVisibilityMode

private enum class SanctuaryTab { BROWSE, FAVORITES, PERSONAL }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuoteSanctuaryScreen(
    uiState: StillnessUiState,
    onNavigateBack: () -> Unit,
    onToggleFavorite: (SanctuaryQuote) -> Unit,
    onTogglePin: (SanctuaryQuote) -> Unit,
    onClearPin: () -> Unit,
    onSetSourceMode: (QuoteSourceMode) -> Unit,
    onSavePersonalQuote: (Long?, String, String, Boolean) -> Unit,
    onDeletePersonalQuote: (Long) -> Unit,
    onClearStatusMessage: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val prefs = uiState.preferences
    var selectedTab by rememberSaveable { mutableStateOf(SanctuaryTab.BROWSE) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedTraditionFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var showComposerDialog by remember { mutableStateOf(false) }
    var editingPersonalQuote by remember { mutableStateOf<PersonalQuote?>(null) }
    var pendingDeleteQuote by remember { mutableStateOf<PersonalQuote?>(null) }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    val pinnedQuote = remember(prefs.pinnedQuoteKey, uiState.personalQuotes) {
        QuoteResolver.findByKey(prefs.pinnedQuoteKey, uiState.personalQuotes)
    }

    val favoritesList = remember(prefs.favoriteBuiltInQuoteKeys, uiState.personalQuotes) {
        QuoteResolver.allFavorites(prefs.favoriteBuiltInQuoteKeys, uiState.personalQuotes)
    }

    val filteredBuiltIn = remember(searchQuery, selectedTraditionFilter) {
        val q = searchQuery.trim().lowercase()
        QuoteResolver.allBuiltInQuotes.filter { quote ->
            val matchesTradition = selectedTraditionFilter == null ||
                quote.tradition?.id == selectedTraditionFilter
            val matchesQuery = q.isEmpty() ||
                quote.text.lowercase().contains(q) ||
                quote.source.lowercase().contains(q) ||
                quote.traditionLabel.lowercase().contains(q)
            matchesTradition && matchesQuery
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Quote Sanctuary",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sanctuary_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            editingPersonalQuote = null
                            showComposerDialog = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sanctuary_add_personal_action"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add personal quote",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Rotation Source & Pinned Status card
                item(key = "sanctuary_rotation_card") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "TIMER & WIDGET STREAM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.semantics { heading() },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = prefs.quoteSourceMode.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                QuoteSourceMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = prefs.quoteSourceMode == mode,
                                        onClick = { onSetSourceMode(mode) },
                                        label = { Text(mode.displayName, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        modifier = Modifier.testTag("quote_source_${mode.id}"),
                                    )
                                }
                            }

                            if (pinnedQuote != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.PushPin,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Pinned: “${pinnedQuote.text}”",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                            )
                                        }
                                        TextButton(
                                            onClick = onClearPin,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("sanctuary_unpin_banner_button"),
                                        ) {
                                            Text("Unpin")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Segmented tab row: Browse | Favorites | Personal
                item(key = "sanctuary_tabs") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedTab == SanctuaryTab.BROWSE,
                            onClick = { selectedTab = SanctuaryTab.BROWSE },
                            label = { Text("Browse") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("sanctuary_tab_browse"),
                        )
                        FilterChip(
                            selected = selectedTab == SanctuaryTab.FAVORITES,
                            onClick = { selectedTab = SanctuaryTab.FAVORITES },
                            label = {
                                Text(
                                    if (favoritesList.isNotEmpty()) "Favorites (${favoritesList.size})" else "Favorites"
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("sanctuary_tab_favorites"),
                        )
                        FilterChip(
                            selected = selectedTab == SanctuaryTab.PERSONAL,
                            onClick = { selectedTab = SanctuaryTab.PERSONAL },
                            label = {
                                Text(
                                    if (uiState.personalQuotes.isNotEmpty()) "Personal (${uiState.personalQuotes.size})" else "Personal"
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("sanctuary_tab_personal"),
                        )
                    }
                }

                when (selectedTab) {
                    SanctuaryTab.BROWSE -> {
                        item(key = "browse_search_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search teachings, authors, or traditions...") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    trailingIcon = if (searchQuery.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Clear search",
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sanctuary_search_input"),
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FilterChip(
                                        selected = selectedTraditionFilter == null,
                                        onClick = { selectedTraditionFilter = null },
                                        label = { Text("All Traditions", style = MaterialTheme.typography.labelSmall) },
                                    )
                                    QuoteTradition.selectableTraditions.forEach { tradition ->
                                        FilterChip(
                                            selected = selectedTraditionFilter == tradition.id,
                                            onClick = {
                                                selectedTraditionFilter = if (selectedTraditionFilter == tradition.id) {
                                                    null
                                                } else {
                                                    tradition.id
                                                }
                                            },
                                            label = { Text(tradition.shortName, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredBuiltIn.isEmpty()) {
                            item {
                                EmptySanctuaryCard("No teachings match your search.")
                            }
                        } else {
                            items(filteredBuiltIn, key = { it.key }) { quote ->
                                val isFav = quote.key in prefs.favoriteBuiltInQuoteKeys
                                val isPinned = prefs.pinnedQuoteKey == quote.key
                                SanctuaryQuoteCard(
                                    quote = quote,
                                    isFavorite = isFav,
                                    isPinned = isPinned,
                                    onToggleFavorite = { onToggleFavorite(quote) },
                                    onTogglePin = { onTogglePin(quote) },
                                )
                            }
                        }
                    }

                    SanctuaryTab.FAVORITES -> {
                        if (favoritesList.isEmpty()) {
                            item {
                                EmptySanctuaryCard(
                                    "Bookmark teachings from Browse or long-press any quote on the Timer screen to gather your favorites here."
                                )
                            }
                        } else {
                            items(favoritesList, key = { it.key }) { quote ->
                                SanctuaryQuoteCard(
                                    quote = quote,
                                    isFavorite = true,
                                    isPinned = prefs.pinnedQuoteKey == quote.key,
                                    onToggleFavorite = { onToggleFavorite(quote) },
                                    onTogglePin = { onTogglePin(quote) },
                                )
                            }
                        }
                    }

                    SanctuaryTab.PERSONAL -> {
                        item(key = "add_personal_cta") {
                            OutlinedButton(
                                onClick = {
                                    editingPersonalQuote = null
                                    showComposerDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("sanctuary_add_personal_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Personal Quote or Mantra")
                            }
                        }

                        if (uiState.personalQuotes.isEmpty()) {
                            item {
                                EmptySanctuaryCard(
                                    "Keep your own contemplations, vows, prayers, or favorite lines private and offline on your device."
                                )
                            }
                        } else {
                            items(uiState.personalQuotes, key = { it.id }) { pq ->
                                val sq = pq.toSanctuaryQuote()
                                SanctuaryQuoteCard(
                                    quote = sq,
                                    isFavorite = pq.isFavorite,
                                    isPinned = prefs.pinnedQuoteKey == sq.key,
                                    onToggleFavorite = { onToggleFavorite(sq) },
                                    onTogglePin = { onTogglePin(sq) },
                                    onEditPersonal = {
                                        editingPersonalQuote = pq
                                        showComposerDialog = true
                                    },
                                    onDeletePersonal = { pendingDeleteQuote = pq },
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }

    if (showComposerDialog) {
        PersonalQuoteComposerDialog(
            existing = editingPersonalQuote,
            onSave = { text, source, isFavorite ->
                onSavePersonalQuote(editingPersonalQuote?.id, text, source, isFavorite)
                showComposerDialog = false
                editingPersonalQuote = null
            },
            onDismiss = {
                showComposerDialog = false
                editingPersonalQuote = null
            },
        )
    }

    pendingDeleteQuote?.let { quoteToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteQuote = null },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Delete Personal Quote?") },
            text = {
                Text(
                    text = "Remove “${quoteToDelete.text.take(80)}${if (quoteToDelete.text.length > 80) "…" else ""}” from your sanctuary?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePersonalQuote(quoteToDelete.id)
                        pendingDeleteQuote = null
                    },
                    modifier = Modifier.testTag("confirm_delete_personal_quote_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteQuote = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SanctuaryQuoteCard(
    quote: SanctuaryQuote,
    isFavorite: Boolean,
    isPinned: Boolean,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onEditPersonal: (() -> Unit)? = null,
    onDeletePersonal: (() -> Unit)? = null,
) {
    val highVis = LocalHighVisibilityMode.current
    val fontScale = LocalDensity.current.fontScale
    val cleanSans = highVis || fontScale >= 1.3f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isPinned) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 8.dp)) {
            Text(
                text = "“${quote.text}”",
                style = if (cleanSans) {
                    MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                    )
                } else {
                    MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = CormorantFontFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                    )
                },
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "— ${quote.source}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (isPinned) "${quote.traditionLabel} · Pinned" else quote.traditionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) AppIcons.Bookmark else AppIcons.BookmarkBorder,
                            contentDescription = stringResource(
                                if (isFavorite) R.string.cd_remove_bookmark_quote else R.string.cd_bookmark_quote
                            ),
                            tint = if (isFavorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = AppIcons.PushPin,
                            contentDescription = stringResource(
                                if (isPinned) R.string.cd_unpin_quote else R.string.cd_pin_quote
                            ),
                            tint = if (isPinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (onEditPersonal != null) {
                        IconButton(
                            onClick = onEditPersonal,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit personal quote",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (onDeletePersonal != null) {
                        IconButton(
                            onClick = onDeletePersonal,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete personal quote",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySanctuaryCard(message: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp),
        )
    }
}

@Composable
private fun PersonalQuoteComposerDialog(
    existing: PersonalQuote?,
    onSave: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var textDraft by remember(existing?.id) { mutableStateOf(existing?.text.orEmpty()) }
    var sourceDraft by remember(existing?.id) { mutableStateOf(existing?.source.orEmpty()) }
    var favoriteDraft by remember(existing?.id) { mutableStateOf(existing?.isFavorite ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = {
            Text(if (existing == null) "Personal Contemplation" else "Edit Personal Quote")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { textDraft = it.take(280) },
                    label = { Text("Quote, prayer, or mantra") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_quote_text_input"),
                )
                OutlinedTextField(
                    value = sourceDraft,
                    onValueChange = { sourceDraft = it.take(80) },
                    label = { Text("Attribution (optional)") },
                    placeholder = { Text("e.g., Personal, Rilke, Morning Vow") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("personal_quote_source_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Include in Favorites",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = favoriteDraft,
                        onCheckedChange = { favoriteDraft = it },
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(textDraft, sourceDraft, favoriteDraft) },
                enabled = textDraft.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_personal_quote_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
