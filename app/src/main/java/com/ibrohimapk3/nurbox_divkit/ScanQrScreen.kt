package com.ibrohimapk3.nurbox_divkit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ScanAccent = Color(0xFFFFCC00)
private val ScanTextPrimary = Color(0xFF14161A)
private val ScanTextSecondary = Color(0xFF8A8F9C)
private val ScanChip = Color(0xFFF1F2F5)

/**
 * Экран сканирования QR-кода на корпусе станции.
 * Повторяет макет: заголовок, фото станции с жёлтой рамкой и кнопка ручного ввода.
 * Камеру и распознавание здесь пока не подключаем.
 */
@Composable
fun ScanQrScreen(
    onBack: () -> Unit,
    onHelp: () -> Unit,
    onManualInput: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(symbol = "←", onClick = onBack)
            RoundIconButton(symbol = "?", onClick = onHelp)
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Сканируйте QR-код",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = ScanTextPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Он находится на корпусе станции",
            fontSize = 14.sp,
            color = ScanTextSecondary,
        )

        Spacer(Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(329f / 404f)
                .clip(RoundedCornerShape(16.dp)),
        ) {
            Image(
                painter = painterResource(R.drawable.scan_station),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            ScanFrame(modifier = Modifier.fillMaxSize())
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Поместите код в рамку",
            fontSize = 14.sp,
            color = ScanTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ScanChip)
                .clickable(onClick = onManualInput),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Ввести код вручную",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = ScanTextPrimary,
            )
        }
    }
}

/** Жёлтые уголки рамки поверх фото. Координаты в долях от размера фото. */
@Composable
private fun ScanFrame(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val left = size.width * 0.27f
        val right = size.width * 0.73f
        val top = size.height * 0.33f
        val bottom = size.height * 0.72f
        val arm = size.width * 0.085f
        val strokeWidth = 4.dp.toPx()

        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(ScanAccent, Offset(x, y), Offset(x + dx, y), strokeWidth, StrokeCap.Round)
            drawLine(ScanAccent, Offset(x, y), Offset(x, y + dy), strokeWidth, StrokeCap.Round)
        }

        corner(left, top, arm, arm)
        corner(right, top, -arm, arm)
        corner(left, bottom, arm, -arm)
        corner(right, bottom, -arm, -arm)
    }
}

@Composable
private fun RoundIconButton(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(ScanChip)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = symbol, fontSize = 18.sp, color = ScanTextPrimary)
    }
}
