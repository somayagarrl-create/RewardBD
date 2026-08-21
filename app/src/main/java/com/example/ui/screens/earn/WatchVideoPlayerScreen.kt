package com.example.ui.screens.earn

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.VideoCampaignEntity
import com.example.data.local.WatchSessionEntity
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.RewardRepository
import com.example.domain.repository.RewardResult
import com.example.ui.components.RewardBDBannerAd
import com.example.ui.components.RewardSuccessDialog
import com.example.ui.theme.PointsGold
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WatchVideoPlayerScreen(
    campaign: VideoCampaignEntity,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authRepo = AuthRepository.getInstance(context)
    val rewardRepo = RewardRepository.getInstance(context)

    val currentUser by authRepo.currentUserState.collectAsState()

    var watchSession by remember { mutableStateOf<WatchSessionEntity?>(null) }
    var secondsWatched by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var isRewardClaimed by remember { mutableStateOf(false) }
    var isClaiming by remember { mutableStateOf(false) }
    var showCelebrationDialog by remember { mutableStateOf(false) }

    val requiredDuration = campaign.requiredWatchDurationSeconds
    val isEligibleForReward = secondsWatched >= requiredDuration

    // Start watch session on initialization
    LaunchedEffect(campaign.id) {
        currentUser?.let { user ->
            val session = rewardRepo.startWatchSession(user.id, campaign.id)
            watchSession = session
        }
    }

    // Playback and Countdown Timer
    LaunchedEffect(isPlaying, secondsWatched, isRewardClaimed) {
        if (isPlaying && !isRewardClaimed && secondsWatched < requiredDuration + 5) {
            delay(1000)
            secondsWatched += 1
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("video_back_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0x33FFFFFF)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stars,
                            contentDescription = null,
                            tint = PointsGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "+${campaign.rewardPoints} Points",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PointsGold
                        )
                    }
                }
            }

            // Video Player Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = campaign.thumbnailUrl,
                    contentDescription = campaign.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Overlay gradient
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x99000000))
                            )
                        )
                )

                // Play / Pause Overlay Button
                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier
                        .size(64.dp)
                        .background(Color(0x88000000), CircleShape)
                        .testTag("video_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }

                // Live timer chip in video bottom corner
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .background(Color(0xCC000000), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$secondsWatched / ${requiredDuration}s",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isEligibleForReward) SuccessGreen else Color.White
                    )
                }
            }

            // Progress Bar under video
            LinearProgressIndicator(
                progress = { (secondsWatched.toFloat() / requiredDuration).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = if (isEligibleForReward) SuccessGreen else MaterialTheme.colorScheme.primary,
                trackColor = Color(0xFF334155)
            )

            // Content Details & Reward Claim section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(20.dp)
            ) {
                Text(
                    text = campaign.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = campaign.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF94A3B8)
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Watch Status Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1E293B)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    if (isEligibleForReward) SuccessGreen.copy(alpha = 0.2f)
                                    else Color(0xFF334155),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isEligibleForReward) Icons.Default.CheckCircle else Icons.Default.Timer,
                                contentDescription = null,
                                tint = if (isEligibleForReward) SuccessGreen else PointsGold,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column {
                            Text(
                                text = if (isEligibleForReward) "Verification Complete!" else "Anti-Cheat Verification",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = if (isEligibleForReward) {
                                    "You watched the required $requiredDuration seconds. You can now claim your reward!"
                                } else {
                                    "Watch for ${requiredDuration - secondsWatched} more seconds to unlock points."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Reward Claim Button
                Button(
                    onClick = {
                        val session = watchSession
                        val user = currentUser
                        if (session != null && user != null && isEligibleForReward && !isRewardClaimed) {
                            scope.launch {
                                isClaiming = true
                                val result = rewardRepo.claimVideoReward(
                                    userId = user.id,
                                    videoId = campaign.id,
                                    sessionToken = session.sessionToken,
                                    durationWatchedSeconds = secondsWatched,
                                    idempotencyKey = session.idempotencyKey
                                )
                                isClaiming = false
                                when (result) {
                                    is RewardResult.Success -> {
                                        isRewardClaimed = true
                                        showCelebrationDialog = true
                                    }
                                    is RewardResult.Error -> {
                                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                    },
                    enabled = isEligibleForReward && !isRewardClaimed && !isClaiming,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("claim_video_reward_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isEligibleForReward) PointsGold else Color(0xFF334155),
                        contentColor = if (isEligibleForReward) Color(0xFF3B2300) else Color(0xFF64748B)
                    )
                ) {
                    if (isClaiming) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else if (isRewardClaimed) {
                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reward Claimed!", fontWeight = FontWeight.Bold)
                    } else if (isEligibleForReward) {
                        Icon(imageVector = Icons.Default.Stars, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Claim +${campaign.rewardPoints} Points", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    } else {
                        Text("Watch ${requiredDuration - secondsWatched}s to Claim", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showCelebrationDialog) {
        RewardSuccessDialog(
            title = "Reward Credited! 🎉",
            pointsEarned = campaign.rewardPoints,
            onDismiss = {
                showCelebrationDialog = false
                onNavigateBack()
            }
        )
    }
}
