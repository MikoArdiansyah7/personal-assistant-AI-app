package com.wakanakinme.aiservise.ai

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wakanakinme.aiservise.ui.components.WakanaButton
import com.wakanakinme.aiservise.ui.components.wakanaFieldColors
import com.wakanakinme.aiservise.ui.theme.WakanaPalette
import com.wakanakinme.aiservise.ui.theme.WakanaTheme

/**
 * Lightweight translucent dialog Activity launched by `[Ketik]` on the bottom subtitle overlay or
 * widget so Anata can type directly to Wakana from any app without interrupting gameplay.
 */
class WakanaPromptActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        configureAppCheck(this, intent)

        setContent {
            WakanaTheme {
                val snap by WakanaAssistantState.snapshot.collectAsStateWithLifecycle()
                var promptText by remember { mutableStateOf("") }

                BackHandler { finish() }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xF5120E19),
                        border = BorderStroke(1.dp, Color(0x88FF9CE3)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Bicara dengan Wakana Kinme ♡",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFFB8EB),
                            )
                            if (snap.subtitleId.isNotBlank()) {
                                Text(
                                    text = snap.subtitleId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WakanaPalette.White,
                                )
                            }
                            if (snap.errorText.isNotBlank()) {
                                Text(
                                    text = snap.errorText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFF8F8F),
                                )
                            }
                            OutlinedTextField(
                                value = promptText,
                                onValueChange = { promptText = it },
                                placeholder = { Text("Tulis perintah untuk Wakana, Anata…") },
                                singleLine = true,
                                colors = wakanaFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wakana_prompt_input"),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WakanaButton(
                                    text = "Tutup",
                                    primary = false,
                                    onClick = { finish() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("wakana_prompt_close"),
                                )
                                WakanaButton(
                                    text = "Kirim",
                                    primary = true,
                                    onClick = {
                                        val q = promptText.trim()
                                        if (q.isNotEmpty()) {
                                            WakanaVoiceService.submitUserText(this@WakanaPromptActivity, q)
                                            finish()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("wakana_prompt_send"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
