package com.wakanakinme.aiservise.app

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wakanakinme.aiservise.data.Prefs
import com.wakanakinme.aiservise.launcher.WeatherRepository
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.WakanaCard
import com.wakanakinme.aiservise.ui.components.WakanaSectionTitle
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.weather.WeatherWidgetConfigActivity
import com.wakanakinme.aiservise.weather.WeatherWidgetProvider

/**
 * Standalone Weather widget section inside the Fitur tab.
 * All removed launcher/desktop/freeform and iPhone-style utility cards have been stripped.
 */
fun LazyListScope.proSuiteItems(
    onToast: (String) -> Unit,
) {
    item(key = "pro_suite_header") {
        Column(modifier = Modifier.padding(top = 8.dp)) {
            Text(
                text = "Widget Layar Utama",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Widget cuaca ganda Indonesia & Jepang yang bisa dipasang di launcher bawaan maupun launcher lain.",
                style = MaterialTheme.typography.bodySmall,
                color = WakanaPalette.Mist,
            )
        }
    }

    item(key = "pro_weather_widget") { WeatherWidgetCard(onToast) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeatherWidgetCard(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { Prefs.get(context) }

    var indoIdx by remember {
        mutableIntStateOf(
            prefs.launcherWeatherCityIdx().coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex),
        )
    }
    var jpIdx by remember {
        mutableIntStateOf(
            prefs.launcherWeatherJpCityIdx().coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex),
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                indoIdx = prefs.launcherWeatherCityIdx()
                    .coerceIn(0, WeatherRepository.INDONESIA_CITIES.lastIndex)
                jpIdx = prefs.launcherWeatherJpCityIdx()
                    .coerceIn(0, WeatherRepository.JAPAN_CITIES.lastIndex)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val indoCity = WeatherRepository.INDONESIA_CITIES[indoIdx].name
    val jpCity = WeatherRepository.JAPAN_CITIES[jpIdx].name

    WakanaCard {
        WakanaSectionTitle("Widget Cuaca (Semua Launcher)")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Widget cuaca ganda Indonesia & Jepang (Open-Meteo) yang berjalan mandiri di launcher bawaan maupun launcher lain lewat menu Widget HP.",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.Mist,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Kota aktif: $indoCity & $jpCity",
            style = MaterialTheme.typography.bodySmall,
            color = WakanaPalette.White,
        )
        Spacer(modifier = Modifier.height(10.dp))
        WakanaButton(
            text = "Pasang Widget Cuaca ke Beranda",
            primary = true,
            onClick = {
                val ok = WeatherWidgetProvider.requestPin(context)
                if (ok) {
                    onToast("Konfirmasi pemasangan Widget Cuaca di layar utama")
                } else {
                    onToast("Tekan lama layar utama launcher > Widget > pilih Wakana Cuaca")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pro_pin_weather_widget_button"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WakanaButton(
                text = "Pilih Kota",
                primary = false,
                onClick = {
                    val intent = Intent(context, WeatherWidgetConfigActivity::class.java)
                    context.startActivity(intent)
                },
                modifier = Modifier.testTag("pro_weather_pick_city_button"),
            )
            WakanaButton(
                text = "Muat Ulang",
                primary = false,
                onClick = {
                    WeatherWidgetProvider.refreshAll(context, force = true)
                    onToast("Memperbarui data cuaca widget...")
                },
                modifier = Modifier.testTag("pro_weather_refresh_button"),
            )
        }
    }
}
