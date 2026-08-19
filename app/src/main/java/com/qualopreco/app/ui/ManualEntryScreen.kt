package com.qualopreco.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.qualopreco.app.data.EntrySource
import com.qualopreco.app.data.PriceEntry
import com.qualopreco.app.data.PriceRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEntryScreen(navController: NavHostController) {
    var productName by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var store by remember { mutableStateOf("") }

    Scaffold(topBar = { TopAppBar(title = { Text("Adicionar manual") }) }) { padding ->
        Column(modifier = Modifier.fillMaxWidth().padding(padding).padding(16.dp)) {
            OutlinedTextField(
                value = productName,
                onValueChange = { productName = it },
                label = { Text("Produto") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it },
                label = { Text("Preço (ex: 12,90)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            OutlinedTextField(
                value = store,
                onValueChange = { store = it },
                label = { Text("Mercado") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Button(
                onClick = {
                    val price = priceText.replace(",", ".").toDoubleOrNull()
                    if (productName.isNotBlank() && store.isNotBlank() && price != null) {
                        PriceRepository.add(
                            PriceEntry(
                                productName = productName.trim(),
                                price = price,
                                store = store.trim(),
                                source = EntrySource.MANUAL
                            )
                        )
                        navController.popBackStack()
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            ) {
                Text("Salvar")
            }
        }
    }
}
