package com.silentdt.rovela.data.repository

import androidx.room.withTransaction
import com.silentdt.rovela.data.backup.RovelaBackupPayload
import com.silentdt.rovela.data.local.RovelaDatabase
import com.silentdt.rovela.data.local.TripSnapshot
import com.silentdt.rovela.data.local.entity.CashAdvanceEntity
import com.silentdt.rovela.data.local.entity.CashAdvanceStatus
import com.silentdt.rovela.data.local.entity.ContributionEntity
import com.silentdt.rovela.data.local.entity.ExpenseAllocationEntity
import com.silentdt.rovela.data.local.entity.ExpenseEntity
import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.LedgerEntryEntity
import com.silentdt.rovela.data.local.entity.LedgerEntryType
import com.silentdt.rovela.data.local.entity.LoanEntity
import com.silentdt.rovela.data.local.entity.LoanSourceType
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.PaymentSource
import com.silentdt.rovela.data.local.entity.PersonalAdvanceEntity
import com.silentdt.rovela.data.local.entity.ReallocationEntity
import com.silentdt.rovela.data.local.entity.ReimbursementEntity
import com.silentdt.rovela.data.local.entity.ReimbursementSource
import com.silentdt.rovela.data.local.entity.RelatedEntityType
import com.silentdt.rovela.data.local.entity.SettlementStatus
import com.silentdt.rovela.data.local.entity.TripEntity
import com.silentdt.rovela.data.local.entity.TripStatus
import com.silentdt.rovela.domain.finance.AllocationCalculator
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest

class LocalRovelaRepository(
    private val database: RovelaDatabase,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : RovelaRepository {

    private val tripDao = database.tripDao()
    private val participantDao = database.participantDao()
    private val contributionDao = database.contributionDao()
    private val expenseDao = database.expenseDao()
    private val personalAdvanceDao = database.personalAdvanceDao()
    private val cashAdvanceDao = database.cashAdvanceDao()
    private val loanDao = database.loanDao()
    private val reallocationDao = database.reallocationDao()
    private val reimbursementDao = database.reimbursementDao()
    private val ledgerDao = database.ledgerDao()

    override fun observeTrips(): Flow<List<TripEntity>> = tripDao.observeAllTrips()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeTripSnapshot(tripId: String): Flow<TripSnapshot?> {
        val triggerFlow = combine(
            tripDao.observeTripById(tripId),
            participantDao.observeParticipantsForTrip(tripId),
            contributionDao.observeContributionsForTrip(tripId),
            expenseDao.observeExpensesForTrip(tripId),
            ledgerDao.observeLedgerEntriesForTrip(tripId),
        ) { trip, _, _, _, _ -> trip?.id }

        return triggerFlow.mapLatest { existingTripId ->
            if (existingTripId == null) null else getTripSnapshot(existingTripId)
        }
    }

    override suspend fun getTripSnapshot(tripId: String): TripSnapshot? {
        return database.withTransaction {
            val trip = tripDao.getTripById(tripId) ?: return@withTransaction null
            val participants = participantDao.getParticipantsForTrip(tripId)
            val contributions = contributionDao.getContributionsForTrip(tripId)
            val expenses = expenseDao.getExpensesForTrip(tripId)
            val allocations = expenseDao.getAllocationsForTrip(tripId)
            val personalAdvances = personalAdvanceDao.getPersonalAdvancesForTrip(tripId)
            val cashAdvances = cashAdvanceDao.getCashAdvancesForTrip(tripId)
            val loans = loanDao.getLoansForTrip(tripId)
            val reallocations = reallocationDao.getReallocationsForTrip(tripId)
            val reimbursements = reimbursementDao.getReimbursementsForTrip(tripId)
            val ledgerEntries = ledgerDao.getLedgerEntriesForTrip(tripId)

            TripSnapshot(
                trip = trip,
                participants = participants,
                contributions = contributions,
                expenses = expenses,
                allocations = allocations,
                personalAdvances = personalAdvances,
                cashAdvances = cashAdvances,
                loans = loans,
                reallocations = reallocations,
                reimbursements = reimbursements,
                ledgerEntries = ledgerEntries,
            )
        }
    }

    override suspend fun createTrip(
        title: String,
        destination: String,
        startDateMillis: Long?,
        endDateMillis: Long?,
        notes: String,
    ): TripEntity {
        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty()) { "Judul perjalanan wajib diisi." }
        if (startDateMillis != null && endDateMillis != null) {
            require(endDateMillis >= startDateMillis) {
                "Tanggal selesai tidak boleh mendahului tanggal mulai."
            }
        }
        val now = clock()
        val trip = TripEntity(
            id = idGenerator(),
            title = trimmedTitle,
            destination = destination.trim(),
            startDateMillis = startDateMillis,
            endDateMillis = endDateMillis,
            status = TripStatus.ACTIVE,
            notes = notes.trim(),
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        database.withTransaction {
            tripDao.insertTrip(trip)
        }
        return trip
    }

    override suspend fun updateTrip(
        tripId: String,
        title: String,
        destination: String,
        startDateMillis: Long?,
        endDateMillis: Long?,
        notes: String,
    ): TripEntity {
        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty()) { "Judul perjalanan wajib diisi." }
        if (startDateMillis != null && endDateMillis != null) {
            require(endDateMillis >= startDateMillis) {
                "Tanggal selesai tidak boleh mendahului tanggal mulai."
            }
        }
        val now = clock()
        lateinit var updated: TripEntity
        database.withTransaction {
            val existing = tripDao.getTripById(tripId)
                ?: throw IllegalArgumentException("Perjalanan tidak ditemukan.")
            updated = existing.copy(
                title = trimmedTitle,
                destination = destination.trim(),
                startDateMillis = startDateMillis,
                endDateMillis = endDateMillis,
                notes = notes.trim(),
                updatedAtMillis = now,
            )
            tripDao.updateTrip(updated)
        }
        return updated
    }

    override suspend fun updateTripStatus(tripId: String, status: String) {
        require(status in setOf(TripStatus.ACTIVE, TripStatus.CLOSED, TripStatus.ARCHIVED)) {
            "Status perjalanan tidak valid: $status"
        }
        database.withTransaction {
            val trip = tripDao.getTripById(tripId)
                ?: throw IllegalArgumentException("Perjalanan tidak ditemukan.")
            tripDao.updateTrip(trip.copy(status = status, updatedAtMillis = clock()))
        }
    }

    override suspend fun addParticipant(
        tripId: String,
        displayName: String,
        role: String,
    ): ParticipantEntity {
        val trimmedName = displayName.trim()
        require(trimmedName.isNotEmpty()) { "Nama peserta wajib diisi." }
        val now = clock()
        val participant = ParticipantEntity(
            id = idGenerator(),
            tripId = tripId,
            displayName = trimmedName,
            role = role,
            isActive = true,
            createdAtMillis = now,
        )
        database.withTransaction {
            val trip = tripDao.getTripById(tripId)
                ?: throw IllegalArgumentException("Perjalanan tidak ditemukan.")
            participantDao.insertParticipant(participant)
            tripDao.updateTrip(trip.copy(updatedAtMillis = now))
        }
        return participant
    }

    override suspend fun setParticipantActive(participantId: String, isActive: Boolean) {
        database.withTransaction {
            val participant = participantDao.getParticipantById(participantId)
                ?: throw IllegalArgumentException("Peserta tidak ditemukan.")
            participantDao.updateParticipant(participant.copy(isActive = isActive))
            val trip = tripDao.getTripById(participant.tripId)
            if (trip != null) {
                tripDao.updateTrip(trip.copy(updatedAtMillis = clock()))
            }
        }
    }

    override suspend fun recordContribution(
        tripId: String,
        participantId: String,
        amountRupiah: Long,
        custodianParticipantId: String?,
        contributionType: String,
        dateMillis: Long,
        note: String,
    ): ContributionEntity {
        require(amountRupiah > 0L) { "Jumlah setoran harus lebih dari Rp0." }
        val now = clock()
        val contribution = ContributionEntity(
            id = idGenerator(),
            tripId = tripId,
            participantId = participantId,
            custodianParticipantId = custodianParticipantId,
            amountRupiah = amountRupiah,
            contributionType = contributionType,
            dateMillis = dateMillis,
            note = note.trim(),
            createdAtMillis = now,
        )
        database.withTransaction {
            val trip = tripDao.getTripById(tripId)
                ?: throw IllegalArgumentException("Perjalanan tidak ditemukan.")
            val participant = participantDao.getParticipantById(participantId)
                ?: throw IllegalArgumentException("Peserta penyetor tidak ditemukan.")
            require(participant.tripId == tripId) { "Peserta tidak terdaftar pada perjalanan ini." }
            if (custodianParticipantId != null) {
                val custodian = participantDao.getParticipantById(custodianParticipantId)
                    ?: throw IllegalArgumentException("Pemegang kas tidak ditemukan.")
                require(custodian.tripId == tripId) { "Pemegang kas bukan peserta perjalanan ini." }
            }

            contributionDao.insertContribution(contribution)
            ledgerDao.insertLedgerEntry(
                LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = tripId,
                    participantId = participantId,
                    entryType = LedgerEntryType.CONTRIBUTION,
                    cashDeltaRupiah = amountRupiah,
                    allocationDeltaRupiah = amountRupiah,
                    relatedEntityType = RelatedEntityType.CONTRIBUTION,
                    relatedEntityId = contribution.id,
                    description = "Setoran dari ${participant.displayName}" +
                        if (note.isNotBlank()) " — ${note.trim()}" else "",
                    timestampMillis = now,
                )
            )
            tripDao.updateTrip(trip.copy(updatedAtMillis = now))
        }
        return contribution
    }

    override suspend fun recordExpense(request: RecordExpenseRequest): ExpenseEntity {
        val preview = AllocationCalculator.buildExpensePreview(
            title = request.title,
            expenseScope = request.expenseScope,
            totalAmountRupiah = request.totalAmountRupiah,
            payerParticipantId = request.payerParticipantId,
            beneficiaryParticipantIds = request.beneficiaryParticipantIds,
            paymentSource = request.paymentSource,
        )

        val now = clock()
        val expenseId = idGenerator()
        val expense = ExpenseEntity(
            id = expenseId,
            tripId = request.tripId,
            title = preview.title,
            expenseScope = preview.expenseScope,
            totalAmountRupiah = preview.totalAmountRupiah,
            payerParticipantId = preview.payerParticipantId,
            paymentSource = preview.paymentSource,
            cashAdvanceId = request.cashAdvanceId,
            category = request.category,
            dateMillis = request.dateMillis,
            note = request.note.trim(),
            isReversed = false,
            createdAtMillis = now,
        )

        database.withTransaction {
            val trip = tripDao.getTripById(request.tripId)
                ?: throw IllegalArgumentException("Perjalanan tidak ditemukan.")
            val tripParticipants = participantDao.getParticipantsForTrip(request.tripId)
            val participantById = tripParticipants.associateBy { it.id }

            require(request.payerParticipantId in participantById) {
                "Pembayar bukan peserta perjalanan ini."
            }
            preview.allocations.forEach { allocation ->
                require(allocation.beneficiaryParticipantId in participantById) {
                    "Penerima manfaat ${allocation.beneficiaryParticipantId} bukan peserta perjalanan ini."
                }
            }

            if (request.paymentSource == PaymentSource.ADVANCE_FUND) {
                val advanceId = request.cashAdvanceId
                    ?: throw IllegalArgumentException("Pilih uang muka yang akan direkonsiliasi.")
                val cashAdvance = cashAdvanceDao.getById(advanceId)
                    ?: throw IllegalArgumentException("Uang muka tidak ditemukan.")
                require(cashAdvance.tripId == request.tripId) {
                    "Uang muka bukan milik perjalanan ini."
                }
                val remainingAdvance =
                    cashAdvance.amountRupiah - cashAdvance.reconciledExpenseAmountRupiah - cashAdvance.returnedCashAmountRupiah
                require(request.totalAmountRupiah <= remainingAdvance) {
                    "Jumlah pengeluaran melebihi sisa uang muka yang belum direkonsiliasi."
                }
                val updatedReconciled = cashAdvance.reconciledExpenseAmountRupiah + request.totalAmountRupiah
                val updatedStatus = if (updatedReconciled + cashAdvance.returnedCashAmountRupiah >= cashAdvance.amountRupiah) {
                    CashAdvanceStatus.RECONCILED
                } else {
                    CashAdvanceStatus.PARTIALLY_RECONCILED
                }
                cashAdvanceDao.updateCashAdvance(
                    cashAdvance.copy(
                        reconciledExpenseAmountRupiah = updatedReconciled,
                        status = updatedStatus,
                    )
                )
            }

            expenseDao.insertExpense(expense)

            val allocationEntities = preview.allocations.map { alloc ->
                ExpenseAllocationEntity(
                    id = idGenerator(),
                    tripId = request.tripId,
                    expenseId = expenseId,
                    beneficiaryParticipantId = alloc.beneficiaryParticipantId,
                    allocatedAmountRupiah = alloc.allocatedAmountRupiah,
                    remainderAssigned = alloc.remainderAssigned,
                )
            }
            expenseDao.insertAllocations(allocationEntities)

            val ledgerEntries = mutableListOf<LedgerEntryEntity>()
            val isSelfPaidOwnPersonal =
                request.expenseScope == ExpenseScope.PERSONAL &&
                    request.paymentSource == PaymentSource.PERSONAL_CASH &&
                    request.beneficiaryParticipantIds.singleOrNull() == request.payerParticipantId

            if (preview.sharedCashImpactRupiah != 0L) {
                ledgerEntries += LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = request.tripId,
                    participantId = request.payerParticipantId,
                    entryType = LedgerEntryType.SHARED_CASH_OUTFLOW,
                    cashDeltaRupiah = preview.sharedCashImpactRupiah,
                    relatedEntityType = RelatedEntityType.EXPENSE,
                    relatedEntityId = expenseId,
                    description = "Kas bersama keluar untuk ${expense.title}",
                    timestampMillis = now,
                )
            }

            allocationEntities.forEach { alloc ->
                val allocationDelta = if (isSelfPaidOwnPersonal) 0L else -alloc.allocatedAmountRupiah
                val beneficiaryName = participantById[alloc.beneficiaryParticipantId]?.displayName ?: ""
                ledgerEntries += LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = request.tripId,
                    participantId = alloc.beneficiaryParticipantId,
                    entryType = LedgerEntryType.EXPENSE_ALLOCATION,
                    allocationDeltaRupiah = allocationDelta,
                    relatedEntityType = RelatedEntityType.EXPENSE,
                    relatedEntityId = expenseId,
                    description = "Alokasi ${expense.title} untuk $beneficiaryName",
                    timestampMillis = now,
                )
            }

            if (preview.personalAdvanceCreatedRupiah > 0L) {
                val advance = PersonalAdvanceEntity(
                    id = idGenerator(),
                    tripId = request.tripId,
                    expenseId = expenseId,
                    payerParticipantId = request.payerParticipantId,
                    amountRupiah = preview.personalAdvanceCreatedRupiah,
                    settledAmountRupiah = 0L,
                    status = SettlementStatus.OPEN,
                    note = request.note.trim(),
                    createdAtMillis = now,
                )
                personalAdvanceDao.insertPersonalAdvance(advance)
                val payerName = participantById[request.payerParticipantId]?.displayName ?: ""
                ledgerEntries += LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = request.tripId,
                    participantId = request.payerParticipantId,
                    entryType = LedgerEntryType.PERSONAL_ADVANCE_CREATED,
                    receivableDeltaRupiah = preview.personalAdvanceCreatedRupiah,
                    relatedEntityType = RelatedEntityType.EXPENSE,
                    relatedEntityId = expenseId,
                    description = "Talangan pribadi oleh $payerName untuk ${expense.title}",
                    timestampMillis = now,
                )
            }

            if (preview.cashAdvanceReconciledRupiah > 0L) {
                ledgerEntries += LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = request.tripId,
                    participantId = request.payerParticipantId,
                    entryType = LedgerEntryType.CASH_ADVANCE_RECONCILED,
                    relatedEntityType = RelatedEntityType.EXPENSE,
                    relatedEntityId = expenseId,
                    description = "Rekonsiliasi uang muka untuk ${expense.title}",
                    timestampMillis = now,
                )
            }

            ledgerDao.insertLedgerEntries(ledgerEntries)
            tripDao.updateTrip(trip.copy(updatedAtMillis = now))
        }

        return expense
    }

    override suspend fun reverseExpense(expenseId: String, reason: String) {
        val trimmedReason = reason.trim().ifEmpty { "Pembatalan pengeluaran" }
        val now = clock()
        database.withTransaction {
            val expense = expenseDao.getExpenseById(expenseId)
                ?: throw IllegalArgumentException("Pengeluaran tidak ditemukan.")
            require(!expense.isReversed) { "Pengeluaran ini sudah dibatalkan sebelumnya." }

            val linkedAdvance = personalAdvanceDao.getByExpenseId(expenseId)
            if (linkedAdvance != null) {
                require(linkedAdvance.settledAmountRupiah == 0L) {
                    "Pengeluaran dengan talangan yang sudah diganti tidak dapat dibatalkan langsung."
                }
                personalAdvanceDao.updatePersonalAdvance(
                    linkedAdvance.copy(status = SettlementStatus.REVERSED)
                )
            }

            if (expense.paymentSource == PaymentSource.ADVANCE_FUND && expense.cashAdvanceId != null) {
                val cashAdvance = cashAdvanceDao.getById(expense.cashAdvanceId)
                if (cashAdvance != null) {
                    val updatedReconciled =
                        (cashAdvance.reconciledExpenseAmountRupiah - expense.totalAmountRupiah)
                            .coerceAtLeast(0L)
                    val updatedStatus = when {
                        updatedReconciled == 0L && cashAdvance.returnedCashAmountRupiah == 0L ->
                            CashAdvanceStatus.OPEN
                        updatedReconciled + cashAdvance.returnedCashAmountRupiah >= cashAdvance.amountRupiah ->
                            CashAdvanceStatus.RECONCILED
                        else -> CashAdvanceStatus.PARTIALLY_RECONCILED
                    }
                    cashAdvanceDao.updateCashAdvance(
                        cashAdvance.copy(
                            reconciledExpenseAmountRupiah = updatedReconciled,
                            status = updatedStatus,
                        )
                    )
                }
            }

            expenseDao.updateExpense(expense.copy(isReversed = true))

            val originalEntries = ledgerDao.getEntriesByRelatedEntityId(expenseId)
            val reversalEntries = originalEntries.map { original ->
                LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = original.tripId,
                    participantId = original.participantId,
                    entryType = LedgerEntryType.REVERSAL,
                    cashDeltaRupiah = -original.cashDeltaRupiah,
                    allocationDeltaRupiah = -original.allocationDeltaRupiah,
                    receivableDeltaRupiah = -original.receivableDeltaRupiah,
                    payableDeltaRupiah = -original.payableDeltaRupiah,
                    relatedEntityType = RelatedEntityType.EXPENSE,
                    relatedEntityId = expenseId,
                    reversalOfEntryId = original.id,
                    description = "Pembalikan (${trimmedReason}): ${original.description}",
                    timestampMillis = now,
                )
            }
            if (reversalEntries.isNotEmpty()) {
                ledgerDao.insertLedgerEntries(reversalEntries)
            }

            val trip = tripDao.getTripById(expense.tripId)
            if (trip != null) {
                tripDao.updateTrip(trip.copy(updatedAtMillis = now))
            }
        }
    }

    override suspend fun settlePersonalAdvance(
        personalAdvanceId: String,
        amountRupiah: Long,
        sourceType: String,
        dateMillis: Long,
        note: String,
    ): ReimbursementEntity {
        require(amountRupiah > 0L) { "Jumlah penggantian harus lebih dari Rp0." }
        require(sourceType in setOf(ReimbursementSource.SHARED_CASH, ReimbursementSource.PARTICIPANT_DIRECT)) {
            "Sumber penggantian tidak valid."
        }
        val now = clock()
        lateinit var reimbursement: ReimbursementEntity
        database.withTransaction {
            val advance = personalAdvanceDao.getById(personalAdvanceId)
                ?: throw IllegalArgumentException("Data talangan pribadi tidak ditemukan.")
            require(advance.status != SettlementStatus.REVERSED) {
                "Talangan yang sudah dibatalkan tidak dapat diganti."
            }
            val outstanding = advance.amountRupiah - advance.settledAmountRupiah
            require(amountRupiah <= outstanding) {
                "Jumlah penggantian melebihi sisa talangan yang belum diganti."
            }

            val newSettled = advance.settledAmountRupiah + amountRupiah
            val newStatus = if (newSettled >= advance.amountRupiah) {
                SettlementStatus.SETTLED
            } else {
                SettlementStatus.PARTIALLY_SETTLED
            }
            personalAdvanceDao.updatePersonalAdvance(
                advance.copy(settledAmountRupiah = newSettled, status = newStatus)
            )

            reimbursement = ReimbursementEntity(
                id = idGenerator(),
                tripId = advance.tripId,
                personalAdvanceId = advance.id,
                expenseId = advance.expenseId,
                recipientParticipantId = advance.payerParticipantId,
                amountRupiah = amountRupiah,
                sourceType = sourceType,
                dateMillis = dateMillis,
                note = note.trim(),
                createdAtMillis = now,
            )
            reimbursementDao.insertReimbursement(reimbursement)

            val recipient = participantDao.getParticipantById(advance.payerParticipantId)
            val cashDelta = if (sourceType == ReimbursementSource.SHARED_CASH) -amountRupiah else 0L
            ledgerDao.insertLedgerEntry(
                LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = advance.tripId,
                    participantId = advance.payerParticipantId,
                    entryType = LedgerEntryType.REIMBURSEMENT,
                    cashDeltaRupiah = cashDelta,
                    receivableDeltaRupiah = -amountRupiah,
                    relatedEntityType = RelatedEntityType.REIMBURSEMENT,
                    relatedEntityId = reimbursement.id,
                    description = "Penggantian talangan ke ${recipient?.displayName ?: advance.payerParticipantId}",
                    timestampMillis = now,
                )
            )

            val trip = tripDao.getTripById(advance.tripId)
            if (trip != null) {
                tripDao.updateTrip(trip.copy(updatedAtMillis = now))
            }
        }
        return reimbursement
    }

    override suspend fun disburseCashAdvance(
        tripId: String,
        recipientParticipantId: String,
        disbursedByParticipantId: String?,
        amountRupiah: Long,
        dateMillis: Long,
        note: String,
    ): CashAdvanceEntity {
        require(amountRupiah > 0L) { "Jumlah uang muka harus lebih dari Rp0." }
        val now = clock()
        val cashAdvance = CashAdvanceEntity(
            id = idGenerator(),
            tripId = tripId,
            recipientParticipantId = recipientParticipantId,
            disbursedByParticipantId = disbursedByParticipantId,
            amountRupiah = amountRupiah,
            reconciledExpenseAmountRupiah = 0L,
            returnedCashAmountRupiah = 0L,
            status = CashAdvanceStatus.OPEN,
            dateMillis = dateMillis,
            note = note.trim(),
            createdAtMillis = now,
        )
        database.withTransaction {
            val trip = tripDao.getTripById(tripId)
                ?: throw IllegalArgumentException("Perjalanan tidak ditemukan.")
            val recipient = participantDao.getParticipantById(recipientParticipantId)
                ?: throw IllegalArgumentException("Penerima uang muka tidak ditemukan.")
            require(recipient.tripId == tripId) { "Penerima bukan peserta perjalanan ini." }
            if (disbursedByParticipantId != null) {
                val disburser = participantDao.getParticipantById(disbursedByParticipantId)
                    ?: throw IllegalArgumentException("Pencair uang muka tidak ditemukan.")
                require(disburser.tripId == tripId) { "Pencair uang muka bukan peserta perjalanan ini." }
            }

            cashAdvanceDao.insertCashAdvance(cashAdvance)
            ledgerDao.insertLedgerEntry(
                LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = tripId,
                    participantId = recipientParticipantId,
                    entryType = LedgerEntryType.CASH_ADVANCE_DISBURSED,
                    cashDeltaRupiah = -amountRupiah,
                    relatedEntityType = RelatedEntityType.CASH_ADVANCE,
                    relatedEntityId = cashAdvance.id,
                    description = "Pencairan uang muka ke ${recipient.displayName}",
                    timestampMillis = now,
                )
            )
            tripDao.updateTrip(trip.copy(updatedAtMillis = now))
        }
        return cashAdvance
    }

    override suspend fun returnUnusedCashAdvance(
        cashAdvanceId: String,
        returnedAmountRupiah: Long,
        dateMillis: Long,
        note: String,
    ) {
        require(returnedAmountRupiah > 0L) { "Jumlah pengembalian harus lebih dari Rp0." }
        val now = clock()
        database.withTransaction {
            val cashAdvance = cashAdvanceDao.getById(cashAdvanceId)
                ?: throw IllegalArgumentException("Uang muka tidak ditemukan.")
            val remaining =
                cashAdvance.amountRupiah - cashAdvance.reconciledExpenseAmountRupiah - cashAdvance.returnedCashAmountRupiah
            require(returnedAmountRupiah <= remaining) {
                "Jumlah pengembalian melebihi sisa uang muka yang belum digunakan."
            }

            val updatedReturned = cashAdvance.returnedCashAmountRupiah + returnedAmountRupiah
            val updatedStatus = if (cashAdvance.reconciledExpenseAmountRupiah + updatedReturned >= cashAdvance.amountRupiah) {
                CashAdvanceStatus.RECONCILED
            } else {
                CashAdvanceStatus.PARTIALLY_RECONCILED
            }
            cashAdvanceDao.updateCashAdvance(
                cashAdvance.copy(
                    returnedCashAmountRupiah = updatedReturned,
                    status = updatedStatus,
                )
            )

            val recipient = participantDao.getParticipantById(cashAdvance.recipientParticipantId)
            ledgerDao.insertLedgerEntry(
                LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = cashAdvance.tripId,
                    participantId = cashAdvance.recipientParticipantId,
                    entryType = LedgerEntryType.CASH_ADVANCE_RETURNED,
                    cashDeltaRupiah = returnedAmountRupiah,
                    relatedEntityType = RelatedEntityType.CASH_ADVANCE,
                    relatedEntityId = cashAdvance.id,
                    description = "Pengembalian sisa uang muka dari ${recipient?.displayName ?: cashAdvance.recipientParticipantId}",
                    timestampMillis = now,
                )
            )

            val trip = tripDao.getTripById(cashAdvance.tripId)
            if (trip != null) {
                tripDao.updateTrip(trip.copy(updatedAtMillis = now))
            }
        }
    }

    override suspend fun recordLoan(
        tripId: String,
        borrowerParticipantId: String,
        lenderParticipantId: String?,
        sourceType: String,
        principalAmountRupiah: Long,
        isOutsideTripBudget: Boolean,
        dateMillis: Long,
        note: String,
    ): LoanEntity {
        require(principalAmountRupiah > 0L) { "Jumlah pinjaman harus lebih dari Rp0." }
        require(sourceType in setOf(LoanSourceType.SHARED_POOL, LoanSourceType.PARTICIPANT)) {
            "Sumber pinjaman tidak valid."
        }
        if (isOutsideTripBudget) {
            require(sourceType == LoanSourceType.PARTICIPANT) {
                "Pinjaman di luar anggaran perjalanan harus berasal dari antar peserta, bukan kas bersama."
            }
        }
        if (sourceType == LoanSourceType.PARTICIPANT) {
            require(!lenderParticipantId.isNullOrBlank()) { "Pilih pemberi pinjaman." }
            require(lenderParticipantId != borrowerParticipantId) {
                "Pemberi pinjaman dan peminjam tidak boleh sama."
            }
        }
        val now = clock()
        val loan = LoanEntity(
            id = idGenerator(),
            tripId = tripId,
            lenderParticipantId = if (sourceType == LoanSourceType.PARTICIPANT) lenderParticipantId else null,
            borrowerParticipantId = borrowerParticipantId,
            sourceType = sourceType,
            principalAmountRupiah = principalAmountRupiah,
            repaidAmountRupiah = 0L,
            isOutsideTripBudget = isOutsideTripBudget,
            status = SettlementStatus.OPEN,
            dateMillis = dateMillis,
            note = note.trim(),
            createdAtMillis = now,
        )
        database.withTransaction {
            val trip = tripDao.getTripById(tripId)
                ?: throw IllegalArgumentException("Perjalanan tidak ditemukan.")
            val borrower = participantDao.getParticipantById(borrowerParticipantId)
                ?: throw IllegalArgumentException("Peminjam tidak ditemukan.")
            require(borrower.tripId == tripId) { "Peminjam bukan peserta perjalanan ini." }
            if (sourceType == LoanSourceType.PARTICIPANT && lenderParticipantId != null) {
                val lender = participantDao.getParticipantById(lenderParticipantId)
                    ?: throw IllegalArgumentException("Pemberi pinjaman tidak ditemukan.")
                require(lender.tripId == tripId) { "Pemberi pinjaman bukan peserta perjalanan ini." }
            }

            loanDao.insertLoan(loan)

            val cashDelta = if (!isOutsideTripBudget && sourceType == LoanSourceType.SHARED_POOL) {
                -principalAmountRupiah
            } else {
                0L
            }
            val label = if (isOutsideTripBudget) "Pinjaman di luar anggaran perjalanan" else "Pinjaman sementara"
            ledgerDao.insertLedgerEntry(
                LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = tripId,
                    participantId = borrowerParticipantId,
                    entryType = LedgerEntryType.LOAN_CREATED,
                    cashDeltaRupiah = cashDelta,
                    payableDeltaRupiah = principalAmountRupiah,
                    relatedEntityType = RelatedEntityType.LOAN,
                    relatedEntityId = loan.id,
                    description = "$label untuk ${borrower.displayName}",
                    timestampMillis = now,
                )
            )
            tripDao.updateTrip(trip.copy(updatedAtMillis = now))
        }
        return loan
    }

    override suspend fun repayLoan(
        loanId: String,
        repaymentAmountRupiah: Long,
        dateMillis: Long,
        note: String,
    ) {
        require(repaymentAmountRupiah > 0L) { "Jumlah pelunasan harus lebih dari Rp0." }
        val now = clock()
        database.withTransaction {
            val loan = loanDao.getLoanById(loanId)
                ?: throw IllegalArgumentException("Pinjaman tidak ditemukan.")
            require(loan.status != SettlementStatus.REVERSED) {
                "Pinjaman yang sudah dibatalkan tidak dapat dilunasi."
            }
            val remaining = loan.principalAmountRupiah - loan.repaidAmountRupiah
            require(repaymentAmountRupiah <= remaining) {
                "Jumlah pelunasan melebihi sisa pokok pinjaman."
            }
            val updatedRepaid = loan.repaidAmountRupiah + repaymentAmountRupiah
            val updatedStatus = if (updatedRepaid >= loan.principalAmountRupiah) {
                SettlementStatus.SETTLED
            } else {
                SettlementStatus.PARTIALLY_SETTLED
            }
            loanDao.updateLoan(loan.copy(repaidAmountRupiah = updatedRepaid, status = updatedStatus))

            val borrower = participantDao.getParticipantById(loan.borrowerParticipantId)
            val cashDelta = if (!loan.isOutsideTripBudget && loan.sourceType == LoanSourceType.SHARED_POOL) {
                repaymentAmountRupiah
            } else {
                0L
            }
            ledgerDao.insertLedgerEntry(
                LedgerEntryEntity(
                    id = idGenerator(),
                    tripId = loan.tripId,
                    participantId = loan.borrowerParticipantId,
                    entryType = LedgerEntryType.LOAN_REPAYMENT,
                    cashDeltaRupiah = cashDelta,
                    payableDeltaRupiah = -repaymentAmountRupiah,
                    relatedEntityType = RelatedEntityType.LOAN,
                    relatedEntityId = loan.id,
                    description = "Pelunasan pinjaman oleh ${borrower?.displayName ?: loan.borrowerParticipantId}",
                    timestampMillis = now,
                )
            )

            val trip = tripDao.getTripById(loan.tripId)
            if (trip != null) {
                tripDao.updateTrip(trip.copy(updatedAtMillis = now))
            }
        }
    }

    override suspend fun recordPermanentReallocation(
        tripId: String,
        fromParticipantId: String,
        toParticipantId: String,
        amountRupiah: Long,
        dateMillis: Long,
        note: String,
    ): ReallocationEntity {
        require(amountRupiah > 0L) { "Jumlah realokasi harus lebih dari Rp0." }
        require(fromParticipantId != toParticipantId) {
            "Peserta sumber dan tujuan realokasi harus berbeda."
        }
        val now = clock()
        val reallocation = ReallocationEntity(
            id = idGenerator(),
            tripId = tripId,
            fromParticipantId = fromParticipantId,
            toParticipantId = toParticipantId,
            amountRupiah = amountRupiah,
            dateMillis = dateMillis,
            note = note.trim(),
            createdAtMillis = now,
        )
        database.withTransaction {
            val trip = tripDao.getTripById(tripId)
                ?: throw IllegalArgumentException("Perjalanan tidak ditemukan.")
            val from = participantDao.getParticipantById(fromParticipantId)
                ?: throw IllegalArgumentException("Peserta asal tidak ditemukan.")
            val to = participantDao.getParticipantById(toParticipantId)
                ?: throw IllegalArgumentException("Peserta tujuan tidak ditemukan.")
            require(from.tripId == tripId && to.tripId == tripId) {
                "Kedua peserta harus terdaftar pada perjalanan yang sama."
            }

            reallocationDao.insertReallocation(reallocation)
            ledgerDao.insertLedgerEntries(
                listOf(
                    LedgerEntryEntity(
                        id = idGenerator(),
                        tripId = tripId,
                        participantId = fromParticipantId,
                        entryType = LedgerEntryType.REALLOCATION_OUT,
                        allocationDeltaRupiah = -amountRupiah,
                        relatedEntityType = RelatedEntityType.REALLOCATION,
                        relatedEntityId = reallocation.id,
                        description = "Realokasi permanen ke ${to.displayName}",
                        timestampMillis = now,
                    ),
                    LedgerEntryEntity(
                        id = idGenerator(),
                        tripId = tripId,
                        participantId = toParticipantId,
                        entryType = LedgerEntryType.REALLOCATION_IN,
                        allocationDeltaRupiah = amountRupiah,
                        relatedEntityType = RelatedEntityType.REALLOCATION,
                        relatedEntityId = reallocation.id,
                        description = "Realokasi permanen dari ${from.displayName}",
                        timestampMillis = now,
                    ),
                )
            )
            tripDao.updateTrip(trip.copy(updatedAtMillis = now))
        }
        return reallocation
    }

    override suspend fun readFullBackupPayload(exportedAtMillis: Long): RovelaBackupPayload {
        return database.withTransaction {
            RovelaBackupPayload(
                schemaVersion = RovelaBackupPayload.CURRENT_BACKUP_SCHEMA_VERSION,
                appId = RovelaBackupPayload.EXPECTED_APP_ID,
                developerCredit = RovelaBackupPayload.EXPECTED_DEVELOPER_CREDIT,
                exportedAtMillis = exportedAtMillis,
                trips = tripDao.getAllTrips(),
                participants = participantDao.getAllParticipants(),
                contributions = contributionDao.getAllContributions(),
                expenses = expenseDao.getAllExpenses(),
                allocations = expenseDao.getAllAllocations(),
                personalAdvances = personalAdvanceDao.getAllPersonalAdvances(),
                cashAdvances = cashAdvanceDao.getAllCashAdvances(),
                loans = loanDao.getAllLoans(),
                reallocations = reallocationDao.getAllReallocations(),
                reimbursements = reimbursementDao.getAllReimbursements(),
                ledgerEntries = ledgerDao.getAllLedgerEntries(),
            )
        }
    }

    override suspend fun replaceAllFromBackup(payload: RovelaBackupPayload) {
        database.withTransaction {
            ledgerDao.deleteAllLedgerEntries()
            reimbursementDao.deleteAllReimbursements()
            reallocationDao.deleteAllReallocations()
            loanDao.deleteAllLoans()
            cashAdvanceDao.deleteAllCashAdvances()
            personalAdvanceDao.deleteAllPersonalAdvances()
            expenseDao.deleteAllAllocations()
            expenseDao.deleteAllExpenses()
            contributionDao.deleteAllContributions()
            participantDao.deleteAllParticipants()
            tripDao.deleteAllTrips()

            tripDao.insertTrips(payload.trips)
            participantDao.insertParticipants(payload.participants)
            contributionDao.insertContributions(payload.contributions)
            expenseDao.insertExpenses(payload.expenses)
            expenseDao.insertAllocations(payload.allocations)
            personalAdvanceDao.insertPersonalAdvances(payload.personalAdvances)
            cashAdvanceDao.insertCashAdvances(payload.cashAdvances)
            loanDao.insertLoans(payload.loans)
            reallocationDao.insertReallocations(payload.reallocations)
            reimbursementDao.insertReimbursements(payload.reimbursements)
            ledgerDao.insertLedgerEntries(payload.ledgerEntries)
        }
    }
}
