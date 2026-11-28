package com.silentdt.rovela.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.silentdt.rovela.data.local.entity.TripEntity
import com.silentdt.rovela.data.local.entity.TripStatus
import com.silentdt.rovela.domain.finance.RupiahFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripListScreen(
    trips: List<TripEntity>,
    onOpenTrip: (String) -> Unit,
    onCreateTrip: (
        title: String,
        destination: String,
        startDateMillis: Long?,
        endDateMillis: Long?,
        notes: String,
    ) -> Unit,
    onOpenBackupRestore: () -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "ROVELA",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Keuangan & Perjalanan Grup Offline",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenBackupRestore) {
                        Icon(
                            imageVector = Icons.Default.Backup,
                            contentDescription = "Cadangan & Pemulihan",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Buat Perjalanan Baru",
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (trips.isEmpty()) {
                EmptyTripsState(
                    onCreateTripClick = { showCreateDialog = true },
                    onOpenBackupClick = onOpenBackupRestore,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(trips, key = { it.id }) { trip ->
                        TripCard(
                            trip = trip,
                            onClick = { onOpenTrip(trip.id) },
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Mode lokal offline • Tanpa akun",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Silent.dt by Haydar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTripDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { title, destination, startDateMillis, endDateMillis, notes ->
                onCreateTrip(title, destination, startDateMillis, endDateMillis, notes)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun EmptyTripsState(
    onCreateTripClick: () -> Unit,
    onOpenBackupClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Belum Ada Perjalanan",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Mulai dengan membuat perjalanan baru, tambahkan peserta, catat setoran kas, lalu kelola pengeluaran bersama dan pribadi secara transparan.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onCreateTripClick) {
            Text("Buat Perjalanan Pertama")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenBackupClick) {
            Text("Pulihkan dari Cadangan JSON")
        }
    }
}

@Composable
private fun TripCard(
    trip: TripEntity,
    onClick: () -> Unit,
) {
    val statusLabel = when (trip.status) {
        TripStatus.CLOSED -> "Selesai"
        TripStatus.ARCHIVED -> "Diarsipkan"
        else -> "Aktif"
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = trip.title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (trip.destination.isNotBlank()) {
                Text(
                    text = "Tujuan: ${trip.destination}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val dateInfo = when {
                trip.startDateMillis != null && trip.endDateMillis != null ->
                    "${RupiahFormatter.formatDate(trip.startDateMillis)} – ${RupiahFormatter.formatDate(trip.endDateMillis)}"
                trip.startDateMillis != null ->
                    "Mulai ${RupiahFormatter.formatDate(trip.startDateMillis)}"
                else ->
                    "Diperbarui ${RupiahFormatter.formatDate(trip.updatedAtMillis)}"
            }
            Text(
                text = dateInfo,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (trip.notes.isNotBlank()) {
                Text(
                    text = trip.notes,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun CreateTripDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        destination: String,
        startDateMillis: Long?,
        endDateMillis: Long?,
        notes: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var startDateInput by remember { mutableStateOf("") }
    var endDateInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Perjalanan baru",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Atur perjalanan dan keuangan grup dari satu tempat.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text("Nama perjalanan *") },
                    placeholder = { Text("Contoh: Liburan Bandung") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Tujuan") },
                    placeholder = { Text("Kota atau lokasi tujuan") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = startDateInput,
                    onValueChange = {
                        startDateInput = it
                        errorMessage = null
                    },
                    label = { Text("Tanggal mulai") },
                    placeholder = { Text("DD/MM/YYYY") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = endDateInput,
                    onValueChange = {
                        endDateInput = it
                        errorMessage = null
                    },
                    label = { Text("Tanggal selesai") },
                    placeholder = { Text("DD/MM/YYYY") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan") },
                    placeholder = { Text("Tambahkan detail perjalanan (opsional)") },
                    minLines = 2,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMessage = "Nama perjalanan wajib diisi."
                        return@Button
                    }
                    val parsedStart = if (startDateInput.isBlank()) {
                        null
                    } else {
                        RupiahFormatter.parseDateInput(startDateInput) ?: run {
                            errorMessage = "Format tanggal mulai harus dd/MM/yyyy."
                            return@Button
                        }
                    }
                    val parsedEnd = if (endDateInput.isBlank()) {
                        null
                    } else {
                        RupiahFormatter.parseDateInput(endDateInput) ?: run {
                            errorMessage = "Format tanggal selesai harus dd/MM/yyyy."
                            return@Button
                        }
                    }
                    if (parsedStart != null && parsedEnd != null && parsedEnd < parsedStart) {
                        errorMessage = "Tanggal selesai tidak boleh mendahului tanggal mulai."
                        return@Button
                    }
                    onConfirm(title, destination, parsedStart, parsedEnd, notes)
                },
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}
