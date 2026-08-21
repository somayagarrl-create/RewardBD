package com.example.ui.screens.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.VideoCampaignEntity
import com.example.ui.screens.earn.EarnScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.wallet.WalletScreen
import com.example.ui.viewmodels.AuthViewModel
import com.example.ui.viewmodels.EarnViewModel
import com.example.ui.viewmodels.HomeViewModel
import com.example.ui.viewmodels.NotificationViewModel
import com.example.ui.viewmodels.WalletViewModel

data class NavItem(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun MainScreen(
    homeViewModel: HomeViewModel,
    earnViewModel: EarnViewModel,
    walletViewModel: WalletViewModel,
    authViewModel: AuthViewModel,
    notificationViewModel: NotificationViewModel,
    onNavigateToVideo: (VideoCampaignEntity) -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val navItems = listOf(
        NavItem("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        NavItem("Earn", Icons.Filled.MonetizationOn, Icons.Outlined.MonetizationOn, "nav_earn"),
        NavItem("Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet"),
        NavItem("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
    )

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                modifier = Modifier.testTag("bottom_nav_bar")
            ) {
                navItems.forEachIndexed { index, item ->
                    val isSelected = selectedTabIndex == index
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { selectedTabIndex = index },
                        icon = {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.title
                            )
                        },
                        label = {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.testTag(item.testTag)
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (selectedTabIndex) {
                0 -> HomeScreen(
                    homeViewModel = homeViewModel,
                    notificationViewModel = notificationViewModel,
                    onNavigateToEarnTab = { selectedTabIndex = 1 },
                    onNavigateToWalletTab = { selectedTabIndex = 2 },
                    onNavigateToNotifications = onNavigateToNotifications,
                    onNavigateToAdmin = onNavigateToAdmin,
                    onWatchVideoClick = { selectedTabIndex = 1 }
                )
                1 -> EarnScreen(
                    earnViewModel = earnViewModel,
                    authViewModel = authViewModel,
                    onWatchVideoClick = { campaign ->
                        onNavigateToVideo(campaign)
                    }
                )
                2 -> WalletScreen(
                    walletViewModel = walletViewModel
                )
                3 -> ProfileScreen(
                    authViewModel = authViewModel,
                    onNavigateToAdmin = onNavigateToAdmin,
                    onNavigateToNotifications = onNavigateToNotifications
                )
            }
        }
    }
}
