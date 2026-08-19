package com.qualopreco.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qualopreco.app.data.PriceRepository
import java.time.format.DateTimeFormatter

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailScreen(productName: String) {
    val entries by PriceRepository.entries.collectAsState()
    val matches = entries
        .filter { it.productName.equals(productName, ignoreCase = true) }
        .sortedBy { it.price }

    Scaffold(topBar = { TopAppBar(title = { Text(productName) }) }) { padding ->
        if (matches.isEmpty()) {
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                Text(
                    "Nenhum preço registrado para este produto",
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(matches) { entry ->
                    ListItem(
                        headlineContent = { Text(entry.store) },
                        supportingContent = { Text(entry.date.format(DATE_FORMAT)) },
                        trailingContent = { Text("R$ %.2f".format(entry.price)) }
                    )
                }
            }
        }
    }
}
