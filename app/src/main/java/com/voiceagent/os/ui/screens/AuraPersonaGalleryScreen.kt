package com.voiceagent.os.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceagent.os.core.agent.AuraCharacterTheme
import com.voiceagent.os.core.i18n.LocalAuraStrings
import com.voiceagent.os.core.voice.AgentState
import com.voiceagent.os.ui.components.Aura3DAvatarStage
import com.voiceagent.os.ui.components.AuraVrmStorage
import com.voiceagent.os.ui.components.personaThumbDrawable

/**
 * Full-screen Persona Gallery with live 3D VRM avatar preview across ALL personas
 * (including Urmila Royal Saree), 3D/2D toggle, and Custom .vrm import.
 */
@Composable
fun AuraPersonaGalleryScreen(
    activeTheme: AuraCharacterTheme,
    use3DAvatar: Boolean = true,
    customVrmStamp: Long = 0L,
    onToggle3DAvatar: (Boolean) -> Unit = {},
    onCustomVrmChanged: (Long) -> Unit = {},
    onApplyTheme: (AuraCharacterTheme) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalAuraStrings.current
    var previewTheme by remember(activeTheme) { mutableStateOf(activeTheme) }
    var preview3D by remember(use3DAvatar) { mutableStateOf(use3DAvatar) }
    var localVrmStamp by remember(customVrmStamp) { mutableLongStateOf(customVrmStamp) }
    val hasCustomVrm = remember(localVrmStamp) { AuraVrmStorage.hasCustomVrm(context) }

    val vrmPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            AuraVrmStorage.importCustomVrm(context, uri)
                .onSuccess {
                    val stamp = System.currentTimeMillis()
                    localVrmStamp = stamp
                    preview3D = true
                    onToggle3DAvatar(true)
                    onCustomVrmChanged(stamp)
                    Toast.makeText(context, "Custom 3D .vrm loaded!", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Invalid .vrm file", Toast.LENGTH_LONG).show()
                }
        }
    }

    val groups = remember { listOf("Aura", "Urmila", "Jarvis", "Venom") }
    var selectedGroup by remember(activeTheme) { mutableStateOf(activeTheme.personaGroup) }

    val groupVariants = remember(selectedGroup) {
        AuraCharacterTheme.entries.filter { it.personaGroup == selectedGroup }
    }
    val isCurrentlyActive = previewTheme == activeTheme
    val goldAccent = Color(0xFFE9BA6A)
    val glassBg = Color(0xFF182447).copy(alpha = 0.72f)

    Box(modifier = Modifier.fillMaxSize()) {
        // Live full-bleed 3D VRM or 2D portrait showcase
        Aura3DAvatarStage(
            theme = previewTheme,
            agentState = AgentState.IDLE,
            use3DAvatar = preview3D,
            customVrmStamp = localVrmStamp,
            bottomFadeAlpha = 0.96f,
            showAmbientEffects = true,
            interactiveTap = true
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Header: Back Circle + "Persona"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(glassBg)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = s.personaTitle,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                // Compact 3D / 2D Toggle Chip
                Surface(
                    color = if (preview3D) Color(0xFF134E4A).copy(alpha = 0.90f) else glassBg,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (preview3D) Color(0xFF2DD4BF) else Color.White.copy(alpha = 0.25f),
                            RoundedCornerShape(50)
                        )
                        .clickable {
                            preview3D = !preview3D
                            onToggle3DAvatar(preview3D)
                        }
                ) {
                    Text(
                        text = if (preview3D) "3D LIVE" else "2D ART",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (preview3D) Color(0xFF99F6E4) else Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Category Pills: Aura | Urmila | Jarvis | Venom
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(groups) { group ->
                    val active = selectedGroup == group
                    Surface(
                        color = if (active) Color(0xFF5D4C34).copy(alpha = 0.92f) else Color(0xFF111A36).copy(alpha = 0.55f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = if (active) goldAccent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(50)
                            )
                            .clickable {
                                selectedGroup = group
                                val firstInGroup = AuraCharacterTheme.entries.firstOrNull { it.personaGroup == group }
                                if (firstInGroup != null) previewTheme = firstInGroup
                            }
                    ) {
                        Text(
                            text = group,
                            color = if (active) Color(0xFFFDF0CE) else Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Custom .vrm loader pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = glassBg,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .border(1.dp, goldAccent.copy(alpha = 0.4f), RoundedCornerShape(50))
                        .clickable { vrmPicker.launch(arrayOf("*/*")) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, tint = goldAccent, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.loadCustomVrm, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (hasCustomVrm) {
                    Surface(
                        color = Color(0xFF3F1D2B).copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .border(1.dp, Color(0xFFFB7185).copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable {
                                AuraVrmStorage.clearCustomVrm(context)
                                val stamp = System.currentTimeMillis()
                                localVrmStamp = stamp
                                onCustomVrmChanged(stamp)
                                Toast.makeText(context, "Default 3D avatar restored", Toast.LENGTH_SHORT).show()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.resetDefaultVrm, fontSize = 11.sp, color = Color(0xFFFFE4E6), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // Unobstructed Portrait Showcase Space
            Spacer(modifier = Modifier.weight(1f))

            // Bottom Character Details + Variant Cards + Golden CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                    Text(
                        text = previewTheme.personaGroup,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = previewTheme.tagline,
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Horizontal Variant Cards (ALL unlocked & free)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(groupVariants, key = { it.id }) { variant ->
                        val isSelected = variant == previewTheme
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(114.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF172347).copy(alpha = if (isSelected) 0.88f else 0.70f))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) goldAccent else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable { previewTheme = variant }
                                .padding(vertical = 12.dp, horizontal = 8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = personaThumbDrawable(variant)),
                                contentDescription = variant.lookTitle,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (isSelected) goldAccent else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = variant.lookTitle,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (variant == activeTheme) Color(0xFF3E3524)
                                        else Color(0xFF103230)
                                    )
                                    .border(
                                        1.dp,
                                        if (variant == activeTheme) goldAccent.copy(alpha = 0.75f)
                                        else Color(0xFF34D399).copy(alpha = 0.65f),
                                        RoundedCornerShape(50)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                if (variant == activeTheme) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = goldAccent,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("ACTIVE", fontSize = 9.sp, color = goldAccent, fontWeight = FontWeight.Bold)
                                } else {
                                    Text("FREE", fontSize = 9.sp, color = Color(0xFF34D399), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = previewTheme.caption,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.padding(horizontal = 18.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Golden Pill Primary Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(54.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.horizontalGradient(
                                if (isCurrentlyActive) {
                                    listOf(Color(0xFF8C7443).copy(alpha = 0.85f), Color(0xFFA78A4F).copy(alpha = 0.85f))
                                } else {
                                    listOf(Color(0xFFD5A24C), Color(0xFFF6D07C))
                                }
                            )
                        )
                        .clickable(enabled = !isCurrentlyActive) {
                            onApplyTheme(previewTheme)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isCurrentlyActive) s.alreadyInUse else String.format(s.useLabel, previewTheme.lookTitle),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrentlyActive) Color(0xFF1F1A10).copy(alpha = 0.75f) else Color(0xFF1A1409)
                    )
                }
            }
        }
    }
}
