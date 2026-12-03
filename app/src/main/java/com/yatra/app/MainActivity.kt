package com.yatra.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.yatra.app.core.di.AppContainer
import com.yatra.app.navigation.YatraRootNavHost
import com.yatra.app.ui.theme.YatraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YatraTheme {
                val appContainer = remember { AppContainer(applicationContext) }
                var route by rememberSaveable { mutableStateOf(YatraRoute.Splash) }
                YatraRootNavHost(
                    route = route,
                    onNavigate = { destination -> route = destination },
                    authRepository = appContainer.authRepository,
                    membershipRepository = appContainer.tourMembershipRepository,
                    familyBookingRepository = appContainer.familyBookingRepository,
                    seatPlannerRepository = appContainer.seatPlannerRepository,
                )
            }
        }
    }
}
