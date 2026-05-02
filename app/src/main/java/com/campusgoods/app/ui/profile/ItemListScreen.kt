package com.campusgoods.app.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
fun MyPublishedItemsScreen(
    onItemClick: (Item) -> Unit,
    onBack: () -> Unit,
    vm: ProfileViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    LaunchedEffect(Unit) { vm.load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("我发布的") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.myItems.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("还没有发布商品", color = MaterialTheme.colorScheme.outline)
            }
            else -> WaterfallGrid(
                items = state.myItems,
                onItemClick = onItemClick,
                onLoadMore = {},
                modifier = Modifier.padding(padding).fillMaxSize()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyBoughtItemsScreen(
    onItemClick: (Item) -> Unit,
    onBack: () -> Unit,
    vm: ProfileViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    LaunchedEffect(Unit) { vm.load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("我买到的") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.boughtItems.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("还没有购买记录", color = MaterialTheme.colorScheme.outline)
            }
            else -> WaterfallGrid(
                items = state.boughtItems,
                onItemClick = onItemClick,
                onLoadMore = {},
                modifier = Modifier.padding(padding).fillMaxSize()
            )
        }
    }
}
