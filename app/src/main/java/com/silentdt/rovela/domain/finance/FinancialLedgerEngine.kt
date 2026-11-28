package com.silentdt.rovela.domain.finance

import com.silentdt.rovela.data.local.TripSnapshot
import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.LoanSourceType
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.PaymentSource
import com.silentdt.rovela.data.local.entity.ReimbursementSource
import com.silentdt.rovela.data.local.entity.SettlementStatus

data class ParticipantFinancialSummary(
    val participant: ParticipantEntity,
    val totalContributedRupiah: Long,
    val permanentReallocationInRupiah: Long,
    val permanentReallocationOutRupiah: Long,
    val sharedExpenseShareRupiah: Long,
    val personalExpenseRupiah: Long,
    val personalPaidBySharedCashRupiah: Long,
    val totalAllocatedExpenseRupiah: Long,
    val remainingAllocationRupiah: Long,
    val reimbursementReceivableRupiah: Long,
    val openSharedPoolLoanRupiah: Long,
    val openCashAdvanceHeldRupiah: Long,
    val custodianCashInflowRupiah: Long,
    val outsideBudgetLoanOwedRupiah: Long,
    val outsideBudgetLoanReceivableRupiah: Long,
) {
    val obligationToSharedPoolRupiah: Long
        get() = openSharedPoolLoanRupiah + if (remainingAllocationRupiah < 0L) -remainingAllocationRupiah else 0L
}

data class TripFinancialSummary(
    val tripId: String,
    val totalContributionsRupiah: Long,
    val totalTripExpensesRupiah: Long,
    val totalSharedExpensesRupiah: Long,
    val totalPersonalExpensesRupiah: Long,
    val physicalSharedCashBalanceRupiah: Long,
    val totalRemainingAllocationsRupiah: Long,
    val totalUnsettledReimbursementsRupiah: Long,
    val totalOpenCashAdvancesRupiah: Long,
    val totalOpenSharedPoolLoansRupiah: Long,
    val totalOutsideBudgetLoansRupiah: Long,
    val participantSummaries: List<ParticipantFinancialSummary>,
    val ledgerCashBalanceRupiah: Long,
    val reconciliationDiscrepancyRupiah: Long,
) {
    val isReconciled: Boolean
        get() = reconciliationDiscrepancyRupiah == 0L
}

/**
 * Single authoritative financial calculation engine for ROVELA.
 *
 * Accounting invariants enforced:
 * - Contributions are incoming funds, NEVER expenses.
 * - Reimbursements settle PersonalAdvanceEntity obligations, NEVER duplicate expenses.
 * - Cash advances track disbursed vs reconciled vs returned funds, NEVER double-counted.
 * - Temporary loans are tracked separately from permanent reallocations.
 * - Loans outside the trip budget NEVER enter trip expenses or shared cash totals.
 * - Every participant's individual allocation remains independently queryable even when
 *   all cash is physically held in one combined pool.
 */
object FinancialLedgerEngine {

    fun calculateTripSummary(snapshot: TripSnapshot): TripFinancialSummary {
        val activeExpenses = snapshot.expenses.filter { !it.isReversed }
        val activeExpenseById = activeExpenses.associateBy { it.id }
        val activeAllocations = snapshot.allocations.filter { it.expenseId in activeExpenseById }

        val totalContributions = snapshot.contributions.sumOf { it.amountRupiah }
        val totalTripExpenses = activeExpenses.sumOf { it.totalAmountRupiah }
        val totalSharedExpenses = activeExpenses
            .filter { it.expenseScope != ExpenseScope.PERSONAL }
            .sumOf { it.totalAmountRupiah }
        val totalPersonalExpenses = activeExpenses
            .filter { it.expenseScope == ExpenseScope.PERSONAL }
            .sumOf { it.totalAmountRupiah }

        val expensesPaidFromSharedCash = activeExpenses
            .filter { it.paymentSource == PaymentSource.SHARED_CASH }
            .sumOf { it.totalAmountRupiah }

        val reimbursementsFromSharedCash = snapshot.reimbursements
            .filter { it.sourceType == ReimbursementSource.SHARED_CASH }
            .sumOf { it.amountRupiah }

        val cashAdvancesDisbursed = snapshot.cashAdvances.sumOf { it.amountRupiah }
        val cashAdvancesReturned = snapshot.cashAdvances.sumOf { it.returnedCashAmountRupiah }
        val totalOpenCashAdvances = snapshot.cashAdvances.sumOf {
            (it.amountRupiah - it.reconciledExpenseAmountRupiah - it.returnedCashAmountRupiah).coerceAtLeast(0L)
        }

        val activeSharedPoolLoans = snapshot.loans.filter {
            !it.isOutsideTripBudget &&
                it.sourceType == LoanSourceType.SHARED_POOL &&
                it.status != SettlementStatus.REVERSED
        }
        val sharedPoolLoansPrincipal = activeSharedPoolLoans.sumOf { it.principalAmountRupiah }
        val sharedPoolLoansRepaid = activeSharedPoolLoans.sumOf { it.repaidAmountRupiah }
        val totalOpenSharedPoolLoans = activeSharedPoolLoans.sumOf {
            (it.principalAmountRupiah - it.repaidAmountRupiah).coerceAtLeast(0L)
        }

        val activeOutsideBudgetLoans = snapshot.loans.filter {
            it.isOutsideTripBudget && it.status != SettlementStatus.REVERSED
        }
        val totalOutsideBudgetLoans = activeOutsideBudgetLoans.sumOf {
            (it.principalAmountRupiah - it.repaidAmountRupiah).coerceAtLeast(0L)
        }

        val physicalSharedCashBalance = totalContributions -
            expensesPaidFromSharedCash -
            reimbursementsFromSharedCash -
            cashAdvancesDisbursed +
            cashAdvancesReturned -
            sharedPoolLoansPrincipal +
            sharedPoolLoansRepaid

        val activePersonalAdvances = snapshot.personalAdvances.filter {
            it.status != SettlementStatus.REVERSED
        }
        val totalUnsettledReimbursements = activePersonalAdvances.sumOf {
            (it.amountRupiah - it.settledAmountRupiah).coerceAtLeast(0L)
        }

        val participantSummaries = snapshot.participants.map { participant ->
            val pid = participant.id
            val contributed = snapshot.contributions
                .filter { it.participantId == pid }
                .sumOf { it.amountRupiah }

            val reallocationIn = snapshot.reallocations
                .filter { it.toParticipantId == pid }
                .sumOf { it.amountRupiah }

            val reallocationOut = snapshot.reallocations
                .filter { it.fromParticipantId == pid }
                .sumOf { it.amountRupiah }

            val myAllocations = activeAllocations.filter { it.beneficiaryParticipantId == pid }

            var sharedShare = 0L
            var personalShare = 0L
            var personalPaidBySharedCash = 0L
            var selfPaidOwnPersonal = 0L

            for (alloc in myAllocations) {
                val expense = activeExpenseById[alloc.expenseId] ?: continue
                if (expense.expenseScope == ExpenseScope.PERSONAL) {
                    personalShare += alloc.allocatedAmountRupiah
                    if (
                        expense.paymentSource == PaymentSource.SHARED_CASH ||
                        expense.paymentSource == PaymentSource.ADVANCE_FUND
                    ) {
                        personalPaidBySharedCash += alloc.allocatedAmountRupiah
                    } else if (
                        expense.paymentSource == PaymentSource.PERSONAL_CASH &&
                        expense.payerParticipantId == pid
                    ) {
                        selfPaidOwnPersonal += alloc.allocatedAmountRupiah
                    }
                } else {
                    sharedShare += alloc.allocatedAmountRupiah
                }
            }

            // Personal expenses paid out of the owner's own personal pocket do not consume
            // their share inside the group's shared cash pool.
            val allocationConsumedFromPool = (sharedShare + personalShare) - selfPaidOwnPersonal
            val remainingAllocation =
                contributed + reallocationIn - reallocationOut - allocationConsumedFromPool

            val receivable = activePersonalAdvances
                .filter { it.payerParticipantId == pid }
                .sumOf { (it.amountRupiah - it.settledAmountRupiah).coerceAtLeast(0L) }

            val sharedLoanOwed = activeSharedPoolLoans
                .filter { it.borrowerParticipantId == pid }
                .sumOf { (it.principalAmountRupiah - it.repaidAmountRupiah).coerceAtLeast(0L) }

            val openAdvanceHeld = snapshot.cashAdvances
                .filter { it.recipientParticipantId == pid }
                .sumOf {
                    (it.amountRupiah - it.reconciledExpenseAmountRupiah - it.returnedCashAmountRupiah)
                        .coerceAtLeast(0L)
                }

            val custodianInflow = snapshot.contributions
                .filter { it.custodianParticipantId == pid }
                .sumOf { it.amountRupiah }

            val outsideOwed = activeOutsideBudgetLoans
                .filter { it.borrowerParticipantId == pid }
                .sumOf { (it.principalAmountRupiah - it.repaidAmountRupiah).coerceAtLeast(0L) }

            val outsideReceivable = activeOutsideBudgetLoans
                .filter { it.lenderParticipantId == pid }
                .sumOf { (it.principalAmountRupiah - it.repaidAmountRupiah).coerceAtLeast(0L) }

            ParticipantFinancialSummary(
                participant = participant,
                totalContributedRupiah = contributed,
                permanentReallocationInRupiah = reallocationIn,
                permanentReallocationOutRupiah = reallocationOut,
                sharedExpenseShareRupiah = sharedShare,
                personalExpenseRupiah = personalShare,
                personalPaidBySharedCashRupiah = personalPaidBySharedCash,
                totalAllocatedExpenseRupiah = sharedShare + personalShare,
                remainingAllocationRupiah = remainingAllocation,
                reimbursementReceivableRupiah = receivable,
                openSharedPoolLoanRupiah = sharedLoanOwed,
                openCashAdvanceHeldRupiah = openAdvanceHeld,
                custodianCashInflowRupiah = custodianInflow,
                outsideBudgetLoanOwedRupiah = outsideOwed,
                outsideBudgetLoanReceivableRupiah = outsideReceivable,
            )
        }

        val totalRemainingAllocations = participantSummaries.sumOf { it.remainingAllocationRupiah }
        val ledgerCashBalance = snapshot.ledgerEntries.sumOf { it.cashDeltaRupiah }

        // Accounting identity:
        // physicalSharedCash + openCashAdvances + openSharedPoolLoans
        //   == totalRemainingAllocations + totalUnsettledReimbursements
        // (for direct participant-to-participant reimbursements outside shared cash, adjust accordingly)
        val directReimbursements = snapshot.reimbursements
            .filter { it.sourceType == ReimbursementSource.PARTICIPANT_DIRECT }
            .sumOf { it.amountRupiah }

        val leftSide = physicalSharedCashBalance + totalOpenCashAdvances + totalOpenSharedPoolLoans
        val rightSide = totalRemainingAllocations + totalUnsettledReimbursements + directReimbursements
        val balanceEquationDiff = leftSide - rightSide
        val ledgerCashDiff = physicalSharedCashBalance - ledgerCashBalance
        val discrepancy = if (balanceEquationDiff != 0L) balanceEquationDiff else ledgerCashDiff

        return TripFinancialSummary(
            tripId = snapshot.trip.id,
            totalContributionsRupiah = totalContributions,
            totalTripExpensesRupiah = totalTripExpenses,
            totalSharedExpensesRupiah = totalSharedExpenses,
            totalPersonalExpensesRupiah = totalPersonalExpenses,
            physicalSharedCashBalanceRupiah = physicalSharedCashBalance,
            totalRemainingAllocationsRupiah = totalRemainingAllocations,
            totalUnsettledReimbursementsRupiah = totalUnsettledReimbursements,
            totalOpenCashAdvancesRupiah = totalOpenCashAdvances,
            totalOpenSharedPoolLoansRupiah = totalOpenSharedPoolLoans,
            totalOutsideBudgetLoansRupiah = totalOutsideBudgetLoans,
            participantSummaries = participantSummaries,
            ledgerCashBalanceRupiah = ledgerCashBalance,
            reconciliationDiscrepancyRupiah = discrepancy,
        )
    }
}
