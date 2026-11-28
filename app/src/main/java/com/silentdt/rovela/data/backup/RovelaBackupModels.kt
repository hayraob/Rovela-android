package com.silentdt.rovela.data.backup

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
import kotlinx.serialization.Serializable

@Serializable
data class RovelaBackupPayload(
    val schemaVersion: Int = CURRENT_BACKUP_SCHEMA_VERSION,
    val appId: String = EXPECTED_APP_ID,
    val developerCredit: String = EXPECTED_DEVELOPER_CREDIT,
    val exportedAtMillis: Long,
    val trips: List<TripEntity> = emptyList(),
    val participants: List<ParticipantEntity> = emptyList(),
    val contributions: List<ContributionEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val allocations: List<ExpenseAllocationEntity> = emptyList(),
    val personalAdvances: List<PersonalAdvanceEntity> = emptyList(),
    val cashAdvances: List<CashAdvanceEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val reallocations: List<ReallocationEntity> = emptyList(),
    val reimbursements: List<ReimbursementEntity> = emptyList(),
    val ledgerEntries: List<LedgerEntryEntity> = emptyList(),
) {
    companion object {
        const val CURRENT_BACKUP_SCHEMA_VERSION = 1
        const val EXPECTED_APP_ID = "com.silentdt.rovela"
        const val EXPECTED_DEVELOPER_CREDIT = "Silent.dt by Haydar"
    }
}

data class BackupRestoreSummary(
    val tripCount: Int,
    val participantCount: Int,
    val contributionCount: Int,
    val expenseCount: Int,
    val ledgerEntryCount: Int,
)

interface RovelaBackupStore {
    suspend fun readFullBackupPayload(exportedAtMillis: Long): RovelaBackupPayload
    suspend fun replaceAllFromBackup(payload: RovelaBackupPayload)
}

class BackupException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
