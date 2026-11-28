package com.silentdt.rovela.data.backup

import com.silentdt.rovela.data.local.entity.ContributionType
import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.LoanSourceType
import com.silentdt.rovela.data.local.entity.PaymentSource
import com.silentdt.rovela.data.local.entity.ReimbursementSource
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

class RovelaBackupManager(
    private val backupStore: RovelaBackupStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    suspend fun exportToJson(): Result<String> {
        return try {
            val payload = backupStore.readFullBackupPayload(exportedAtMillis = clock())
            validatePayload(payload)
            Result.success(json.encodeToString(RovelaBackupPayload.serializer(), payload))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(
                BackupException(
                    "Gagal mengekspor cadangan ROVELA: ${t.message ?: "terjadi kesalahan tak terduga."}",
                    t,
                )
            )
        }
    }

    suspend fun parseAndValidateBackup(rawJson: String): Result<RovelaBackupPayload> {
        return try {
            if (rawJson.isBlank()) {
                throw BackupException("Isi berkas cadangan kosong.")
            }
            val payload = json.decodeFromString(RovelaBackupPayload.serializer(), rawJson)
            validatePayload(payload)
            Result.success(payload)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(
                BackupException(
                    "Berkas cadangan tidak valid: ${t.message ?: "format JSON tidak dikenali."}",
                    t,
                )
            )
        }
    }

    suspend fun importFromJson(rawJson: String): Result<BackupRestoreSummary> {
        return try {
            if (rawJson.isBlank()) {
                throw BackupException("Isi berkas cadangan kosong.")
            }
            val payload = json.decodeFromString(RovelaBackupPayload.serializer(), rawJson)
            validatePayload(payload)
            backupStore.replaceAllFromBackup(payload)
            Result.success(
                BackupRestoreSummary(
                    tripCount = payload.trips.size,
                    participantCount = payload.participants.size,
                    contributionCount = payload.contributions.size,
                    expenseCount = payload.expenses.size,
                    ledgerEntryCount = payload.ledgerEntries.size,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(
                BackupException(
                    "Gagal memulihkan cadangan ROVELA: ${t.message ?: "data tidak dapat diproses."}",
                    t,
                )
            )
        }
    }

    private fun validatePayload(payload: RovelaBackupPayload) {
        if (payload.appId != RovelaBackupPayload.EXPECTED_APP_ID) {
            throw BackupException(
                "Identitas aplikasi cadangan tidak cocok (${payload.appId}). Harus ${RovelaBackupPayload.EXPECTED_APP_ID}."
            )
        }
        if (payload.schemaVersion != RovelaBackupPayload.CURRENT_BACKUP_SCHEMA_VERSION) {
            throw BackupException(
                "Versi skema cadangan ${payload.schemaVersion} tidak didukung (didukung: versi ${RovelaBackupPayload.CURRENT_BACKUP_SCHEMA_VERSION})."
            )
        }

        val tripIds = payload.trips.map { it.id }.toSet()
        if (tripIds.size != payload.trips.size) {
            throw BackupException("Ditemukan ID perjalanan duplikat pada cadangan.")
        }

        val participantById = payload.participants.associateBy { it.id }
        if (participantById.size != payload.participants.size) {
            throw BackupException("Ditemukan ID peserta duplikat pada cadangan.")
        }
        payload.participants.forEach { participant ->
            if (participant.tripId !in tripIds) {
                throw BackupException("Peserta ${participant.displayName} merujuk ke perjalanan yang tidak ada.")
            }
        }

        val contributionIds = mutableSetOf<String>()
        payload.contributions.forEach { contribution ->
            if (!contributionIds.add(contribution.id)) {
                throw BackupException("Ditemukan ID setoran duplikat: ${contribution.id}.")
            }
            val participant = participantById[contribution.participantId]
            if (contribution.tripId !in tripIds || participant == null || participant.tripId != contribution.tripId) {
                throw BackupException("Setoran ${contribution.id} memiliki referensi perjalanan/peserta tidak valid.")
            }
            if (contribution.custodianParticipantId != null) {
                val custodian = participantById[contribution.custodianParticipantId]
                if (custodian == null || custodian.tripId != contribution.tripId) {
                    throw BackupException("Pemegang kas pada setoran ${contribution.id} tidak valid.")
                }
            }
            if (contribution.amountRupiah <= 0L) {
                throw BackupException("Jumlah setoran ${contribution.id} harus lebih dari Rp0.")
            }
            if (contribution.contributionType !in setOf(ContributionType.INITIAL_DEPOSIT, ContributionType.TOP_UP)) {
                throw BackupException("Jenis setoran tidak didukung: ${contribution.contributionType}.")
            }
        }

        val cashAdvanceById = payload.cashAdvances.associateBy { it.id }
        if (cashAdvanceById.size != payload.cashAdvances.size) {
            throw BackupException("Ditemukan ID uang muka duplikat pada cadangan.")
        }
        payload.cashAdvances.forEach { ca ->
            val recipient = participantById[ca.recipientParticipantId]
            if (ca.tripId !in tripIds || recipient == null || recipient.tripId != ca.tripId) {
                throw BackupException("Uang muka ${ca.id} memiliki referensi tidak valid.")
            }
            if (ca.disbursedByParticipantId != null) {
                val disburser = participantById[ca.disbursedByParticipantId]
                if (disburser == null || disburser.tripId != ca.tripId) {
                    throw BackupException("Pencair uang muka ${ca.id} tidak valid.")
                }
            }
            if (ca.amountRupiah <= 0L || ca.reconciledExpenseAmountRupiah < 0L || ca.returnedCashAmountRupiah < 0L) {
                throw BackupException("Nilai uang muka ${ca.id} tidak valid.")
            }
            if (ca.reconciledExpenseAmountRupiah + ca.returnedCashAmountRupiah > ca.amountRupiah) {
                throw BackupException("Rekonsiliasi uang muka ${ca.id} melebihi jumlah uang muka.")
            }
        }

        val expenseIds = payload.expenses.map { it.id }.toSet()
        if (expenseIds.size != payload.expenses.size) {
            throw BackupException("Ditemukan ID pengeluaran duplikat pada cadangan.")
        }

        val allocationsByExpense = payload.allocations.groupBy { it.expenseId }
        payload.expenses.forEach { expense ->
            val payer = participantById[expense.payerParticipantId]
            if (expense.tripId !in tripIds || payer == null || payer.tripId != expense.tripId) {
                throw BackupException("Pengeluaran '${expense.title}' memiliki referensi tidak valid.")
            }
            if (expense.totalAmountRupiah <= 0L) {
                throw BackupException("Nominal pengeluaran '${expense.title}' harus lebih dari Rp0.")
            }
            if (expense.expenseScope !in setOf(ExpenseScope.PERSONAL, ExpenseScope.SHARED_ALL, ExpenseScope.SHARED_SELECTED)) {
                throw BackupException("Cakupan pengeluaran tidak valid: ${expense.expenseScope}.")
            }
            if (expense.paymentSource !in setOf(PaymentSource.SHARED_CASH, PaymentSource.PERSONAL_CASH, PaymentSource.ADVANCE_FUND)) {
                throw BackupException("Sumber dana tidak valid: ${expense.paymentSource}.")
            }
            if (expense.paymentSource == PaymentSource.ADVANCE_FUND) {
                val linkedAdvance = expense.cashAdvanceId?.let { cashAdvanceById[it] }
                if (linkedAdvance == null || linkedAdvance.tripId != expense.tripId) {
                    throw BackupException("Pengeluaran '${expense.title}' merujuk ke uang muka yang tidak valid.")
                }
            }
            val expenseAllocs = allocationsByExpense[expense.id].orEmpty()
            if (expenseAllocs.isEmpty()) {
                throw BackupException("Pengeluaran '${expense.title}' tidak memiliki rincian alokasi peserta.")
            }
            val allocSum = expenseAllocs.sumOf { it.allocatedAmountRupiah }
            if (allocSum != expense.totalAmountRupiah) {
                throw BackupException("Total alokasi pengeluaran '${expense.title}' tidak cocok dengan jumlah pengeluaran.")
            }
        }

        val allocationIds = mutableSetOf<String>()
        val allocationPairs = mutableSetOf<Pair<String, String>>()
        payload.allocations.forEach { alloc ->
            if (!allocationIds.add(alloc.id)) {
                throw BackupException("Ditemukan ID alokasi duplikat: ${alloc.id}.")
            }
            if (!allocationPairs.add(alloc.expenseId to alloc.beneficiaryParticipantId)) {
                throw BackupException("Ditemukan alokasi duplikat untuk peserta ${alloc.beneficiaryParticipantId} pada pengeluaran ${alloc.expenseId}.")
            }
            val beneficiary = participantById[alloc.beneficiaryParticipantId]
            if (alloc.tripId !in tripIds || alloc.expenseId !in expenseIds || beneficiary == null || beneficiary.tripId != alloc.tripId) {
                throw BackupException("Alokasi ${alloc.id} memiliki referensi tidak valid.")
            }
            if (alloc.allocatedAmountRupiah < 0L) {
                throw BackupException("Alokasi ${alloc.id} tidak boleh bernilai negatif.")
            }
        }

        val seenAdvanceExpenseIds = mutableSetOf<String>()
        val personalAdvanceIds = mutableSetOf<String>()
        payload.personalAdvances.forEach { advance ->
            if (!personalAdvanceIds.add(advance.id)) {
                throw BackupException("Ditemukan ID talangan pribadi duplikat: ${advance.id}.")
            }
            if (!seenAdvanceExpenseIds.add(advance.expenseId)) {
                throw BackupException("Ditemukan talangan pribadi duplikat untuk pengeluaran ${advance.expenseId}.")
            }
            val payer = participantById[advance.payerParticipantId]
            if (advance.tripId !in tripIds || advance.expenseId !in expenseIds || payer == null || payer.tripId != advance.tripId) {
                throw BackupException("Talangan pribadi ${advance.id} memiliki referensi tidak valid.")
            }
            if (advance.amountRupiah <= 0L || advance.settledAmountRupiah < 0L || advance.settledAmountRupiah > advance.amountRupiah) {
                throw BackupException("Nilai talangan pribadi ${advance.id} tidak konsisten.")
            }
        }

        val loanIds = mutableSetOf<String>()
        payload.loans.forEach { loan ->
            if (!loanIds.add(loan.id)) {
                throw BackupException("Ditemukan ID pinjaman duplikat: ${loan.id}.")
            }
            val borrower = participantById[loan.borrowerParticipantId]
            if (loan.tripId !in tripIds || borrower == null || borrower.tripId != loan.tripId) {
                throw BackupException("Pinjaman ${loan.id} memiliki referensi tidak valid.")
            }
            if (loan.lenderParticipantId != null) {
                val lender = participantById[loan.lenderParticipantId]
                if (lender == null || lender.tripId != loan.tripId) {
                    throw BackupException("Pemberi pinjaman pada ${loan.id} tidak valid.")
                }
            }
            if (loan.sourceType !in setOf(LoanSourceType.SHARED_POOL, LoanSourceType.PARTICIPANT)) {
                throw BackupException("Sumber pinjaman tidak valid: ${loan.sourceType}.")
            }
            if (loan.principalAmountRupiah <= 0L || loan.repaidAmountRupiah < 0L || loan.repaidAmountRupiah > loan.principalAmountRupiah) {
                throw BackupException("Nilai pinjaman ${loan.id} tidak konsisten.")
            }
        }

        val reallocationIds = mutableSetOf<String>()
        payload.reallocations.forEach { realloc ->
            if (!reallocationIds.add(realloc.id)) {
                throw BackupException("Ditemukan ID realokasi permanen duplikat: ${realloc.id}.")
            }
            val from = participantById[realloc.fromParticipantId]
            val to = participantById[realloc.toParticipantId]
            if (
                realloc.tripId !in tripIds ||
                from == null || from.tripId != realloc.tripId ||
                to == null || to.tripId != realloc.tripId
            ) {
                throw BackupException("Realokasi permanen ${realloc.id} memiliki referensi tidak valid.")
            }
            if (realloc.fromParticipantId == realloc.toParticipantId || realloc.amountRupiah <= 0L) {
                throw BackupException("Realokasi permanen ${realloc.id} tidak valid.")
            }
        }

        val reimbursementIds = mutableSetOf<String>()
        payload.reimbursements.forEach { reimb ->
            if (!reimbursementIds.add(reimb.id)) {
                throw BackupException("Ditemukan ID penggantian dana duplikat: ${reimb.id}.")
            }
            val recipient = participantById[reimb.recipientParticipantId]
            if (
                reimb.tripId !in tripIds ||
                reimb.personalAdvanceId !in personalAdvanceIds ||
                reimb.expenseId !in expenseIds ||
                recipient == null || recipient.tripId != reimb.tripId
            ) {
                throw BackupException("Penggantian dana ${reimb.id} memiliki referensi tidak valid.")
            }
            if (reimb.sourceType !in setOf(ReimbursementSource.SHARED_CASH, ReimbursementSource.PARTICIPANT_DIRECT)) {
                throw BackupException("Sumber penggantian dana tidak valid: ${reimb.sourceType}.")
            }
            if (reimb.amountRupiah <= 0L) {
                throw BackupException("Jumlah penggantian dana ${reimb.id} harus lebih dari Rp0.")
            }
        }

        val ledgerEntryIds = payload.ledgerEntries.map { it.id }.toSet()
        if (ledgerEntryIds.size != payload.ledgerEntries.size) {
            throw BackupException("Ditemukan ID entri buku besar duplikat pada cadangan.")
        }
        payload.ledgerEntries.forEach { entry ->
            if (entry.tripId !in tripIds) {
                throw BackupException("Entri buku besar ${entry.id} merujuk ke perjalanan tidak valid.")
            }
            if (entry.participantId != null) {
                val participant = participantById[entry.participantId]
                if (participant == null || participant.tripId != entry.tripId) {
                    throw BackupException("Entri buku besar ${entry.id} merujuk ke peserta tidak valid.")
                }
            }
            if (entry.reversalOfEntryId != null && entry.reversalOfEntryId !in ledgerEntryIds) {
                throw BackupException("Entri pembalikan ${entry.id} merujuk ke entri asal ${entry.reversalOfEntryId} yang tidak ada.")
            }
        }
    }
}
