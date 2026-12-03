package com.yatra.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yatra.app.R
import com.yatra.app.ui.components.YatraPrimaryButton
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.SkyBlue
import com.yatra.app.ui.theme.Surface as YatraSurface
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onLogin: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = YatraSpacing.page, vertical = YatraSpacing.large),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandHeader()
                Spacer(modifier = Modifier.height(YatraSpacing.extraLarge))
                BusHero()
                Spacer(modifier = Modifier.height(YatraSpacing.section))
                Text(
                    text = "Manage every mile together",
                    style = MaterialTheme.typography.headlineLarge,
                    color = Navy,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(YatraSpacing.small))
                Text(
                    text = "Keep your tours, passengers, seats and route updates organised in one place.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(YatraSpacing.extraLarge))
                YatraPrimaryButton(
                    text = "Get Started",
                    onClick = onGetStarted,
                )
                Spacer(modifier = Modifier.height(YatraSpacing.medium))
                OutlinedButton(
                    onClick = onLogin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(YatraSpacing.buttonHeight),
                    shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                ) {
                    Text(
                        "Log in",
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(YatraSpacing.large))
                Text(
                    text = "Built for bus tours, not just bookings",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SkyBlue,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = YatraSurface,
            shadowElevation = 2.dp,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "YATRA bus logo",
                modifier = Modifier.padding(4.dp),
            )
        }
        Spacer(modifier = Modifier.width(YatraSpacing.medium))
        Column {
            Text(
                text = "YATRA",
                style = MaterialTheme.typography.titleLarge,
                color = Navy,
            )
            Text(
                text = "Smart Bus Tour Management",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BusHero() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(196.dp),
        shape = RoundedCornerShape(YatraSpacing.cornerExtraLarge),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = "Illustration of a YATRA tour bus",
                modifier = Modifier.size(132.dp),
            )
            Text(
                text = "Every stop, seat and update in sync",
                style = MaterialTheme.typography.labelLarge,
                color = Navy,
                textAlign = TextAlign.Center,
            )
        }
    }
}
