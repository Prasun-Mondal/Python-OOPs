package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppTab
import com.example.data.FinanceFormatters
import com.example.ui.FinanceViewModel
import com.example.ui.components.BackupDueBanner
import com.example.ui.components.BluebratzHeader
import com.example.ui.components.FloatingPillTabBar
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.components.PinLockOverlay
import com.example.ui.screens.ExpensesTab
import com.example.ui.screens.IncomeTab
import com.example.ui.screens.MoreTab
import com.example.ui.screens.NetWorthTab
import com.example.ui.theme.BluebratzTheme
import com.example.ui.theme.LocalFinanceColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val viewModel: FinanceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        setContent {
            BluebratzTheme {
                BluebratzApp(viewModel = viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }
}

@Composable
private fun BluebratzApp(viewModel: FinanceViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pinState by viewModel.pinState.collectAsStateWithLifecycle()
    val fc = LocalFinanceColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var showMonthPicker by remember { mutableStateOf(false) }

    // Scroll to top when switching tabs
    LaunchedEffect(uiState.selectedTab) {
        scrollState.scrollTo(0)
    }

    // Back button behavior for cancelable PIN overlay or secondary tabs
    BackHandler(enabled = pinState.visible && pinState.cancelable) {
        viewModel.onPinKeyPress("c")
    }
    BackHandler(enabled = !pinState.visible && uiState.selectedTab != AppTab.EXPENSES) {
        viewModel.selectTab(AppTab.EXPENSES)
    }

    // SAF JSON Backup Exporter (zero storage permissions needed)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = viewModel.buildBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
                viewModel.onBackupSaved("Backup saved")
            } catch (_: Exception) {
                viewModel.setBackupMessage("Couldn’t save backup file.")
            }
        }
    }

    // SAF JSON / CSV Backup Importer (zero storage permissions needed)
    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                }
                if (text != null) {
                    viewModel.restoreFromText(text)
                } else {
                    viewModel.setBackupMessage("Couldn’t read that file.")
                }
            } catch (_: Exception) {
                viewModel.setBackupMessage("Couldn’t read that file.")
            }
        }
    }

    fun launchBackupExport() {
        exportLauncher.launch("bluebratz-backup-${FinanceFormatters.todayYmd()}.json")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(fc.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BluebratzHeader(
                monthLabel = uiState.selectedMonthLabel,
                showMonthPill = uiState.selectedTab != AppTab.MORE,
                onMonthPillClick = { showMonthPicker = true }
            )

            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                BackupDueBanner(
                    visible = uiState.isBackupDue,
                    message = uiState.backupDueMessage,
                    onBackupNow = { launchBackupExport() },
                    onSnooze = { viewModel.snoozeBackupReminder() }
                )

                if (uiState.selectedTab != AppTab.MORE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .padding(top = 18.dp, bottom = 16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_month_and_year),
                            style = MaterialTheme.typography.labelMedium,
                            color = fc.muted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = uiState.selectedMonthLabel,
                            style = MaterialTheme.typography.displayMedium,
                            color = fc.text
                        )
                    }
                }

                AnimatedContent(
                    targetState = uiState.selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tabTransition"
                ) { tab ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        when (tab) {
                            AppTab.EXPENSES -> ExpensesTab(
                                state = uiState,
                                onBudgetChange = viewModel::setBudget,
                                onAddExpense = viewModel::addExpense,
                                onDeleteExpense = viewModel::deleteExpense,
                                onExpenseDateChange = viewModel::setExpenseFormDate,
                                onRangeChange = viewModel::setSpendingRange
                            )
                            AppTab.INCOME -> IncomeTab(
                                state = uiState,
                                onAddIncome = viewModel::addIncome,
                                onDeleteIncome = viewModel::deleteIncome,
                                onIncomeDateChange = viewModel::setIncomeFormDate
                            )
                            AppTab.NET_WORTH -> NetWorthTab(
                                state = uiState,
                                onAddAsset = viewModel::addAsset,
                                onUpdateAssetAmount = viewModel::updateAssetAmount,
                                onDeleteAsset = viewModel::deleteAsset,
                                onCopyPreviousMonth = viewModel::copyHoldingsFromPreviousMonth
                            )
                            AppTab.MORE -> MoreTab(
                                state = uiState,
                                onExportBackup = { launchBackupExport() },
                                onPickRestoreFile = {
                                    restoreFileLauncher.launch(arrayOf("application/json", "text/csv", "text/plain", "*/*"))
                                },
                                onRestoreFromText = viewModel::restoreFromText,
                                onSetOrChangePin = viewModel::startSetOrChangePinFlow,
                                onRemovePin = viewModel::startRemovePinFlow
                            )
                        }
                    }
                }

                // Bottom breathing space so content scrolls cleanly past floating pill tab bar
                Spacer(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .height(110.dp)
                )
            }
        }

        // Floating pill tab bar
        FloatingPillTabBar(
            selectedTab = uiState.selectedTab,
            showMoreBadge = uiState.isBackupDue,
            onSelectTab = viewModel::selectTab,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // Month & year selector dialog
        if (showMonthPicker) {
            MonthYearPickerDialog(
                selectedMonth = uiState.selectedMonth,
                onDismiss = { showMonthPicker = false },
                onConfirm = { picked ->
                    viewModel.selectMonth(picked)
                    showMonthPicker = false
                }
            )
        }

        // Full-screen intro splash & 4-digit PIN lock overlay
        PinLockOverlay(
            state = pinState,
            onKeyPress = viewModel::onPinKeyPress
        )
    }
}
