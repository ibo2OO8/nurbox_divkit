package com.ibrohimapk3.nurbox_divkit

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    // null — экран A01 «Карта», иначе A02 «Станция» с выбранной станцией
    var selectedStation by remember { mutableStateOf<String?>(null) }
    // true — поверх текущего экрана открыт экран сканирования QR
    var showScan by remember { mutableStateOf(false) }
    // true — поверх карты открыт экран профиля
    var showProfile by remember { mutableStateOf(false) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun handle(url: Uri) {
        when (url.host) {
            "station" -> selectedStation = url.getQueryParameter("id")
            "how-it-works" -> toast("Как это работает?")
            "scan-qr" -> showScan = true
            "profile" -> showProfile = true
            "profile-back" -> showProfile = false
            "locate" -> toast("Моё местоположение")
            "tariff" -> toast("Тариф")
        }
    }

    // Назад закрывает верхний экран: сканер, затем профиль, затем станцию
    BackHandler(enabled = showScan || showProfile || selectedStation != null) {
        when {
            showScan -> showScan = false
            showProfile -> showProfile = false
            else -> selectedStation = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (selectedStation == null) {
            DivCard(asset = "a01_map", onAction = ::handle, modifier = Modifier.fillMaxSize())
        } else {
            DivCard(asset = "a02_station", onAction = ::handle, modifier = Modifier.fillMaxSize())
        }

        if (showScan) {
            ScanQrScreen(
                onAction = { url ->
                    when (url.host) {
                        "scan-back" -> showScan = false
                        "scan-help" -> toast("Где найти код?")
                        "manual-code" -> toast("Ввод кода вручную")
                    }
                },
                onCode = { raw ->
                    showScan = false
                    val uri = Uri.parse(raw)
                    if (uri.scheme == "nurbox" && uri.host == "station") {
                        selectedStation = uri.getQueryParameter("id")
                    } else {
                        toast("Код: $raw")
                    }
                },
            )
        }

        if (showProfile) {
            DivCard(asset = "a04_profile", onAction = ::handle, modifier = Modifier.fillMaxSize())
        }
    }
}
