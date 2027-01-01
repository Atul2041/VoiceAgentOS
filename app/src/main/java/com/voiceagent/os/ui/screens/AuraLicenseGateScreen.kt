package com.voiceagent.os.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.R
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.license.AuraLicenseManager
import com.voiceagent.os.core.license.LicenseStatus
import com.voiceagent.os.core.license.LicenseUiState
import com.voiceagent.os.ui.components.AuraCompanionStage
import kotlinx.coroutines.launch

/**
 * Full-screen moonlit first-launch Activation & Anti-Tamper Firewall Gate.
 * Supports device-locked ECDSA P-256 License Keys, signed Master keys, and a 24-hour Free Trial.
 */
@Composable
fun AuraLicenseGateScreen(
    licenseState: LicenseUiState,
    onStateChanged: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var keyInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    val gold = Color(0xFFF3C66E)
    val glassCard = Color(0xFF131D3D).copy(alpha = 0.88f)

    Box(modifier = Modifier.fillMaxSize()) {
        AuraCompanionStage(
            theme = AuraCharacterTheme.SAREE,
            bottomFadeAlpha = 0.96f,
            showAmbientEffects = true
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Brand Crest
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_voiceagent),
                contentDescription = "AURA AI",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.5.dp, gold.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "AURA AI Activation",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "ECDSA P-256 Protected • Anti-Tamper Firewall",
                    fontSize = 11.sp,
                    color = Color(0xFF34D399),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = glassCard),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (licenseState.status == LicenseStatus.TAMPERED) Color(0xFFF87171) else gold.copy(alpha = 0.35f),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = licenseState.message,
                        fontSize = 12.sp,
                        color = if (licenseState.status == LicenseStatus.TAMPERED || licenseState.status == LicenseStatus.TRIAL_EXPIRED || licenseState.status == LicenseStatus.KEY_EXPIRED) {
                            Color(0xFFFCA5A5)
                        } else Color.White.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Device Code Box (1-tap copy)
                    Text("आपका Device Code (1 Key = 1 Phone)", fontSize = 11.sp, color = gold, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0A1128))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = licenseState.deviceCode,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color.White
                        )
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(licenseState.deviceCode))
                            isError = false
                            feedback = "Device Code कॉपी हो गया!"
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = gold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("License Key (AURA1.xxx.yyy)") },
                        placeholder = { Text("यहाँ अपनी Key पेस्ट करें") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (feedback.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = feedback,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isError) Color(0xFFF87171) else Color(0xFF34D399)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Golden Activate Button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFD5A24C), Color(0xFFF6D07C))))
                            .clickable {
                                val res = AuraLicenseManager.activateKey(context, keyInput)
                                if (res.isSuccess) {
                                    isError = false
                                    feedback = res.getOrThrow()
                                    onStateChanged()
                                } else {
                                    isError = true
                                    feedback = res.exceptionOrNull()?.localizedMessage ?: "Activation failed"
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF1A1409), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Activate License", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1409))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Workflow A: Auto-Fetch signed key straight from GitHub (zero copy-paste!)
                    Button(
                        onClick = {
                            scope.launch {
                                val res = AuraLicenseManager.syncLicenseFromGitHub(context, silent = false)
                                if (res.isSuccess) {
                                    isError = false
                                    feedback = res.getOrThrow()
                                    onStateChanged()
                                } else {
                                    isError = true
                                    feedback = res.exceptionOrNull()?.localizedMessage ?: "GitHub sync error"
                                }
                            }
                        },
                        enabled = !licenseState.isSyncing && licenseState.certVerified,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9), contentColor = Color.White),
                        shape = RoundedCornerShape(23.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        if (licenseState.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("GitHub से जाँच रहा है...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text("Auto-Fetch License (GitHub)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 24-Hour Free Trial Button (shown only if unused and APK cert is valid)
                    if (!licenseState.trialAlreadyUsed && licenseState.certVerified) {
                        OutlinedButton(
                            onClick = {
                                val res = AuraLicenseManager.startFreeTrial24h(context)
                                if (res.isSuccess) {
                                    isError = false
                                    feedback = res.getOrThrow()
                                    onStateChanged()
                                } else {
                                    isError = true
                                    feedback = res.exceptionOrNull()?.localizedMessage ?: "Trial unavailable"
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(23.dp)
                        ) {
                            Text("24 घंटे का मुफ़्त ट्रायल शुरू करें", color = gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Get License Key Button (contact details intentionally left empty for now)
                    TextButton(
                        onClick = {
                            val contact = AuraLicenseManager.LICENSE_CONTACT_URL
                            if (contact.isBlank()) {
                                isError = false
                                feedback = "संपर्क विवरण अभी खाली है — बाद में यहाँ WhatsApp / Telegram लिंक जोड़ा जाएगा।"
                            } else {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(contact)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Get License Key", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Firewall: Cert=${if (licenseState.certVerified) "OK" else "FAIL"} • Clock=${if (licenseState.clockVerified) "OK" else "TAMPERED"} • HMAC Vault=ON",
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.55f)
            )
        }
    }
}
