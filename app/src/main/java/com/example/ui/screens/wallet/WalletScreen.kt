package com.example.ui.screens.wallet

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TransactionEntity
import com.example.data.local.WithdrawalEntity
import com.example.domain.model.TransactionStatus
import com.example.domain.model.TransactionType
import com.example.domain.model.WithdrawalStatus
import com.example.ui.components.RewardBDBannerAd
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TransactionItemCard
import com.example.ui.theme.BkashPink
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PointsGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodels.WalletUiEvent
import com.example.ui.viewmodels.WalletViewModel
import kotlinx.coroutines.flow.collectLatest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    walletViewModel: WalletViewModel
) {
    val context = LocalContext.current
    val wallet by walletViewModel.wallet.collectAsState()
    val transactions by walletViewModel.transactions.collectAsState()
    val userWithdrawals by walletViewModel.userWithdrawals.collectAsState()
    val appSettings by walletViewModel.appSettings.collectAsState()
    val selectedFilter by walletViewModel.selectedFilter.collectAsState()
    val isLoading by walletViewModel.isLoading.collectAsState()

    var showWithdrawalDialog by remember { mutableStateOf(false) }
    var selectedTransactionForDetails by remember { mutableStateOf<TransactionEntity?>(null) }
    var activeCategoryFilter by remember { mutableStateOf("ALL") } // ALL, REWARDS, WITHDRAWALS

    LaunchedEffect(Unit) {
        walletViewModel.uiEvents.collectLatest { event ->
            when (event) {
                is WalletUiEvent.ShowToast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                is WalletUiEvent.WithdrawalSubmitted -> {
                    showWithdrawalDialog = false
                    Toast.makeText(
                        context,
                        "Withdrawal request of ৳${event.bdt} BDT submitted successfully!",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val availablePoints = wallet?.availablePoints ?: 0L
    val pendingPoints = wallet?.pendingPoints ?: 0L
    val totalEarned = wallet?.totalEarned ?: 0L
    val totalWithdrawn = wallet?.totalWithdrawn ?: 0L

    val pointsPerBdt = appSettings?.pointsPerBdt ?: 100
    val minWithdrawalBdt = appSettings?.minWithdrawalBdt ?: 50.0
    val maxWithdrawalBdt = appSettings?.maxWithdrawalBdt ?: 1000.0

    val bdtAvailable = availablePoints.toDouble() / pointsPerBdt
    val bdtPending = pendingPoints.toDouble() / pointsPerBdt
    val bdtWithdrawn = totalWithdrawn.toDouble() / pointsPerBdt

    // Filter transactions
    val filteredTransactions = remember(transactions, activeCategoryFilter) {
        when (activeCategoryFilter) {
            "REWARDS" -> transactions.filter {
                it.type in listOf(
                    TransactionType.VIDEO_REWARD,
                    TransactionType.ADMOB_REWARD,
                    TransactionType.DAILY_CHECKIN,
                    TransactionType.TASK_REWARD,
                    TransactionType.REFERRAL_REWARD
                )
            }
            "WITHDRAWALS" -> transactions.filter {
                it.type in listOf(
                    TransactionType.WITHDRAWAL_RESERVED,
                    TransactionType.WITHDRAWAL_COMPLETED,
                    TransactionType.WITHDRAWAL_REJECTED
                )
            }
            else -> transactions
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("wallet_screen_scroll"),
        contentPadding = PaddingValues(bottom = 90.dp)
    ) {
        // Wallet Balances Showcase Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("wallet_hero_card"),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF0F172A), // Slate 900
                                    Color(0xFF312E81), // Indigo 900
                                    Color(0xFF4F46E5)  // Indigo 600
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Available Balance",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xCCFFFFFF)
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x33FFFFFF)
                            ) {
                                Text(
                                    text = "৳ ${String.format(Locale.US, "%.2f", bdtAvailable)} BDT",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "%,d".format(availablePoints),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 38.sp
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "Points (100 Points = ৳ 1.00 BDT)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xAAFFFFFF)
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // Stats Trio (Pending, Withdrawn, Total Earned)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x22FFFFFF))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "%,d".format(pendingPoints),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = PendingAmber
                                    )
                                )
                                Text(
                                    text = "Pending (৳%.0f)".format(bdtPending),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xCCFFFFFF)
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "%,d".format(totalWithdrawn),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF86EFAC)
                                    )
                                )
                                Text(
                                    text = "Paid (৳%.0f)".format(bdtWithdrawn),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xCCFFFFFF)
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "%,d".format(totalEarned),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = PointsGold
                                    )
                                )
                                Text(
                                    text = "Lifetime Earned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xCCFFFFFF)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary Withdrawal Action Button
        item {
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Button(
                    onClick = { showWithdrawalDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("request_withdrawal_main_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Withdraw to bKash / Nagad",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Active / Pending Withdrawal Requests
        if (userWithdrawals.any { it.status == WithdrawalStatus.PENDING || it.status == WithdrawalStatus.UNDER_REVIEW }) {
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    SectionHeader(title = "Active Cashout Requests")
                }
            }

            items(userWithdrawals.filter { it.status == WithdrawalStatus.PENDING || it.status == WithdrawalStatus.UNDER_REVIEW }) { wth ->
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    UserWithdrawalStatusCard(withdrawal = wth)
                }
            }
        }

        // Adaptive Banner Ad
        item {
            RewardBDBannerAd(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }

        // Transaction History Header & Filter Chips
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                SectionHeader(title = "Transaction Log")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "All Logs",
                        "REWARDS" to "Earnings",
                        "WITHDRAWALS" to "Withdrawals"
                    ).forEach { (key, label) ->
                        val isSelected = activeCategoryFilter == key
                        FilterChip(
                            selected = isSelected,
                            onClick = { activeCategoryFilter = key },
                            label = { Text(label) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }
            }
        }

        if (filteredTransactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No transactions found in this category.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredTransactions) { tx ->
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    TransactionItemCard(
                        transaction = tx,
                        onClick = { selectedTransactionForDetails = tx }
                    )
                }
            }
        }
    }

    // Withdrawal Input Dialog
    if (showWithdrawalDialog) {
        WithdrawalDialog(
            availablePoints = availablePoints,
            pointsPerBdt = pointsPerBdt,
            minWithdrawalBdt = minWithdrawalBdt,
            maxWithdrawalBdt = maxWithdrawalBdt,
            isLoading = isLoading,
            onDismiss = { showWithdrawalDialog = false },
            onSubmitWithdrawal = { method, phone, accountType, amountBdt ->
                walletViewModel.submitWithdrawal(method, phone, accountType, amountBdt)
            }
        )
    }

    // Transaction Details Bottom Sheet
    selectedTransactionForDetails?.let { tx ->
        ModalBottomSheet(
            onDismissRequest = { selectedTransactionForDetails = null },
            sheetState = rememberModalBottomSheetState()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "Transaction Details",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(16.dp))

                DetailRow(label = "Transaction ID", value = tx.id)
                DetailRow(label = "Description", value = tx.description)
                DetailRow(label = "Points", value = "${if (tx.pointsAmount > 0) "+" else ""}${tx.pointsAmount} pts")
                DetailRow(label = "BDT Value", value = "৳ ${String.format(Locale.US, "%.2f", tx.bdtAmount)}")
                DetailRow(label = "Status", value = tx.status.name)
                DetailRow(
                    label = "Date & Time",
                    value = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(tx.createdAt))
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { selectedTransactionForDetails = null },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
fun UserWithdrawalStatusCard(
    withdrawal: WithdrawalEntity,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        if (withdrawal.paymentMethod.displayName == "bKash") BkashPink.copy(alpha = 0.15f)
                        else NagadOrange.copy(alpha = 0.15f),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (withdrawal.paymentMethod.displayName == "bKash") "bK" else "Nag",
                    fontWeight = FontWeight.Black,
                    color = if (withdrawal.paymentMethod.displayName == "bKash") BkashPink else NagadOrange
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "৳${withdrawal.bdtAmount.toInt()} BDT to ${withdrawal.paymentMethod.displayName}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "${withdrawal.accountType}: ${withdrawal.accountNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            StatusBadge(status = withdrawal.status)
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
    }
}
