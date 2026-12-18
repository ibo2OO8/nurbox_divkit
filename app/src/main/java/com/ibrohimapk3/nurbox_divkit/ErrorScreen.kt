package com.ibrohimapk3.nurbox_divkit

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Общий DivKit-экран ошибок. Тексты и ссылки можно настроить для каждого сценария. */
@Composable
fun ErrorScreen(
    title: String,
    subtitle: String,
    primaryButtonText: String,
    onAction: (Uri) -> Unit,
    details: String = "",
    secondaryActionText: String = "",
    modifier: Modifier = Modifier,
    backActionUrl: String = "nurbox://error-back",
    secondaryActionUrl: String = "nurbox://error-change-number",
    primaryActionUrl: String = "nurbox://error-return-number",
) {
    DivCard(
        asset = "error_screen",
        onAction = onAction,
        modifier = modifier,
        variables = mapOf(
            "errorTitle" to title,
            "errorSubtitle" to subtitle,
            "errorDetails" to details,
            "secondaryActionText" to secondaryActionText,
            "primaryButtonText" to primaryButtonText,
            "backActionUrl" to backActionUrl,
            "secondaryActionUrl" to secondaryActionUrl,
            "primaryActionUrl" to primaryActionUrl,
        ),
    )
}
