package com.silentdt.rovela.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.silentdt.rovela.ui.screens.BackupRestoreScreen
import com.silentdt.rovela.ui.screens.TripDetailScreen
import com.silentdt.rovela.ui.screens.TripListScreen

@Composable
fun RovelaApp(
    viewModel: RovelaViewModel,
) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val trips by viewModel.trips.collectAsStateWithLifecycle()
    val tripDetail by viewModel.selectedTripDetail.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback.message) {
        val message = feedback.message
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (currentScreen) {
                RovelaScreen.TRIP_LIST -> {
                    TripListScreen(
                        trips = trips,
                        onOpenTrip = viewModel::openTrip,
                        onCreateTrip = viewModel::createTrip,
                        onOpenBackupRestore = viewModel::openBackupRestore,
                    )
                }

                RovelaScreen.TRIP_DETAIL -> {
                    val detail = tripDetail
                    if (detail == null) {
                        TripListScreen(
                            trips = trips,
                            onOpenTrip = viewModel::openTrip,
                            onCreateTrip = viewModel::createTrip,
                            onOpenBackupRestore = viewModel::openBackupRestore,
                        )
                    } else {
                        TripDetailScreen(
                            detail = detail,
                            onBack = viewModel::openTripList,
                            onOpenBackup = viewModel::openBackupRestore,
                            onUpdateTrip = viewModel::updateTrip,
                            onUpdateTripStatus = viewModel::updateTripStatus,
                            onAddParticipant = viewModel::addParticipant,
                            onSetParticipantActive = viewModel::setParticipantActive,
                            onRecordContribution = viewModel::recordContribution,
                            onRecordExpense = viewModel::recordExpense,
                            onReverseExpense = viewModel::reverseExpense,
                            onSettlePersonalAdvance = viewModel::settlePersonalAdvance,
                            onDisburseCashAdvance = viewModel::disburseCashAdvance,
                            onReturnUnusedCashAdvance = viewModel::returnUnusedCashAdvance,
                            onRecordLoan = viewModel::recordLoan,
                            onRepayLoan = viewModel::repayLoan,
                            onRecordPermanentReallocation = viewModel::recordPermanentReallocation,
                        )
                    }
                }

                RovelaScreen.BACKUP_RESTORE -> {
                    BackupRestoreScreen(
                        state = backupState,
                        onBack = viewModel::openTripList,
                        onExport = viewModel::exportBackup,
                        onValidate = viewModel::validateBackupJson,
                        onConfirmImport = viewModel::confirmImportBackup,
                    )
                }
            }
        }
    }
}
