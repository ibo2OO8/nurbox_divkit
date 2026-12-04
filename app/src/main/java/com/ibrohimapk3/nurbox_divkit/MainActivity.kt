package com.ibrohimapk3.nurbox_divkit

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun handle(url: Uri) {
        when (url.host) {
            "station" -> selectedStation = url.getQueryParameter("id")
            "how-it-works" -> toast("Как это работает?")
            "scan-qr" -> toast("Скан QR")
            "profile" -> toast("Профиль")
            "locate" -> toast("Моё местоположение")
            "tariff" -> toast("Тариф")
        }
    }

    BackHandler(enabled = selectedStation != null) { selectedStation = null }

    if (selectedStation == null) {
        DivCard(asset = "a01_map", onAction = ::handle, modifier = Modifier.fillMaxSize())
    } else {
        DivCard(asset = "a02_station", onAction = ::handle, modifier = Modifier.fillMaxSize())
    }
}
