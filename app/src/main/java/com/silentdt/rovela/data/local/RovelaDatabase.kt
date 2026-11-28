package com.silentdt.rovela.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.silentdt.rovela.data.local.dao.CashAdvanceDao
import com.silentdt.rovela.data.local.dao.ContributionDao
import com.silentdt.rovela.data.local.dao.ExpenseDao
import com.silentdt.rovela.data.local.dao.LedgerDao
import com.silentdt.rovela.data.local.dao.LoanDao
import com.silentdt.rovela.data.local.dao.ParticipantDao
import com.silentdt.rovela.data.local.dao.PersonalAdvanceDao
import com.silentdt.rovela.data.local.dao.ReallocationDao
import com.silentdt.rovela.data.local.dao.ReimbursementDao
import com.silentdt.rovela.data.local.dao.TripDao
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

@Database(
    entities = [
        TripEntity::class,
        ParticipantEntity::class,
        ContributionEntity::class,
        ExpenseEntity::class,
        ExpenseAllocationEntity::class,
        PersonalAdvanceEntity::class,
        CashAdvanceEntity::class,
        LoanEntity::class,
        ReallocationEntity::class,
        ReimbursementEntity::class,
        LedgerEntryEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class RovelaDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun participantDao(): ParticipantDao
    abstract fun contributionDao(): ContributionDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun personalAdvanceDao(): PersonalAdvanceDao
    abstract fun cashAdvanceDao(): CashAdvanceDao
    abstract fun loanDao(): LoanDao
    abstract fun reallocationDao(): ReallocationDao
    abstract fun reimbursementDao(): ReimbursementDao
    abstract fun ledgerDao(): LedgerDao

    companion object {
        const val DATABASE_NAME = "rovela.db"

        fun create(context: Context): RovelaDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                RovelaDatabase::class.java,
                DATABASE_NAME,
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }
}
