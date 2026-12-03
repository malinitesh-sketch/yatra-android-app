package com.yatra.app.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yatra.app.ui.theme.Navy
import com.yatra.app.ui.theme.Surface
import com.yatra.app.ui.theme.YatraSpacing

@Composable
fun YatraPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(YatraSpacing.buttonHeight),
        enabled = enabled && !loading,
        shape = RoundedCornerShape(YatraSpacing.cornerMedium),
        colors = ButtonDefaults.buttonColors(
            containerColor = Navy,
            contentColor = Surface,
        ),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp).semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                },
                color = Surface,
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.size(YatraSpacing.small))
        }
        Text(text = text, fontWeight = FontWeight.SemiBold)
    }
}
