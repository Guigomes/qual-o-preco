package com.qualopreco.app.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val SHORT_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateFilterButton(label: String, date: LocalDate?, onPick: (LocalDate?) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }

    OutlinedButton(onClick = { showPicker = true }) {
        Text(date?.format(SHORT_DATE_FORMAT) ?: label)
    }

    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date?.toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onPick(state.selectedDateMillis?.toLocalDate())
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(navController: NavHostController) {
    val entries by PriceRepository.entries.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedStore by remember { mutableStateOf<String?>(null) }
    var dateFrom by remember { mutableStateOf<LocalDate?>(null) }
    var dateTo by remember { mutableStateOf<LocalDate?>(null) }
    var storeMenuExpanded by remember { mutableStateOf(false) }

    val stores = entries.map { it.store }.distinct().sorted()

    val filtered = entries.filter { entry ->
        (query.isBlank() || entry.productName.contains(query, ignoreCase = true)) &&
            (selectedStore == null || entry.store == selectedStore) &&
            (dateFrom == null || !entry.date.toLocalDate().isBefore(dateFrom)) &&
            (dateTo == null || !entry.date.toLocalDate().isAfter(dateTo))
    }

    val hasActiveFilters = selectedStore != null || dateFrom != null || dateTo != null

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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )

            ExposedDropdownMenuBox(
                expanded = storeMenuExpanded,
                onExpandedChange = { storeMenuExpanded = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = selectedStore ?: "Todos os mercados",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Mercado") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = storeMenuExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = storeMenuExpanded,
                    onDismissRequest = { storeMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Todos os mercados") },
                        onClick = { selectedStore = null; storeMenuExpanded = false }
                    )
                    stores.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s) },
                            onClick = { selectedStore = s; storeMenuExpanded = false }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateFilterButton("De", dateFrom) { dateFrom = it }
                DateFilterButton("Até", dateTo) { dateTo = it }
                if (hasActiveFilters) {
                    TextButton(onClick = {
                        selectedStore = null
                        dateFrom = null
                        dateTo = null
                    }) {
                        Text("Limpar filtros")
                    }
                }
            }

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
                                Text("${entry.store} · ${entry.date.format(SHORT_DATE_FORMAT)}")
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
