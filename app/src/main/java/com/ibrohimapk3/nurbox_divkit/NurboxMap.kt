package com.ibrohimapk3.nurbox_divkit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.PathParser
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

/** Станция на карте: [available] — число пауэрбанков в бейдже маркера. */
private data class MapStation(val id: String, val lat: Double, val lng: Double, val available: Int)

// Пример координат (Душанбе) — заменить данными с сервера, когда они появятся
private val STATIONS = listOf(
    MapStation("1", 38.5745, 68.7875, 2),
    MapStation("2", 38.5603, 68.7740, 3),
    MapStation("3", 38.5588, 68.7985, 6),
    MapStation("4", 38.5495, 68.7870, 4),
)

private val CITY_CENTER = LatLng(38.5598, 68.7870)
private const val CITY_ZOOM = 13.0
private const val STATION_ZOOM = 15.0

// Бесплатный векторный стиль на данных OpenStreetMap, ключ не нужен.
// Если его не удалось загрузить — запасной растровый стиль OSM ниже.
private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private const val FALLBACK_STYLE_JSON = """
{"version":8,"name":"nurbox-osm",
 "sources":{"osm":{"type":"raster","tileSize":256,"maxzoom":19,
   "tiles":["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
   "attribution":"© OpenStreetMap contributors"}},
 "layers":[{"id":"osm","type":"raster","source":"osm"}]}
"""

private const val STATIONS_SOURCE = "stations"
private const val STATIONS_LAYER = "stations-layer"

/**
 * Нативная карта maplibre, которая лежит под DivKit-экранами.
 * DivKit рисует поверх неё только кнопки и панели, сама карта — не DivKit.
 */
class NurboxMap(private val context: Context) {
    private val density = context.resources.displayMetrics.density
    private var map: MapLibreMap? = null
    private var styleReady = false
    private var usedFallback = false

    // Что просит показать приложение: станция в фокусе и открыта ли нижняя панель
    private var focusStation: String? = null
    private var sheetOpen = false
    private var stationsVisible = true
    private var topInsetDp = 0

    /** Вызывается при тапе по маркеру станции. */
    var onStation: (String) -> Unit = {}

    val mapView: MapView

    init {
        MapLibre.getInstance(context)
        // TextureView, чтобы DivKit-слой с тенями и скруглениями нормально ложился поверх
        val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
        mapView = MapView(context, options)
        mapView.getMapAsync { m ->
            map = m
            m.uiSettings.apply {
                isCompassEnabled = false
                isLogoEnabled = false
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
                attributionGravity = Gravity.TOP or Gravity.START
            }
            applyInsets()
            m.cameraPosition = CameraPosition.Builder().target(CITY_CENTER).zoom(CITY_ZOOM).build()
            m.addOnMapClickListener { latLng ->
                if (!stationsVisible || !styleReady) return@addOnMapClickListener false
                val screen = m.projection.toScreenLocation(latLng)
                val id = m.queryRenderedFeatures(screen, STATIONS_LAYER)
                    .firstOrNull()?.getStringProperty("id")
                if (id != null) {
                    onStation(id)
                    true
                } else {
                    false
                }
            }
            loadStyle(m, Style.Builder().fromUri(STYLE_URL))
        }
        mapView.addOnDidFailLoadingMapListener {
            val m = map
            if (m != null && !styleReady && !usedFallback) {
                usedFallback = true
                loadStyle(m, Style.Builder().fromJson(FALLBACK_STYLE_JSON))
            }
        }
    }

    private fun loadStyle(m: MapLibreMap, builder: Style.Builder) {
        m.setStyle(builder) { style ->
            styleReady = true
            addStations(style)
            applyVisibility()
            applyFocus(animated = false)
        }
    }

    private fun addStations(style: Style) {
        val features = STATIONS.map { s ->
            style.addImage("station-${s.id}", stationIcon(s.available))
            Feature.fromGeometry(Point.fromLngLat(s.lng, s.lat)).apply {
                addStringProperty("id", s.id)
                addStringProperty("icon", "station-${s.id}")
            }
        }
        style.addSource(GeoJsonSource(STATIONS_SOURCE, FeatureCollection.fromFeatures(features)))
        style.addLayer(
            SymbolLayer(STATIONS_LAYER, STATIONS_SOURCE).withProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
        )
    }

    /** Иконка станции как в макете: белый круг с молнией и тёмно-синий бейдж с числом. */
    private fun stationIcon(available: Int): Bitmap {
        val d = density
        val size = (56 * d).toInt()
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.density = context.resources.displayMetrics.densityDpi
        val c = Canvas(bmp)
        val cx = 28 * d
        val cy = 28 * d

        val circle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(4 * d, 0f, 1.5f * d, 0x40000000)
        }
        c.drawCircle(cx, cy, 22 * d, circle)

        val bolt = PathParser.createPathFromPathData("M13 2L4 14h6l-1 8 9-12h-6l1-8z")
        val m = Matrix().apply {
            postScale(20 * d / 24f, 20 * d / 24f)
            postTranslate(cx - 10 * d, cy - 10 * d)
        }
        bolt.transform(m)
        c.drawPath(bolt, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#14161A") })

        val bx = cx + 15.5f * d
        val by = cy - 12.5f * d
        c.drawCircle(bx, by, 9.5f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E2A4A") })
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11 * d
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        c.drawText(available.toString(), bx, by - (text.ascent() + text.descent()) / 2, text)
        return bmp
    }

    /** Фокус: станция по id (или весь город) и поднята ли нижняя панель, которая закрывает низ экрана. */
    fun focus(stationId: String?, sheetOpen: Boolean, stationsVisible: Boolean) {
        this.focusStation = stationId
        this.sheetOpen = sheetOpen
        this.stationsVisible = stationsVisible
        applyVisibility()
        applyFocus(animated = true)
    }

    /** Отступ сверху под статус-бар, чтобы кнопка атрибуции карты не пряталась под ним. */
    fun setTopInsetDp(dp: Int) {
        topInsetDp = dp
        applyInsets()
    }

    private fun applyInsets() {
        val m = map ?: return
        // под плашкой «Nurbox» в левом верхнем углу
        m.uiSettings.setAttributionMargins(
            (16 * density).toInt(),
            ((topInsetDp + 64) * density).toInt(),
            0,
            0,
        )
    }

    private fun applyVisibility() {
        val style = map?.style ?: return
        if (!styleReady) return
        style.getLayer(STATIONS_LAYER)?.setProperties(
            PropertyFactory.visibility(if (stationsVisible) Property.VISIBLE else Property.NONE),
        )
    }

    private fun applyFocus(animated: Boolean) {
        val m = map ?: return
        val height = mapView.height.takeIf { it > 0 } ?: context.resources.displayMetrics.heightPixels
        // Нижняя панель занимает примерно треть экрана — центрируем карту над ней
        m.setPadding(0, 0, 0, if (sheetOpen) (height * 0.38f).toInt() else 0)
        val station = STATIONS.firstOrNull { it.id == focusStation }
        val update = if (station != null) {
            CameraUpdateFactory.newLatLngZoom(LatLng(station.lat, station.lng), STATION_ZOOM)
        } else {
            CameraUpdateFactory.newLatLngZoom(CITY_CENTER, CITY_ZOOM)
        }
        if (animated) m.animateCamera(update, 500) else m.moveCamera(update)
    }
}

/** Создаёт карту и привязывает её жизненный цикл к активити. */
@Composable
fun rememberNurboxMap(onStation: (String) -> Unit): NurboxMap {
    val context = LocalContext.current
    val nurboxMap = remember { NurboxMap(context) }
    nurboxMap.onStation = onStation

    DisposableEffect(nurboxMap) {
        val lifecycle = (context as ComponentActivity).lifecycle
        val view = nurboxMap.mapView
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> view.onCreate(null)
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                Lifecycle.Event.ON_DESTROY -> view.onDestroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return nurboxMap
}

@Composable
fun NurboxMapLayer(nurboxMap: NurboxMap, modifier: Modifier = Modifier) {
    AndroidView(factory = { nurboxMap.mapView }, modifier = modifier)
}
