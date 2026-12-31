package com.bookorbit.feature.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.feature.authors.AuthorsScreen
import com.bookorbit.feature.collections.CollectionsScreen
import com.bookorbit.feature.library.LibrariesScreen
import com.bookorbit.feature.scopes.SmartScopesScreen
import com.bookorbit.feature.series.SeriesScreen
import com.bookorbit.ui.components.DiscButton

private val SECTIONS: List<Pair<Int, ImageVector>> = listOf(
    R.string.lib_chip_books to Icons.AutoMirrored.Outlined.LibraryBooks,
    R.string.lib_chip_series to Icons.Outlined.CollectionsBookmark,
    R.string.lib_chip_authors to Icons.Outlined.People,
    R.string.lib_chip_collections to Icons.Outlined.Inventory2,
    R.string.lib_chip_scopes to Icons.Outlined.Tune,
)

/** The Library tab: one place for every way to browse the collection, switched from its title. */
@Composable
fun LibraryHubScreen(
    onSearch: () -> Unit,
    showsStatusBar: Boolean,
    onBookClick: (Int) -> Unit,
    onAuthorClick: (id: Int, name: String) -> Unit,
    onSeriesClick: (id: Int, name: String) -> Unit,
) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Box((if (showsStatusBar) Modifier.statusBarsPadding() else Modifier).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Box(Modifier.align(Alignment.Center)) {
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClickLabel = stringResource(R.string.lib_browse_by)) { open = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(SECTIONS[section].second, contentDescription = null)
                    Text(
                        stringResource(SECTIONS[section].first),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    SECTIONS.forEachIndexed { index, (label, icon) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label), style = MaterialTheme.typography.bodyLarge) },
                            leadingIcon = { Icon(icon, contentDescription = null) },
                            trailingIcon = { if (index == section) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.selected)) },
                            onClick = {
                                section = index
                                open = false
                            },
                        )
                    }
                }
            }
            DiscButton(Icons.Outlined.Search, stringResource(R.string.search), onSearch, Modifier.align(Alignment.CenterEnd))
        }
        Box(Modifier.weight(1f).fillMaxSize()) {
            when (section) {
                0 -> LibrariesScreen(onBookClick = onBookClick)
                1 -> SeriesScreen(onSeriesClick = onSeriesClick)
                2 -> AuthorsScreen(onAuthorClick = onAuthorClick)
                3 -> CollectionsScreen(onBookClick = onBookClick)
                else -> SmartScopesScreen(onBookClick = onBookClick)
            }
        }
    }
}
