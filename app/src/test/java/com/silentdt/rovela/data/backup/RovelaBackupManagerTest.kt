package com.silentdt.rovela.data.backup

import com.silentdt.rovela.data.local.entity.ContributionEntity
import com.silentdt.rovela.data.local.entity.ContributionType
import com.silentdt.rovela.data.local.entity.ExpenseAllocationEntity
import com.silentdt.rovela.data.local.entity.ExpenseCategory
import com.silentdt.rovela.data.local.entity.ExpenseEntity
import com.silentdt.rovela.data.local.entity.ExpenseScope
import com.silentdt.rovela.data.local.entity.LedgerEntryEntity
import com.silentdt.rovela.data.local.entity.LedgerEntryType
import com.silentdt.rovela.data.local.entity.ParticipantEntity
import com.silentdt.rovela.data.local.entity.ParticipantRole
import com.silentdt.rovela.data.local.entity.PaymentSource
import com.silentdt.rovela.data.local.entity.RelatedEntityType
import com.silentdt.rovela.data.local.entity.TripEntity
import com.silentdt.rovela.data.local.entity.TripStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RovelaBackupManagerTest {

    private val now = 1_732_700_000_000L

    private fun sampleValidPayload(): RovelaBackupPayload {
        val trip = TripEntity(
            id = "t1",
            title = "Trip Bali",
            destination = "Bali",
            startDateMillis = null,
            endDateMillis = null,
            status = TripStatus.ACTIVE,
            notes = "",
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        val p1 = ParticipantEntity("p1", "t1", "Andi", ParticipantRole.TREASURER, true, now)
        val p2 = ParticipantEntity("p2", "t1", "Budi", ParticipantRole.MEMBER, true, now)
        val c1 = ContributionEntity("c1", "t1", "p1", "p1", 1_000_000L, ContributionType.INITIAL_DEPOSIT, now, "", now)
        val e1 = ExpenseEntity(
            id = "e1",
            tripId = "t1",
            title = "Makan Malam",
            expenseScope = ExpenseScope.SHARED_ALL,
            totalAmountRupiah = 200_000L,
            payerParticipantId = "p1",
            paymentSource = PaymentSource.SHARED_CASH,
            category = ExpenseCategory.FOOD_DRINK,
            dateMillis = now,
            createdAtMillis = now,
        )
        val a1 = ExpenseAllocationEntity("a1", "t1", "e1", "p1", 100_000L, false)
        val a2 = ExpenseAllocationEntity("a2", "t1", "e1", "p2", 100_000L, false)
        val l1 = LedgerEntryEntity(
            id = "l1",
            tripId = "t1",
            participantId = "p1",
            entryType = LedgerEntryType.CONTRIBUTION,
            cashDeltaRupiah = 1_000_000L,
            allocationDeltaRupiah = 1_000_000L,
            relatedEntityType = RelatedEntityType.CONTRIBUTION,
            relatedEntityId = "c1",
            description = "Setoran awal",
            timestampMillis = now,
        )
        return RovelaBackupPayload(
            exportedAtMillis = now,
            trips = listOf(trip),
            participants = listOf(p1, p2),
            contributions = listOf(c1),
            expenses = listOf(e1),
            expenseAllocations = listOf(a1, a2),
            ledgerEntries = listOf(l1),
        )
    }

    @Test
    fun exportAndImportRethrowCancellationException() = runTest {
        val store = object : RovelaBackupStore {
            override suspend fun readFullBackupPayload(exportedAtMillis: Long): RovelaBackupPayload {
                throw CancellationException("cancel-export")
            }

            override suspend fun replaceAllFromBackup(payload: RovelaBackupPayload) {
                throw CancellationException("cancel-import")
            }
        }
        val manager = RovelaBackupManager(backupStore = store)

        try {
            manager.exportToJson()
            fail("exportToJson must rethrow CancellationException")
        } catch (e: CancellationException) {
            assertEquals("cancel-export", e.message)
        }

        val validJson = Json.encodeToString(
            RovelaBackupPayload.serializer(),
            RovelaBackupPayload(exportedAtMillis = 1_732_700_000_000L),
        )
        try {
            manager.importFromJson(validJson)
            fail("importFromJson must rethrow CancellationException")
        } catch (e: CancellationException) {
            assertEquals("cancel-import", e.message)
        }
    }

    @Test
    fun importRejectsWrongAppIdAndUnsupportedSchemaVersion() = runTest {
        val store = object : RovelaBackupStore {
            override suspend fun readFullBackupPayload(exportedAtMillis: Long): RovelaBackupPayload {
                return RovelaBackupPayload(exportedAtMillis = exportedAtMillis)
            }

            override suspend fun replaceAllFromBackup(payload: RovelaBackupPayload) = Unit
        }
        val manager = RovelaBackupManager(backupStore = store)

        val wrongAppIdJson = Json.encodeToString(
            RovelaBackupPayload.serializer(),
            RovelaBackupPayload(
                appId = "com.example.other",
                exportedAtMillis = 1_732_700_000_000L,
            ),
        )
        val wrongAppIdResult = manager.importFromJson(wrongAppIdJson)
        assertTrue(wrongAppIdResult.isFailure)

        val wrongVersionJson = Json.encodeToString(
            RovelaBackupPayload.serializer(),
            RovelaBackupPayload(
                schemaVersion = 99,
                exportedAtMillis = 1_732_700_000_000L,
            ),
        )
        val wrongVersionResult = manager.importFromJson(wrongVersionJson)
        assertTrue(wrongVersionResult.isFailure)
    }

    @Test
    fun exportAndImportRoundTripRestoresAllEntitiesCleanly() = runTest {
        var currentPayload = sampleValidPayload()
        var restoredPayload: RovelaBackupPayload? = null
        val store = object : RovelaBackupStore {
            override suspend fun readFullBackupPayload(exportedAtMillis: Long): RovelaBackupPayload {
                return currentPayload.copy(exportedAtMillis = exportedAtMillis)
            }

            override suspend fun replaceAllFromBackup(payload: RovelaBackupPayload) {
                restoredPayload = payload
                currentPayload = payload
            }
        }
        val manager = RovelaBackupManager(backupStore = store)

        val exported = manager.exportToJson()
        assertTrue(exported.isSuccess)

        val imported = manager.importFromJson(exported.getOrThrow())
        assertTrue(imported.isSuccess)
        val summary = imported.getOrThrow()
        assertEquals(1, summary.tripCount)
        assertEquals(2, summary.participantCount)
        assertEquals(1, summary.expenseCount)
        assertEquals(1, summary.ledgerEntryCount)
        assertEquals(2, restoredPayload?.expenseAllocations?.size)
    }

    @Test
    fun importRejectsCorruptedReferencesDuplicatesAndMismatchedAllocations() = runTest {
        val store = object : RovelaBackupStore {
            override suspend fun readFullBackupPayload(exportedAtMillis: Long): RovelaBackupPayload {
                return RovelaBackupPayload(exportedAtMillis = exportedAtMillis)
            }

            override suspend fun replaceAllFromBackup(payload: RovelaBackupPayload) = Unit
        }
        val manager = RovelaBackupManager(backupStore = store)
        val base = sampleValidPayload()

        // 1. Duplicate contribution ID
        val dupContrib = base.copy(contributions = base.contributions + base.contributions.first())
        assertTrue(manager.importFromJson(Json.encodeToString(RovelaBackupPayload.serializer(), dupContrib)).isFailure)

        // 2. Allocation sum mismatch
        val badAlloc = base.copy(
            expenseAllocations = listOf(
                ExpenseAllocationEntity("a1", "t1", "e1", "p1", 100_000L, false),
                ExpenseAllocationEntity("a2", "t1", "e1", "p2", 90_000L, false),
            ),
        )
        assertTrue(manager.importFromJson(Json.encodeToString(RovelaBackupPayload.serializer(), badAlloc)).isFailure)

        // 3. ADVANCE_FUND expense referencing missing cashAdvanceId
        val badAdvanceRef = base.copy(
            expenses = listOf(
                base.expenses.first().copy(
                    paymentSource = PaymentSource.ADVANCE_FUND,
                    cashAdvanceId = "ca-missing",
                ),
            ),
        )
        assertTrue(manager.importFromJson(Json.encodeToString(RovelaBackupPayload.serializer(), badAdvanceRef)).isFailure)

        // 4. Ledger reversal referencing non-existent entry
        val badReversalRef = base.copy(
            ledgerEntries = base.ledgerEntries + LedgerEntryEntity(
                id = "l2",
                tripId = "t1",
                participantId = "p1",
                entryType = LedgerEntryType.REVERSAL,
                cashDeltaRupiah = 0L,
                relatedEntityType = RelatedEntityType.EXPENSE,
                relatedEntityId = "e1",
                reversalOfEntryId = "l-missing",
                description = "Pembalikan yatim",
                timestampMillis = now + 1L,
            ),
        )
        assertTrue(manager.importFromJson(Json.encodeToString(RovelaBackupPayload.serializer(), badReversalRef)).isFailure)

        // 5. Cross-trip participant mismatch
        val secondTrip = TripEntity(
            id = "t2",
            title = "Trip Lain",
            destination = "",
            startDateMillis = null,
            endDateMillis = null,
            status = TripStatus.ACTIVE,
            notes = "",
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        val crossTripContrib = base.copy(
            trips = base.trips + secondTrip,
            contributions = listOf(base.contributions.first().copy(tripId = "t2")),
        )
        assertTrue(manager.importFromJson(Json.encodeToString(RovelaBackupPayload.serializer(), crossTripContrib)).isFailure)
    }
}
