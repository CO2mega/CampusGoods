package com.campusgoods.app.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.ui.components.WaterfallGrid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onItemClick: (Item) -> Unit,
    vm: SearchViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val displayItems = remember(state.fastResults, state.refinedResults) {
        if (state.refinedResults.isNotEmpty()) state.refinedResults else state.fastResults
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        SearchBar(
            query = state.query,
            onQueryChange = vm::onQueryChange,
            onSearch = vm::search,
            active = false,
            onActiveChange = {},
            placeholder = { Text("搜索商品") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {}

        // Recent searches
        if (state.query.isEmpty() && state.recentSearches.isNotEmpty()) {
            Text(
                "最近搜索",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.recentSearches) { keyword ->
                    SuggestionChip(
                        onClick = { vm.search(keyword) },
                        label = { Text(keyword) }
                    )
                }
            }
        }

        // Status indicator
        if (state.isSearching || state.isRefining) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (state.isSearching) "搜索中..." else "精准匹配中...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }

        if (displayItems.isEmpty() && !state.isSearching && state.query.isNotEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("没有找到相关商品", color = MaterialTheme.colorScheme.outline)
            }
        } else {
            WaterfallGrid(
                items = displayItems,
                onItemClick = onItemClick,
                onLoadMore = vm::loadMore,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
