package com.silentdt.rovela.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.silentdt.rovela.data.local.entity.CashAdvanceEntity
import com.silentdt.rovela.data.local.entity.CashAdvanceStatus
import com.silentdt.rovela.data.local.entity.ContributionType
import com.silentdt.rovela.data.local.entity.ExpenseCategory
import com.silentdt.rovela.data.local.entity.ExpenseEntity
import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.LoanEntity
import com.silentdt.rovela.data.local.entity.LoanSourceType
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.ParticipantRole
import com.silentdt.rovela.data.local.entity.PaymentSource
import com.silentdt.rovela.data.local.entity.PersonalAdvanceEntity
import com.silentdt.rovela.data.local.entity.ReimbursementSource
import com.silentdt.rovela.data.local.entity.SettlementStatus
import com.silentdt.rovela.data.local.entity.TripEntity
import com.silentdt.rovela.data.local.entity.TripStatus
import com.silentdt.rovela.data.repository.RecordExpenseRequest
import com.silentdt.rovela.domain.finance.ParticipantFinancialSummary
import com.silentdt.rovela.domain.finance.RupiahFormatter
import com.silentdt.rovela.domain.finance.TripFinancialSummary
import com.silentdt.rovela.ui.TripDetailUiState
import java.util.Calendar

private enum class QuickFilterChip(val label: String) {
    ALL("Semua"),
    SHARED("Pengeluaran bersama"),
    PERSONAL("Pengeluaran pribadi"),
    INITIAL_DEPOSIT("Setoran awal"),
    TODAY("Hari ini"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    detail: TripDetailUiState,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onUpdateTrip: (String, String, String, Long?, Long?, String) -> Unit,
    onUpdateTripStatus: (String, String) -> Unit,
    onAddParticipant: (String, String, String) -> Unit,
    onSetParticipantActive: (String, Boolean) -> Unit,
    onRecordContribution: (String, String, Long, String?, String, Long, String) -> Unit,
    onRecordExpense: (RecordExpenseRequest) -> Unit,
    onReverseExpense: (String, String) -> Unit,
    onSettlePersonalAdvance: (String, Long, String, Long, String) -> Unit,
    onDisburseCashAdvance: (String, String, String?, Long, Long, String) -> Unit,
    onReturnUnusedCashAdvance: (String, Long, Long, String) -> Unit,
    onRecordLoan: (String, String, String?, String, Long, Boolean, Long, String) -> Unit,
    onRepayLoan: (String, Long, Long, String) -> Unit,
    onRecordPermanentReallocation: (String, String, String, Long, Long, String) -> Unit,
) {
    val snapshot = detail.snapshot
    val summary = detail.summary
    val trip = snapshot.trip
    val participantNames = remember(snapshot.participants) {
        snapshot.participants.associate { it.id to it.displayName }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeFilter by remember { mutableStateOf(QuickFilterChip.ALL) }

    var showEditTripDialog by remember { mutableStateOf(false) }
    var showAddParticipantDialog by remember { mutableStateOf(false) }
    var showContributionDialog by remember { mutableStateOf(false) }
    var defaultContributionType by remember { mutableStateOf(ContributionType.INITIAL_DEPOSIT) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showLoanDialog by remember { mutableStateOf(false) }
    var showCashAdvanceDialog by remember { mutableStateOf(false) }
    var showReallocationDialog by remember { mutableStateOf(false) }
    var showStatusConfirmation by remember { mutableStateOf(false) }
    var expenseToReverse by remember { mutableStateOf<ExpenseEntity?>(null) }
    var personalAdvanceToSettle by remember { mutableStateOf<PersonalAdvanceEntity?>(null) }
    var cashAdvanceToReturn by remember { mutableStateOf<CashAdvanceEntity?>(null) }
    var loanToRepay by remember { mutableStateOf<LoanEntity?>(null) }

    val openCashAdvances = remember(snapshot.cashAdvances) {
        snapshot.cashAdvances.filter { it.status != CashAdvanceStatus.RECONCILED }
    }

    val subtitleParts = buildList {
        if (trip.destination.isNotBlank()) add(trip.destination)
        val start = trip.startDateMillis?.let(RupiahFormatter::formatDate)
        val end = trip.endDateMillis?.let(RupiahFormatter::formatDate)
        when {
            start != null && end != null -> add("$start - $end")
            start != null -> add("Mulai $start")
            end != null -> add("Selesai $end")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = trip.title, style = MaterialTheme.typography.titleLarge)
                        if (subtitleParts.isNotEmpty()) {
                            Text(
                                text = subtitleParts.joinToString(" • "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke daftar perjalanan",
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { showEditTripDialog = true }) {
                        Text("Edit")
                    }
                    TextButton(onClick = { showStatusConfirmation = true }) {
                        Text(if (trip.status == TripStatus.CLOSED) "Buka" else "Tutup")
                    }
                    IconButton(onClick = onOpenBackup) {
                        Icon(
                            imageVector = Icons.Default.Backup,
                            contentDescription = "Cadangan & Pemulihan",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (snapshot.participants.isNotEmpty()) {
                FloatingActionButton(onClick = { showExpenseDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Catat Pengeluaran",
                    )
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TripFinancialHeader(summary = summary)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickFilterChip.entries.forEach { chip ->
                    FilterChip(
                        selected = activeFilter == chip,
                        onClick = {
                            activeFilter = chip
                            when (chip) {
                                QuickFilterChip.INITIAL_DEPOSIT -> {
                                    defaultContributionType = ContributionType.INITIAL_DEPOSIT
                                    selectedTab = 2
                                }
                                QuickFilterChip.SHARED,
                                QuickFilterChip.PERSONAL,
                                QuickFilterChip.TODAY -> {
                                    selectedTab = 1
                                }
                                QuickFilterChip.ALL -> Unit
                            }
                        },
                        label = { Text(chip.label) },
                    )
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Peserta") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Pengeluaran") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Kas & Pinjaman") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Buku Besar") })
            }

            when (selectedTab) {
                0 -> ParticipantsTab(
                    participantSummaries = summary.participantSummaries,
                    onAddParticipantClick = { showAddParticipantDialog = true },
                    onReallocationClick = { showReallocationDialog = true },
                    onToggleActive = onSetParticipantActive,
                )

                1 -> ExpensesTab(
                    expenses = snapshot.expenses,
                    allocationsByExpense = snapshot.allocations.groupBy { it.expenseId },
                    participantNames = participantNames,
                    filter = activeFilter,
                    hasParticipants = snapshot.participants.isNotEmpty(),
                    onAddExpenseClick = { showExpenseDialog = true },
                    onReverseClick = { expenseToReverse = it },
                )

                2 -> CashAndLoansTab(
                    detail = detail,
                    participantNames = participantNames,
                    onAddContributionClick = {
                        defaultContributionType = ContributionType.INITIAL_DEPOSIT
                        showContributionDialog = true
                    },
                    onDisburseCashAdvanceClick = { showCashAdvanceDialog = true },
                    onAddLoanClick = { showLoanDialog = true },
                    onRequestSettlePersonalAdvance = { personalAdvanceToSettle = it },
                    onRequestReturnCashAdvance = { cashAdvanceToReturn = it },
                    onRequestRepayLoan = { loanToRepay = it },
                )

                3 -> LedgerTab(
                    detail = detail,
                    participantNames = participantNames,
                )
            }
        }
    }

    if (showEditTripDialog) {
        EditTripDialog(
            trip = trip,
            onDismiss = { showEditTripDialog = false },
            onConfirm = { title, destination, startDateMillis, endDateMillis, notes ->
                onUpdateTrip(trip.id, title, destination, startDateMillis, endDateMillis, notes)
                showEditTripDialog = false
            },
        )
    }

    if (showAddParticipantDialog) {
        AddParticipantDialog(
            onDismiss = { showAddParticipantDialog = false },
            onConfirm = { name, role ->
                onAddParticipant(trip.id, name, role)
                showAddParticipantDialog = false
            },
        )
    }

    if (showContributionDialog && snapshot.participants.isNotEmpty()) {
        ContributionDialog(
            participants = snapshot.participants,
            initialType = defaultContributionType,
            onDismiss = { showContributionDialog = false },
            onConfirm = { participantId, custodianId, amount, type, note ->
                onRecordContribution(
                    trip.id,
                    participantId,
                    amount,
                    custodianId,
                    type,
                    System.currentTimeMillis(),
                    note,
                )
                showContributionDialog = false
            },
        )
    }

    if (showExpenseDialog && snapshot.participants.isNotEmpty()) {
        ExpenseFormDialog(
            tripId = trip.id,
            participants = snapshot.participants,
            openCashAdvances = openCashAdvances,
            onDismiss = { showExpenseDialog = false },
            onConfirmSave = onRecordExpense,
        )
    }

    if (showCashAdvanceDialog && snapshot.participants.isNotEmpty()) {
        CashAdvanceDialog(
            participants = snapshot.participants,
            onDismiss = { showCashAdvanceDialog = false },
            onConfirm = { recipientId, disburserId, amount, note ->
                onDisburseCashAdvance(
                    trip.id,
                    recipientId,
                    disburserId,
                    amount,
                    System.currentTimeMillis(),
                    note,
                )
                showCashAdvanceDialog = false
            },
        )
    }

    if (showLoanDialog && snapshot.participants.isNotEmpty()) {
        LoanDialog(
            participants = snapshot.participants,
            onDismiss = { showLoanDialog = false },
            onConfirm = { borrowerId, lenderId, sourceType, amount, outsideBudget, note ->
                onRecordLoan(
                    trip.id,
                    borrowerId,
                    lenderId,
                    sourceType,
                    amount,
                    outsideBudget,
                    System.currentTimeMillis(),
                    note,
                )
                showLoanDialog = false
            },
        )
    }

    if (showReallocationDialog && snapshot.participants.size >= 2) {
        ReallocationDialog(
            participants = snapshot.participants,
            onDismiss = { showReallocationDialog = false },
            onConfirm = { fromId, toId, amount, note ->
                onRecordPermanentReallocation(
                    trip.id,
                    fromId,
                    toId,
                    amount,
                    System.currentTimeMillis(),
                    note,
                )
                showReallocationDialog = false
            },
        )
    }

    val pendingReverse = expenseToReverse
    if (pendingReverse != null) {
        ReverseExpenseConfirmationDialog(
            expense = pendingReverse,
            onDismiss = { expenseToReverse = null },
            onConfirm = { reason ->
                onReverseExpense(pendingReverse.id, reason)
                expenseToReverse = null
            },
        )
    }

    val pendingPersonalAdvance = personalAdvanceToSettle
    if (pendingPersonalAdvance != null) {
        val payerName = participantNames[pendingPersonalAdvance.payerParticipantId]
            ?: pendingPersonalAdvance.payerParticipantId
        SettlePersonalAdvanceDialog(
            advance = pendingPersonalAdvance,
            payerName = payerName,
            onDismiss = { personalAdvanceToSettle = null },
            onConfirm = { amount, sourceType, note ->
                onSettlePersonalAdvance(
                    pendingPersonalAdvance.id,
                    amount,
                    sourceType,
                    System.currentTimeMillis(),
                    note,
                )
                personalAdvanceToSettle = null
            },
        )
    }

    val pendingCashAdvance = cashAdvanceToReturn
    if (pendingCashAdvance != null) {
        val holderName = participantNames[pendingCashAdvance.recipientParticipantId]
            ?: pendingCashAdvance.recipientParticipantId
        ReturnCashAdvanceDialog(
            cashAdvance = pendingCashAdvance,
            holderName = holderName,
            onDismiss = { cashAdvanceToReturn = null },
            onConfirm = { amount, note ->
                onReturnUnusedCashAdvance(
                    pendingCashAdvance.id,
                    amount,
                    System.currentTimeMillis(),
                    note,
                )
                cashAdvanceToReturn = null
            },
        )
    }

    val pendingLoan = loanToRepay
    if (pendingLoan != null) {
        val borrowerName = participantNames[pendingLoan.borrowerParticipantId]
            ?: pendingLoan.borrowerParticipantId
        RepayLoanDialog(
            loan = pendingLoan,
            borrowerName = borrowerName,
            onDismiss = { loanToRepay = null },
            onConfirm = { amount, note ->
                onRepayLoan(
                    pendingLoan.id,
                    amount,
                    System.currentTimeMillis(),
                    note,
                )
                loanToRepay = null
            },
        )
    }

    if (showStatusConfirmation) {
        val nextStatus = if (trip.status == TripStatus.CLOSED) TripStatus.ACTIVE else TripStatus.CLOSED
        val actionTitle = if (nextStatus == TripStatus.CLOSED) "Tutup Perjalanan" else "Buka Kembali Perjalanan"
        val actionMessage = if (nextStatus == TripStatus.CLOSED) {
            "Perjalanan akan ditandai selesai. Seluruh riwayat transaksi, alokasi peserta, dan buku besar tetap tersimpan dan dapat diaudit."
        } else {
            "Perjalanan akan dibuka kembali ke status aktif."
        }
        AlertDialog(
            onDismissRequest = { showStatusConfirmation = false },
            title = { Text(actionTitle) },
            text = { Text(actionMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateTripStatus(trip.id, nextStatus)
                        showStatusConfirmation = false
                    },
                ) {
                    Text("Konfirmasi")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStatusConfirmation = false }) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun TripFinancialHeader(summary: TripFinancialSummary) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Kas Bersama Fisik",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = RupiahFormatter.format(summary.physicalSharedCashBalanceRupiah),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Total Pengeluaran",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = RupiahFormatter.format(summary.totalTripExpensesRupiah),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Setoran Masuk: ${RupiahFormatter.format(summary.totalContributionsRupiah)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = if (summary.isReconciled) "Rekonsiliasi: Cocok" else "Selisih: ${RupiahFormatter.format(summary.reconciliationDiscrepancyRupiah)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (summary.totalUnsettledReimbursementsRupiah > 0L || summary.totalOpenCashAdvancesRupiah > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Talangan Belum Diganti: ${RupiahFormatter.format(summary.totalUnsettledReimbursementsRupiah)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "Uang Muka: ${RupiahFormatter.format(summary.totalOpenCashAdvancesRupiah)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun ParticipantsTab(
    participantSummaries: List<ParticipantFinancialSummary>,
    onAddParticipantClick: () -> Unit,
    onReallocationClick: () -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = onAddParticipantClick) {
                    Text("Tambah Peserta")
                }
                if (participantSummaries.size >= 2) {
                    OutlinedButton(onClick = onReallocationClick) {
                        Text("Realokasi Permanen")
                    }
                }
            }
        }
        if (participantSummaries.isEmpty()) {
            item {
                Text(
                    text = "Belum ada peserta. Tambahkan peserta perjalanan terlebih dahulu untuk mencatat setoran dan alokasi pengeluaran.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(participantSummaries, key = { it.participant.id }) { item ->
                ParticipantAllocationCard(
                    summary = item,
                    onToggleActive = onToggleActive,
                )
            }
        }
    }
}

@Composable
private fun ParticipantAllocationCard(
    summary: ParticipantFinancialSummary,
    onToggleActive: (String, Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary.participant.displayName +
                        if (summary.participant.role == ParticipantRole.TREASURER) " (Bendahara)" else "",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Sisa Alokasi: ${RupiahFormatter.format(summary.remainingAllocationRupiah)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (summary.remainingAllocationRupiah < 0L) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Text(
                text = "Setoran: ${RupiahFormatter.format(summary.totalContributedRupiah)} • Bagian Bersama: ${RupiahFormatter.format(summary.sharedExpenseShareRupiah)} • Pribadi: ${RupiahFormatter.format(summary.personalExpenseRupiah)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (summary.personalPaidBySharedCashRupiah > 0L) {
                Text(
                    text = "Belanja Pribadi via Kas Bersama: ${RupiahFormatter.format(summary.personalPaidBySharedCashRupiah)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (summary.custodianCashInflowRupiah > 0L) {
                Text(
                    text = "Setoran Diterima (Pemegang Kas): ${RupiahFormatter.format(summary.custodianCashInflowRupiah)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (summary.reimbursementReceivableRupiah > 0L) {
                Text(
                    text = "Piutang Penggantian Talangan: ${RupiahFormatter.format(summary.reimbursementReceivableRupiah)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (summary.obligationToSharedPoolRupiah > 0L) {
                Text(
                    text = "Kewajiban ke Kas Bersama: ${RupiahFormatter.format(summary.obligationToSharedPoolRupiah)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (summary.openCashAdvanceHeldRupiah > 0L) {
                Text(
                    text = "Uang Muka Dipegang: ${RupiahFormatter.format(summary.openCashAdvanceHeldRupiah)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (summary.outsideBudgetLoanOwedRupiah > 0L || summary.outsideBudgetLoanReceivableRupiah > 0L) {
                Text(
                    text = "Pinjaman Luar Anggaran — Utang: ${RupiahFormatter.format(summary.outsideBudgetLoanOwedRupiah)} • Piutang: ${RupiahFormatter.format(summary.outsideBudgetLoanReceivableRupiah)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = { onToggleActive(summary.participant.id, !summary.participant.isActive) },
                ) {
                    Text(if (summary.participant.isActive) "Nonaktifkan" else "Aktifkan Kembali")
                }
            }
        }
    }
}

@Composable
private fun ExpensesTab(
    expenses: List<ExpenseEntity>,
    allocationsByExpense: Map<String, List<com.silentdt.rovela.data.local.entity.ExpenseAllocationEntity>>,
    participantNames: Map<String, String>,
    filter: QuickFilterChip,
    hasParticipants: Boolean,
    onAddExpenseClick: () -> Unit,
    onReverseClick: (ExpenseEntity) -> Unit,
) {
    val startOfToday = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val filteredExpenses = remember(expenses, filter, startOfToday) {
        when (filter) {
            QuickFilterChip.SHARED -> expenses.filter { it.expenseScope != ExpenseScope.PERSONAL }
            QuickFilterChip.PERSONAL -> expenses.filter { it.expenseScope == ExpenseScope.PERSONAL }
            QuickFilterChip.TODAY -> expenses.filter { it.dateMillis >= startOfToday }
            else -> expenses
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!hasParticipants) {
            item {
                Text(
                    text = "Tambahkan peserta di tab Peserta sebelum mencatat pengeluaran.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (filteredExpenses.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Belum ada pengeluaran untuk filter '${filter.label}'.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onAddExpenseClick) {
                        Text("Catat Pengeluaran Baru")
                    }
                }
            }
        } else {
            items(filteredExpenses, key = { it.id }) { expense ->
                val allocs = allocationsByExpense[expense.id].orEmpty()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = expense.title + if (expense.isReversed) " (DIBATALKAN)" else "",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = RupiahFormatter.format(expense.totalAmountRupiah),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        val scopeText = when (expense.expenseScope) {
                            ExpenseScope.PERSONAL -> "Pribadi"
                            ExpenseScope.SHARED_ALL -> "Bersama (Semua)"
                            else -> "Bersama (Terpilih)"
                        }
                        val payerName = participantNames[expense.payerParticipantId] ?: expense.payerParticipantId
                        Text(
                            text = "$scopeText • ${ExpenseCategory.displayLabel(expense.category)} • Pembayar: $payerName",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Penerima manfaat: " + allocs.joinToString(", ") { alloc ->
                                val name = participantNames[alloc.beneficiaryParticipantId] ?: alloc.beneficiaryParticipantId
                                "$name (${RupiahFormatter.format(alloc.allocatedAmountRupiah)})"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (!expense.isReversed) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(onClick = { onReverseClick(expense) }) {
                                    Text("Batalkan (Pembalikan)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CashAndLoansTab(
    detail: TripDetailUiState,
    participantNames: Map<String, String>,
    onAddContributionClick: () -> Unit,
    onDisburseCashAdvanceClick: () -> Unit,
    onAddLoanClick: () -> Unit,
    onRequestSettlePersonalAdvance: (PersonalAdvanceEntity) -> Unit,
    onRequestReturnCashAdvance: (CashAdvanceEntity) -> Unit,
    onRequestRepayLoan: (LoanEntity) -> Unit,
) {
    val snapshot = detail.snapshot
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onAddContributionClick,
                    enabled = snapshot.participants.isNotEmpty(),
                ) {
                    Text("Catat Setoran")
                }
                OutlinedButton(
                    onClick = onDisburseCashAdvanceClick,
                    enabled = snapshot.participants.isNotEmpty(),
                ) {
                    Text("Cairkan Uang Muka")
                }
                OutlinedButton(
                    onClick = onAddLoanClick,
                    enabled = snapshot.participants.isNotEmpty(),
                ) {
                    Text("Catat Pinjaman")
                }
            }
        }

        item {
            Text(text = "Setoran Dana Masuk (${snapshot.contributions.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (snapshot.contributions.isEmpty()) {
            item {
                Text(
                    text = "Belum ada setoran kas. Setoran menambah kas bersama dan alokasi masing-masing peserta (bukan pengeluaran).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(snapshot.contributions, key = { it.id }) { contrib ->
                val payer = participantNames[contrib.participantId] ?: contrib.participantId
                val custodianLabel = contrib.custodianParticipantId?.let {
                    " • Pemegang kas: ${participantNames[it] ?: it}"
                }.orEmpty()
                val typeLabel = if (contrib.contributionType == ContributionType.INITIAL_DEPOSIT) "Setoran awal" else "Setoran tambahan"
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "$payer • $typeLabel", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${RupiahFormatter.formatDate(contrib.dateMillis)}$custodianLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = RupiahFormatter.format(contrib.amountRupiah),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        val openPersonalAdvances = snapshot.personalAdvances.filter {
            it.status != SettlementStatus.SETTLED && it.status != SettlementStatus.REVERSED
        }
        if (openPersonalAdvances.isNotEmpty()) {
            item {
                Text(text = "Talangan Pribadi Belum Diganti (${openPersonalAdvances.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(openPersonalAdvances, key = { it.id }) { advance ->
                val remaining = advance.amountRupiah - advance.settledAmountRupiah
                val payer = participantNames[advance.payerParticipantId] ?: advance.payerParticipantId
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Talangan $payer", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Sisa: ${RupiahFormatter.format(remaining)} dari ${RupiahFormatter.format(advance.amountRupiah)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Button(onClick = { onRequestSettlePersonalAdvance(advance) }) {
                            Text("Ganti")
                        }
                    }
                }
            }
        }

        val openCashAdvances = snapshot.cashAdvances.filter { it.status != CashAdvanceStatus.RECONCILED }
        if (openCashAdvances.isNotEmpty()) {
            item {
                Text(text = "Uang Muka Aktif (${openCashAdvances.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(openCashAdvances, key = { it.id }) { ca ->
                val remaining = ca.amountRupiah - ca.reconciledExpenseAmountRupiah - ca.returnedCashAmountRupiah
                val holder = participantNames[ca.recipientParticipantId] ?: ca.recipientParticipantId
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Uang muka $holder", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Sisa belum dipakai: ${RupiahFormatter.format(remaining)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (remaining > 0L) {
                            OutlinedButton(onClick = { onRequestReturnCashAdvance(ca) }) {
                                Text("Kembalikan Sisa")
                            }
                        }
                    }
                }
            }
        }

        val openLoans = snapshot.loans.filter { it.status != SettlementStatus.SETTLED && it.status != SettlementStatus.REVERSED }
        if (openLoans.isNotEmpty()) {
            item {
                Text(text = "Pinjaman Sementara (${openLoans.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(openLoans, key = { it.id }) { loan ->
                val remaining = loan.principalAmountRupiah - loan.repaidAmountRupiah
                val borrower = participantNames[loan.borrowerParticipantId] ?: loan.borrowerParticipantId
                val lenderSuffix = loan.lenderParticipantId?.let { " dari ${participantNames[it] ?: it}" }.orEmpty()
                val scopeLabel = if (loan.isOutsideTripBudget) "Di luar anggaran perjalanan" else "Pinjaman kas perjalanan"
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "$borrower$lenderSuffix • $scopeLabel", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Sisa: ${RupiahFormatter.format(remaining)} dari ${RupiahFormatter.format(loan.principalAmountRupiah)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Button(onClick = { onRequestRepayLoan(loan) }) {
                            Text("Bayar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerTab(
    detail: TripDetailUiState,
    participantNames: Map<String, String>,
) {
    val entries = detail.snapshot.ledgerEntries
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (entries.isEmpty()) {
            item {
                Text(
                    text = "Belum ada entri buku besar. Setiap transaksi keuangan akan tercatat secara berurutan dan dapat diaudit di sini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(text = entry.description, style = MaterialTheme.typography.titleMedium)
                        val actor = entry.participantId?.let { participantNames[it] ?: it } ?: "Kas Bersama"
                        Text(
                            text = "${entry.entryType} • $actor • ${RupiahFormatter.formatDateTime(entry.timestampMillis)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Kas: ${RupiahFormatter.formatSigned(entry.cashDeltaRupiah)} | Alokasi: ${RupiahFormatter.formatSigned(entry.allocationDeltaRupiah)}",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (entry.reversalOfEntryId != null) {
                            Text(
                                text = "Pembalikan dari entri: ${entry.reversalOfEntryId}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditTripDialog(
    trip: TripEntity,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long?, Long?, String) -> Unit,
) {
    var title by remember(trip.id) { mutableStateOf(trip.title) }
    var destination by remember(trip.id) { mutableStateOf(trip.destination) }
    var startDateInput by remember(trip.id) {
        mutableStateOf(trip.startDateMillis?.let(RupiahFormatter::formatDateInput).orEmpty())
    }
    var endDateInput by remember(trip.id) {
        mutableStateOf(trip.endDateMillis?.let(RupiahFormatter::formatDateInput).orEmpty())
    }
    var notes by remember(trip.id) { mutableStateOf(trip.notes) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Detail Perjalanan") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text("Nama Perjalanan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Destinasi (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = startDateInput,
                    onValueChange = {
                        startDateInput = it
                        error = null
                    },
                    label = { Text("Tanggal Mulai (opsional)") },
                    placeholder = { Text("dd/MM/yyyy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = endDateInput,
                    onValueChange = {
                        endDateInput = it
                        error = null
                    },
                    label = { Text("Tanggal Selesai (opsional)") },
                    placeholder = { Text("dd/MM/yyyy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan (opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = title.trim()
                    if (trimmedTitle.isEmpty()) {
                        error = "Nama perjalanan wajib diisi."
                        return@Button
                    }
                    val parsedStart = if (startDateInput.isBlank()) {
                        null
                    } else {
                        RupiahFormatter.parseDateInput(startDateInput) ?: run {
                            error = "Format tanggal mulai harus dd/MM/yyyy (contoh: 15/08/2026)."
                            return@Button
                        }
                    }
                    val parsedEnd = if (endDateInput.isBlank()) {
                        null
                    } else {
                        RupiahFormatter.parseDateInput(endDateInput) ?: run {
                            error = "Format tanggal selesai harus dd/MM/yyyy (contoh: 18/08/2026)."
                            return@Button
                        }
                    }
                    if (parsedStart != null && parsedEnd != null && parsedEnd < parsedStart) {
                        error = "Tanggal selesai tidak boleh lebih awal dari tanggal mulai."
                        return@Button
                    }
                    onConfirm(trimmedTitle, destination.trim(), parsedStart, parsedEnd, notes.trim())
                },
            ) {
                Text("Simpan Perubahan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
private fun AddParticipantDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var isTreasurer by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Peserta") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Nama Peserta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isTreasurer, onCheckedChange = { isTreasurer = it })
                    Text("Tetapkan sebagai Bendahara")
                }
                if (error != null) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        error = "Nama peserta wajib diisi."
                    } else {
                        onConfirm(trimmed, if (isTreasurer) ParticipantRole.TREASURER else ParticipantRole.MEMBER)
                    }
                },
            ) {
                Text("Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
private fun ContributionDialog(
    participants: List<ParticipantEntity>,
    initialType: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, Long, String, String) -> Unit,
) {
    var participantId by remember { mutableStateOf(participants.first().id) }
    var custodianId by remember { mutableStateOf<String?>(participants.firstOrNull { it.role == ParticipantRole.TREASURER }?.id) }
    var amountInput by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(initialType) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Setoran Dana Masuk") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Peserta Penyetor", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    participants.forEach { p ->
                        FilterChip(
                            selected = participantId == p.id,
                            onClick = { participantId = p.id },
                            label = { Text(p.displayName) },
                        )
                    }
                }
                Text("Pemegang Kas Fisik", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = custodianId == null,
                        onClick = { custodianId = null },
                        label = { Text("Kas Umum") },
                    )
                    participants.forEach { p ->
                        FilterChip(
                            selected = custodianId == p.id,
                            onClick = { custodianId = p.id },
                            label = {
                                Text(
                                    if (p.role == ParticipantRole.TREASURER) "${p.displayName} (Bendahara)" else p.displayName,
                                )
                            },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == ContributionType.INITIAL_DEPOSIT,
                        onClick = { type = ContributionType.INITIAL_DEPOSIT },
                        label = { Text("Setoran awal") },
                    )
                    FilterChip(
                        selected = type == ContributionType.TOP_UP,
                        onClick = { type = ContributionType.TOP_UP },
                        label = { Text("Setoran tambahan") },
                    )
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        error = null
                    },
                    label = { Text("Jumlah Setoran (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error!!,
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
                    if (amount == null || amount <= 0L) {
                        error = "Masukkan nominal setoran yang valid."
                    } else {
                        onConfirm(participantId, custodianId, amount, type, note.trim())
                    }
                },
            ) {
                Text("Simpan Setoran")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        },
    )
}

@Composable
private fun CashAdvanceDialog(
    participants: List<ParticipantEntity>,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, Long, String) -> Unit,
) {
    var recipientId by remember { mutableStateOf(participants.first().id) }
    var disburserId by remember { mutableStateOf<String?>(participants.firstOrNull { it.role == ParticipantRole.TREASURER }?.id) }
    var amountInput by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cairkan Uang Muka") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Penerima Uang Muka", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    participants.forEach { p ->
                        FilterChip(
                            selected = recipientId == p.id,
                            onClick = { recipientId = p.id },
                            label = { Text(p.displayName) },
                        )
                    }
                }
                Text("Dicairkan Oleh (opsional)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = disburserId == null,
                        onClick = { disburserId = null },
                        label = { Text("Kas Bersama") },
                    )
                    participants.forEach { p ->
                        FilterChip(
                            selected = disburserId == p.id,
                            onClick = { disburserId = p.id },
                            label = { Text(p.displayName) },
                        )
                    }
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        error = null
                    },
                    label = { Text("Nominal Uang Muka (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Keperluan / Catatan") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error!!,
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
                    if (amount == null || amount <= 0L) {
                        error = "Masukkan nominal uang muka yang valid."
                    } else {
                        onConfirm(recipientId, disburserId, amount, note.trim())
                    }
                },
            ) {
                Text("Cairkan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun LoanDialog(
    participants: List<ParticipantEntity>,
    onDismiss: () -> Unit,
    onConfirm: (String, String?, String, Long, Boolean, String) -> Unit,
) {
    val canPeerLoan = participants.size >= 2
    var borrowerId by remember { mutableStateOf(participants.first().id) }
    var sourceType by remember { mutableStateOf(LoanSourceType.SHARED_POOL) }
    var lenderId by remember {
        mutableStateOf(participants.firstOrNull { it.id != participants.first().id }?.id)
    }
    var outsideBudget by remember { mutableStateOf(false) }
    var amountInput by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pinjaman Sementara") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Peminjam", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    participants.forEach { p ->
                        FilterChip(
                            selected = borrowerId == p.id,
                            onClick = {
                                borrowerId = p.id
                                if (lenderId == p.id) {
                                    lenderId = participants.firstOrNull { it.id != p.id }?.id
                                }
                                error = null
                            },
                            label = { Text(p.displayName) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sourceType == LoanSourceType.SHARED_POOL,
                        onClick = {
                            sourceType = LoanSourceType.SHARED_POOL
                            outsideBudget = false
                            error = null
                        },
                        label = { Text("Dari Kas Bersama") },
                    )
                    FilterChip(
                        selected = sourceType == LoanSourceType.PARTICIPANT,
                        enabled = canPeerLoan,
                        onClick = {
                            sourceType = LoanSourceType.PARTICIPANT
                            if (lenderId == null || lenderId == borrowerId) {
                                lenderId = participants.firstOrNull { it.id != borrowerId }?.id
                            }
                            error = null
                        },
                        label = { Text("Antar Peserta") },
                    )
                }
                if (sourceType == LoanSourceType.PARTICIPANT) {
                    Text("Pemberi Pinjaman", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        participants.filter { it.id != borrowerId }.forEach { p ->
                            FilterChip(
                                selected = lenderId == p.id,
                                onClick = {
                                    lenderId = p.id
                                    error = null
                                },
                                label = { Text(p.displayName) },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = outsideBudget,
                        enabled = canPeerLoan,
                        onCheckedChange = { checked ->
                            outsideBudget = checked
                            if (checked) {
                                sourceType = LoanSourceType.PARTICIPANT
                                if (lenderId == null || lenderId == borrowerId) {
                                    lenderId = participants.firstOrNull { it.id != borrowerId }?.id
                                }
                            }
                            error = null
                        },
                    )
                    Text("Pinjaman di luar anggaran perjalanan (antar peserta)")
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        error = null
                    },
                    label = { Text("Pokok Pinjaman (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error!!,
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
                    when {
                        amount == null || amount <= 0L -> {
                            error = "Masukkan nominal pinjaman yang valid."
                        }
                        sourceType == LoanSourceType.PARTICIPANT && (lenderId == null || lenderId == borrowerId) -> {
                            error = "Pilih pemberi pinjaman yang berbeda dari peminjam."
                        }
                        else -> {
                            onConfirm(
                                borrowerId,
                                if (sourceType == LoanSourceType.PARTICIPANT) lenderId else null,
                                sourceType,
                                amount,
                                outsideBudget,
                                note.trim(),
                            )
                        }
                    }
                },
            ) {
                Text("Simpan Pinjaman")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun ReallocationDialog(
    participants: List<ParticipantEntity>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, String) -> Unit,
) {
    var fromId by remember { mutableStateOf(participants.first().id) }
    var toId by remember { mutableStateOf(participants.first { it.id != participants.first().id }.id) }
    var amountInput by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Realokasi Permanen") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Realokasi permanen memindahkan kepemilikan alokasi secara tetap (bukan pinjaman).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Dari Peserta", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    participants.forEach { p ->
                        FilterChip(
                            selected = fromId == p.id,
                            onClick = {
                                fromId = p.id
                                if (toId == p.id) {
                                    toId = participants.first { it.id != p.id }.id
                                }
                                error = null
                            },
                            label = { Text(p.displayName) },
                        )
                    }
                }
                Text("Ke Peserta", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    participants.filter { it.id != fromId }.forEach { p ->
                        FilterChip(
                            selected = toId == p.id,
                            onClick = {
                                toId = p.id
                                error = null
                            },
                            label = { Text(p.displayName) },
                        )
                    }
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        error = null
                    },
                    label = { Text("Nominal Realokasi (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error!!,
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
                    when {
                        amount == null || amount <= 0L -> {
                            error = "Masukkan nominal realokasi yang valid."
                        }
                        fromId == toId -> {
                            error = "Peserta pengirim dan penerima realokasi harus berbeda."
                        }
                        else -> {
                            onConfirm(fromId, toId, amount, note.trim())
                        }
                    }
                },
            ) {
                Text("Konfirmasi Realokasi")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun SettlePersonalAdvanceDialog(
    advance: PersonalAdvanceEntity,
    payerName: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, String) -> Unit,
) {
    val remaining = advance.amountRupiah - advance.settledAmountRupiah
    var amountInput by remember(advance.id) { mutableStateOf(remaining.toString()) }
    var sourceType by remember(advance.id) { mutableStateOf(ReimbursementSource.SHARED_CASH) }
    var note by remember(advance.id) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konfirmasi Penggantian Talangan") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Penggantian dana talangan untuk $payerName. Sisa belum diganti: ${RupiahFormatter.format(remaining)}. Penggantian tidak menggandakan total pengeluaran.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("Sumber Penggantian", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = sourceType == ReimbursementSource.SHARED_CASH,
                        onClick = { sourceType = ReimbursementSource.SHARED_CASH },
                        label = { Text("Kas Bersama") },
                    )
                    FilterChip(
                        selected = sourceType == ReimbursementSource.PARTICIPANT_DIRECT,
                        onClick = { sourceType = ReimbursementSource.PARTICIPANT_DIRECT },
                        label = { Text("Langsung Antar Peserta") },
                    )
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        error = null
                    },
                    label = { Text("Nominal Penggantian (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error!!,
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
                    when {
                        amount == null || amount <= 0L -> error = "Masukkan nominal penggantian yang valid."
                        amount > remaining -> error = "Nominal melebihi sisa talangan (${RupiahFormatter.format(remaining)})."
                        else -> onConfirm(amount, sourceType, note.trim())
                    }
                },
            ) {
                Text("Konfirmasi Ganti")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun ReturnCashAdvanceDialog(
    cashAdvance: CashAdvanceEntity,
    holderName: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit,
) {
    val remaining = cashAdvance.amountRupiah - cashAdvance.reconciledExpenseAmountRupiah - cashAdvance.returnedCashAmountRupiah
    var amountInput by remember(cashAdvance.id) { mutableStateOf(remaining.toString()) }
    var note by remember(cashAdvance.id) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konfirmasi Pengembalian Uang Muka") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Pengembalian sisa uang muka dari $holderName ke kas bersama. Sisa belum dipakai: ${RupiahFormatter.format(remaining)}.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        error = null
                    },
                    label = { Text("Nominal Dikembalikan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error!!,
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
                    when {
                        amount == null || amount <= 0L -> error = "Masukkan nominal pengembalian yang valid."
                        amount > remaining -> error = "Nominal melebihi sisa uang muka (${RupiahFormatter.format(remaining)})."
                        else -> onConfirm(amount, note.trim())
                    }
                },
            ) {
                Text("Konfirmasi Kembalikan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun RepayLoanDialog(
    loan: LoanEntity,
    borrowerName: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit,
) {
    val remaining = loan.principalAmountRupiah - loan.repaidAmountRupiah
    var amountInput by remember(loan.id) { mutableStateOf(remaining.toString()) }
    var note by remember(loan.id) { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konfirmasi Pembayaran Pinjaman") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Pembayaran pinjaman oleh $borrowerName. Sisa pokok pinjaman: ${RupiahFormatter.format(remaining)}.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        error = null
                    },
                    label = { Text("Nominal Pembayaran (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error!!,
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
                    when {
                        amount == null || amount <= 0L -> error = "Masukkan nominal pembayaran yang valid."
                        amount > remaining -> error = "Nominal melebihi sisa pinjaman (${RupiahFormatter.format(remaining)})."
                        else -> onConfirm(amount, note.trim())
                    }
                },
            ) {
                Text("Konfirmasi Bayar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
private fun ReverseExpenseConfirmationDialog(
    expense: ExpenseEntity,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konfirmasi Pembalikan Pengeluaran") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Pengeluaran '${expense.title}' (${RupiahFormatter.format(expense.totalAmountRupiah)}) tidak akan dihapus secara diam-diam. Sistem akan menambahkan entri pembalikan resmi pada buku besar.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Alasan Pembatalan") },
                    placeholder = { Text("Contoh: salah nominal") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(reason.trim()) }) {
                Text("Ya, Buat Pembalikan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
