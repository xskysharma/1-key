package com.onewave.onekey.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onewave.onekey.bridge.EngineConfigDto
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.bridge.TranslateRequestDto
import com.onewave.onekey.bridge.TranslateResultDto
import com.onewave.onekey.service.OneKeyTranslateBridge
import com.onewave.onekey.ui.components.LiquidGlassChip
import com.onewave.onekey.ui.theme.LocalLiquidGlass

/**
 * Inbuilt Deep Multi-Engine Translation Studio inside the 1-Key Keyboard:
 * - 1-Key Built-In Offline Rust Translator (default, 0 bytes network)
 * - Proton Private Zero-Knowledge Shield (Rust PII Redaction + local secret re-hydration)
 * - DeepL (Formality Default/Formal/Informal + Context Window)
 * - Google Translate (System On-Device / BYOK)
 * - Microsoft Bing Translator v3.0 (Latin Transliteration + Multi-Script)
 * - Compare All 5 side-by-side consensus view!
 */
@Composable
fun TranslateStudioPanel(
    height: Dp,
    config: EngineConfigDto,
    initialText: String,
    onInsert: (String) -> Unit,
    onCopy: (String) -> Unit,
    onClose: () -> Unit,
) {
    val glass = LocalLiquidGlass.current
    val context = LocalContext.current

    var sourceLang by remember { mutableStateOf("Auto") }
    var targetLang by remember { mutableStateOf(config.translate_target_lang) }
    var provider by remember { mutableStateOf(config.translate_provider) }
    var formality by remember { mutableStateOf(config.translate_formality) }
    var compareMode by remember { mutableStateOf(false) }

    var singleResult by remember { mutableStateOf<TranslateResultDto?>(null) }
    var compareResults by remember { mutableStateOf<List<TranslateResultDto>>(emptyList()) }

    val req = remember(initialText, sourceLang, targetLang, provider, formality, config.translate_scrub_pii) {
        TranslateRequestDto(
            text = initialText,
            source_lang = sourceLang,
            target_lang = targetLang,
            provider = provider,
            formality = formality,
            scrub_pii = config.translate_scrub_pii,
            include_transliteration = config.translate_include_transliteration,
        )
    }

    LaunchedEffect(req, compareMode) {
        if (initialText.isBlank()) {
            singleResult = null
            compareResults = emptyList()
            return@LaunchedEffect
        }
        if (compareMode) {
            compareResults = OneKeyRepository.compareTranslationsOffline(req)
        } else {
            singleResult = OneKeyTranslateBridge.translate(context, req)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        // Row 1: Header + Language Swap + Done
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Translate", color = glass.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(glass.keyFill.copy(alpha = 0.7f))
                        .clickable {
                            if (sourceLang != "Auto") {
                                val tmp = sourceLang
                                sourceLang = targetLang
                                targetLang = tmp
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text("$sourceLang ⇄ $targetLang", color = glass.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                text = "Done",
                color = glass.accent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        Spacer(Modifier.height(6.dp))

        // Row 2: Multi-Engine Provider Strip (Offline, Proton, DeepL, Google, Bing, Compare All)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val providers = listOf(
                "OneKeyOffline" to "1-Key Offline",
                "ProtonPrivate" to "Proton Shield",
                "DeepL" to "DeepL",
                "GoogleTranslate" to "Google",
                "MicrosoftBing" to "Bing",
            )
            providers.forEach { (id, label) ->
                LiquidGlassChip(
                    label = label,
                    selected = !compareMode && provider == id,
                    onClick = {
                        compareMode = false
                        provider = id
                    },
                )
            }
            LiquidGlassChip(
                label = "Compare All",
                selected = compareMode,
                onClick = { compareMode = !compareMode },
            )
        }

        Spacer(Modifier.height(6.dp))

        // Row 3: Target Languages + DeepL Formality toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val langs = listOf("Hinglish", "Hindi", "English", "Spanish", "French", "German", "Arabic", "Russian", "Japanese", "Portuguese", "Italian")
            langs.forEach { lang ->
                LiquidGlassChip(
                    label = lang.take(2).uppercase() + " " + lang,
                    selected = targetLang == lang,
                    onClick = { targetLang = lang },
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(glass.accentSoft)
                    .clickable {
                        formality = when (formality) {
                            "Default" -> "Formal"
                            "Formal" -> "Informal"
                            else -> "Default"
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("Tone: $formality", color = glass.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Output Area
        if (initialText.isBlank()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = "Type a phrase (e.g. 'How are you?', 'Good morning', 'On my way') to translate live with Proton PII protection.",
                    color = glass.textSecondary,
                    fontSize = 12.5.sp,
                )
            }
        } else {
            val cards = if (compareMode) compareResults else listOfNotNull(singleResult)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(cards) { res ->
                    val rim = Brush.horizontalGradient(
                        listOf(glass.accent.copy(alpha = 0.65f), glass.privacyGreen.copy(alpha = 0.65f))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(glass.cardFill)
                            .border(1.dp, rim, RoundedCornerShape(18.dp))
                            .padding(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${res.provider_label} • ${res.detected_source} → ${res.target_lang}",
                                color = glass.accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (res.pii_items_shielded > 0) {
                                Text(
                                    text = "🛡 ${res.pii_items_shielded} PII shielded",
                                    color = glass.privacyGreen,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = res.translated_text,
                            color = glass.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 21.sp,
                        )
                        if (!res.transliteration.isNullOrBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = res.transliteration,
                                color = glass.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = res.engine_note,
                                color = glass.textSecondary.copy(alpha = 0.72f),
                                fontSize = 10.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Copy",
                                color = glass.textSecondary,
                                fontSize = 12.5.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onCopy(res.translated_text) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(glass.accent)
                                    .clickable { onInsert(res.translated_text) }
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text("Insert", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
