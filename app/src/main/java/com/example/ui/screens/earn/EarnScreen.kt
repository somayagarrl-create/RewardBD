package com.example.ui.screens.earn

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.TaskEntity
import com.example.data.local.VideoCampaignEntity
import com.example.ui.components.RewardBDBannerAd
import com.example.ui.components.RewardSuccessDialog
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BkashPink
import com.example.ui.theme.PointsGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodels.AuthViewModel
import com.example.ui.viewmodels.EarnUiEvent
import com.example.ui.viewmodels.EarnViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun EarnScreen(
    earnViewModel: EarnViewModel,
    authViewModel: AuthViewModel,
    onWatchVideoClick: (VideoCampaignEntity) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val activeCampaigns by earnViewModel.activeCampaigns.collectAsState()
    val activeTasks by earnViewModel.activeTasks.collectAsState()
    val completedTasks by earnViewModel.completedTasks.collectAsState()
    val isCheckedInToday by earnViewModel.isCheckedInToday.collectAsState()
    val currentStreak by earnViewModel.currentStreak.collectAsState()
    val todayVideoRewards by earnViewModel.todayVideoRewards.collectAsState()
    val todayAdMobRewards by earnViewModel.todayAdMobRewards.collectAsState()
    val referralCount by earnViewModel.referralCount.collectAsState()
    val referralEarnings by earnViewModel.referralEarnings.collectAsState()
    val isLoading by earnViewModel.isLoading.collectAsState()
    val currentUser by authViewModel.currentUser.collectAsState()
    val appSettings by earnViewModel.appSettings.collectAsState()

    var showRewardDialog by remember { mutableStateOf<Pair<String, Long>?>(null) }
    var enteredReferralCode by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        earnViewModel.refreshState()
        earnViewModel.uiEvents.collectLatest { event ->
            when (event) {
                is EarnUiEvent.ShowToast -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
                is EarnUiEvent.RewardClaimed -> {
                    showRewardDialog = Pair(event.title, event.points)
                }
            }
        }
    }

    val completedTaskIds = remember(completedTasks) {
        completedTasks.map { it.taskId }.toSet()
    }

    val maxAdMobPerDay = appSettings?.dailyAdLimit ?: 20
    val maxVideosPerDay = appSettings?.dailyVideoLimit ?: 20

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("earn_screen_scroll"),
        contentPadding = PaddingValues(bottom = 90.dp)
    ) {
        // Daily Streak Card
        item {
            DailyCheckinStreakCard(
                isCheckedInToday = isCheckedInToday,
                currentStreak = currentStreak,
                isLoading = isLoading,
                onClaimCheckin = { earnViewModel.claimDailyCheckin() },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }

        // AdMob Rewarded Ad Card
        item {
            SponsoredAdCard(
                todayCount = todayAdMobRewards,
                maxCount = maxAdMobPerDay,
                isLoading = isLoading,
                onWatchAdClick = {
                    activity?.let { earnViewModel.watchRewardedAd(it) }
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }

        // Section: Watch & Earn Videos
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                SectionHeader(
                    title = "Watch & Earn Videos",
                    actionLabel = "$todayVideoRewards/$maxVideosPerDay Today"
                )
            }
        }

        if (activeCampaigns.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No video campaigns currently active. Check back shortly!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(activeCampaigns) { campaign ->
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    VideoCampaignItemCard(
                        campaign = campaign,
                        isLimitReached = todayVideoRewards >= maxVideosPerDay,
                        onWatchClick = { onWatchVideoClick(campaign) }
                    )
                }
            }
        }

        // Adaptive Banner Ad
        item {
            RewardBDBannerAd(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
        }

        // Section: Daily Tasks & Offers
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                SectionHeader(title = "Daily Tasks & Missions")
            }
        }

        if (activeTasks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All tasks completed for today! Check back tomorrow.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(activeTasks) { task ->
                val isCompleted = completedTaskIds.contains(task.id)
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    DailyTaskItemCard(
                        task = task,
                        isCompleted = isCompleted,
                        isLoading = isLoading,
                        onClaimTask = { earnViewModel.claimTask(task) }
                    )
                }
            }
        }

        // Section: Refer & Earn Program
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                SectionHeader(title = "Refer & Earn Program")
                ReferralProgramCard(
                    userReferralCode = currentUser?.referralCode ?: "RBD-0000",
                    referralCount = referralCount,
                    referralEarnings = referralEarnings,
                    hasReferredBy = !currentUser?.referredBy.isNullOrBlank(),
                    enteredCode = enteredReferralCode,
                    onEnteredCodeChange = { enteredReferralCode = it },
                    onApplyCode = {
                        earnViewModel.applyReferralCode(enteredReferralCode)
                        enteredReferralCode = ""
                    }
                )
            }
        }
    }

    // Celebration Dialog
    showRewardDialog?.let { (title, points) ->
        RewardSuccessDialog(
            title = title,
            pointsEarned = points,
            onDismiss = { showRewardDialog = null }
        )
    }
}

@Composable
fun DailyCheckinStreakCard(
    isCheckedInToday: Boolean,
    currentStreak: Int,
    isLoading: Boolean,
    onClaimCheckin: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_checkin_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔥", fontSize = 22.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Daily Check-in Streak",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Day $currentStreak of 7-Day Cycle",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF3C7)
                ) {
                    Text(
                        text = "+${20 + (currentStreak * 5)} pts",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF92400E),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 7 Days Visual Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                for (day in 1..7) {
                    val isChecked = day <= currentStreak && isCheckedInToday
                    val isCurrentDay = day == currentStreak + 1 && !isCheckedInToday

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    when {
                                        isChecked -> SuccessGreen
                                        isCurrentDay -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    CircleShape
                                )
                                .border(
                                    width = if (isCurrentDay) 2.dp else 0.dp,
                                    color = if (isCurrentDay) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChecked) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Text(
                                    text = "$day",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isCurrentDay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "D$day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onClaimCheckin,
                enabled = !isCheckedInToday && !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("claim_checkin_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCheckedInToday) Color(0xFFE2E8F0) else MaterialTheme.colorScheme.primary,
                    contentColor = if (isCheckedInToday) Color(0xFF94A3B8) else Color.White
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else if (isCheckedInToday) {
                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Checked In for Today ✓", fontWeight = FontWeight.Bold)
                } else {
                    Text("Claim Daily Streak Bonus", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SponsoredAdCard(
    todayCount: Int,
    maxCount: Int,
    isLoading: Boolean,
    onWatchAdClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLimitReached = todayCount >= maxCount

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = Color(0xFF1E293B)
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(PointsGold.copy(alpha = 0.2f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Stars,
                    contentDescription = null,
                    tint = PointsGold,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sponsored Video Ad",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = "+30 Points • ($todayCount/$maxCount today)",
                    style = MaterialTheme.typography.bodySmall,
                    color = PointsGold
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = onWatchAdClick,
                enabled = !isLimitReached && !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PointsGold,
                    contentColor = Color(0xFF3B2300)
                ),
                modifier = Modifier.testTag("watch_sponsored_ad_button")
            ) {
                Text(
                    text = if (isLimitReached) "Limit" else "Watch Ad",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun VideoCampaignItemCard(
    campaign: VideoCampaignEntity,
    isLimitReached: Boolean,
    onWatchClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isLimitReached) { onWatchClick() }
            .testTag("campaign_item_${campaign.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Video Thumbnail
            Box(
                modifier = Modifier
                    .size(width = 90.dp, height = 65.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = campaign.thumbnailUrl,
                    contentDescription = campaign.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(Color(0x99000000), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Details
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = campaign.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${campaign.requiredWatchDurationSeconds}s watch time",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Reward badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFDCFCE7)
            ) {
                Text(
                    text = "+${campaign.rewardPoints} pts",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF166534),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun DailyTaskItemCard(
    task: TaskEntity,
    isCompleted: Boolean,
    isLoading: Boolean,
    onClaimTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.5.dp)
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
                        if (isCompleted) Color(0xFFDCFCE7) else MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isCompleted) "✓" else "🎯",
                    fontSize = 20.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isCompleted) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFDCFCE7)
                ) {
                    Text(
                        text = "Claimed",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF166534),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            } else {
                Button(
                    onClick = onClaimTask,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("+${task.rewardPoints} pts", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
fun ReferralProgramCard(
    userReferralCode: String,
    referralCount: Int,
    referralEarnings: Long,
    hasReferredBy: Boolean,
    enteredCode: String,
    onEnteredCodeChange: (String) -> Unit,
    onApplyCode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.5.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Invite Friends & Earn",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Get 150 points for every friend who joins!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("🎁", fontSize = 24.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Stats strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$referralCount",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "Friends Joined",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "+$referralEarnings",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = SuccessGreen
                        )
                    )
                    Text(
                        text = "Referral Points",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // User referral code box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "YOUR REFERRAL CODE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = userReferralCode,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                    )
                }

                Row {
                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Referral Code", userReferralCode))
                            Toast.makeText(context, "Referral Code Copied!", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copy")
                    }

                    IconButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Join RewardBD and start earning bKash & Nagad cash! Use my referral code: $userReferralCode to get 500 bonus points instantly."
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Referral Code"))
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = "Share")
                    }
                }
            }

            if (!hasReferredBy) {
                Spacer(modifier = Modifier.height(16.dp))
                // Have a referral code input
                Text(
                    text = "Have a referral code from a friend?",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = enteredCode,
                        onValueChange = { onEnteredCodeChange(it) },
                        placeholder = { Text("Enter code (e.g. RBD-XXX)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onApplyCode,
                        enabled = enteredCode.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}
