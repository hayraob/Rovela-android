package com.silentdt.rovela.data.local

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

data class TripSnapshot(
    val trip: TripEntity,
    val participants: List<ParticipantEntity>,
    val contributions: List<ContributionEntity>,
    val expenses: List<ExpenseEntity>,
    val allocations: List<ExpenseAllocationEntity>,
    val personalAdvances: List<PersonalAdvanceEntity>,
    val cashAdvances: List<CashAdvanceEntity>,
    val loans: List<LoanEntity>,
    val reallocations: List<ReallocationEntity>,
    val reimbursements: List<ReimbursementEntity>,
    val ledgerEntries: List<LedgerEntryEntity>,
)
