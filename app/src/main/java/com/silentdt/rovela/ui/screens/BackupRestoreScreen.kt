package com.silentdt.rovela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.silentdt.rovela.ui.BackupUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    state: BackupUiState,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onValidate: (String) -> Unit,
    onConfirmImport: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var importJsonInput by remember { mutableStateOf("") }
    var showOverwriteConfirmation by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cadangan & Pemulihan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Ekspor Cadangan Lokal (JSON)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Cadangan otomatis sistem Android dinonaktifkan demi keamanan data keuangan. Gunakan fitur ekspor resmi ROVELA untuk menyimpan salinan data secara penuh.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onExport,
                            enabled = !state.isBusy,
                        ) {
                            Text("Buat Cadangan JSON")
                        }
                        if (state.exportedJson.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(state.exportedJson))
                                },
                            ) {
                                Text("Salin JSON")
                            }
                        }
                    }
                    if (state.exportedJson.isNotBlank()) {
                        OutlinedTextField(
                            value = state.exportedJson,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Hasil Ekspor JSON (Versi 1)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp),
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Pulihkan dari Cadangan JSON",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Validasi cadangan terlebih dahulu sebelum menimpa data lokal saat ini. Pemulihan dijalankan secara atomik dalam satu transaksi database.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = importJsonInput,
                        onValueChange = { importJsonInput = it },
                        label = { Text("Tempel JSON Cadangan ROVELA") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 220.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onValidate(importJsonInput) },
                            enabled = !state.isBusy && importJsonInput.isNotBlank(),
                        ) {
                            Text("Validasi Cadangan")
                        }
                        Button(
                            onClick = { showOverwriteConfirmation = true },
                            enabled = !state.isBusy && state.validatedPayload != null,
                        ) {
                            Text("Pulihkan Data")
                        }
                    }
                    state.validatedPayload?.let { payload ->
                        Text(
                            text = "Tervalidasi: ${payload.trips.size} perjalanan, ${payload.participants.size} peserta, ${payload.contributions.size} setoran, ${payload.expenses.size} pengeluaran, ${payload.ledgerEntries.size} entri buku besar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }

    if (showOverwriteConfirmation && state.validatedPayload != null) {
        AlertDialog(
            onDismissRequest = { showOverwriteConfirmation = false },
            title = { Text("Konfirmasi Penimpaan Data Lokal") },
            text = {
                Text(
                    "Pemulihan ini akan menggantikan seluruh data perjalanan dan keuangan di perangkat dengan isi berkas cadangan (${state.validatedPayload.trips.size} perjalanan). Lanjutkan?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOverwriteConfirmation = false
                        onConfirmImport(importJsonInput)
                    },
                ) {
                    Text("Ya, Pulihkan Sekarang")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverwriteConfirmation = false }) {
                    Text("Batal")
                }
            },
        )
    }
}
