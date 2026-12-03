package com.yatra.app.auth.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yatra.app.ui.components.YatraInfoCard
import com.yatra.app.ui.components.YatraTopBar
import com.yatra.app.ui.theme.ErrorContainer
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Success
import com.yatra.app.ui.theme.SuccessContainer
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun AuthScreenContainer(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    topBarTitle: String = "YATRA",
    content: @Composable ColumnScope.() -> Unit,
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
                    .padding(horizontal = YatraSpacing.page, vertical = YatraSpacing.small),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                YatraTopBar(title = topBarTitle, onBack = onBack)
                Spacer(modifier = Modifier.height(YatraSpacing.medium))
                Text(
                    text = title,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.headlineLarge,
                    color = Navy,
                )
                Text(
                    text = subtitle,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(YatraSpacing.large))
                content()
                Spacer(modifier = Modifier.height(YatraSpacing.large))
            }
        }
    }
}

@Composable
fun AuthFeedbackBanner(
    errorMessage: String? = null,
    infoMessage: String? = null,
    successMessage: String? = null,
) {
    when {
        errorMessage != null -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                color = ErrorContainer,
            ) {
                Text(
                    text = errorMessage,
                    modifier = Modifier.padding(YatraSpacing.medium),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Spacer(modifier = Modifier.height(YatraSpacing.medium))
        }
        successMessage != null -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(YatraSpacing.cornerMedium),
                color = SuccessContainer,
            ) {
                Text(
                    text = successMessage,
                    modifier = Modifier.padding(YatraSpacing.medium),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Success,
                )
            }
            Spacer(modifier = Modifier.height(YatraSpacing.medium))
        }
        infoMessage != null -> {
            YatraInfoCard {
                Text(
                    text = infoMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(YatraSpacing.medium))
        }
    }
}
