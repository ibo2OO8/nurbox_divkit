package com.ibrohimapk3.nurbox_divkit

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import com.ibrohimapk3.nurbox_divkit.ui.theme.Nurbox_divkitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Nurbox_divkitTheme {
                NurboxApp()
            }
        }
    }
}


@Composable
fun NurboxApp() {
    // null — экран A01 «Карта», иначе A02 «Станция» с выбранной станцией
    var selectedStation by remember { mutableStateOf<String?>(null) }
    // true — поверх текущего экрана открыт экран сканирования QR
    var showScan by remember { mutableStateOf(false) }
    // true — поверх карты открыт экран профиля
    var showProfile by remember { mutableStateOf(false) }
    // true — поверх профиля открыт экран входа по номеру телефона
    var showLogin by remember { mutableStateOf(false) }
    // true — поверх входа открыт экран ввода кода из SMS
    var showCode by remember { mutableStateOf(false) }
    // true — поверх кода открыт общий экран ошибки
    var showError by remember { mutableStateOf(false) }
    // true — после сканирования любого QR открыт экран «Взять пауэрбанк»
    var showRent by remember { mutableStateOf(false) }

    // Нативная карта maplibre под всеми DivKit-экранами; тап по маркеру открывает станцию
    val nurboxMap = rememberNurboxMap(onStation = { id -> selectedStation = id })

    val density = LocalDensity.current
    val statusBarDp = (WindowInsets.statusBars.getTop(density) / density.density).toInt()
    LaunchedEffect(statusBarDp) { nurboxMap.setTopInsetDp(statusBarDp) }

    // Карта следует за приложением: станция в фокусе, под нижней панелью — сдвиг, на экране аренды маркеры скрыты
    LaunchedEffect(selectedStation, showRent) {
        nurboxMap.focus(
            stationId = selectedStation,
            sheetOpen = selectedStation != null || showRent,
            stationsVisible = !showRent,
        )
    }

    fun handle(url: Uri) {
        when (url.host) {
            "station" -> selectedStation = url.getQueryParameter("id")
            "scan-qr" -> showScan = true
            "profile" -> showProfile = true
            "profile-back" -> showProfile = false
            "login" -> showLogin = true
            "login-back" -> showLogin = false
            "get-code" -> showCode = true
            "code-back", "code-change-number" -> showCode = false
            "sms-too-many-attempts" -> showError = true
            "error-back" -> showError = false
            "error-change-number", "error-return-number" -> {
                showError = false
                showCode = false
            }
        }
    }

    // Назад закрывает верхний экран: сканер, вход, профиль, затем станцию
    BackHandler(enabled = showRent || showScan || showError || showCode || showLogin || showProfile || selectedStation != null) {
        when {
            showRent -> showRent = false
            showScan -> showScan = false
            showError -> showError = false
            showCode -> showCode = false
            showLogin -> showLogin = false
            showProfile -> showProfile = false
            else -> selectedStation = null
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
        NurboxMapLayer(nurboxMap, modifier = Modifier.fillMaxSize())

        // Карточки поверх карты прозрачные, кроме кнопок и панелей — остальные касания уходят карте
        if (!showRent) {
            if (selectedStation == null) {
                DivCard(
                    asset = "a01_map",
                    onAction = ::handle,
                    modifier = Modifier.fillMaxSize(),
                    touchPassthrough = nurboxMap.mapView,
                )
            } else {
                DivCard(
                    asset = "a02_station",
                    onAction = ::handle,
                    modifier = Modifier.fillMaxSize(),
                    touchPassthrough = nurboxMap.mapView,
                )
            }
        }

        if (showScan) {
            ScanQrScreen(
                onAction = { url ->
                    if (url.host == "scan-back") showScan = false
                },
                // Конкретного формата QR пока нет — любой код открывает экран аренды
                onCode = {
                    showScan = false
                    showRent = true
                },
            )
        }

        if (showProfile) {
            DivCard(asset = "a04_profile", onAction = ::handle, modifier = Modifier.fillMaxSize())
        }

        if (showLogin) {
            // imePadding поднимает кнопку «Получить код» над клавиатурой телефона
            DivCard(
                asset = "a05_login",
                onAction = ::handle,
                modifier = Modifier.fillMaxSize().imePadding(),
            )
        }

        if (showCode) {
            DivCard(
                asset = "a06_code",
                onAction = ::handle,
                modifier = Modifier.fillMaxSize().imePadding(),
            )
        }

        if (showError) {
            ErrorScreen(
                title = "Слишком много попыток",
                subtitle = "Новый код можно запросить через 15 минут",
                details = "Для безопасности подождите 15 минут",
                secondaryActionText = "Изменить номер",
                primaryButtonText = "Вернуться к номеру",
                onAction = ::handle,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (showRent) {
            DivCard(
                asset = "a07_rent",
                onAction = ::handle,
                modifier = Modifier.fillMaxSize(),
                touchPassthrough = nurboxMap.mapView,
            )
        }
    }
}
