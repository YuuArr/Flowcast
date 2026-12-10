package io.github.yuuarr.flowcast.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuuarr.flowcast.ui.theme.Brand

/** First-launch welcome on the brand lime. [onStart] gets the optional nickname and marks it as seen. */
@Composable
fun OnboardingScreen(onStart: (name: String) -> Unit) {
    var name by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Brand.Lime).safeDrawingPadding()) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(Brand.Ink), contentAlignment = Alignment.Center) {
                    Text("F", color = Brand.Lime, fontWeight = FontWeight.Black)
                }
                Text("Flowcast", color = Brand.Ink, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
            }
            Illustration(Modifier.fillMaxWidth().weight(1f))
            Text("Catat Uang", fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold, color = Brand.Ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tanpa", fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold, color = Brand.Ink)
                Surface(shape = CircleShape, color = Brand.Ink, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Brand.Lime,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp).size(24.dp))
                }
            }
            Text("Ribet.", fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold, color = Brand.Ink)
            Text(
                "Ketik seperti chat atau foto struk, AI yang merapikan. Data tetap di HP kamu.",
                color = Brand.Ink.copy(alpha = 0.7f), modifier = Modifier.padding(top = 12.dp),
            )
            OutlinedTextField(
                name, { name = it.take(20) }, Modifier.fillMaxWidth().padding(top = 16.dp), singleLine = true,
                label = { Text("Nama panggilan (opsional)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Brand.Ink, unfocusedTextColor = Brand.Ink,
                    focusedBorderColor = Brand.Ink, unfocusedBorderColor = Brand.Ink.copy(alpha = 0.5f),
                    focusedLabelColor = Brand.Ink, unfocusedLabelColor = Brand.Ink.copy(alpha = 0.7f), cursorColor = Brand.Ink,
                ),
            )
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onStart("") }) { Text("Lewati", color = Brand.Ink) }
                Spacer(Modifier.weight(1f))
                Text("Mulai", color = Brand.Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 12.dp))
                Surface(onClick = { onStart(name) }, shape = CircleShape, color = Brand.Ink, modifier = Modifier.size(64.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, "Mulai", tint = Color.White,
                            modifier = Modifier.rotate(-45f))
                    }
                }
            }
        }
    }
}

/** Original line-art scene: a phone with a receipt and floating coins, drawn in code. */
@Composable
private fun Illustration(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(260.dp)) {
            drawCircle(Color.White.copy(alpha = 0.35f), radius = size.minDimension / 2)
            drawCircle(Brand.Ink, radius = size.minDimension / 2, style = Stroke(2.dp.toPx()))
        }
        // phone
        Surface(shape = RoundedCornerShape(26.dp), color = Color.White, modifier = Modifier.size(130.dp, 220.dp).rotate(-8f),
            border = androidx.compose.foundation.BorderStroke(3.dp, Brand.Ink)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(40.dp).height(6.dp).clip(CircleShape).background(Brand.Ink).align(Alignment.CenterHorizontally))
                Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp)).background(Brand.Ink)) {
                    Text("Rp", color = Brand.Lime, fontWeight = FontWeight.Black, modifier = Modifier.padding(8.dp))
                }
                repeat(4) { i ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(if (i == 1) Brand.Lime else Brand.Paper))
                        Box(Modifier.padding(start = 6.dp).height(6.dp).width((50 - i * 6).dp).clip(CircleShape).background(Brand.Paper))
                    }
                }
            }
        }
        // receipt
        Surface(shape = RoundedCornerShape(8.dp), color = Color.White, modifier = Modifier.offset(96.dp, (-70).dp).size(64.dp, 82.dp).rotate(12f),
            border = androidx.compose.foundation.BorderStroke(2.dp, Brand.Ink)) {
            Canvas(Modifier.padding(10.dp)) {
                repeat(5) { i -> drawLine(Brand.Ink, Offset(0f, i * 11.dp.toPx()), Offset(size.width * (if (i == 4) 0.5f else 1f), i * 11.dp.toPx()), 2.dp.toPx()) }
            }
        }
        // coins
        listOf(Offset(-110f, -95f), Offset(-120f, 70f), Offset(100f, 92f)).forEachIndexed { i, o ->
            Box(Modifier.offset(o.x.dp, o.y.dp).size((34 - i * 4).dp).clip(CircleShape).background(Brand.Ink), contentAlignment = Alignment.Center) {
                Text("Rp", color = Brand.Lime, fontSize = (11 - i).sp, fontWeight = FontWeight.Bold)
            }
        }
        Text("✨", fontSize = 28.sp, modifier = Modifier.offset((-70).dp, (-125).dp))
    }
}
