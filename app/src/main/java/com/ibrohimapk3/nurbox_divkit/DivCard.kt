package com.ibrohimapk3.nurbox_divkit

import android.annotation.SuppressLint
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import com.yandex.div.DivDataTag
import com.yandex.div.coil.CoilDivImageLoader
import com.yandex.div.core.Div2Context
import com.yandex.div.core.DivActionHandler
import com.yandex.div.core.DivConfiguration
import com.yandex.div.core.DivViewFacade
import com.yandex.div.core.view2.Div2View
import com.yandex.div.data.DivParsingEnvironment
import com.yandex.div.json.ParsingErrorLogger
import com.yandex.div.json.expressions.ExpressionResolver
import com.yandex.div2.DivAction
import com.yandex.div2.DivData
import org.json.JSONObject

private const val APP_SCHEME = "nurbox"

/**
 * Показывает DivKit-карточку из assets/divkit/<asset>.
 * Действия вида nurbox://... отдаются в [onAction], остальные обрабатывает DivKit.
 */
@SuppressLint("ContextCastToActivity")
@Composable
fun DivCard(
    asset: String,
    onAction: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activity = LocalContext.current as ComponentActivity
    val currentOnAction by rememberUpdatedState(onAction)

    val divView = remember(asset) {
        val handler = object : DivActionHandler() {
            override fun handleAction(
                action: DivAction,
                view: DivViewFacade,
                resolver: ExpressionResolver,
            ): Boolean {
                val url = action.url?.evaluate(resolver)
                if (url != null && url.scheme == APP_SCHEME) {
                    currentOnAction(url)
                    return true
                }
                return super.handleAction(action, view, resolver)
            }
        }
        val configuration = DivConfiguration.Builder(CoilDivImageLoader(activity))
            .actionHandler(handler)
            .visualErrorsEnabled(true)
            .build()
        val divContext = Div2Context(
            baseContext = activity,
            configuration = configuration,
            lifecycleOwner = activity,
        )

        val json = activity.assets.open("divkit/$asset.json")
            .bufferedReader().use { JSONObject(it.readText()) }
        val environment = DivParsingEnvironment(ParsingErrorLogger.LOG).apply {
            json.optJSONObject("templates")?.let { parseTemplates(it) }
        }
        val divData = DivData(environment, json.getJSONObject("card"))

        Div2View(divContext).apply { setData(divData, DivDataTag(asset)) }
    }

    // Отступы под системные панели передаём в DivKit-переменные insetTop / insetBottom (dp)
    val density = LocalDensity.current
    val insetTop = (WindowInsets.statusBars.getTop(density) / density.density).toInt()
    val insetBottom = (WindowInsets.navigationBars.getBottom(density) / density.density).toInt()

    AndroidView(
        factory = { divView },
        update = { view ->
            view.setVariable("insetTop", insetTop.toString())
            view.setVariable("insetBottom", insetBottom.toString())
        },
        modifier = modifier,
    )
}
