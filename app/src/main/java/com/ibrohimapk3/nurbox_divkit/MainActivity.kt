package com.ibrohimapk3.nurbox_divkit

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
    var stationOpen by remember { mutableStateOf(false) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    fun handle(url: Uri) {
        when (url.host) {
            "station" -> stationOpen = true
            "close" -> stationOpen = false
            "how-it-works" -> toast("Как это работает?")
            "scan-qr" -> toast("Скан QR")
        }
    }

    Box(Modifier.fillMaxSize()) {
        // A01 — карта
        DivCard(
            asset = "a01_map",
            onAction = ::handle,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        )
        // A02 — шторка станции поверх карты
        if (stationOpen) {
            DivCard(
                asset = "a02_station",
                onAction = ::handle,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            )
        }
    }
}
