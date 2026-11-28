package com.silentdt.rovela.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.silentdt.rovela.data.backup.BackupRestoreSummary
import com.silentdt.rovela.data.backup.RovelaBackupManager
import com.silentdt.rovela.data.backup.RovelaBackupPayload
import com.silentdt.rovela.data.local.TripSnapshot
import com.silentdt.rovela.data.local.entity.ContributionType
import com.silentdt.rovela.data.local.entity.LoanSourceType
import com.silentdt.rovela.data.local.entity.ParticipantRole
import com.silentdt.rovela.data.local.entity.ReimbursementSource
import com.silentdt.rovela.data.local.entity.TripEntity
import com.silentdt.rovela.data.repository.RecordExpenseRequest
import com.silentdt.rovela.data.repository.RovelaRepository
import com.silentdt.rovela.domain.finance.FinancialLedgerEngine
import com.silentdt.rovela.domain.finance.TripFinancialSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RovelaScreen {
    TRIP_LIST,
    TRIP_DETAIL,
    BACKUP_RESTORE,
}

data class TripDetailUiState(
    val snapshot: TripSnapshot,
    val summary: TripFinancialSummary,
)

data class BackupUiState(
    val exportedJson: String = "",
    val validatedPayload: RovelaBackupPayload? = null,
    val lastRestoreSummary: BackupRestoreSummary? = null,
    val isBusy: Boolean = false,
)

data class RovelaUiFeedback(
    val message: String? = null,
    val isError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RovelaViewModel(
    private val repository: RovelaRepository,
    private val backupManager: RovelaBackupManager,
) : ViewModel() {

    private val _currentScreen = MutableStateFlow(RovelaScreen.TRIP_LIST)
    val currentScreen: StateFlow<RovelaScreen> = _currentScreen.asStateFlow()

    private val _selectedTripId = MutableStateFlow<String?>(null)
    val selectedTripId: StateFlow<String?> = _selectedTripId.asStateFlow()

    private val _backupState = MutableStateFlow(BackupUiState())
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private val _feedback = MutableStateFlow(RovelaUiFeedback())
    val feedback: StateFlow<RovelaUiFeedback> = _feedback.asStateFlow()

    val trips: StateFlow<List<TripEntity>> = repository.observeTrips()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selectedTripDetail: StateFlow<TripDetailUiState?> = _selectedTripId
        .flatMapLatest { tripId ->
            if (tripId == null) {
                flowOf(null)
            } else {
                repository.observeTripSnapshot(tripId).map { snapshot ->
                    snapshot?.let {
                        TripDetailUiState(
                            snapshot = it,
                            summary = FinancialLedgerEngine.calculateTripSummary(it),
                        )
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun openTrip(tripId: String) {
        _selectedTripId.value = tripId
        _currentScreen.value = RovelaScreen.TRIP_DETAIL
    }

    fun openTripList() {
        _currentScreen.value = RovelaScreen.TRIP_LIST
    }

    fun openBackupRestore() {
        _currentScreen.value = RovelaScreen.BACKUP_RESTORE
    }

    fun clearFeedback() {
        _feedback.value = RovelaUiFeedback()
    }

    fun createTrip(
        title: String,
        destination: String,
        startDateMillis: Long?,
        endDateMillis: Long?,
        notes: String,
    ) {
        runAction(successMessage = "Perjalanan berhasil dibuat.") {
            val trip = repository.createTrip(
                title = title,
                destination = destination,
                startDateMillis = startDateMillis,
                endDateMillis = endDateMillis,
                notes = notes,
            )
            _selectedTripId.value = trip.id
            _currentScreen.value = RovelaScreen.TRIP_DETAIL
        }
    }

    fun updateTrip(
        tripId: String,
        title: String,
        destination: String,
        startDateMillis: Long?,
        endDateMillis: Long?,
        notes: String,
    ) {
        runAction(successMessage = "Detail perjalanan berhasil diperbarui.") {
            repository.updateTrip(
                tripId = tripId,
                title = title,
                destination = destination,
                startDateMillis = startDateMillis,
                endDateMillis = endDateMillis,
                notes = notes,
            )
        }
    }

    fun updateTripStatus(tripId: String, status: String) {
        runAction(successMessage = "Status perjalanan diperbarui.") {
            repository.updateTripStatus(tripId, status)
        }
    }

    fun addParticipant(
        tripId: String,
        displayName: String,
        role: String = ParticipantRole.MEMBER,
    ) {
        runAction(successMessage = "Peserta berhasil ditambahkan.") {
            repository.addParticipant(tripId = tripId, displayName = displayName, role = role)
        }
    }

    fun setParticipantActive(participantId: String, isActive: Boolean) {
        val msg = if (isActive) {
            "Peserta diaktifkan kembali."
        } else {
            "Peserta dinonaktifkan. Riwayat keuangannya tetap tersimpan."
        }
        runAction(successMessage = msg) {
            repository.setParticipantActive(participantId, isActive)
        }
    }

    fun recordContribution(
        tripId: String,
        participantId: String,
        amountRupiah: Long,
        custodianParticipantId: String?,
        contributionType: String = ContributionType.INITIAL_DEPOSIT,
        dateMillis: Long,
        note: String,
    ) {
        runAction(successMessage = "Setoran berhasil dicatat ke kas & alokasi peserta.") {
            repository.recordContribution(
                tripId = tripId,
                participantId = participantId,
                amountRupiah = amountRupiah,
                custodianParticipantId = custodianParticipantId,
                contributionType = contributionType,
                dateMillis = dateMillis,
                note = note,
            )
        }
    }

    fun recordExpense(request: RecordExpenseRequest) {
        runAction(successMessage = "Pengeluaran dan alokasi peserta tersimpan.") {
            repository.recordExpense(request)
        }
    }

    fun reverseExpense(expenseId: String, reason: String) {
        runAction(successMessage = "Pengeluaran dibatalkan melalui entri pembalikan buku besar.") {
            repository.reverseExpense(expenseId = expenseId, reason = reason)
        }
    }

    fun settlePersonalAdvance(
        personalAdvanceId: String,
        amountRupiah: Long,
        sourceType: String = ReimbursementSource.SHARED_CASH,
        dateMillis: Long,
        note: String,
    ) {
        runAction(successMessage = "Penggantian talangan berhasil dicatat.") {
            repository.settlePersonalAdvance(
                personalAdvanceId = personalAdvanceId,
                amountRupiah = amountRupiah,
                sourceType = sourceType,
                dateMillis = dateMillis,
                note = note,
            )
        }
    }

    fun disburseCashAdvance(
        tripId: String,
        recipientParticipantId: String,
        disbursedByParticipantId: String?,
        amountRupiah: Long,
        dateMillis: Long,
        note: String,
    ) {
        runAction(successMessage = "Uang muka berhasil dicairkan.") {
            repository.disburseCashAdvance(
                tripId = tripId,
                recipientParticipantId = recipientParticipantId,
                disbursedByParticipantId = disbursedByParticipantId,
                amountRupiah = amountRupiah,
                dateMillis = dateMillis,
                note = note,
            )
        }
    }

    fun returnUnusedCashAdvance(
        cashAdvanceId: String,
        returnedAmountRupiah: Long,
        dateMillis: Long,
        note: String,
    ) {
        runAction(successMessage = "Pengembalian sisa uang muka dicatat.") {
            repository.returnUnusedCashAdvance(
                cashAdvanceId = cashAdvanceId,
                returnedAmountRupiah = returnedAmountRupiah,
                dateMillis = dateMillis,
                note = note,
            )
        }
    }

    fun recordLoan(
        tripId: String,
        borrowerParticipantId: String,
        lenderParticipantId: String?,
        sourceType: String = LoanSourceType.SHARED_POOL,
        principalAmountRupiah: Long,
        isOutsideTripBudget: Boolean,
        dateMillis: Long,
        note: String,
    ) {
        runAction(successMessage = "Pinjaman sementara berhasil dicatat.") {
            repository.recordLoan(
                tripId = tripId,
                borrowerParticipantId = borrowerParticipantId,
                lenderParticipantId = lenderParticipantId,
                sourceType = sourceType,
                principalAmountRupiah = principalAmountRupiah,
                isOutsideTripBudget = isOutsideTripBudget,
                dateMillis = dateMillis,
                note = note,
            )
        }
    }

    fun repayLoan(
        loanId: String,
        repaymentAmountRupiah: Long,
        dateMillis: Long,
        note: String,
    ) {
        runAction(successMessage = "Pelunasan pinjaman berhasil dicatat.") {
            repository.repayLoan(
                loanId = loanId,
                repaymentAmountRupiah = repaymentAmountRupiah,
                dateMillis = dateMillis,
                note = note,
            )
        }
    }

    fun recordPermanentReallocation(
        tripId: String,
        fromParticipantId: String,
        toParticipantId: String,
        amountRupiah: Long,
        dateMillis: Long,
        note: String,
    ) {
        runAction(successMessage = "Realokasi permanen berhasil dicatat.") {
            repository.recordPermanentReallocation(
                tripId = tripId,
                fromParticipantId = fromParticipantId,
                toParticipantId = toParticipantId,
                amountRupiah = amountRupiah,
                dateMillis = dateMillis,
                note = note,
            )
        }
    }

    fun exportBackup() {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true) }
            try {
                val result = backupManager.exportToJson()
                result.fold(
                    onSuccess = { json ->
                        _backupState.update { it.copy(exportedJson = json, isBusy = false) }
                        _feedback.value = RovelaUiFeedback("Cadangan JSON berhasil dibuat.")
                    },
                    onFailure = { err ->
                        _backupState.update { it.copy(isBusy = false) }
                        _feedback.value = RovelaUiFeedback(
                            message = err.message ?: "Gagal mengekspor cadangan.",
                            isError = true,
                        )
                    },
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun validateBackupJson(rawJson: String) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true, validatedPayload = null) }
            try {
                val result = backupManager.parseAndValidateBackup(rawJson)
                result.fold(
                    onSuccess = { payload ->
                        _backupState.update { it.copy(validatedPayload = payload, isBusy = false) }
                        _feedback.value = RovelaUiFeedback(
                            "Validasi berhasil: ${payload.trips.size} perjalanan siap dipulihkan."
                        )
                    },
                    onFailure = { err ->
                        _backupState.update { it.copy(validatedPayload = null, isBusy = false) }
                        _feedback.value = RovelaUiFeedback(
                            message = err.message ?: "Cadangan tidak valid.",
                            isError = true,
                        )
                    },
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun confirmImportBackup(rawJson: String) {
        viewModelScope.launch {
            _backupState.update { it.copy(isBusy = true) }
            try {
                val result = backupManager.importFromJson(rawJson)
                result.fold(
                    onSuccess = { summary ->
                        _selectedTripId.value = null
                        _backupState.update {
                            it.copy(
                                isBusy = false,
                                validatedPayload = null,
                                lastRestoreSummary = summary,
                            )
                        }
                        _feedback.value = RovelaUiFeedback(
                            "Pemulihan selesai: ${summary.tripCount} perjalanan, ${summary.expenseCount} pengeluaran."
                        )
                    },
                    onFailure = { err ->
                        _backupState.update { it.copy(isBusy = false) }
                        _feedback.value = RovelaUiFeedback(
                            message = err.message ?: "Gagal memulihkan cadangan.",
                            isError = true,
                        )
                    },
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun runAction(
        successMessage: String,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                block()
                _feedback.value = RovelaUiFeedback(successMessage)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _feedback.value = RovelaUiFeedback(
                    message = t.message ?: "Terjadi kesalahan saat menyimpan data.",
                    isError = true,
                )
            }
        }
    }

    companion object {
        fun factory(
            repository: RovelaRepository,
            backupManager: RovelaBackupManager,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(RovelaViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return RovelaViewModel(repository = repository, backupManager = backupManager) as T
            }
        }
    }
}
