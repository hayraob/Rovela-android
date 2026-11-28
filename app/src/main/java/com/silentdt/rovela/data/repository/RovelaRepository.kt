package com.silentdt.rovela.data.repository

import com.silentdt.rovela.data.backup.RovelaBackupStore
import com.silentdt.rovela.data.local.TripSnapshot
import com.silentdt.rovela.data.local.entity.CashAdvanceEntity
import com.silentdt.rovela.data.local.entity.ContributionEntity
import com.silentdt.rovela.data.local.entity.ContributionType
import com.silentdt.rovela.data.local.entity.ExpenseEntity
import com.silentdt.rovela.data.local.entity.LoanEntity
import com.silentdt.rovela.data.local.entity.LoanSourceType
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.ParticipantRole
import com.silentdt.rovela.data.local.entity.ReallocationEntity
import com.silentdt.rovela.data.local.entity.ReimbursementEntity
import com.silentdt.rovela.data.local.entity.ReimbursementSource
import com.silentdt.rovela.data.local.entity.TripEntity
import kotlinx.coroutines.flow.Flow

data class RecordExpenseRequest(
    val tripId: String,
    val title: String,
    val expenseScope: String,
    val totalAmountRupiah: Long,
    val payerParticipantId: String,
    val beneficiaryParticipantIds: List<String>,
    val paymentSource: String,
    val cashAdvanceId: String? = null,
    val category: String,
    val dateMillis: Long,
    val note: String = "",
)

interface RovelaRepository : RovelaBackupStore {
    fun observeTrips(): Flow<List<TripEntity>>
    fun observeTripSnapshot(tripId: String): Flow<TripSnapshot?>
    suspend fun getTripSnapshot(tripId: String): TripSnapshot?

    suspend fun createTrip(
        title: String,
        destination: String = "",
        startDateMillis: Long? = null,
        endDateMillis: Long? = null,
        notes: String = "",
    ): TripEntity

    suspend fun updateTrip(
        tripId: String,
        title: String,
        destination: String = "",
        startDateMillis: Long? = null,
        endDateMillis: Long? = null,
        notes: String = "",
    ): TripEntity

    suspend fun updateTripStatus(tripId: String, status: String)

    suspend fun addParticipant(
        tripId: String,
        displayName: String,
        role: String = ParticipantRole.MEMBER,
    ): ParticipantEntity

    suspend fun setParticipantActive(participantId: String, isActive: Boolean)

    suspend fun recordContribution(
        tripId: String,
        participantId: String,
        amountRupiah: Long,
        custodianParticipantId: String? = null,
        contributionType: String = ContributionType.INITIAL_DEPOSIT,
        dateMillis: Long,
        note: String = "",
    ): ContributionEntity

    suspend fun recordExpense(request: RecordExpenseRequest): ExpenseEntity

    suspend fun reverseExpense(expenseId: String, reason: String)

    suspend fun settlePersonalAdvance(
        personalAdvanceId: String,
        amountRupiah: Long,
        sourceType: String = ReimbursementSource.SHARED_CASH,
        dateMillis: Long,
        note: String = "",
    ): ReimbursementEntity

    suspend fun disburseCashAdvance(
        tripId: String,
        recipientParticipantId: String,
        disbursedByParticipantId: String? = null,
        amountRupiah: Long,
        dateMillis: Long,
        note: String = "",
    ): CashAdvanceEntity

    suspend fun returnUnusedCashAdvance(
        cashAdvanceId: String,
        returnedAmountRupiah: Long,
        dateMillis: Long,
        note: String = "",
    )

    suspend fun recordLoan(
        tripId: String,
        borrowerParticipantId: String,
        lenderParticipantId: String? = null,
        sourceType: String = LoanSourceType.SHARED_POOL,
        principalAmountRupiah: Long,
        isOutsideTripBudget: Boolean = false,
        dateMillis: Long,
        note: String = "",
    ): LoanEntity

    suspend fun repayLoan(
        loanId: String,
        repaymentAmountRupiah: Long,
        dateMillis: Long,
        note: String = "",
    )

    suspend fun recordPermanentReallocation(
        tripId: String,
        fromParticipantId: String,
        toParticipantId: String,
        amountRupiah: Long,
        dateMillis: Long,
        note: String = "",
    ): ReallocationEntity
}
