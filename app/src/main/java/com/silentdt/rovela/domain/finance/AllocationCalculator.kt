package com.silentdt.rovela.domain.finance

import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.PaymentSource

data class BeneficiaryAllocation(
    val beneficiaryParticipantId: String,
    val allocatedAmountRupiah: Long,
    val remainderAssigned: Boolean,
)

data class ExpensePreview(
    val title: String,
    val expenseScope: String,
    val totalAmountRupiah: Long,
    val payerParticipantId: String,
    val paymentSource: String,
    val allocations: List<BeneficiaryAllocation>,
    val sharedCashImpactRupiah: Long,
    val personalAdvanceCreatedRupiah: Long,
    val cashAdvanceReconciledRupiah: Long,
    val personalPaidBySharedCashObligationRupiah: Long,
    val balanceImpactDescription: String,
)

/**
 * Pure integer Rupiah allocation calculator.
 *
 * Remainder rule (deterministic):
 * 1. Beneficiaries are sorted ascending by participantId.
 * 2. Each beneficiary receives `base = totalAmountRupiah / count`.
 * 3. `remainder = (totalAmountRupiah % count).toInt()`.
 * 4. The first `remainder` beneficiaries in the sorted list receive `+1L` Rupiah
 *    and are marked `remainderAssigned = true`.
 * 5. Sum of all allocations ALWAYS equals `totalAmountRupiah` exactly.
 */
object AllocationCalculator {

    fun calculateEqualAllocations(
        totalAmountRupiah: Long,
        beneficiaryParticipantIds: List<String>,
    ): List<BeneficiaryAllocation> {
        require(totalAmountRupiah > 0L) {
            "Jumlah pengeluaran harus lebih dari Rp0."
        }
        require(beneficiaryParticipantIds.isNotEmpty()) {
            "Minimal satu penerima manfaat harus dipilih."
        }
        val uniqueIds = beneficiaryParticipantIds.distinct()
        require(uniqueIds.size == beneficiaryParticipantIds.size) {
            "Daftar penerima manfaat tidak boleh mengandung peserta duplikat."
        }

        val sortedIds = uniqueIds.sorted()
        val count = sortedIds.size.toLong()
        val baseShare = totalAmountRupiah / count
        val remainder = (totalAmountRupiah % count).toInt()

        val result = sortedIds.mapIndexed { index, participantId ->
            val getsRemainder = index < remainder
            BeneficiaryAllocation(
                beneficiaryParticipantId = participantId,
                allocatedAmountRupiah = baseShare + if (getsRemainder) 1L else 0L,
                remainderAssigned = getsRemainder,
            )
        }

        check(result.sumOf { it.allocatedAmountRupiah } == totalAmountRupiah) {
            "Total alokasi harus sama persis dengan jumlah pengeluaran."
        }
        return result
    }

    fun buildExpensePreview(
        title: String,
        expenseScope: String,
        totalAmountRupiah: Long,
        payerParticipantId: String,
        beneficiaryParticipantIds: List<String>,
        paymentSource: String,
        participantNames: Map<String, String> = emptyMap(),
    ): ExpensePreview {
        require(title.isNotBlank()) {
            "Judul pengeluaran wajib diisi."
        }
        if (expenseScope == ExpenseScope.PERSONAL) {
            require(beneficiaryParticipantIds.size == 1) {
                "Pengeluaran pribadi harus memiliki tepat satu pemilik peserta."
            }
        }

        val allocations = calculateEqualAllocations(
            totalAmountRupiah = totalAmountRupiah,
            beneficiaryParticipantIds = beneficiaryParticipantIds,
        )

        val sharedCashImpact = when (paymentSource) {
            PaymentSource.SHARED_CASH -> -totalAmountRupiah
            else -> 0L
        }

        val personalAdvanceCreated = when (paymentSource) {
            PaymentSource.PERSONAL_CASH -> {
                val isSelfOnlyPersonal =
                    expenseScope == ExpenseScope.PERSONAL &&
                        beneficiaryParticipantIds.singleOrNull() == payerParticipantId
                if (isSelfOnlyPersonal) 0L else totalAmountRupiah
            }
            else -> 0L
        }

        val cashAdvanceReconciled = when (paymentSource) {
            PaymentSource.ADVANCE_FUND -> totalAmountRupiah
            else -> 0L
        }

        val personalPaidBySharedCash =
            if (expenseScope == ExpenseScope.PERSONAL && paymentSource == PaymentSource.SHARED_CASH) {
                totalAmountRupiah
            } else {
                0L
            }

        val payerName = participantNames[payerParticipantId] ?: payerParticipantId
        val balanceDescription = when (paymentSource) {
            PaymentSource.SHARED_CASH -> {
                if (personalPaidBySharedCash > 0L) {
                    val ownerId = beneficiaryParticipantIds.first()
                    val ownerName = participantNames[ownerId] ?: ownerId
                    "Kas bersama berkurang ${RupiahFormatter.format(totalAmountRupiah)} dan mengurangi alokasi pribadi $ownerName (bukan dibebankan ke seluruh grup)."
                } else {
                    "Kas bersama berkurang ${RupiahFormatter.format(totalAmountRupiah)} dan alokasi ${allocations.size} penerima manfaat dikurangi sesuai bagian masing-masing."
                }
            }
            PaymentSource.PERSONAL_CASH -> {
                if (personalAdvanceCreated > 0L) {
                    "Kas bersama belum berkurang. Dicatat talangan pribadi sebesar ${RupiahFormatter.format(personalAdvanceCreated)} yang harus diganti ke $payerName."
                } else {
                    "Dibayar pribadi oleh $payerName untuk kebutuhan pribadi sendiri; kas bersama tidak berubah."
                }
            }
            PaymentSource.ADVANCE_FUND -> {
                "Merekonsiliasi uang muka aktif sebesar ${RupiahFormatter.format(totalAmountRupiah)} tanpa mengurangi kas bersama dua kali."
            }
            else -> throw IllegalArgumentException("Sumber dana tidak dikenal: $paymentSource")
        }

        return ExpensePreview(
            title = title.trim(),
            expenseScope = expenseScope,
            totalAmountRupiah = totalAmountRupiah,
            payerParticipantId = payerParticipantId,
            paymentSource = paymentSource,
            allocations = allocations,
            sharedCashImpactRupiah = sharedCashImpact,
            personalAdvanceCreatedRupiah = personalAdvanceCreated,
            cashAdvanceReconciledRupiah = cashAdvanceReconciled,
            personalPaidBySharedCashObligationRupiah = personalPaidBySharedCash,
            balanceImpactDescription = balanceDescription,
        )
    }
}
