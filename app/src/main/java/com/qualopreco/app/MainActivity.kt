package com.qualopreco.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.qualopreco.app.data.PriceRepository
import com.qualopreco.app.ui.HomeScreen
import com.qualopreco.app.ui.ManualEntryScreen
import com.qualopreco.app.ui.ProductDetailScreen
import com.qualopreco.app.ui.ScanReceiptScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PriceRepository.seedOnlineDataIfEmpty()
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") { HomeScreen(navController) }
                        composable("manual") { ManualEntryScreen(navController) }
                        composable("scan") { ScanReceiptScreen(navController) }
                        composable(
                            "product/{name}",
                            arguments = listOf(navArgument("name") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val name = backStackEntry.arguments?.getString("name").orEmpty()
                            ProductDetailScreen(productName = name)
                        }
                    }
                }
            }
        }
    }
}
