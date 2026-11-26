package com.example.vovoguard.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.vovoguard.ui.theme.*
import com.example.vovoguard.ui.viewmodel.HomeViewModel

@Composable
fun HomeScreen(viewModel: HomeViewModel, onNavigateToBlockedList: () -> Unit = {}) {
    val blockedThisMonth by viewModel.blockedThisMonth.collectAsState(0)
    val recentBlocked by viewModel.blockedNumbers.collectAsState(emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Status do app: Sua avó está protegida"
                },
            colors = CardDefaults.cardColors(
                containerColor = ProtectedGreenLight
            )
        ) {
            Column(
                modifier = Modifier
                    .padding(32.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text =  "✓",
                    style = MaterialTheme.typography.displayLarge,
                    color = ProtectedGreen
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Vovó está\nprotegida",
                    style = MaterialTheme.typography.displayLarge,
                    color = ProtectedGreen,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bloqueadas este mês",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = blockedThisMonth.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ProtectedGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Números bloqueados",
                style = MaterialTheme.typography.headlineMedium
            )
            TextButton(onClick = onNavigateToBlockedList) {
                Text("Ver todos", style = MaterialTheme.typography.bodyLarge)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(recentBlocked) { blocked ->
                BlockedNumberCard(
                    number = blocked.phoneNumber,
                    reason = blocked.reason,
                    onUnblock = { viewModel.unblock(blocked) }
                )
            }
        }
    }
}

@Composable
fun BlockedNumberCard(
    number: String,
    reason: String,
    onUnblock: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = number,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = if (reason == "AUTO") "Bloqueado automaticamente"
                            else "Bloqueado manualmente",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            TextButton(onClick = onUnblock) {
                Text("Desbloquear")
            }
        }
    }
}