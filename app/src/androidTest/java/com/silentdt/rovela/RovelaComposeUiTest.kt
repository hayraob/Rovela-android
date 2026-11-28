package com.silentdt.rovela

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.silentdt.rovela.data.backup.RovelaBackupManager
import com.silentdt.rovela.data.local.RovelaDatabase
import com.silentdt.rovela.data.local.entity.ParticipantRole
import com.silentdt.rovela.data.repository.LocalRovelaRepository
import com.silentdt.rovela.ui.RovelaApp
import com.silentdt.rovela.ui.RovelaViewModel
import com.silentdt.rovela.ui.theme.RovelaTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RovelaComposeUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var database: RovelaDatabase
    private lateinit var repository: LocalRovelaRepository
    private lateinit var backupManager: RovelaBackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, RovelaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LocalRovelaRepository(database = database)
        backupManager = RovelaBackupManager(backupStore = repository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun horizontalFilterChipsSetoranAwalAndHariIniAreScrollableAndDisplayed() {
        val tripId = runBlocking {
            val trip = repository.createTrip(
                title = "Perjalanan Dieng",
                destination = "Wonosobo",
            )
            repository.addParticipant(
                tripId = trip.id,
                displayName = "Haydar",
                role = ParticipantRole.TREASURER,
            )
            trip.id
        }

        val viewModel = RovelaViewModel(
            repository = repository,
            backupManager = backupManager,
        )
        viewModel.openTrip(tripId)

        composeTestRule.setContent {
            RovelaTheme {
                RovelaApp(viewModel = viewModel)
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Perjalanan Dieng").assertIsDisplayed()

        // DEF-05: Scroll horizontal chip row before asserting visibility
        composeTestRule.onNodeWithText("Setoran awal")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithText("Hari ini")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun tripListDisplaysEmptyStateAndDeveloperCredit() {
        val viewModel = RovelaViewModel(
            repository = repository,
            backupManager = backupManager,
        )

        composeTestRule.setContent {
            RovelaTheme {
                RovelaApp(viewModel = viewModel)
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("ROVELA").assertIsDisplayed()
        composeTestRule.onNodeWithText("Belum Ada Perjalanan").assertIsDisplayed()
        composeTestRule.onNodeWithText("Silent.dt by Haydar").assertIsDisplayed()
    }

    @Test
    fun selectingSetoranAwalChipSwitchesToCashAndLoansTab() {
        val tripId = runBlocking {
            val trip = repository.createTrip(title = "Trip Bromo")
            repository.addParticipant(tripId = trip.id, displayName = "Budi")
            trip.id
        }

        val viewModel = RovelaViewModel(
            repository = repository,
            backupManager = backupManager,
        )
        viewModel.openTrip(tripId)

        composeTestRule.setContent {
            RovelaTheme {
                RovelaApp(viewModel = viewModel)
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Setoran awal")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Catat Setoran").assertIsDisplayed()
    }
}
