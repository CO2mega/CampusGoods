package com.campusgoods.app.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.campusgoods.app.data.model.Item
import com.campusgoods.app.ui.components.ItemCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onItemClick: (Item) -> Unit,
    onPublishClick: () -> Unit,
    onMyItemsClick: () -> Unit,
    onBoughtItemsClick: () -> Unit,
    onSignedOut: () -> Unit,
    vm: ProfileViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()

    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(state.isSignedOut) { if (state.isSignedOut) onSignedOut() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("我的") },
                actions = {
                    IconButton(onClick = { vm.signOut() }) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "退出登录")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // Profile header
            state.profile?.let { profile ->
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(56.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                profile.nickname.take(1),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.nickname, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${state.myItems.size} 件在售",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                // Wallet balance
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("账户余额", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "¥${String.format("%.2f", profile.balance)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(onClick = { vm.showRechargeDialog() }) { Text("充值") }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Divider()

            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                // 我发布的 section
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onMyItemsClick) { Text("我发布的", style = MaterialTheme.typography.titleSmall) }
                    TextButton(onClick = onPublishClick) { Text("+ 发布新商品") }
                }
                if (state.myItems.isEmpty() && !state.isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        Text("还没有发布商品", color = MaterialTheme.colorScheme.outline)
                    }
                } else {
                    val preview = state.myItems.take(2)
                    androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 600.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalItemSpacing = 8.dp,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        items(preview, key = { it.id }) { item ->
                            ItemCard(item = item, onClick = { onItemClick(item) })
                        }
                    }
                }

                Divider()

                // 我买到的 section
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBoughtItemsClick) { Text("我买到的", style = MaterialTheme.typography.titleSmall) }
                }
                if (state.boughtItems.isEmpty() && !state.isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        Text("还没有购买记录", color = MaterialTheme.colorScheme.outline)
                    }
                } else {
                    val preview = state.boughtItems.take(2)
                    androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 600.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalItemSpacing = 8.dp,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        items(preview, key = { it.id }) { item ->
                            ItemCard(item = item, onClick = { onItemClick(item) })
                        }
                    }
                }
            }
        }
    }

    if (state.showRechargeDialog) {
        var amount by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { vm.dismissRechargeDialog() },
            title = { Text("充值") },
            text = {
                Column {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) amount = it },
                        label = { Text("金额 (¥)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.rechargeError?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.recharge(amount) }) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissRechargeDialog() }) { Text("取消") }
            }
        )
    }
}
