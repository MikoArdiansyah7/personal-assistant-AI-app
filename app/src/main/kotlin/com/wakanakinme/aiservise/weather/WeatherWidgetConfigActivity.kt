package com.wakanakinme.aiservise.weather

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.WeatherRepository
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaGlassBackground
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme

/**
 * Configuration & city picker screen for [WeatherWidgetProvider].
 * Works both when first placing the widget on any Android launcher and when tapping the widget later.
 */
class WeatherWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        }

        val initialTab = intent?.getIntExtra(EXTRA_INITIAL_TAB, 0)?.coerceIn(0, 1) ?: 0
        val prefs = Prefs.get(this)

        setContent {
            WakanaTheme {
                WeatherConfigScreen(
                    initialTab = initialTab,
                    initialIndoIdx = prefs.launcherWeatherCityIdx().coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex),
                    initialJpIdx = prefs.launcherWeatherJpCityIdx().coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex),
                    onSave = { indoIdx, jpIdx ->
                        prefs.setLauncherWeatherCityIdx(indoIdx)
                        prefs.setLauncherWeatherJpCityIdx(jpIdx)
                        // Immediately show updated city names and trigger live fetch
                        val awm = AppWidgetManager.getInstance(this)
                        val rv = WeatherWidgetProvider.buildViews(
                            this,
                            WeatherRepository.loadCachedSnapshot(this, indoIdx, jpIdx),
                            loading = true,
                        )
                        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            awm.updateAppWidget(appWidgetId, rv)
                            setResult(
                                Activity.RESULT_OK,
                                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                            )
                        }
                        WeatherWidgetProvider.refreshAll(this, force = true)
                        Toast.makeText(this, "Kota cuaca diperbarui", Toast.LENGTH_SHORT).show()
                        finish()
                    },
                    onCancel = { finish() },
                )
            }
        }
    }

    companion object {
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"
    }
}

@Composable
private fun WeatherConfigScreen(
    initialTab: Int,
    initialIndoIdx: Int,
    initialJpIdx: Int,
    onSave: (indoIdx: Int, jpIdx: Int) -> Unit,
    onCancel: () -> Unit,
) {
    var activeTab by remember { mutableIntStateOf(initialTab) }
    var indoIdx by remember { mutableIntStateOf(initialIndoIdx) }
    var jpIdx by remember { mutableIntStateOf(initialJpIdx) }
    var query by remember { mutableStateOf("") }

    val list = if (activeTab == 0) WeatherRepository.INDONESIA_CITIES else WeatherRepository.JAPAN_CITIES
    val filtered = remember(activeTab, query) {
        val q = query.trim().lowercase()
        list.mapIndexedNotNull { idx, city ->
            if (q.isEmpty() ||
                city.name.lowercase().contains(q) ||
                city.region.lowercase().contains(q)
            ) {
                idx to city
            } else {
                null
            }
        }
    }

    WakanaGlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("weather_cfg_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = WakanaPalette.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Widget Cuaca Wakana",
                        style = MaterialTheme.typography.titleMedium,
                        color = WakanaPalette.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${WeatherRepository.INDONESIA_CITIES[indoIdx].name} / ${WeatherRepository.JAPAN_CITIES[jpIdx].name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WakanaPalette.Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { onSave(indoIdx, jpIdx) },
                    modifier = Modifier.testTag("weather_cfg_refresh_save"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Simpan dan muat ulang cuaca",
                        tint = Color(0xFF7FD0FF),
                    )
                }
            }

            // Tab toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RegionTabChip(
                    label = "Indonesia (${WeatherRepository.INDONESIA_CITIES.size})",
                    selected = activeTab == 0,
                    accent = Color(0xFF64D2FF),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_cfg_tab_indo"),
                    onClick = {
                        activeTab = 0
                        query = ""
                    },
                )
                RegionTabChip(
                    label = "Jepang (${WeatherRepository.JAPAN_CITIES.size})",
                    selected = activeTab == 1,
                    accent = Color(0xFFFF9CE3),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_cfg_tab_jp"),
                    onClick = {
                        activeTab = 1
                        query = ""
                    },
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Cari kota atau provinsi…") },
                colors = wakanaFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_cfg_search"),
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(
                    items = filtered,
                    key = { _, pair -> "${activeTab}_${pair.first}" },
                ) { _, (origIdx, city) ->
                    val selected = if (activeTab == 0) indoIdx == origIdx else jpIdx == origIdx
                    val accent = if (activeTab == 0) Color(0xFF64D2FF) else Color(0xFFFF9CE3)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) accent.copy(alpha = 0.22f) else Color(0x18FFFFFF))
                            .border(
                                width = 1.dp,
                                color = if (selected) accent.copy(alpha = 0.65f) else Color(0x22FFFFFF),
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                if (activeTab == 0) indoIdx = origIdx else jpIdx = origIdx
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = city.name,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = WakanaPalette.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = city.region,
                                fontSize = 11.sp,
                                color = WakanaPalette.Silver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Terpilih",
                                tint = accent,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            WakanaButton(
                text = "Simpan & Terapkan ke Widget",
                primary = true,
                onClick = { onSave(indoIdx, jpIdx) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_cfg_save_btn"),
            )
        }
    }
}

@Composable
private fun RegionTabChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.24f) else Color(0x16FFFFFF))
            .border(
                width = 1.dp,
                color = if (selected) accent.copy(alpha = 0.72f) else Color(0x28FFFFFF),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) WakanaPalette.White else WakanaPalette.Silver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
