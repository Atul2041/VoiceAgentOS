package com.voiceagent.os.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.core.settings.AuraPreferencesStore

/**
 * Clean Obsidian & Champagne-Gold 4-digit PIN lock screen shown only when the user enables
 * App Lock inside Settings -> App Lock & Privacy.
 */
@Composable
fun AuraPinLockGate(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    val obsidian = Color(0xFF0A0F18)
    val surface = Color(0xFF141D2B)
    val gold = Color(0xFFE6BC6A)

    fun pushDigit(d: String) {
        if (entered.length >= 4) return
        error = ""
        val next = entered + d
        entered = next
        if (next.length == 4) {
            if (AuraPreferencesStore.verifyPin(context, next)) {
                onUnlocked()
            } else {
                error = "गलत PIN — फिर से कोशिश करें।"
                entered = ""
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(obsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(gold.copy(alpha = 0.14f))
                .border(1.dp, gold.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = gold, modifier = Modifier.size(30.dp))
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text("AURA AI Locked", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Spacer(modifier = Modifier.height(6.dp))
        Text("जारी रखने के लिए अपना 4-अंकों का PIN डालें", fontSize = 13.sp, color = Color.White.copy(alpha = 0.65f))
        Spacer(modifier = Modifier.height(22.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(4) { i ->
                val filled = i < entered.length
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (filled) gold else Color.White.copy(alpha = 0.14f))
                        .border(1.dp, if (filled) gold else Color.White.copy(alpha = 0.25f), CircleShape)
                )
            }
        }

        if (error.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(error, fontSize = 12.sp, color = Color(0xFFF87171), fontWeight = FontWeight.SemiBold)
        } else {
            Spacer(modifier = Modifier.height(28.dp))
        }

        Spacer(modifier = Modifier.height(20.dp))

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "DEL")
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(0.78f),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    row.forEach { key ->
                        when (key) {
                            "" -> Spacer(modifier = Modifier.size(68.dp))
                            "DEL" -> Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(surface)
                                    .clickable {
                                        if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete", tint = Color.White)
                            }
                            else -> Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(surface)
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                                    .clickable { pushDigit(key) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(key, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
