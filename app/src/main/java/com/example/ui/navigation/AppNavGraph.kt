package com.example.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.data.local.VideoCampaignEntity
import com.example.ui.screens.admin.AdminDashboardScreen
import com.example.ui.screens.auth.WelcomeAuthScreen
import com.example.ui.screens.earn.WatchVideoPlayerScreen
import com.example.ui.screens.main.MainScreen
import com.example.ui.screens.notifications.NotificationCenterScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.viewmodels.AdminViewModel
import com.example.ui.viewmodels.AdminViewModelFactory
import com.example.ui.viewmodels.AuthViewModel
import com.example.ui.viewmodels.AuthViewModelFactory
import com.example.ui.viewmodels.EarnViewModel
import com.example.ui.viewmodels.EarnViewModelFactory
import com.example.ui.viewmodels.HomeViewModel
import com.example.ui.viewmodels.HomeViewModelFactory
import com.example.ui.viewmodels.NotificationViewModel
import com.example.ui.viewmodels.NotificationViewModelFactory
import com.example.ui.viewmodels.WalletViewModel
import com.example.ui.viewmodels.WalletViewModelFactory

object AppDestinations {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val AUTH = "auth"
    const val MAIN = "main"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"
    const val WATCH_VIDEO = "watch_video/{campaignId}"
}

@Composable
fun AppNavGraph(
    navController: NavHostController
) {
    val context = LocalContext.current

    val authViewModel: AuthViewModel = viewModel(factory = AuthViewModelFactory(context))
    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModelFactory(context))
    val earnViewModel: EarnViewModel = viewModel(factory = EarnViewModelFactory(context))
    val walletViewModel: WalletViewModel = viewModel(factory = WalletViewModelFactory(context))
    val notificationViewModel: NotificationViewModel = viewModel(factory = NotificationViewModelFactory(context))
    val adminViewModel: AdminViewModel = viewModel(factory = AdminViewModelFactory(context))

    val activeCampaigns by earnViewModel.activeCampaigns.collectAsState()

    NavHost(
        navController = navController,
        startDestination = AppDestinations.SPLASH,
        enterTransition = { fadeIn(animationSpec = tween(250)) },
        exitTransition = { fadeOut(animationSpec = tween(250)) }
    ) {
        composable(AppDestinations.SPLASH) {
            SplashScreen(
                onNavigateToHome = {
                    navController.navigate(AppDestinations.MAIN) {
                        popUpTo(AppDestinations.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    navController.navigate(AppDestinations.AUTH) {
                        popUpTo(AppDestinations.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(AppDestinations.ONBOARDING) {
                        popUpTo(AppDestinations.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(AppDestinations.ONBOARDING) {
            OnboardingScreen(
                onFinishOnboarding = {
                    navController.navigate(AppDestinations.AUTH) {
                        popUpTo(AppDestinations.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(AppDestinations.AUTH) {
            WelcomeAuthScreen(
                viewModel = authViewModel,
                onNavigateToHome = {
                    navController.navigate(AppDestinations.MAIN) {
                        popUpTo(AppDestinations.AUTH) { inclusive = true }
                    }
                }
            )
        }

        composable(AppDestinations.MAIN) {
            MainScreen(
                homeViewModel = homeViewModel,
                earnViewModel = earnViewModel,
                walletViewModel = walletViewModel,
                authViewModel = authViewModel,
                notificationViewModel = notificationViewModel,
                onNavigateToVideo = { campaign ->
                    navController.navigate("watch_video/${campaign.id}")
                },
                onNavigateToNotifications = {
                    navController.navigate(AppDestinations.NOTIFICATIONS)
                },
                onNavigateToAdmin = {
                    navController.navigate(AppDestinations.ADMIN)
                },
                onNavigateToLogin = {
                    navController.navigate(AppDestinations.AUTH) {
                        popUpTo(AppDestinations.MAIN) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = AppDestinations.WATCH_VIDEO,
            arguments = listOf(navArgument("campaignId") { type = NavType.StringType })
        ) { backStackEntry ->
            val campaignId = backStackEntry.arguments?.getString("campaignId")
            val campaign = activeCampaigns.find { it.id == campaignId }
                ?: VideoCampaignEntity(
                    id = campaignId ?: "camp_001",
                    title = "Featured Showcase Campaign",
                    description = "Watch this sponsored video presentation to claim points.",
                    videoUrl = "https://www.w3schools.com/html/mov_bbb.mp4",
                    thumbnailUrl = "https://images.unsplash.com/photo-1574717024653-61fd2cf4d44d?w=400",
                    rewardPoints = 50,
                    requiredWatchDurationSeconds = 15
                )

            WatchVideoPlayerScreen(
                campaign = campaign,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(AppDestinations.NOTIFICATIONS) {
            NotificationCenterScreen(
                notificationViewModel = notificationViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(AppDestinations.ADMIN) {
            AdminDashboardScreen(
                adminViewModel = adminViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
