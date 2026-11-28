package com.silentdt.rovela.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey val id: String,
    val title: String,
    val destination: String = "",
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val status: String = TripStatus.ACTIVE,
    val notes: String = "",
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "participants",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("tripId"),
    ],
)
data class ParticipantEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val displayName: String,
    val role: String = ParticipantRole.MEMBER,
    val isActive: Boolean = true,
    val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "contributions",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["participantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["custodianParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("participantId"),
        Index("custodianParticipantId"),
    ],
)
data class ContributionEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val participantId: String,
    val custodianParticipantId: String? = null,
    val amountRupiah: Long,
    val contributionType: String = ContributionType.INITIAL_DEPOSIT,
    val dateMillis: Long,
    val note: String = "",
    val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["payerParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("payerParticipantId"),
    ],
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val title: String,
    val expenseScope: String,
    val totalAmountRupiah: Long,
    val payerParticipantId: String,
    val paymentSource: String,
    val cashAdvanceId: String? = null,
    val category: String,
    val dateMillis: Long,
    val note: String = "",
    val isReversed: Boolean = false,
    val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "expense_allocations",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["beneficiaryParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("expenseId"),
        Index("beneficiaryParticipantId"),
        Index(value = ["expenseId", "beneficiaryParticipantId"], unique = true),
    ],
)
data class ExpenseAllocationEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val expenseId: String,
    val beneficiaryParticipantId: String,
    val allocatedAmountRupiah: Long,
    val remainderAssigned: Boolean = false,
)

@Serializable
@Entity(
    tableName = "personal_advances",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["payerParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("payerParticipantId"),
        Index(value = ["expenseId"], unique = true),
    ],
)
data class PersonalAdvanceEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val expenseId: String,
    val payerParticipantId: String,
    val amountRupiah: Long,
    val settledAmountRupiah: Long = 0L,
    val status: String = SettlementStatus.OPEN,
    val note: String = "",
    val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "cash_advances",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipientParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["disbursedByParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("recipientParticipantId"),
        Index("disbursedByParticipantId"),
    ],
)
data class CashAdvanceEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val recipientParticipantId: String,
    val disbursedByParticipantId: String? = null,
    val amountRupiah: Long,
    val reconciledExpenseAmountRupiah: Long = 0L,
    val returnedCashAmountRupiah: Long = 0L,
    val status: String = CashAdvanceStatus.OPEN,
    val dateMillis: Long,
    val note: String = "",
    val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "loans",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["lenderParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["borrowerParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("lenderParticipantId"),
        Index("borrowerParticipantId"),
    ],
)
data class LoanEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val lenderParticipantId: String? = null,
    val borrowerParticipantId: String,
    val sourceType: String = LoanSourceType.SHARED_POOL,
    val principalAmountRupiah: Long,
    val repaidAmountRupiah: Long = 0L,
    val isOutsideTripBudget: Boolean = false,
    val status: String = SettlementStatus.OPEN,
    val dateMillis: Long,
    val note: String = "",
    val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "reallocations",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["toParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("fromParticipantId"),
        Index("toParticipantId"),
    ],
)
data class ReallocationEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val fromParticipantId: String,
    val toParticipantId: String,
    val amountRupiah: Long,
    val dateMillis: Long,
    val note: String = "",
    val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "reimbursements",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PersonalAdvanceEntity::class,
            parentColumns = ["id"],
            childColumns = ["personalAdvanceId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipientParticipantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("personalAdvanceId"),
        Index("expenseId"),
        Index("recipientParticipantId"),
    ],
)
data class ReimbursementEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val personalAdvanceId: String,
    val expenseId: String,
    val recipientParticipantId: String,
    val amountRupiah: Long,
    val sourceType: String = ReimbursementSource.SHARED_CASH,
    val dateMillis: Long,
    val note: String = "",
    val createdAtMillis: Long,
)

@Serializable
@Entity(
    tableName = "ledger_entries",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ParticipantEntity::class,
            parentColumns = ["id"],
            childColumns = ["participantId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("tripId"),
        Index("participantId"),
        Index("relatedEntityId"),
        Index("reversalOfEntryId"),
    ],
)
data class LedgerEntryEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val participantId: String? = null,
    val entryType: String,
    val cashDeltaRupiah: Long = 0L,
    val allocationDeltaRupiah: Long = 0L,
    val receivableDeltaRupiah: Long = 0L,
    val payableDeltaRupiah: Long = 0L,
    val relatedEntityType: String,
    val relatedEntityId: String,
    val reversalOfEntryId: String? = null,
    val description: String,
    val timestampMillis: Long,
)

object TripStatus {
    const val ACTIVE = "ACTIVE"
    const val CLOSED = "CLOSED"
    const val ARCHIVED = "ARCHIVED"
}

object ParticipantRole {
    const val MEMBER = "MEMBER"
    const val TREASURER = "TREASURER"
}

object ContributionType {
    const val INITIAL_DEPOSIT = "INITIAL_DEPOSIT"
    const val TOP_UP = "TOP_UP"
}

object ExpenseScope {
    const val PERSONAL = "PERSONAL"
    const val SHARED_ALL = "SHARED_ALL"
    const val SHARED_SELECTED = "SHARED_SELECTED"
}

object PaymentSource {
    const val SHARED_CASH = "SHARED_CASH"
    const val PERSONAL_CASH = "PERSONAL_CASH"
    const val ADVANCE_FUND = "ADVANCE_FUND"
}

object ExpenseCategory {
    const val TRANSPORT = "TRANSPORT"
    const val ACCOMMODATION = "PENGINAPAN"
    const val FOOD_DRINK = "MAKAN_MINUM"
    const val TICKETS_ACTIVITY = "TIKET_AKTIVITAS"
    const val SUPPLIES = "PERLENGKAPAN"
    const val PERSONAL = "PRIBADI"
    const val OTHER = "LAINNYA"

    val all: List<String> = listOf(
        TRANSPORT,
        ACCOMMODATION,
        FOOD_DRINK,
        TICKETS_ACTIVITY,
        SUPPLIES,
        PERSONAL,
        OTHER,
    )

    fun displayLabel(category: String): String = when (category) {
        TRANSPORT -> "Transportasi"
        ACCOMMODATION -> "Penginapan"
        FOOD_DRINK -> "Makan & Minum"
        TICKETS_ACTIVITY -> "Tiket & Aktivitas"
        SUPPLIES -> "Perlengkapan"
        PERSONAL -> "Pribadi"
        else -> "Lainnya"
    }
}

object SettlementStatus {
    const val OPEN = "OPEN"
    const val PARTIALLY_SETTLED = "PARTIALLY_SETTLED"
    const val SETTLED = "SETTLED"
    const val REVERSED = "REVERSED"
}

object CashAdvanceStatus {
    const val OPEN = "OPEN"
    const val PARTIALLY_RECONCILED = "PARTIALLY_RECONCILED"
    const val RECONCILED = "RECONCILED"
}

object LoanSourceType {
    const val SHARED_POOL = "SHARED_POOL"
    const val PARTICIPANT = "PARTICIPANT"
}

object ReimbursementSource {
    const val SHARED_CASH = "SHARED_CASH"
    const val PARTICIPANT_DIRECT = "PARTICIPANT_DIRECT"
}

object LedgerEntryType {
    const val CONTRIBUTION = "CONTRIBUTION"
    const val EXPENSE_ALLOCATION = "EXPENSE_ALLOCATION"
    const val SHARED_CASH_OUTFLOW = "SHARED_CASH_OUTFLOW"
    const val PERSONAL_ADVANCE_CREATED = "PERSONAL_ADVANCE_CREATED"
    const val REIMBURSEMENT = "REIMBURSEMENT"
    const val CASH_ADVANCE_DISBURSED = "CASH_ADVANCE_DISBURSED"
    const val CASH_ADVANCE_RECONCILED = "CASH_ADVANCE_RECONCILED"
    const val CASH_ADVANCE_RETURNED = "CASH_ADVANCE_RETURNED"
    const val LOAN_CREATED = "LOAN_CREATED"
    const val LOAN_REPAYMENT = "LOAN_REPAYMENT"
    const val REALLOCATION_OUT = "REALLOCATION_OUT"
    const val REALLOCATION_IN = "REALLOCATION_IN"
    const val REVERSAL = "REVERSAL"
}

object RelatedEntityType {
    const val CONTRIBUTION = "CONTRIBUTION"
    const val EXPENSE = "EXPENSE"
    const val PERSONAL_ADVANCE = "PERSONAL_ADVANCE"
    const val REIMBURSEMENT = "REIMBURSEMENT"
    const val CASH_ADVANCE = "CASH_ADVANCE"
    const val LOAN = "LOAN"
    const val REALLOCATION = "REALLOCATION"
}
