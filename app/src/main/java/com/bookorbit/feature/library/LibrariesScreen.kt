package com.bookorbit.feature.library

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.bookorbit.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import com.bookorbit.core.settings.GridStyle
import com.bookorbit.feature.library.filters.SORT_OPTIONS
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import com.bookorbit.feature.library.filters.countActiveFilters
import com.bookorbit.ui.components.BookGrid

@Composable
fun LibrariesScreen(
    onBookClick: (Int) -> Unit,
    vm: LibrariesViewModel = hiltViewModel(),
) {
    val libraries by vm.libraries.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val selectedId by vm.selectedId.collectAsStateWithLifecycle()
    val filters by vm.filters.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val gridStyle by vm.gridStyle.collectAsStateWithLifecycle()
    val books = vm.books.collectAsLazyPagingItems()

    val selected = libraries.firstOrNull { it.id == selectedId }
    var pickerOpen by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }
    val activeFilterCount = countActiveFilters(filters)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(enabled = libraries.size > 1, onClickLabel = stringResource(R.string.choose_library)) { pickerOpen = true },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selected?.name ?: stringResource(R.string.lib_default_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (libraries.size > 1) Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                selected?.bookCount?.let { count ->
                    Text(
                        "  ·  " + pluralStringResource(R.plurals.lib_book_count, count, count),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                DropdownMenu(expanded = pickerOpen, onDismissRequest = { pickerOpen = false }) {
                    libraries.forEach { lib ->
                        DropdownMenuItem(
                            text = { Text(lib.name) },
                            onClick = {
                                vm.selectLibrary(lib.id)
                                pickerOpen = false
                            },
                        )
                    }
                }
            }
            TextButton(onClick = { sheetOpen = true }, enabled = selectedId != null) {
                BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                    Icon(Icons.Filled.SwapVert, contentDescription = stringResource(R.string.filter_and_sort))
                }
                val label = SORT_OPTIONS.firstOrNull { it.first == sort.field }?.second ?: R.string.sort_title
                Text(stringResource(label), fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 6.dp))
            }
            ViewOptions(gridStyle, vm::setGridStyle)
        }

        when (status) {
            LibrariesViewModel.Status.ERROR -> Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.couldn_t_load_your_libraries), color = MaterialTheme.colorScheme.error)
                Text(
                    stringResource(R.string.check_your_connection_books_you),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Button(onClick = vm::loadLibraries, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.retry)) }
            }
            LibrariesViewModel.Status.EMPTY -> Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.you_don_t_have_access),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> BookGrid(
                items = books,
                onBookClick = onBookClick,
                emptyText = stringResource(R.string.no_books_in_this_library),
                style = gridStyle,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (sheetOpen) {
        FilterSortSheet(
            initialFilters = filters,
            initialSort = sort,
            searchCatalog = { kind, q -> vm.searchCatalog(kind, q) },
            onApply = { f, s ->
                vm.applyFilters(f, s)
                sheetOpen = false
            },
            onDismiss = { sheetOpen = false },
        )
    }
}

/** Grid or list, how many across, and what is written under each cover. */
@Composable
private fun ViewOptions(style: GridStyle, onChange: (GridStyle) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreHoriz, contentDescription = stringResource(R.string.lib_view_options)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Option(R.string.lib_view_grid, !style.list) { onChange(style.copy(list = false)) }
            Option(R.string.lib_view_list, style.list) { onChange(style.copy(list = true)) }
            if (!style.list) {
                HorizontalDivider()
                Option(R.string.lib_two_columns, style.columns == 2) { onChange(style.copy(columns = 2)) }
                Option(R.string.lib_three_columns, style.columns != 2) { onChange(style.copy(columns = 3)) }
                HorizontalDivider()
                Option(R.string.lib_show_titles, style.showTitles) { onChange(style.copy(showTitles = !style.showTitles)) }
                Option(R.string.lib_show_authors, style.showAuthors) { onChange(style.copy(showAuthors = !style.showAuthors)) }
            }
        }
    }
}

@Composable
private fun Option(label: Int, on: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label), style = MaterialTheme.typography.bodyLarge) },
        leadingIcon = { if (on) Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.selected)) },
        onClick = onClick,
    )
}
