package com.silentdt.rovela

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.silentdt.rovela.data.backup.RovelaBackupManager
import com.silentdt.rovela.data.backup.RovelaBackupPayload
import com.silentdt.rovela.data.backup.RovelaBackupStore
import com.silentdt.rovela.data.local.RovelaDatabase
import com.silentdt.rovela.data.local.entity.ContributionType
import com.silentdt.rovela.data.local.entity.ExpenseCategory
import com.silentdt.rovela.data.local.entity.ExpenseEntity
import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.LedgerEntryType
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.ParticipantRole
import com.silentdt.rovela.data.local.entity.PaymentSource
import com.silentdt.rovela.data.local.entity.PersonalAdvanceEntity
import com.silentdt.rovela.data.local.entity.SettlementStatus
import com.silentdt.rovela.data.local.entity.TripEntity
import com.silentdt.rovela.data.local.entity.TripStatus
import com.silentdt.rovela.data.repository.LocalRovelaRepository
import com.silentdt.rovela.data.repository.RecordExpenseRequest
import com.silentdt.rovela.domain.finance.FinancialLedgerEngine
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RovelaInstrumentedTest {

    private lateinit var context: Context
    private lateinit var dbName: String
    private lateinit var database: RovelaDatabase
    private lateinit var repository: LocalRovelaRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbName = "rovela_instrumented_${UUID.randomUUID()}.db"
        database = Room.databaseBuilder(context, RovelaDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .build()
        repository = LocalRovelaRepository(database = database)
    }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun getTripSnapshotIsAtomicUnderConcurrentWalWritesAndSafeInsideNestedTransaction() = runBlocking {
        val now = 1_732_700_000_000L
        val trip = repository.createTrip(title = "Uji Atomik WAL", destination = "Bandung")
        val p1 = repository.addParticipant(trip.id, "Ayu", ParticipantRole.TREASURER)
        val p2 = repository.addParticipant(trip.id, "Bima", ParticipantRole.MEMBER)
        val p3 = repository.addParticipant(trip.id, "Citra", ParticipantRole.MEMBER)

        repository.recordContribution(
            tripId = trip.id,
            participantId = p1.id,
            amountRupiah = 1_500_000L,
            custodianParticipantId = p1.id,
            contributionType = ContributionType.INITIAL_DEPOSIT,
            dateMillis = now,
        )
        repository.recordContribution(
            tripId = trip.id,
            participantId = p2.id,
            amountRupiah = 1_500_000L,
            custodianParticipantId = p1.id,
            contributionType = ContributionType.INITIAL_DEPOSIT,
            dateMillis = now,
        )
        repository.recordContribution(
            tripId = trip.id,
            participantId = p3.id,
            amountRupiah = 1_500_000L,
            custodianParticipantId = p1.id,
            contributionType = ContributionType.INITIAL_DEPOSIT,
            dateMillis = now,
        )

        val totalWrites = 25
        val writerStarted = CountDownLatch(1)
        val writerFinished = AtomicBoolean(false)

        val writerJob = launch(Dispatchers.IO) {
            writerStarted.countDown()
            for (index in 1..totalWrites) {
                repository.recordExpense(
                    RecordExpenseRequest(
                        tripId = trip.id,
                        title = "Pengeluaran WAL #$index",
                        expenseScope = ExpenseScope.SHARED_ALL,
                        totalAmountRupiah = 30_000L + index.toLong(),
                        payerParticipantId = p1.id,
                        beneficiaryParticipantIds = listOf(p1.id, p2.id, p3.id),
                        paymentSource = PaymentSource.SHARED_CASH,
                        category = ExpenseCategory.FOOD_DRINK,
                        dateMillis = now + index,
                    )
                )
            }
            writerFinished.set(true)
        }

        val readerDeferred = async(Dispatchers.IO) {
            assertTrue("Writer did not start in time", writerStarted.await(10, TimeUnit.SECONDS))
            var snapshotCount = 0
            while (!writerFinished.get() || snapshotCount < 5) {
                val snapshot = repository.getTripSnapshot(trip.id)
                assertNotNull("Snapshot must not be null during concurrent writes", snapshot)
                val nonNullSnapshot = snapshot!!
                val allocationsByExpense = nonNullSnapshot.allocations.groupBy { it.expenseId }

                // Every expense visible in the snapshot must have complete matching allocations
                // and complete ledger entries (no torn reads across tables).
                for (expense in nonNullSnapshot.expenses) {
                    val allocs = allocationsByExpense[expense.id].orEmpty()
                    assertEquals(
                        "Expense ${expense.id} must have 3 allocations in atomic snapshot",
                        3,
                        allocs.size,
                    )
                    assertEquals(
                        "Allocation sum must equal expense total in atomic snapshot",
                        expense.totalAmountRupiah,
                        allocs.sumOf { it.allocatedAmountRupiah },
                    )
                    val relatedLedger = nonNullSnapshot.ledgerEntries.filter { it.relatedEntityId == expense.id }
                    assertTrue(
                        "Expense ${expense.id} must have matching ledger entries in atomic snapshot",
                        relatedLedger.isNotEmpty(),
                    )
                }

                val summary = FinancialLedgerEngine.calculateTripSummary(nonNullSnapshot)
                assertTrue(
                    "Snapshot financial reconciliation must hold (discrepancy=${summary.reconciliationDiscrepancyRupiah})",
                    summary.isReconciled,
                )
                snapshotCount++
                if (writerFinished.get() && nonNullSnapshot.expenses.size == totalWrites) {
                    break
                }
            }
            snapshotCount
        }

        writerJob.join()
        val observedSnapshots = readerDeferred.await()
        assertTrue("Reader should observe snapshots concurrently", observedSnapshots > 0)

        // Verify getTripSnapshot() is safe inside an already-active nested Room transaction
        // and observes uncommitted writes made inside the enclosing transaction.
        val nestedObservedCount = database.withTransaction {
            val beforeInsideTx = repository.getTripSnapshot(trip.id)
            assertNotNull(beforeInsideTx)
            assertEquals(totalWrites, beforeInsideTx!!.expenses.size)

            repository.recordExpense(
                RecordExpenseRequest(
                    tripId = trip.id,
                    title = "Pengeluaran Dalam Transaksi Bersarang",
                    expenseScope = ExpenseScope.SHARED_ALL,
                    totalAmountRupiah = 90_000L,
                    payerParticipantId = p2.id,
                    beneficiaryParticipantIds = listOf(p1.id, p2.id, p3.id),
                    paymentSource = PaymentSource.PERSONAL_CASH,
                    category = ExpenseCategory.TRANSPORT,
                    dateMillis = now + 999L,
                )
            )

            val afterInsideTx = repository.getTripSnapshot(trip.id)
            assertNotNull(afterInsideTx)
            val nestedSummary = FinancialLedgerEngine.calculateTripSummary(afterInsideTx!!)
            assertTrue("Nested transaction snapshot must reconcile", nestedSummary.isReconciled)
            assertEquals(1, afterInsideTx.personalAdvances.size)
            afterInsideTx.expenses.size
        }

        assertEquals(totalWrites + 1, nestedObservedCount)
    }

    @Test
    fun backupManagerRethrowsCancellationExceptionOnExportAndImport() = runBlocking {
        val cancellingStore = object : RovelaBackupStore {
            override suspend fun readFullBackupPayload(exportedAtMillis: Long): RovelaBackupPayload {
                throw CancellationException("Pembatalan ekspor teruji")
            }

            override suspend fun replaceAllFromBackup(payload: RovelaBackupPayload) {
                throw CancellationException("Pembatalan impor teruji")
            }
        }

        val backupManager = RovelaBackupManager(backupStore = cancellingStore)

        // 1. Export must rethrow CancellationException directly instead of returning Result.failure
        try {
            val result = backupManager.exportToJson()
            fail("Expected CancellationException on exportToJson, but received Result: $result")
        } catch (expected: CancellationException) {
            assertEquals("Pembatalan ekspor teruji", expected.message)
        }

        // 2. Import must rethrow CancellationException directly instead of returning Result.failure
        val validEmptyBackup = Json.encodeToString(
            RovelaBackupPayload.serializer(),
            RovelaBackupPayload(
                schemaVersion = RovelaBackupPayload.CURRENT_BACKUP_SCHEMA_VERSION,
                appId = RovelaBackupPayload.EXPECTED_APP_ID,
                developerCredit = RovelaBackupPayload.EXPECTED_DEVELOPER_CREDIT,
                exportedAtMillis = 1_732_700_000_000L,
            ),
        )

        try {
            val result = backupManager.importFromJson(validEmptyBackup)
            fail("Expected CancellationException on importFromJson, but received Result: $result")
        } catch (expected: CancellationException) {
            assertEquals("Pembatalan impor teruji", expected.message)
        }
    }

    @Test
    fun databaseRejectsDuplicatePersonalAdvanceForSameExpenseId() = runBlocking {
        val now = 1_732_700_000_000L
        val tripId = "trip-unique-advance"
        val payerId = "participant-payer"
        val expenseId = "expense-unique-advance"

        database.tripDao().insertTrip(
            TripEntity(
                id = tripId,
                title = "Trip Uji Unik Talangan",
                status = TripStatus.ACTIVE,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
        )
        database.participantDao().insertParticipant(
            ParticipantEntity(
                id = payerId,
                tripId = tripId,
                displayName = "Dina",
                role = ParticipantRole.MEMBER,
                isActive = true,
                createdAtMillis = now,
            )
        )
        database.expenseDao().insertExpense(
            ExpenseEntity(
                id = expenseId,
                tripId = tripId,
                title = "Sewa Mobil",
                expenseScope = ExpenseScope.SHARED_ALL,
                totalAmountRupiah = 600_000L,
                payerParticipantId = payerId,
                paymentSource = PaymentSource.PERSONAL_CASH,
                category = ExpenseCategory.TRANSPORT,
                dateMillis = now,
                isReversed = false,
                createdAtMillis = now,
            )
        )

        val firstAdvance = PersonalAdvanceEntity(
            id = "advance-1",
            tripId = tripId,
            expenseId = expenseId,
            payerParticipantId = payerId,
            amountRupiah = 600_000L,
            settledAmountRupiah = 0L,
            status = SettlementStatus.OPEN,
            note = "Talangan pertama",
            createdAtMillis = now,
        )
        database.personalAdvanceDao().insertPersonalAdvance(firstAdvance)

        val duplicateAdvance = PersonalAdvanceEntity(
            id = "advance-2",
            tripId = tripId,
            expenseId = expenseId,
            payerParticipantId = payerId,
            amountRupiah = 600_000L,
            settledAmountRupiah = 0L,
            status = SettlementStatus.OPEN,
            note = "Talangan duplikat untuk expenseId yang sama",
            createdAtMillis = now + 1L,
        )

        try {
            database.personalAdvanceDao().insertPersonalAdvance(duplicateAdvance)
            fail("Expected SQLiteConstraintException when inserting duplicate PersonalAdvanceEntity for same expenseId")
        } catch (expected: SQLiteConstraintException) {
            assertNotNull(expected.message)
        }

        val storedAdvances = database.personalAdvanceDao().getPersonalAdvancesForTrip(tripId)
        assertEquals(1, storedAdvances.size)
        assertEquals("advance-1", storedAdvances.single().id)
    }

    @Test
    fun launcherIntentResolvesMainActivity() {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setPackage(context.packageName)
        }
        val resolved = context.packageManager.queryIntentActivities(launcherIntent, 0)
        assertTrue(
            "App must be discoverable via ACTION_MAIN + CATEGORY_LAUNCHER",
            resolved.any { it.activityInfo.name == MainActivity::class.java.name },
        )
    }

    @Test
    fun reverseExpenseCreatesTraceableReversalLedgerAndRestoresBalances() = runBlocking {
        val now = 1_732_700_000_000L
        val trip = repository.createTrip(title = "Uji Pembalikan", destination = "Malang")
        val p1 = repository.addParticipant(trip.id, "Andi", ParticipantRole.TREASURER)
        val p2 = repository.addParticipant(trip.id, "Budi", ParticipantRole.MEMBER)

        repository.recordContribution(trip.id, p1.id, 500_000L, p1.id, ContributionType.INITIAL_DEPOSIT, now)
        repository.recordContribution(trip.id, p2.id, 500_000L, p1.id, ContributionType.INITIAL_DEPOSIT, now)

        val expense = repository.recordExpense(
            RecordExpenseRequest(
                tripId = trip.id,
                title = "Makan Siang Keliru",
                expenseScope = ExpenseScope.SHARED_ALL,
                totalAmountRupiah = 200_000L,
                payerParticipantId = p1.id,
                beneficiaryParticipantIds = listOf(p1.id, p2.id),
                paymentSource = PaymentSource.SHARED_CASH,
                category = ExpenseCategory.FOOD_DRINK,
                dateMillis = now,
            )
        )

        repository.reverseExpense(expense.id, "Salah nominal")

        val snapshot = repository.getTripSnapshot(trip.id)!!
        val storedExpense = snapshot.expenses.single { it.id == expense.id }
        assertTrue("Expense must be marked isReversed=true", storedExpense.isReversed)

        val reversalEntries = snapshot.ledgerEntries.filter {
            it.entryType == LedgerEntryType.REVERSAL && it.relatedEntityId == expense.id
        }
        assertTrue("Reversal entries must be recorded", reversalEntries.isNotEmpty())
        assertTrue(
            "Every reversal entry must reference its original ledger entry ID",
            reversalEntries.all { it.reversalOfEntryId != null },
        )

        val summary = FinancialLedgerEngine.calculateTripSummary(snapshot)
        assertEquals(0L, summary.totalTripExpensesRupiah)
        assertEquals(1_000_000L, summary.physicalSharedCashBalanceRupiah)
        assertTrue(summary.isReconciled)

        try {
            repository.reverseExpense(expense.id, "Duplikat pembatalan")
            fail("Reversing an already reversed expense must throw IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            assertNotNull(expected.message)
        }
    }

    @Test
    fun recordExpenseValidationFailureLeavesNoPartialRecords() = runBlocking {
        val now = 1_732_700_000_000L
        val trip = repository.createTrip(title = "Uji Rollback Atomik")
        val p1 = repository.addParticipant(trip.id, "Andi", ParticipantRole.TREASURER)
        repository.recordContribution(trip.id, p1.id, 500_000L, p1.id, ContributionType.INITIAL_DEPOSIT, now)

        try {
            repository.recordExpense(
                RecordExpenseRequest(
                    tripId = trip.id,
                    title = "Pengeluaran Penerima Tidak Valid",
                    expenseScope = ExpenseScope.SHARED_SELECTED,
                    totalAmountRupiah = 100_000L,
                    payerParticipantId = p1.id,
                    beneficiaryParticipantIds = listOf(p1.id, "peserta-tidak-ada"),
                    paymentSource = PaymentSource.SHARED_CASH,
                    category = ExpenseCategory.OTHER,
                    dateMillis = now,
                )
            )
            fail("Expected IllegalArgumentException for unknown beneficiary")
        } catch (expected: IllegalArgumentException) {
            assertNotNull(expected.message)
        }

        val snapshot = repository.getTripSnapshot(trip.id)!!
        assertEquals(0, snapshot.expenses.size)
        assertEquals(0, snapshot.allocations.size)
        assertEquals(1, snapshot.ledgerEntries.size)
        assertEquals(500_000L, FinancialLedgerEngine.calculateTripSummary(snapshot).physicalSharedCashBalanceRupiah)
    }
}
