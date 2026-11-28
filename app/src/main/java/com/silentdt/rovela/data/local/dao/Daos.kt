package com.silentdt.rovela.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.silentdt.rovela.data.local.entity.CashAdvanceEntity
import com.silentdt.rovela.data.local.entity.ContributionEntity
import com.silentdt.rovela.data.local.entity.ExpenseAllocationEntity
import com.silentdt.rovela.data.local.entity.ExpenseEntity
import com.silentdt.rovela.data.local.entity.LedgerEntryEntity
import com.silentdt.rovela.data.local.entity.LoanEntity
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.PersonalAdvanceEntity
import com.silentdt.rovela.data.local.entity.ReallocationEntity
import com.silentdt.rovela.data.local.entity.ReimbursementEntity
import com.silentdt.rovela.data.local.entity.TripEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY updatedAtMillis DESC")
    fun observeAllTrips(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips ORDER BY updatedAtMillis DESC")
    suspend fun getAllTrips(): List<TripEntity>

    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1")
    suspend fun getTripById(tripId: String): TripEntity?

    @Query("SELECT * FROM trips WHERE id = :tripId LIMIT 1")
    fun observeTripById(tripId: String): Flow<TripEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTrip(trip: TripEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTrips(trips: List<TripEntity>)

    @Update
    suspend fun updateTrip(trip: TripEntity)

    @Query("DELETE FROM trips")
    suspend fun deleteAllTrips()
}

@Dao
interface ParticipantDao {
    @Query("SELECT * FROM participants WHERE tripId = :tripId ORDER BY createdAtMillis ASC, id ASC")
    fun observeParticipantsForTrip(tripId: String): Flow<List<ParticipantEntity>>

    @Query("SELECT * FROM participants WHERE tripId = :tripId ORDER BY createdAtMillis ASC, id ASC")
    suspend fun getParticipantsForTrip(tripId: String): List<ParticipantEntity>

    @Query("SELECT * FROM participants ORDER BY createdAtMillis ASC, id ASC")
    suspend fun getAllParticipants(): List<ParticipantEntity>

    @Query("SELECT * FROM participants WHERE id = :participantId LIMIT 1")
    suspend fun getParticipantById(participantId: String): ParticipantEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertParticipant(participant: ParticipantEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertParticipants(participants: List<ParticipantEntity>)

    @Update
    suspend fun updateParticipant(participant: ParticipantEntity)

    @Query("DELETE FROM participants")
    suspend fun deleteAllParticipants()
}

@Dao
interface ContributionDao {
    @Query("SELECT * FROM contributions WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeContributionsForTrip(tripId: String): Flow<List<ContributionEntity>>

    @Query("SELECT * FROM contributions WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getContributionsForTrip(tripId: String): List<ContributionEntity>

    @Query("SELECT * FROM contributions ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllContributions(): List<ContributionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertContribution(contribution: ContributionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertContributions(contributions: List<ContributionEntity>)

    @Query("DELETE FROM contributions")
    suspend fun deleteAllContributions()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeExpensesForTrip(tripId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getExpensesForTrip(tripId: String): List<ExpenseEntity>

    @Query("SELECT * FROM expenses ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllExpenses(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :expenseId LIMIT 1")
    suspend fun getExpenseById(expenseId: String): ExpenseEntity?

    @Query("SELECT * FROM expense_allocations WHERE tripId = :tripId ORDER BY expenseId ASC, beneficiaryParticipantId ASC")
    fun observeAllocationsForTrip(tripId: String): Flow<List<ExpenseAllocationEntity>>

    @Query("SELECT * FROM expense_allocations WHERE tripId = :tripId ORDER BY expenseId ASC, beneficiaryParticipantId ASC")
    suspend fun getAllocationsForTrip(tripId: String): List<ExpenseAllocationEntity>

    @Query("SELECT * FROM expense_allocations WHERE expenseId = :expenseId ORDER BY beneficiaryParticipantId ASC")
    suspend fun getAllocationsForExpense(expenseId: String): List<ExpenseAllocationEntity>

    @Query("SELECT * FROM expense_allocations ORDER BY expenseId ASC, beneficiaryParticipantId ASC")
    suspend fun getAllAllocations(): List<ExpenseAllocationEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocations(allocations: List<ExpenseAllocationEntity>)

    @Query("DELETE FROM expense_allocations")
    suspend fun deleteAllAllocations()

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()
}

@Dao
interface PersonalAdvanceDao {
    @Query("SELECT * FROM personal_advances WHERE tripId = :tripId ORDER BY createdAtMillis DESC")
    fun observePersonalAdvancesForTrip(tripId: String): Flow<List<PersonalAdvanceEntity>>

    @Query("SELECT * FROM personal_advances WHERE tripId = :tripId ORDER BY createdAtMillis DESC")
    suspend fun getPersonalAdvancesForTrip(tripId: String): List<PersonalAdvanceEntity>

    @Query("SELECT * FROM personal_advances ORDER BY createdAtMillis DESC")
    suspend fun getAllPersonalAdvances(): List<PersonalAdvanceEntity>

    @Query("SELECT * FROM personal_advances WHERE id = :advanceId LIMIT 1")
    suspend fun getById(advanceId: String): PersonalAdvanceEntity?

    @Query("SELECT * FROM personal_advances WHERE expenseId = :expenseId LIMIT 1")
    suspend fun getByExpenseId(expenseId: String): PersonalAdvanceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPersonalAdvance(advance: PersonalAdvanceEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPersonalAdvances(advances: List<PersonalAdvanceEntity>)

    @Update
    suspend fun updatePersonalAdvance(advance: PersonalAdvanceEntity)

    @Query("DELETE FROM personal_advances")
    suspend fun deleteAllPersonalAdvances()
}

@Dao
interface CashAdvanceDao {
    @Query("SELECT * FROM cash_advances WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeCashAdvancesForTrip(tripId: String): Flow<List<CashAdvanceEntity>>

    @Query("SELECT * FROM cash_advances WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getCashAdvancesForTrip(tripId: String): List<CashAdvanceEntity>

    @Query("SELECT * FROM cash_advances ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllCashAdvances(): List<CashAdvanceEntity>

    @Query("SELECT * FROM cash_advances WHERE id = :cashAdvanceId LIMIT 1")
    suspend fun getById(cashAdvanceId: String): CashAdvanceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCashAdvance(cashAdvance: CashAdvanceEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCashAdvances(cashAdvances: List<CashAdvanceEntity>)

    @Update
    suspend fun updateCashAdvance(cashAdvance: CashAdvanceEntity)

    @Query("DELETE FROM cash_advances")
    suspend fun deleteAllCashAdvances()
}

@Dao
interface LoanDao {
    @Query("SELECT * FROM loans WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeLoansForTrip(tripId: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getLoansForTrip(tripId: String): List<LoanEntity>

    @Query("SELECT * FROM loans ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllLoans(): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE id = :loanId LIMIT 1")
    suspend fun getLoanById(loanId: String): LoanEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLoan(loan: LoanEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLoans(loans: List<LoanEntity>)

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Query("DELETE FROM loans")
    suspend fun deleteAllLoans()
}

@Dao
interface ReallocationDao {
    @Query("SELECT * FROM reallocations WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeReallocationsForTrip(tripId: String): Flow<List<ReallocationEntity>>

    @Query("SELECT * FROM reallocations WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getReallocationsForTrip(tripId: String): List<ReallocationEntity>

    @Query("SELECT * FROM reallocations ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllReallocations(): List<ReallocationEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReallocation(reallocation: ReallocationEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReallocations(reallocations: List<ReallocationEntity>)

    @Query("DELETE FROM reallocations")
    suspend fun deleteAllReallocations()
}

@Dao
interface ReimbursementDao {
    @Query("SELECT * FROM reimbursements WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    fun observeReimbursementsForTrip(tripId: String): Flow<List<ReimbursementEntity>>

    @Query("SELECT * FROM reimbursements WHERE tripId = :tripId ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getReimbursementsForTrip(tripId: String): List<ReimbursementEntity>

    @Query("SELECT * FROM reimbursements ORDER BY dateMillis DESC, createdAtMillis DESC")
    suspend fun getAllReimbursements(): List<ReimbursementEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReimbursement(reimbursement: ReimbursementEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReimbursements(reimbursements: List<ReimbursementEntity>)

    @Query("DELETE FROM reimbursements")
    suspend fun deleteAllReimbursements()
}

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger_entries WHERE tripId = :tripId ORDER BY timestampMillis DESC, id DESC")
    fun observeLedgerEntriesForTrip(tripId: String): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE tripId = :tripId ORDER BY timestampMillis DESC, id DESC")
    suspend fun getLedgerEntriesForTrip(tripId: String): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries WHERE relatedEntityId = :relatedEntityId ORDER BY timestampMillis ASC")
    suspend fun getEntriesByRelatedEntityId(relatedEntityId: String): List<LedgerEntryEntity>

    @Query("SELECT * FROM ledger_entries ORDER BY timestampMillis DESC, id DESC")
    suspend fun getAllLedgerEntries(): List<LedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLedgerEntry(entry: LedgerEntryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLedgerEntries(entries: List<LedgerEntryEntity>)

    @Query("DELETE FROM ledger_entries")
    suspend fun deleteAllLedgerEntries()
}
