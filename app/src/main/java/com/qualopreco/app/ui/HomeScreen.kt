package com.qualopreco.app.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.qualopreco.app.data.PriceRepository

@Composable
fun HomeScreen(navController: NavHostController) {
    val entries by PriceRepository.entries.collectAsState()
    var query by remember { mutableStateOf("") }

    val filtered = if (query.isBlank()) {
        entries
    } else {
        entries.filter { it.productName.contains(query, ignoreCase = true) }
    }

    Scaffold(
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate("scan") },
                    icon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                    text = { Text("Escanear nota") }
                )
                Spacer(Modifier.height(8.dp))
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate("manual") },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Adicionar manual") }
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Consultar produto") },
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            )

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(if (entries.isEmpty()) "Nenhum preço registrado ainda" else "Nenhum produto encontrado")
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered.reversed()) { entry ->
                        ListItem(
                            headlineContent = { Text(entry.productName) },
                            supportingContent = {
                                Text("${entry.store} · ${entry.source.name}")
                            },
                            trailingContent = { Text("R$ %.2f".format(entry.price)) },
                            modifier = Modifier.clickable {
                                val encoded = Uri.encode(entry.productName)
                                navController.navigate("product/$encoded")
                            }
                        )
                    }
                }
            }
        }
    }
}
