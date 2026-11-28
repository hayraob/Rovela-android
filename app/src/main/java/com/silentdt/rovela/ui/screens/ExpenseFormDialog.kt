package com.silentdt.rovela.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.silentdt.rovela.data.local.entity.CashAdvanceEntity
import com.silentdt.rovela.data.local.entity.ExpenseCategory
import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.PaymentSource
import com.silentdt.rovela.data.repository.RecordExpenseRequest
import com.silentdt.rovela.domain.finance.AllocationCalculator
import com.silentdt.rovela.domain.finance.ExpensePreview
import com.silentdt.rovela.domain.finance.RupiahFormatter

@Composable
fun ExpenseFormDialog(
    tripId: String,
    participants: List<ParticipantEntity>,
    openCashAdvances: List<CashAdvanceEntity>,
    onDismiss: () -> Unit,
    onConfirmSave: (RecordExpenseRequest) -> Unit,
) {
    val activeParticipants = remember(participants) {
        participants.filter { it.isActive }.ifEmpty { participants }
    }
    val participantNames = remember(participants) {
        participants.associate { it.id to it.displayName }
    }

    var title by remember { mutableStateOf("") }
    var expenseScope by remember { mutableStateOf(ExpenseScope.SHARED_ALL) }
    var selectedBeneficiaries by remember(activeParticipants) {
        mutableStateOf(activeParticipants.map { it.id }.toSet())
    }
    var personalOwnerId by remember(activeParticipants) {
        mutableStateOf(activeParticipants.firstOrNull()?.id.orEmpty())
    }
    var amountInput by remember { mutableStateOf("") }
    var payerId by remember(activeParticipants) {
        mutableStateOf(activeParticipants.firstOrNull()?.id.orEmpty())
    }
    var paymentSource by remember { mutableStateOf(PaymentSource.SHARED_CASH) }
    var selectedCashAdvanceId by remember(openCashAdvances) {
        mutableStateOf(openCashAdvances.firstOrNull()?.id)
    }
    var category by remember { mutableStateOf(ExpenseCategory.FOOD_DRINK) }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dateInput by remember { mutableStateOf(RupiahFormatter.formatDateInput(dateMillis)) }
    var note by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingPreview by remember { mutableStateOf<ExpensePreview?>(null) }
    var pendingRequest by remember { mutableStateOf<RecordExpenseRequest?>(null) }

    if (pendingPreview != null && pendingRequest != null) {
        ExpenseConfirmationPreviewDialog(
            preview = pendingPreview!!,
            participantNames = participantNames,
            onBackToEdit = {
                pendingPreview = null
                pendingRequest = null
            },
            onConfirm = {
                onConfirmSave(pendingRequest!!)
                onDismiss()
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pengeluaran") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text("1. Judul Pengeluaran") },
                    placeholder = { Text("Contoh: Makan malam bersama") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "2. Jenis Pengeluaran",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = expenseScope == ExpenseScope.SHARED_ALL,
                        onClick = {
                            expenseScope = ExpenseScope.SHARED_ALL
                            selectedBeneficiaries = activeParticipants.map { it.id }.toSet()
                            errorMessage = null
                        },
                        label = { Text("Bersama (Semua)") },
                    )
                    FilterChip(
                        selected = expenseScope == ExpenseScope.SHARED_SELECTED,
                        onClick = {
                            expenseScope = ExpenseScope.SHARED_SELECTED
                            errorMessage = null
                        },
                        label = { Text("Bersama (Terpilih)") },
                    )
                    FilterChip(
                        selected = expenseScope == ExpenseScope.PERSONAL,
                        onClick = {
                            expenseScope = ExpenseScope.PERSONAL
                            if (personalOwnerId.isBlank()) {
                                personalOwnerId = activeParticipants.firstOrNull()?.id.orEmpty()
                            }
                            errorMessage = null
                        },
                        label = { Text("Pribadi") },
                    )
                }

                when (expenseScope) {
                    ExpenseScope.PERSONAL -> {
                        Text(
                            text = "Pemilik Pengeluaran Pribadi",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            activeParticipants.forEach { participant ->
                                FilterChip(
                                    selected = personalOwnerId == participant.id,
                                    onClick = { personalOwnerId = participant.id },
                                    label = { Text(participant.displayName) },
                                )
                            }
                        }
                    }

                    ExpenseScope.SHARED_SELECTED -> {
                        Text(
                            text = "3–4. Pilih Penerima Manfaat",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        activeParticipants.forEach { participant ->
                            val checked = participant.id in selectedBeneficiaries
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedBeneficiaries = if (isChecked) {
                                            selectedBeneficiaries + participant.id
                                        } else {
                                            selectedBeneficiaries - participant.id
                                        }
                                        errorMessage = null
                                    },
                                )
                                Text(
                                    text = participant.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "Dialokasikan ke seluruh ${activeParticipants.size} peserta aktif.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorMessage = null
                    },
                    label = { Text("5. Total Nominal (Rp)") },
                    placeholder = { Text("Contoh: 150000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "6. Pembayar (terpisah dari penerima manfaat)",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    activeParticipants.forEach { participant ->
                        FilterChip(
                            selected = payerId == participant.id,
                            onClick = { payerId = participant.id },
                            label = { Text(participant.displayName) },
                        )
                    }
                }

                Text(
                    text = "7. Sumber Dana",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = paymentSource == PaymentSource.SHARED_CASH,
                        onClick = { paymentSource = PaymentSource.SHARED_CASH },
                        label = { Text("Kas Bersama") },
                    )
                    FilterChip(
                        selected = paymentSource == PaymentSource.PERSONAL_CASH,
                        onClick = { paymentSource = PaymentSource.PERSONAL_CASH },
                        label = { Text("Uang Pribadi / Talangan") },
                    )
                    if (openCashAdvances.isNotEmpty()) {
                        FilterChip(
                            selected = paymentSource == PaymentSource.ADVANCE_FUND,
                            onClick = { paymentSource = PaymentSource.ADVANCE_FUND },
                            label = { Text("Uang Muka") },
                        )
                    }
                }

                if (paymentSource == PaymentSource.ADVANCE_FUND) {
                    Text(
                        text = "Pilih Uang Muka yang Direkonsiliasi",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    openCashAdvances.forEach { advance ->
                        val remaining =
                            advance.amountRupiah - advance.reconciledExpenseAmountRupiah - advance.returnedCashAmountRupiah
                        val holder = participantNames[advance.recipientParticipantId] ?: advance.recipientParticipantId
                        FilterChip(
                            selected = selectedCashAdvanceId == advance.id,
                            onClick = { selectedCashAdvanceId = advance.id },
                            label = { Text("$holder • Sisa ${RupiahFormatter.format(remaining)}") },
                        )
                    }
                }

                Text(
                    text = "8. Kategori",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpenseCategory.all.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(ExpenseCategory.displayLabel(cat)) },
                        )
                    }
                }

                OutlinedTextField(
                    value = dateInput,
                    onValueChange = {
                        dateInput = it
                        errorMessage = null
                    },
                    label = { Text("9. Tanggal (dd/MM/yyyy)") },
                    placeholder = { Text("dd/MM/yyyy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val now = System.currentTimeMillis()
                            dateMillis = now
                            dateInput = RupiahFormatter.formatDateInput(now)
                            errorMessage = null
                        },
                    ) {
                        Text("Hari ini")
                    }
                    OutlinedButton(
                        onClick = {
                            val yesterday = System.currentTimeMillis() - 86_400_000L
                            dateMillis = yesterday
                            dateInput = RupiahFormatter.formatDateInput(yesterday)
                            errorMessage = null
                        },
                    ) {
                        Text("Kemarin")
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("10. Catatan (opsional)") },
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
                    val amount = RupiahFormatter.parseRupiahInput(amountInput)
                    if (title.isBlank()) {
                        errorMessage = "Judul pengeluaran wajib diisi."
                        return@Button
                    }
                    if (amount == null || amount <= 0L) {
                        errorMessage = "Masukkan nominal Rupiah yang valid (lebih dari Rp0)."
                        return@Button
                    }
                    if (payerId.isBlank()) {
                        errorMessage = "Pilih pembayar terlebih dahulu."
                        return@Button
                    }
                    val parsedDate = RupiahFormatter.parseDateInput(dateInput)
                    if (parsedDate == null) {
                        errorMessage = "Format tanggal tidak valid. Gunakan dd/MM/yyyy."
                        return@Button
                    }
                    dateMillis = parsedDate
                    val beneficiaries = when (expenseScope) {
                        ExpenseScope.PERSONAL -> listOf(personalOwnerId).filter { it.isNotBlank() }
                        ExpenseScope.SHARED_ALL -> activeParticipants.map { it.id }
                        else -> selectedBeneficiaries.toList()
                    }
                    if (beneficiaries.isEmpty()) {
                        errorMessage = "Pilih minimal satu penerima manfaat."
                        return@Button
                    }
                    if (paymentSource == PaymentSource.ADVANCE_FUND) {
                        val selectedAdvance = openCashAdvances.firstOrNull { it.id == selectedCashAdvanceId }
                        if (selectedAdvance == null) {
                            errorMessage = "Pilih uang muka yang akan direkonsiliasi."
                            return@Button
                        }
                        val remaining = selectedAdvance.amountRupiah -
                            selectedAdvance.reconciledExpenseAmountRupiah -
                            selectedAdvance.returnedCashAmountRupiah
                        if (amount > remaining) {
                            errorMessage = "Nominal melebihi sisa uang muka (${RupiahFormatter.format(remaining)})."
                            return@Button
                        }
                    }

                    val preview = AllocationCalculator.buildExpensePreview(
                        title = title,
                        expenseScope = expenseScope,
                        totalAmountRupiah = amount,
                        payerParticipantId = payerId,
                        beneficiaryParticipantIds = beneficiaries,
                        paymentSource = paymentSource,
                        participantNames = participantNames,
                    )
                    pendingPreview = preview
                    pendingRequest = RecordExpenseRequest(
                        tripId = tripId,
                        title = title.trim(),
                        expenseScope = expenseScope,
                        totalAmountRupiah = amount,
                        payerParticipantId = payerId,
                        beneficiaryParticipantIds = beneficiaries,
                        paymentSource = paymentSource,
                        cashAdvanceId = if (paymentSource == PaymentSource.ADVANCE_FUND) selectedCashAdvanceId else null,
                        category = category,
                        dateMillis = parsedDate,
                        note = note.trim(),
                    )
                },
            ) {
                Text("Pratinjau Alokasi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}

@Composable
private fun ExpenseConfirmationPreviewDialog(
    preview: ExpensePreview,
    participantNames: Map<String, String>,
    onBackToEdit: () -> Unit,
    onConfirm: () -> Unit,
) {
    val paymentSourceLabel = when (preview.paymentSource) {
        PaymentSource.SHARED_CASH -> "Kas Bersama"
        PaymentSource.PERSONAL_CASH -> "Uang Pribadi / Talangan"
        PaymentSource.ADVANCE_FUND -> "Uang Muka"
        else -> preview.paymentSource
    }
    AlertDialog(
        onDismissRequest = onBackToEdit,
        title = { Text("Konfirmasi Pengeluaran") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = preview.title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Total Pengeluaran: ${RupiahFormatter.format(preview.totalAmountRupiah)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Pembayar: ${participantNames[preview.payerParticipantId] ?: preview.payerParticipantId}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Sumber Dana: $paymentSourceLabel",
                    style = MaterialTheme.typography.bodyMedium,
                )

                HorizontalDivider()
                Text(
                    text = "Alokasi Penerima Manfaat (${preview.allocations.size} peserta):",
                    style = MaterialTheme.typography.labelLarge,
                )
                preview.allocations.forEach { alloc ->
                    val name = participantNames[alloc.beneficiaryParticipantId] ?: alloc.beneficiaryParticipantId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = RupiahFormatter.format(alloc.allocatedAmountRupiah),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Dampak Saldo",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Text(
                            text = preview.balanceImpactDescription,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Konfirmasi & Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onBackToEdit) {
                Text("Ubah")
            }
        },
    )
}
