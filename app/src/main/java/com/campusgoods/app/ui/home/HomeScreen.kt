package com.campusgoods.app.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.ui.components.WaterfallGrid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onItemClick: (Item) -> Unit,
    vm: HomeViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("校园好物") })
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                state.error != null -> {
                    Column(modifier = Modifier.align(Alignment.Center)) {
                        Text(state.error ?: "加载失败")
                        Button(onClick = { vm.loadRecommendations() }) { Text("重试") }
                    }
                }
                else -> WaterfallGrid(
                    items = state.items,
                    onItemClick = onItemClick,
                    onLoadMore = { vm.loadMore() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
