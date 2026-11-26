package com.example.vovoguard.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.vovoguard.ui.viewmodel.HomeViewModel

@Composable
fun BlockedListScreen(viewModel: HomeViewModel, onBack: () -> Unit) {
    val blockedNumbers by viewModel.blockedNumbers.collectAsState(emptyList())

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← Voltar", style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                text = "Números bloqueados",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        HorizontalDivider()

        if (blockedNumbers.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nenhum número bloqueado ainda.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(blockedNumbers, key = { it.phoneNumber }) { blocked ->
                    BlockedNumberCard(
                        number = blocked.phoneNumber,
                        reason = blocked.reason,
                        onUnblock = { viewModel.unblock(blocked) }
                    )
                }
            }
        }
    }
}
