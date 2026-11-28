package com.silentdt.rovela.domain.finance

import com.silentdt.rovela.data.local.TripSnapshot
import com.silentdt.rovela.data.local.entity.CashAdvanceEntity
import com.silentdt.rovela.data.local.entity.CashAdvanceStatus
import com.silentdt.rovela.data.local.entity.ContributionEntity
import com.silentdt.rovela.data.local.entity.ContributionType
import com.silentdt.rovela.data.local.entity.ExpenseAllocationEntity
import com.silentdt.rovela.data.local.entity.ExpenseCategory
import com.silentdt.rovela.data.local.entity.ExpenseEntity
import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.LedgerEntryEntity
import com.silentdt.rovela.data.local.entity.LedgerEntryType
import com.silentdt.rovela.data.local.entity.LoanEntity
import com.silentdt.rovela.data.local.entity.LoanSourceType
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.ParticipantRole
import com.silentdt.rovela.data.local.entity.PaymentSource
import com.silentdt.rovela.data.local.entity.PersonalAdvanceEntity
import com.silentdt.rovela.data.local.entity.ReallocationEntity
import com.silentdt.rovela.data.local.entity.ReimbursementEntity
import com.silentdt.rovela.data.local.entity.ReimbursementSource
import com.silentdt.rovela.data.local.entity.RelatedEntityType
import com.silentdt.rovela.data.local.entity.SettlementStatus
import com.silentdt.rovela.data.local.entity.TripEntity
import com.silentdt.rovela.data.local.entity.TripStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialLedgerEngineTest {

    private val now = 1_732_700_000_000L
    private val trip = TripEntity(
        id = "trip-1",
        title = "Eksplorasi Yogyakarta",
        status = TripStatus.ACTIVE,
        createdAtMillis = now,
        updatedAtMillis = now,
    )

    @Test
    fun sixParticipantsContributingOnePointFiveMillionCreatesNineMillionPoolWithoutExpenses() {
        val participants = (1..6).map { idx ->
            ParticipantEntity(
                id = "p$idx",
                tripId = trip.id,
                displayName = "Peserta $idx",
                role = if (idx == 1) ParticipantRole.TREASURER else ParticipantRole.MEMBER,
                isActive = true,
                createdAtMillis = now,
            )
        }
        val contributions = participants.map { p ->
            ContributionEntity(
                id = "c-${p.id}",
                tripId = trip.id,
                participantId = p.id,
                custodianParticipantId = "p1",
                amountRupiah = 1_500_000L,
                contributionType = ContributionType.INITIAL_DEPOSIT,
                dateMillis = now,
                createdAtMillis = now,
            )
        }
        val ledger = contributions.map { c ->
            LedgerEntryEntity(
                id = "l-${c.id}",
                tripId = trip.id,
                participantId = c.participantId,
                entryType = LedgerEntryType.CONTRIBUTION,
                cashDeltaRupiah = c.amountRupiah,
                allocationDeltaRupiah = c.amountRupiah,
                relatedEntityType = RelatedEntityType.CONTRIBUTION,
                relatedEntityId = c.id,
                description = "Setoran awal",
                timestampMillis = now,
            )
        }

        val snapshot = TripSnapshot(
            trip = trip,
            participants = participants,
            contributions = contributions,
            expenses = emptyList(),
            allocations = emptyList(),
            personalAdvances = emptyList(),
            cashAdvances = emptyList(),
            loans = emptyList(),
            reallocations = emptyList(),
            reimbursements = emptyList(),
            ledgerEntries = ledger,
        )

        val summary = FinancialLedgerEngine.calculateTripSummary(snapshot)
        assertEquals(9_000_000L, summary.totalContributionsRupiah)
        assertEquals(9_000_000L, summary.physicalSharedCashBalanceRupiah)
        assertEquals(0L, summary.totalTripExpensesRupiah)
        assertTrue(summary.isReconciled)
        summary.participantSummaries.forEach { ps ->
            assertEquals(1_500_000L, ps.remainingAllocationRupiah)
        }
    }

    @Test
    fun integerAllocationDistributesRemainderDeterministicallyWithExactSum() {
        val allocations = AllocationCalculator.calculateEqualAllocations(
            totalAmountRupiah = 100_000L,
            beneficiaryParticipantIds = listOf("p3", "p1", "p2"),
        )
        assertEquals(3, allocations.size)
        assertEquals("p1", allocations[0].beneficiaryParticipantId)
        assertEquals(33_334L, allocations[0].allocatedAmountRupiah)
        assertTrue(allocations[0].remainderAssigned)
        assertEquals(33_333L, allocations[1].allocatedAmountRupiah)
        assertEquals(33_333L, allocations[2].allocatedAmountRupiah)
        assertEquals(100_000L, allocations.sumOf { it.allocatedAmountRupiah })
    }

    @Test
    fun personalExpenseSelectedBeneficiaryAdvanceReimbursementAndOutsideLoanMaintainExactAccounting() {
        val p1 = ParticipantEntity("p1", trip.id, "Andi", ParticipantRole.TREASURER, true, now)
        val p2 = ParticipantEntity("p2", trip.id, "Budi", ParticipantRole.MEMBER, true, now)
        val p3 = ParticipantEntity("p3", trip.id, "Cici", ParticipantRole.MEMBER, true, now)

        val contributions = listOf(p1, p2, p3).map { p ->
            ContributionEntity("c-${p.id}", trip.id, p.id, p1.id, 1_000_000L, ContributionType.INITIAL_DEPOSIT, now, "", now)
        }

        // Expense 1: Personal expense for p2 paid from shared cash (Rp100,000) -> only p2 affected
        val expPersonal = ExpenseEntity(
            id = "e1",
            tripId = trip.id,
            title = "Oleh-oleh Pribadi Budi",
            expenseScope = ExpenseScope.PERSONAL,
            totalAmountRupiah = 100_000L,
            payerParticipantId = p1.id,
            paymentSource = PaymentSource.SHARED_CASH,
            category = ExpenseCategory.PERSONAL,
            dateMillis = now,
            createdAtMillis = now,
        )
        val allocPersonal = ExpenseAllocationEntity("a1", trip.id, "e1", p2.id, 100_000L, false)

        // Expense 2: Shared between p1 and p2 ONLY, paid by p3 via PERSONAL_CASH (Rp200,000)
        // Payer p3 is NOT a beneficiary!
        val expSelected = ExpenseEntity(
            id = "e2",
            tripId = trip.id,
            title = "Sewa Motor Andi & Budi",
            expenseScope = ExpenseScope.SHARED_SELECTED,
            totalAmountRupiah = 200_000L,
            payerParticipantId = p3.id,
            paymentSource = PaymentSource.PERSONAL_CASH,
            category = ExpenseCategory.TRANSPORT,
            dateMillis = now,
            createdAtMillis = now,
        )
        val allocSelected = listOf(
            ExpenseAllocationEntity("a2", trip.id, "e2", p1.id, 100_000L, false),
            ExpenseAllocationEntity("a3", trip.id, "e2", p2.id, 100_000L, false),
        )
        val personalAdvance = PersonalAdvanceEntity(
            id = "pa1",
            tripId = trip.id,
            expenseId = "e2",
            payerParticipantId = p3.id,
            amountRupiah = 200_000L,
            settledAmountRupiah = 200_000L,
            status = SettlementStatus.SETTLED,
            createdAtMillis = now,
        )
        // Reimburse p3 Rp200,000 from shared cash -> must NOT double-count expense
        val reimbursement = ReimbursementEntity(
            id = "r1",
            tripId = trip.id,
            personalAdvanceId = "pa1",
            expenseId = "e2",
            recipientParticipantId = p3.id,
            amountRupiah = 200_000L,
            sourceType = ReimbursementSource.SHARED_CASH,
            dateMillis = now,
            createdAtMillis = now,
        )

        // Cash advance Rp300,000 to p1: Rp150,000 reconciled via expense e3, Rp150,000 still unused
        val cashAdvance = CashAdvanceEntity(
            id = "ca1",
            tripId = trip.id,
            recipientParticipantId = p1.id,
            amountRupiah = 300_000L,
            reconciledExpenseAmountRupiah = 150_000L,
            returnedCashAmountRupiah = 0L,
            status = CashAdvanceStatus.PARTIALLY_RECONCILED,
            dateMillis = now,
            createdAtMillis = now,
        )
        val expFromAdvance = ExpenseEntity(
            id = "e3",
            tripId = trip.id,
            title = "Makan Siang",
            expenseScope = ExpenseScope.SHARED_ALL,
            totalAmountRupiah = 150_000L,
            payerParticipantId = p1.id,
            paymentSource = PaymentSource.ADVANCE_FUND,
            cashAdvanceId = "ca1",
            category = ExpenseCategory.FOOD_DRINK,
            dateMillis = now,
            createdAtMillis = now,
        )
        val allocFromAdvance = listOf(
            ExpenseAllocationEntity("a4", trip.id, "e3", p1.id, 50_000L, false),
            ExpenseAllocationEntity("a5", trip.id, "e3", p2.id, 50_000L, false),
            ExpenseAllocationEntity("a6", trip.id, "e3", p3.id, 50_000L, false),
        )

        // Outside-trip-budget loan (must NOT affect trip expenses or shared cash!)
        val outsideLoan = LoanEntity(
            id = "loan-ext",
            tripId = trip.id,
            lenderParticipantId = p1.id,
            borrowerParticipantId = p3.id,
            sourceType = LoanSourceType.PARTICIPANT,
            principalAmountRupiah = 500_000L,
            repaidAmountRupiah = 0L,
            isOutsideTripBudget = true,
            status = SettlementStatus.OPEN,
            dateMillis = now,
            createdAtMillis = now,
        )

        // Permanent reallocation: p3 transfers Rp50,000 ownership to p2
        val reallocation = ReallocationEntity(
            id = "realloc-1",
            tripId = trip.id,
            fromParticipantId = p3.id,
            toParticipantId = p2.id,
            amountRupiah = 50_000L,
            dateMillis = now,
            createdAtMillis = now,
        )

        val ledger = listOf(
            LedgerEntryEntity("l1", trip.id, p1.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 1_000_000L, allocationDeltaRupiah = 1_000_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c-p1", description = "Setoran", timestampMillis = now),
            LedgerEntryEntity("l2", trip.id, p2.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 1_000_000L, allocationDeltaRupiah = 1_000_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c-p2", description = "Setoran", timestampMillis = now),
            LedgerEntryEntity("l3", trip.id, p3.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 1_000_000L, allocationDeltaRupiah = 1_000_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c-p3", description = "Setoran", timestampMillis = now),
            LedgerEntryEntity("l4", trip.id, p1.id, LedgerEntryType.SHARED_CASH_OUTFLOW, cashDeltaRupiah = -100_000L, relatedEntityType = RelatedEntityType.EXPENSE, relatedEntityId = "e1", description = "e1", timestampMillis = now),
            LedgerEntryEntity("l5", trip.id, p3.id, LedgerEntryType.REIMBURSEMENT, cashDeltaRupiah = -200_000L, relatedEntityType = RelatedEntityType.REIMBURSEMENT, relatedEntityId = "r1", description = "r1", timestampMillis = now),
            LedgerEntryEntity("l6", trip.id, p1.id, LedgerEntryType.CASH_ADVANCE_DISBURSED, cashDeltaRupiah = -300_000L, relatedEntityType = RelatedEntityType.CASH_ADVANCE, relatedEntityId = "ca1", description = "ca1", timestampMillis = now),
        )

        val snapshot = TripSnapshot(
            trip = trip,
            participants = listOf(p1, p2, p3),
            contributions = contributions,
            expenses = listOf(expPersonal, expSelected, expFromAdvance),
            allocations = listOf(allocPersonal) + allocSelected + allocFromAdvance,
            personalAdvances = listOf(personalAdvance),
            cashAdvances = listOf(cashAdvance),
            loans = listOf(outsideLoan),
            reallocations = listOf(reallocation),
            reimbursements = listOf(reimbursement),
            ledgerEntries = ledger,
        )

        val summary = FinancialLedgerEngine.calculateTripSummary(snapshot)

        // Total expenses = 100k + 200k + 150k = 450k (reimbursement, advance, loan NOT double-counted)
        assertEquals(450_000L, summary.totalTripExpensesRupiah)
        assertEquals(350_000L, summary.totalSharedExpensesRupiah)
        assertEquals(100_000L, summary.totalPersonalExpensesRupiah)

        // Physical shared cash = 3,000,000 - 100,000 (e1) - 200,000 (r1) - 300,000 (ca1) = 2,400,000
        assertEquals(2_400_000L, summary.physicalSharedCashBalanceRupiah)
        assertEquals(150_000L, summary.totalOpenCashAdvancesRupiah)
        assertEquals(0L, summary.totalUnsettledReimbursementsRupiah)
        assertEquals(500_000L, summary.totalOutsideBudgetLoansRupiah)
        assertTrue(summary.isReconciled)

        val s1 = summary.participantSummaries.first { it.participant.id == "p1" }
        val s2 = summary.participantSummaries.first { it.participant.id == "p2" }
        val s3 = summary.participantSummaries.first { it.participant.id == "p3" }

        // p1: 1,000k - 100k(e2) - 50k(e3) = 850k
        assertEquals(850_000L, s1.remainingAllocationRupiah)
        // p2: 1,000k + 50k(realloc) - 100k(e1) - 100k(e2) - 50k(e3) = 800k
        assertEquals(800_000L, s2.remainingAllocationRupiah)
        // p3: 1,000k - 50k(realloc) - 50k(e3) = 900k (NOT charged for e1 or e2!)
        assertEquals(900_000L, s3.remainingAllocationRupiah)
    }

    @Test
    fun rupiahFormatterFormatsPositiveZeroAndNegativeValuesCorrectly() {
        assertEquals("Rp1.500.000", RupiahFormatter.format(1_500_000L))
        assertEquals("Rp0", RupiahFormatter.format(0L))
        assertEquals("-Rp50.000", RupiahFormatter.format(-50_000L))
        assertEquals(1_500_000L, RupiahFormatter.parseRupiahInput("Rp 1.500.000"))
    }

    @Test
    fun personalExpensePaidBySharedCashOrAdvanceExceedingAllocationCreatesObligationOnlyForOwner() {
        val p1 = ParticipantEntity("p1", trip.id, "Andi", ParticipantRole.TREASURER, true, now)
        val p2 = ParticipantEntity("p2", trip.id, "Budi", ParticipantRole.MEMBER, true, now)

        val contributions = listOf(
            ContributionEntity("c1", trip.id, p1.id, p1.id, 200_000L, ContributionType.INITIAL_DEPOSIT, now, "", now),
            ContributionEntity("c2", trip.id, p2.id, p1.id, 200_000L, ContributionType.INITIAL_DEPOSIT, now, "", now),
        )
        val cashAdvance = CashAdvanceEntity(
            id = "ca1",
            tripId = trip.id,
            recipientParticipantId = p1.id,
            amountRupiah = 100_000L,
            reconciledExpenseAmountRupiah = 100_000L,
            returnedCashAmountRupiah = 0L,
            status = CashAdvanceStatus.RECONCILED,
            dateMillis = now,
            createdAtMillis = now,
        )
        val expSharedCash = ExpenseEntity(
            id = "e1",
            tripId = trip.id,
            title = "Belanja Pribadi Budi 1",
            expenseScope = ExpenseScope.PERSONAL,
            totalAmountRupiah = 150_000L,
            payerParticipantId = p1.id,
            paymentSource = PaymentSource.SHARED_CASH,
            category = ExpenseCategory.PERSONAL,
            dateMillis = now,
            createdAtMillis = now,
        )
        val expAdvanceFund = ExpenseEntity(
            id = "e2",
            tripId = trip.id,
            title = "Belanja Pribadi Budi 2",
            expenseScope = ExpenseScope.PERSONAL,
            totalAmountRupiah = 100_000L,
            payerParticipantId = p1.id,
            paymentSource = PaymentSource.ADVANCE_FUND,
            cashAdvanceId = "ca1",
            category = ExpenseCategory.PERSONAL,
            dateMillis = now,
            createdAtMillis = now,
        )
        val allocations = listOf(
            ExpenseAllocationEntity("a1", trip.id, "e1", p2.id, 150_000L, false),
            ExpenseAllocationEntity("a2", trip.id, "e2", p2.id, 100_000L, false),
        )
        val ledger = listOf(
            LedgerEntryEntity("l1", trip.id, p1.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 200_000L, allocationDeltaRupiah = 200_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c1", description = "c1", timestampMillis = now),
            LedgerEntryEntity("l2", trip.id, p2.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 200_000L, allocationDeltaRupiah = 200_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c2", description = "c2", timestampMillis = now),
            LedgerEntryEntity("l3", trip.id, p1.id, LedgerEntryType.CASH_ADVANCE_DISBURSED, cashDeltaRupiah = -100_000L, relatedEntityType = RelatedEntityType.CASH_ADVANCE, relatedEntityId = "ca1", description = "ca1", timestampMillis = now),
            LedgerEntryEntity("l4", trip.id, p1.id, LedgerEntryType.SHARED_CASH_OUTFLOW, cashDeltaRupiah = -150_000L, relatedEntityType = RelatedEntityType.EXPENSE, relatedEntityId = "e1", description = "e1", timestampMillis = now),
        )

        val summary = FinancialLedgerEngine.calculateTripSummary(
            TripSnapshot(
                trip = trip,
                participants = listOf(p1, p2),
                contributions = contributions,
                expenses = listOf(expSharedCash, expAdvanceFund),
                allocations = allocations,
                personalAdvances = emptyList(),
                cashAdvances = listOf(cashAdvance),
                loans = emptyList(),
                reallocations = emptyList(),
                reimbursements = emptyList(),
                ledgerEntries = ledger,
            )
        )

        val s1 = summary.participantSummaries.first { it.participant.id == p1.id }
        val s2 = summary.participantSummaries.first { it.participant.id == p2.id }

        assertEquals(200_000L, s1.remainingAllocationRupiah)
        assertEquals(0L, s1.obligationToSharedPoolRupiah)
        assertEquals(250_000L, s2.personalPaidBySharedCashRupiah)
        assertEquals(-50_000L, s2.remainingAllocationRupiah)
        assertEquals(50_000L, s2.obligationToSharedPoolRupiah)
        assertEquals(150_000L, summary.physicalSharedCashBalanceRupiah)
        assertTrue(summary.isReconciled)
    }

    @Test
    fun sharedPoolLoanPartialRepaymentRemainsDistinctFromReallocationAndReconciles() {
        val p1 = ParticipantEntity("p1", trip.id, "Andi", ParticipantRole.TREASURER, true, now)
        val p2 = ParticipantEntity("p2", trip.id, "Budi", ParticipantRole.MEMBER, true, now)

        val contributions = listOf(
            ContributionEntity("c1", trip.id, p1.id, p1.id, 1_000_000L, ContributionType.INITIAL_DEPOSIT, now, "", now),
            ContributionEntity("c2", trip.id, p2.id, p1.id, 1_000_000L, ContributionType.INITIAL_DEPOSIT, now, "", now),
        )
        val sharedLoan = LoanEntity(
            id = "loan-pool",
            tripId = trip.id,
            lenderParticipantId = null,
            borrowerParticipantId = p2.id,
            sourceType = LoanSourceType.SHARED_POOL,
            principalAmountRupiah = 300_000L,
            repaidAmountRupiah = 100_000L,
            isOutsideTripBudget = false,
            status = SettlementStatus.PARTIALLY_SETTLED,
            dateMillis = now,
            createdAtMillis = now,
        )
        val ledger = listOf(
            LedgerEntryEntity("l1", trip.id, p1.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 1_000_000L, allocationDeltaRupiah = 1_000_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c1", description = "c1", timestampMillis = now),
            LedgerEntryEntity("l2", trip.id, p2.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 1_000_000L, allocationDeltaRupiah = 1_000_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c2", description = "c2", timestampMillis = now),
            LedgerEntryEntity("l3", trip.id, p2.id, LedgerEntryType.LOAN_CREATED, cashDeltaRupiah = -300_000L, relatedEntityType = RelatedEntityType.LOAN, relatedEntityId = "loan-pool", description = "loan", timestampMillis = now),
            LedgerEntryEntity("l4", trip.id, p2.id, LedgerEntryType.LOAN_REPAYMENT, cashDeltaRupiah = 100_000L, relatedEntityType = RelatedEntityType.LOAN, relatedEntityId = "loan-pool", description = "repay", timestampMillis = now),
        )

        val summary = FinancialLedgerEngine.calculateTripSummary(
            TripSnapshot(
                trip = trip,
                participants = listOf(p1, p2),
                contributions = contributions,
                expenses = emptyList(),
                allocations = emptyList(),
                personalAdvances = emptyList(),
                cashAdvances = emptyList(),
                loans = listOf(sharedLoan),
                reallocations = emptyList(),
                reimbursements = emptyList(),
                ledgerEntries = ledger,
            )
        )

        val s1 = summary.participantSummaries.first { it.participant.id == p1.id }
        val s2 = summary.participantSummaries.first { it.participant.id == p2.id }

        assertEquals(0L, summary.totalTripExpensesRupiah)
        assertEquals(1_800_000L, summary.physicalSharedCashBalanceRupiah)
        assertEquals(200_000L, summary.totalOpenSharedPoolLoansRupiah)
        assertEquals(1_000_000L, s1.remainingAllocationRupiah)
        assertEquals(1_000_000L, s2.remainingAllocationRupiah)
        assertEquals(200_000L, s2.obligationToSharedPoolRupiah)
        assertTrue(summary.isReconciled)
    }

    @Test
    fun cashAdvanceReconciliationWithUnusedReturnAndReversedExpenseReconcilesCleanly() {
        val p1 = ParticipantEntity("p1", trip.id, "Andi", ParticipantRole.TREASURER, true, now)
        val p2 = ParticipantEntity("p2", trip.id, "Budi", ParticipantRole.MEMBER, true, now)

        val contributions = listOf(
            ContributionEntity("c1", trip.id, p1.id, p1.id, 500_000L, ContributionType.INITIAL_DEPOSIT, now, "", now),
            ContributionEntity("c2", trip.id, p2.id, p1.id, 500_000L, ContributionType.INITIAL_DEPOSIT, now, "", now),
        )
        val cashAdvance = CashAdvanceEntity(
            id = "ca1",
            tripId = trip.id,
            recipientParticipantId = p1.id,
            amountRupiah = 300_000L,
            reconciledExpenseAmountRupiah = 200_000L,
            returnedCashAmountRupiah = 100_000L,
            status = CashAdvanceStatus.RECONCILED,
            dateMillis = now,
            createdAtMillis = now,
        )
        val activeExpense = ExpenseEntity(
            id = "e1",
            tripId = trip.id,
            title = "Tiket Wisata",
            expenseScope = ExpenseScope.SHARED_ALL,
            totalAmountRupiah = 200_000L,
            payerParticipantId = p1.id,
            paymentSource = PaymentSource.ADVANCE_FUND,
            cashAdvanceId = "ca1",
            category = ExpenseCategory.TICKETS_ACTIVITY,
            dateMillis = now,
            isReversed = false,
            createdAtMillis = now,
        )
        val reversedExpense = ExpenseEntity(
            id = "e2",
            tripId = trip.id,
            title = "Salah Catat Parkir",
            expenseScope = ExpenseScope.SHARED_ALL,
            totalAmountRupiah = 50_000L,
            payerParticipantId = p1.id,
            paymentSource = PaymentSource.SHARED_CASH,
            category = ExpenseCategory.TRANSPORT,
            dateMillis = now,
            isReversed = true,
            createdAtMillis = now,
        )
        val allocations = listOf(
            ExpenseAllocationEntity("a1", trip.id, "e1", p1.id, 100_000L, false),
            ExpenseAllocationEntity("a2", trip.id, "e1", p2.id, 100_000L, false),
            ExpenseAllocationEntity("a3", trip.id, "e2", p1.id, 25_000L, false),
            ExpenseAllocationEntity("a4", trip.id, "e2", p2.id, 25_000L, false),
        )
        val ledger = listOf(
            LedgerEntryEntity("l1", trip.id, p1.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 500_000L, allocationDeltaRupiah = 500_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c1", description = "c1", timestampMillis = now),
            LedgerEntryEntity("l2", trip.id, p2.id, LedgerEntryType.CONTRIBUTION, cashDeltaRupiah = 500_000L, allocationDeltaRupiah = 500_000L, relatedEntityType = RelatedEntityType.CONTRIBUTION, relatedEntityId = "c2", description = "c2", timestampMillis = now),
            LedgerEntryEntity("l3", trip.id, p1.id, LedgerEntryType.CASH_ADVANCE_DISBURSED, cashDeltaRupiah = -300_000L, relatedEntityType = RelatedEntityType.CASH_ADVANCE, relatedEntityId = "ca1", description = "disburse", timestampMillis = now),
            LedgerEntryEntity("l4", trip.id, p1.id, LedgerEntryType.CASH_ADVANCE_RETURNED, cashDeltaRupiah = 100_000L, relatedEntityType = RelatedEntityType.CASH_ADVANCE, relatedEntityId = "ca1", description = "return", timestampMillis = now),
            LedgerEntryEntity("l5", trip.id, p1.id, LedgerEntryType.SHARED_CASH_OUTFLOW, cashDeltaRupiah = -50_000L, relatedEntityType = RelatedEntityType.EXPENSE, relatedEntityId = "e2", description = "e2", timestampMillis = now),
            LedgerEntryEntity("l6", trip.id, p1.id, LedgerEntryType.REVERSAL, cashDeltaRupiah = 50_000L, relatedEntityType = RelatedEntityType.EXPENSE, relatedEntityId = "e2", reversalOfEntryId = "l5", description = "reverse e2", timestampMillis = now + 1L),
        )

        val summary = FinancialLedgerEngine.calculateTripSummary(
            TripSnapshot(
                trip = trip,
                participants = listOf(p1, p2),
                contributions = contributions,
                expenses = listOf(activeExpense, reversedExpense),
                allocations = allocations,
                personalAdvances = emptyList(),
                cashAdvances = listOf(cashAdvance),
                loans = emptyList(),
                reallocations = emptyList(),
                reimbursements = emptyList(),
                ledgerEntries = ledger,
            )
        )

        assertEquals(200_000L, summary.totalTripExpensesRupiah)
        assertEquals(800_000L, summary.physicalSharedCashBalanceRupiah)
        assertEquals(0L, summary.totalOpenCashAdvancesRupiah)
        assertEquals(400_000L, summary.participantSummaries.first { it.participant.id == p1.id }.remainingAllocationRupiah)
        assertEquals(400_000L, summary.participantSummaries.first { it.participant.id == p2.id }.remainingAllocationRupiah)
        assertTrue(summary.isReconciled)
    }

    @Test
    fun rupiahFormatterValidatesDateInputStrictly() {
        val parsed = RupiahFormatter.parseDateInput("15/08/2026")
        assertTrue(parsed != null)
        assertEquals("15/08/2026", RupiahFormatter.formatDateInput(parsed!!))
        assertEquals(null, RupiahFormatter.parseDateInput("31/02/2026"))
        assertEquals(null, RupiahFormatter.parseDateInput("2026-08-15"))
        assertEquals(null, RupiahFormatter.parseDateInput(""))
    }
}
