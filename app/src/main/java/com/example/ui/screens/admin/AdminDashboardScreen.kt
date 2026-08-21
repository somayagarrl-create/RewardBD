package com.example.ui.screens.admin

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AdminAuditLogEntity
import com.example.data.local.AppSettingsEntity
import com.example.data.local.FraudFlagEntity
import com.example.data.local.TaskEntity
import com.example.data.local.UserEntity
import com.example.data.local.VideoCampaignEntity
import com.example.data.local.WithdrawalEntity
import com.example.domain.model.UserRole
import com.example.domain.model.WithdrawalStatus
import com.example.ui.components.StatusBadge
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PointsGold
import com.example.ui.theme.RejectedRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodels.AdminUiEvent
import com.example.ui.viewmodels.AdminViewModel
import kotlinx.coroutines.flow.collectLatest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun AdminDashboardScreen(
    adminViewModel: AdminViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val currentUser by adminViewModel.currentUser.collectAsState()
    val metrics by adminViewModel.metrics.collectAsState()
    val allUsers by adminViewModel.allUsers.collectAsState()
    val allWithdrawals by adminViewModel.allWithdrawals.collectAsState()
    val allCampaigns by adminViewModel.allCampaigns.collectAsState()
    val allTasks by adminViewModel.allTasks.collectAsState()
    val auditLogs by adminViewModel.auditLogs.collectAsState()
    val fraudFlags by adminViewModel.fraudFlags.collectAsState()
    val appSettings by adminViewModel.appSettings.collectAsState()
    val searchQuery by adminViewModel.searchQuery.collectAsState()
    val isLoading by adminViewModel.isLoading.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }

    // Dialog states
    var adjustPointsUser by remember { mutableStateOf<UserEntity?>(null) }
    var adjustPointsAmount by remember { mutableStateOf("100") }
    var adjustPointsReason by remember { mutableStateOf("") }

    var payoutWithdrawal by remember { mutableStateOf<WithdrawalEntity?>(null) }
    var payoutTrxId by remember { mutableStateOf("") }

    var rejectWithdrawal by remember { mutableStateOf<WithdrawalEntity?>(null) }
    var rejectReason by remember { mutableStateOf("Invalid mobile account number") }

    var editingCampaign by remember { mutableStateOf<VideoCampaignEntity?>(null) }
    var showNewCampaignDialog by remember { mutableStateOf(false) }

    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showNewTaskDialog by remember { mutableStateOf(false) }

    // Settings editable states
    var editPointsPerBdt by remember { mutableStateOf("${appSettings?.pointsPerBdt ?: 100}") }
    var editMinWithdrawal by remember { mutableStateOf("${appSettings?.minWithdrawalBdt ?: 50.0}") }
    var editMaxWithdrawal by remember { mutableStateOf("${appSettings?.maxWithdrawalBdt ?: 1000.0}") }
    var editAnnouncement by remember { mutableStateOf(appSettings?.announcementMessage ?: "") }

    LaunchedEffect(appSettings) {
        appSettings?.let {
            editPointsPerBdt = "${it.pointsPerBdt}"
            editMinWithdrawal = "${it.minWithdrawalBdt}"
            editMaxWithdrawal = "${it.maxWithdrawalBdt}"
            editAnnouncement = it.announcementMessage
        }
    }

    LaunchedEffect(Unit) {
        adminViewModel.refreshMetrics()
        adminViewModel.uiEvents.collectLatest { event ->
            when (event) {
                is AdminUiEvent.ShowToast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Role verification guard
    if (currentUser?.role != UserRole.ADMIN) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Access Denied",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Administrator privileges are required to access this control panel.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(onClick = onNavigateBack) {
                    Text("Return Back")
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("admin_dashboard_screen")
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onNavigateBack) {
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "Admin Control Center",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "RewardBD Server & Operation Manager",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(onClick = { adminViewModel.refreshMetrics() }) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh")
            }
        }

        // Tab Navigation
        val tabTitles = listOf("Overview", "Users", "Payouts", "Campaigns", "Settings")
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ) {
            tabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        // Tab Content
        when (selectedTab) {
            0 -> AdminOverviewTab(metrics = metrics, fraudFlags = fraudFlags)
            1 -> AdminUsersTab(
                users = allUsers,
                searchQuery = searchQuery,
                onSearchChange = { adminViewModel.setSearchQuery(it) },
                onToggleSuspension = { adminViewModel.toggleUserSuspension(it) },
                onAdjustPoints = { adjustPointsUser = it }
            )
            2 -> AdminPayoutsTab(
                withdrawals = allWithdrawals,
                onMarkPaid = { payoutWithdrawal = it },
                onReject = { rejectWithdrawal = it }
            )
            3 -> AdminCampaignsAndTasksTab(
                campaigns = allCampaigns,
                tasks = allTasks,
                onAddCampaign = { showNewCampaignDialog = true },
                onDeleteCampaign = { adminViewModel.deleteVideoCampaign(it.id) },
                onAddTask = { showNewTaskDialog = true },
                onDeleteTask = { adminViewModel.deleteTask(it.id) }
            )
            4 -> AdminSettingsAndAuditTab(
                pointsPerBdt = editPointsPerBdt,
                minWithdrawal = editMinWithdrawal,
                maxWithdrawal = editMaxWithdrawal,
                announcement = editAnnouncement,
                onPointsPerBdtChange = { editPointsPerBdt = it },
                onMinWithdrawalChange = { editMinWithdrawal = it },
                onMaxWithdrawalChange = { editMaxWithdrawal = it },
                onAnnouncementChange = { editAnnouncement = it },
                onSaveSettings = {
                    appSettings?.let { current ->
                        val updated = current.copy(
                            pointsPerBdt = editPointsPerBdt.toIntOrNull() ?: 100,
                            minWithdrawalBdt = editMinWithdrawal.toDoubleOrNull() ?: 50.0,
                            maxWithdrawalBdt = editMaxWithdrawal.toDoubleOrNull() ?: 1000.0,
                            announcementMessage = editAnnouncement
                        )
                        adminViewModel.updateSettings(updated)
                    }
                },
                auditLogs = auditLogs
            )
        }
    }

    // 1. Adjust Points Dialog
    adjustPointsUser?.let { targetUser ->
        AlertDialog(
            onDismissRequest = { adjustPointsUser = null },
            title = { Text("Adjust Points: ${targetUser.displayName}") },
            text = {
                Column {
                    Text("Enter positive number to credit or negative to debit.")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = adjustPointsAmount,
                        onValueChange = { adjustPointsAmount = it },
                        label = { Text("Points Delta (e.g. +500 or -200)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = adjustPointsReason,
                        onValueChange = { adjustPointsReason = it },
                        label = { Text("Mandatory Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val delta = adjustPointsAmount.toLongOrNull() ?: 0L
                        if (delta != 0L && adjustPointsReason.isNotBlank()) {
                            adminViewModel.adjustUserPoints(targetUser.id, delta, adjustPointsReason)
                            adjustPointsUser = null
                            adjustPointsReason = ""
                        }
                    },
                    enabled = adjustPointsReason.isNotBlank()
                ) {
                    Text("Apply Adjustment")
                }
            },
            dismissButton = {
                TextButton(onClick = { adjustPointsUser = null }) { Text("Cancel") }
            }
        )
    }

    // 2. Mark Paid Dialog
    payoutWithdrawal?.let { wth ->
        AlertDialog(
            onDismissRequest = { payoutWithdrawal = null },
            title = { Text("Complete Cashout Payout") },
            text = {
                Column {
                    Text("Payout Amount: ৳${wth.bdtAmount.toInt()} BDT via ${wth.paymentMethod.displayName}")
                    Text("Target Number: ${wth.accountType} (${wth.accountNumber})")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = payoutTrxId,
                        onValueChange = { payoutTrxId = it },
                        label = { Text("bKash/Nagad Transaction ID (TrxID)") },
                        placeholder = { Text("e.g. 9J8A7B6C5D") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (payoutTrxId.isNotBlank()) {
                            adminViewModel.markWithdrawalPaid(wth.id, payoutTrxId)
                            payoutWithdrawal = null
                            payoutTrxId = ""
                        }
                    },
                    enabled = payoutTrxId.isNotBlank()
                ) {
                    Text("Mark as Paid ✓")
                }
            },
            dismissButton = {
                TextButton(onClick = { payoutWithdrawal = null }) { Text("Cancel") }
            }
        )
    }

    // 3. Reject Payout Dialog (with Automatic Point Restoration)
    rejectWithdrawal?.let { wth ->
        AlertDialog(
            onDismissRequest = { rejectWithdrawal = null },
            title = { Text("Reject Withdrawal & Refund Balance") },
            text = {
                Column {
                    Text("Target: ৳${wth.bdtAmount.toInt()} BDT (${wth.pointsDeducted} points)")
                    Text("Note: Rejecting will automatically refund ${wth.pointsDeducted} points back to the user's available wallet.", color = Color(0xFFDC2626))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it },
                        label = { Text("Rejection Reason for User") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (rejectReason.isNotBlank()) {
                            adminViewModel.rejectWithdrawal(wth.id, rejectReason)
                            rejectWithdrawal = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    enabled = rejectReason.isNotBlank()
                ) {
                    Text("Reject & Refund Points")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectWithdrawal = null }) { Text("Cancel") }
            }
        )
    }

    // 4. Create New Video Campaign Dialog
    if (showNewCampaignDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var duration by remember { mutableStateOf("15") }
        var points by remember { mutableStateOf("50") }

        AlertDialog(
            onDismissRequest = { showNewCampaignDialog = false },
            title = { Text("Add Video Campaign") },
            text = {
                Column {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Video Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Watch Duration (Seconds)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = points, onValueChange = { points = it }, label = { Text("Reward Points") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            val newCamp = VideoCampaignEntity(
                                id = "camp_${UUID.randomUUID().toString().take(6)}",
                                title = title.trim(),
                                description = desc.trim(),
                                videoUrl = "https://www.w3schools.com/html/mov_bbb.mp4",
                                thumbnailUrl = "https://images.unsplash.com/photo-1574717024653-61fd2cf4d44d?w=400",
                                rewardPoints = points.toLongOrNull() ?: 50L,
                                requiredWatchDurationSeconds = duration.toIntOrNull() ?: 15,
                                active = true
                            )
                            adminViewModel.saveVideoCampaign(newCamp)
                            showNewCampaignDialog = false
                        }
                    }
                ) {
                    Text("Create Campaign")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCampaignDialog = false }) { Text("Cancel") }
            }
        )
    }

    // 5. Create New Task Dialog
    if (showNewTaskDialog) {
        var taskTitle by remember { mutableStateOf("") }
        var taskDesc by remember { mutableStateOf("") }
        var taskReward by remember { mutableStateOf("100") }

        AlertDialog(
            onDismissRequest = { showNewTaskDialog = false },
            title = { Text("Create Daily Task") },
            text = {
                Column {
                    OutlinedTextField(value = taskTitle, onValueChange = { taskTitle = it }, label = { Text("Task Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = taskDesc, onValueChange = { taskDesc = it }, label = { Text("Task Instructions") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = taskReward, onValueChange = { taskReward = it }, label = { Text("Reward Points") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (taskTitle.isNotBlank()) {
                            val newTask = TaskEntity(
                                id = "task_${UUID.randomUUID().toString().take(6)}",
                                title = taskTitle.trim(),
                                description = taskDesc.trim(),
                                rewardPoints = taskReward.toLongOrNull() ?: 100L,
                                taskType = com.example.domain.model.TaskType.APP_INTERACTION,
                                active = true
                            )
                            adminViewModel.saveTask(newTask)
                            showNewTaskDialog = false
                        }
                    }
                ) {
                    Text("Save Task")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewTaskDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AdminOverviewTab(
    metrics: com.example.domain.repository.AdminDashboardMetrics?,
    fraudFlags: List<FraudFlagEntity>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        // Metrics Grid
        item {
            Column {
                Text(
                    text = "System Key Metrics",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminMetricTile(
                        label = "Total Users",
                        value = "${metrics?.totalUsers ?: 0}",
                        icon = Icons.Default.People,
                        color = Color(0xFF2563EB),
                        modifier = Modifier.weight(1f)
                    )
                    AdminMetricTile(
                        label = "Points Issued",
                        value = "%,d".format(metrics?.totalPointsIssued ?: 0L),
                        icon = Icons.Default.Stars,
                        color = PointsGold,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminMetricTile(
                        label = "Pending Payouts",
                        value = "${metrics?.pendingWithdrawalsCount ?: 0}",
                        icon = Icons.Default.AccountBalanceWallet,
                        color = PendingAmber,
                        modifier = Modifier.weight(1f)
                    )
                    AdminMetricTile(
                        label = "Suspicious Flags",
                        value = "${metrics?.fraudFlagsCount ?: 0}",
                        icon = Icons.Default.Warning,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Fraud & Suspicious Telemetry Logs
        item {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Anti-Cheat & Fraud Telemetry Flags",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (fraudFlags.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF0FDF4)
                ) {
                    Text(
                        text = "✓ Clean System: No fraud or anomalous activity detected.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF166534),
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(fraudFlags.take(10)) { flag ->
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = Color(0xFFFEF2F2))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "⚠️ ${flag.flagType}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF991B1B)
                            )
                            Text(
                                text = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(flag.timestamp)),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF7F1D1D)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "User ID: ${flag.userId} • Reason: ${flag.reason} • [${flag.severity}]",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7F1D1D)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminUsersTab(
    users: List<UserEntity>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onToggleSuspension: (UserEntity) -> Unit,
    onAdjustPoints: (UserEntity) -> Unit
) {
    val filteredUsers = remember(users, searchQuery) {
        if (searchQuery.isBlank()) users
        else users.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
            it.email.contains(searchQuery, ignoreCase = true) ||
            it.referralCode.contains(searchQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search users by name, email, or referral code...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_search_input"),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        items(filteredUsers) { user ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = if (user.isSuspended) Color(0xFFFEF2F2) else MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "${user.email} • Code: ${user.referralCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (user.isSuspended) Color(0xFFFEE2E2) else Color(0xFFDCFCE7)
                        ) {
                            Text(
                                text = if (user.isSuspended) "SUSPENDED" else "ACTIVE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (user.isSuspended) Color(0xFF991B1B) else Color(0xFF166534),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = { onAdjustPoints(user) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Adjust Points")
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = { onToggleSuspension(user) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (user.isSuspended) SuccessGreen else MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text(if (user.isSuspended) "Activate" else "Suspend")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPayoutsTab(
    withdrawals: List<WithdrawalEntity>,
    onMarkPaid: (WithdrawalEntity) -> Unit,
    onReject: (WithdrawalEntity) -> Unit
) {
    var statusFilter by remember { mutableStateOf<WithdrawalStatus?>(null) }

    val filteredWithdrawals = remember(withdrawals, statusFilter) {
        if (statusFilter == null) withdrawals
        else withdrawals.filter { it.status == statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    null to "All",
                    WithdrawalStatus.PENDING to "Pending",
                    WithdrawalStatus.PAID to "Paid",
                    WithdrawalStatus.REJECTED to "Rejected"
                ).forEach { (status, label) ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { statusFilter = status },
                        label = { Text(label) },
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }
        }

        if (filteredWithdrawals.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No cashout requests found in this filter.")
                }
            }
        } else {
            items(filteredWithdrawals) { wth ->
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "৳${wth.bdtAmount.toInt()} BDT to ${wth.paymentMethod.displayName}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${wth.accountType}: ${wth.accountNumber} • (${wth.pointsDeducted} pts)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(status = wth.status)
                        }

                        if (!wth.paymentReference.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "TrxID: ${wth.paymentReference}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SuccessGreen
                            )
                        }

                        if (!wth.rejectionReason.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Rejection Reason: ${wth.rejectionReason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        if (wth.status == WithdrawalStatus.PENDING) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = { onReject(wth) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Reject & Refund")
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Button(
                                    onClick = { onMarkPaid(wth) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                ) {
                                    Text("Mark Paid")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCampaignsAndTasksTab(
    campaigns: List<VideoCampaignEntity>,
    tasks: List<TaskEntity>,
    onAddCampaign: () -> Unit,
    onDeleteCampaign: (VideoCampaignEntity) -> Unit,
    onAddTask: () -> Unit,
    onDeleteTask: (TaskEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Active Video Campaigns", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Button(onClick = onAddCampaign, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Video")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        items(campaigns) { camp ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = camp.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "${camp.requiredWatchDurationSeconds}s watch • +${camp.rewardPoints} pts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteCampaign(camp) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Daily Tasks & Offers", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Button(onClick = onAddTask, shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Task")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        items(tasks) { task ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = task.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "${task.description} • +${task.rewardPoints} pts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteTask(task) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSettingsAndAuditTab(
    pointsPerBdt: String,
    minWithdrawal: String,
    maxWithdrawal: String,
    announcement: String,
    onPointsPerBdtChange: (String) -> Unit,
    onMinWithdrawalChange: (String) -> Unit,
    onMaxWithdrawalChange: (String) -> Unit,
    onAnnouncementChange: (String) -> Unit,
    onSaveSettings: () -> Unit,
    auditLogs: List<AdminAuditLogEntity>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            Text(text = "Global Conversion & Limits", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = pointsPerBdt,
                onValueChange = onPointsPerBdtChange,
                label = { Text("Points Per ৳1.00 BDT (Conversion Rate)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = minWithdrawal,
                    onValueChange = onMinWithdrawalChange,
                    label = { Text("Min Payout (BDT)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxWithdrawal,
                    onValueChange = onMaxWithdrawalChange,
                    label = { Text("Max Payout (BDT)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = announcement,
                onValueChange = onAnnouncementChange,
                label = { Text("Global Banner Announcement") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onSaveSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Global App Settings", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "Admin Audit Log History", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(8.dp))
        }

        items(auditLogs.take(15)) { log ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = log.actionType, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(log.timestamp)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Admin: ${log.adminEmail} • ${log.details}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AdminMetricTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier.height(100.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(color.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold))
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
