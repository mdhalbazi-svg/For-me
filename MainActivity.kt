package com.albazi.prayerclock

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

private const val DEFAULT_LATITUDE = 34.62
private const val DEFAULT_LONGITUDE = 71.97
private val PRAYER_NAMES = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent { PrayerClockApp(this) }
    }

    override fun onResume() {
        super.onResume()
        PrayerAlarmScheduler.restore(this)
    }
}

@Composable
fun PrayerClockApp(context: Context) {
    var theme by remember { mutableIntStateOf(1) }
    var now by remember { mutableStateOf(LocalDateTime.now(ZoneId.of("Asia/Karachi"))) }
    var alarms by remember {
        mutableStateOf(
            context.getSharedPreferences("prayer_clock_settings", Context.MODE_PRIVATE)
                .getStringSet("enabled_prayers", PRAYER_NAMES.toSet())
                ?.toSet() ?: PRAYER_NAMES.toSet()
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now(ZoneId.of("Asia/Karachi"))
            delay(1000)
        }
    }

    val palettes = listOf(
        listOf(Color(0xFF101820), Color(0xFF263746), Color(0xFFC9D2D9)),
        listOf(Color(0xFF17191D), Color(0xFF34302B), Color(0xFFD8B978)),
        listOf(Color(0xFF082B43), Color(0xFF124D70), Color(0xFFC4D9E8))
    )
    val palette = palettes[theme]
    val zone = ZoneId.of("Asia/Karachi")
    val today = now.toLocalDate()
    val todayPrayerMap = PrayerCalculator.calculate(
        today, DEFAULT_LATITUDE, DEFAULT_LONGITUDE, zone
    ).asMap()

    val nextPrayer = todayPrayerMap.entries.firstOrNull { (_, hours) ->
        hours.isFinite() && LocalTime.of(
            ((kotlin.math.floor(hours * 60.0 + 0.5).toInt() / 60) % 24 + 24) % 24,
            ((kotlin.math.floor(hours * 60.0 + 0.5).toInt() % 60) + 60) % 60
        ).isAfter(now.toLocalTime())
    }
    val nextPrayerName = nextPrayer?.key ?: "Fajr"
    val nextPrayerTime = nextPrayer?.value ?: PrayerCalculator.calculate(
        today.plusDays(1), DEFAULT_LATITUDE, DEFAULT_LONGITUDE, zone
    ).fajr
    val nextPrayerDayLabel = if (nextPrayer == null) "Tomorrow" else "Today"

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = palette[0],
            surface = palette[1],
            primary = palette[2],
            onSurface = Color.White
        )
    ) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(palette))
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Text(
                        "PRAYER CLOCK",
                        color = palette[2],
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "🇵🇰  Batkhela, Pakistan",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        now.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                        color = Color.White,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Light
                    )
                    Text(
                        now.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy")),
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Spacer(Modifier.height(22.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White.copy(alpha = 0.10f)
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text(
                                "NEXT PRAYER · $nextPrayerDayLabel",
                                color = palette[2],
                                fontSize = 11.sp,
                                letterSpacing = 2.sp
                            )
                            Text(
                                nextPrayerName,
                                color = Color.White,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "At ${PrayerCalculator.format(nextPrayerTime)}",
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        "TODAY'S PRAYERS",
                        color = palette[2],
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Spacer(Modifier.height(8.dp))
                }

                items(todayPrayerMap.entries.toList(), key = { it.key }) { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (entry.key == nextPrayerName && nextPrayer != null) {
                                palette[2].copy(alpha = 0.22f)
                            } else {
                                Color.White.copy(alpha = 0.08f)
                            }
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                entry.key,
                                color = Color.White,
                                modifier = Modifier.weight(1f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                PrayerCalculator.format(entry.value),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(18.dp))
                    Text("DESIGN THEME", color = palette[2], fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        listOf("Platinum", "Gold", "Ocean").forEachIndexed { index, name ->
                            FilterChip(
                                selected = theme == index,
                                onClick = { theme = index },
                                label = { Text(name) }
                            )
                        }
                    }

                    Text("PRAYER ALERTS", color = palette[2], fontWeight = FontWeight.Bold)
                    Text(
                        "Choose which prayer alerts you want. Exact timing depends on Android alarm access.",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp
                    )
                    PRAYER_NAMES.forEach { prayerName ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                prayerName,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = prayerName in alarms,
                                onCheckedChange = { enabled ->
                                    alarms = if (enabled) alarms + prayerName
                                    else alarms - prayerName
                                    PrayerAlarmScheduler.saveSettings(
                                        context,
                                        DEFAULT_LATITUDE,
                                        DEFAULT_LONGITUDE,
                                        alarms
                                    )
                                    PrayerAlarmScheduler.scheduleNextForEnabled(
                                        context,
                                        DEFAULT_LATITUDE,
                                        DEFAULT_LONGITUDE,
                                        alarms
                                    )
                                }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            PrayerAlarmScheduler.saveSettings(
                                context,
                                DEFAULT_LATITUDE,
                                DEFAULT_LONGITUDE,
                                alarms
                            )
                            val alarmManager =
                                context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                !alarmManager.canScheduleExactAlarms()
                            ) {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                )
                            } else {
                                PrayerAlarmScheduler.scheduleNextForEnabled(
                                    context,
                                    DEFAULT_LATITUDE,
                                    DEFAULT_LONGITUDE,
                                    alarms
                                )
                            }
                        }
                    ) {
                        Text("Save and schedule prayer alerts")
                    }

                    Text(
                        "Sample location: Batkhela (34.62, 71.97). This version does not yet include a location picker or calculation-method selector. Verify prayer times locally before relying on them.",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
