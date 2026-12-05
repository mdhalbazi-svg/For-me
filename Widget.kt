package com.albazi.prayerclock

import android.content.Context
import androidx.glance.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class PrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrayerWidget()
}
class PrayerWidget : GlanceAppWidget() {
    @Composable
    override fun Content() {
        val zone = java.time.ZoneId.of("Asia/Karachi")
        val times = PrayerCalculator.calculate(LocalDate.now(zone), 34.62, 71.97, zone)
        Column(
            modifier = GlanceModifier.fillMaxSize().background(ColorProvider(Color(0xFF17212B))).padding(14.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically
        ) {
            Text("PRAYER CLOCK  🇵🇰", style = TextStyle(color = ColorProvider(Color(0xFFD8B978)), fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Text(LocalTime.now(zone).format(DateTimeFormatter.ofPattern("HH:mm")), style = TextStyle(color = ColorProvider(Color.White), fontSize = 28.sp))
            Row(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.Horizontal.SpaceBetween) {
                times.asMap().forEach { (name, time) ->
                    Column {
                        Text(name.take(3), style = TextStyle(color = ColorProvider(Color.LightGray), fontSize = 9.sp))
                        Text(PrayerCalculator.format(time), style = TextStyle(color = ColorProvider(Color.White), fontSize = 10.sp))
                    }
                }
            }
        }
    }
}
