package com.ibrohimapk3.nurbox_divkit

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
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
 *
 * [touchPassthrough] — вид (карта) под карточкой: касания, которые попали на пустое место
 * карточки (без кнопок, панелей и других закрашенных элементов), уходят ему.
 */
@SuppressLint("ContextCastToActivity")
@Composable
fun DivCard(
    asset: String,
    onAction: (Uri) -> Unit,
    modifier: Modifier = Modifier,
    touchPassthrough: View? = null,
    variables: Map<String, String> = emptyMap(),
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
            .visualErrorsEnabled(false)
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
        factory = { context ->
            (divView.parent as? ViewGroup)?.removeView(divView)
            PassthroughFrame(context).apply {
                addView(divView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            }
        },
        update = { frame ->
            frame.target = touchPassthrough
            divView.setVariable("insetTop", insetTop.toString())
            divView.setVariable("insetBottom", insetBottom.toString())
            variables.forEach { (name, value) -> divView.setVariable(name, value) }
        },
        modifier = modifier,
    )
}

private const val MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT

/**
 * Обёртка над DivKit-карточкой. Если под ней есть [target] (карта), то касание, начавшееся
 * на пустом месте карточки, целиком (вместе с жестом) отдаётся карте.
 * «Занято» — это кнопка, панель или любой элемент с фоном; прозрачные контейнеры и текст
 * без фона касания пропускают.
 */
private class PassthroughFrame(context: Context) : FrameLayout(context) {
    var target: View? = null
    private var forwarding = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val map = target ?: return super.dispatchTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            forwarding = !isBusy(this, ev.x, ev.y, depth = 0)
        }
        if (!forwarding) return super.dispatchTouchEvent(ev)
        // карта и карточка занимают один и тот же экран, координаты совпадают
        map.dispatchTouchEvent(ev)
        return true
    }

    private fun isBusy(parent: ViewGroup, x: Float, y: Float, depth: Int): Boolean {
        for (i in parent.childCount - 1 downTo 0) {
            val child = parent.getChildAt(i)
            if (child.visibility != View.VISIBLE) continue
            var cx = x + parent.scrollX - child.left
            var cy = y + parent.scrollY - child.top
            if (!child.matrix.isIdentity) {
                val inverse = Matrix()
                child.matrix.invert(inverse)
                val point = floatArrayOf(cx, cy)
                inverse.mapPoints(point)
                cx = point[0]
                cy = point[1]
            }
            if (cx < 0 || cy < 0 || cx >= child.width || cy >= child.height) continue
            // Div2View и корневой контейнер карточки сами по себе касания не занимают
            if (depth >= 2 && (child.isClickable || child.hasOnClickListeners() || child.hasBackground())) {
                return true
            }
            if (child is ViewGroup && isBusy(child, cx, cy, depth + 1)) return true
        }
        return false
    }

    private fun View.hasBackground(): Boolean {
        val bg = background ?: return false
        return !(bg is ColorDrawable && bg.alpha == 0)
    }
}
