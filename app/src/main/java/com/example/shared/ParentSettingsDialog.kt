package com.example.shared

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import com.example.shared.i18n.I18n
import com.example.shared.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.audio.SoundCategory
import com.example.ui.components.SoundAuditDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ParentSettingsDialog(
    soundManager: SoundManager,
    musicOn: Boolean,
    onToggleMusic: () -> Unit,
    onResetProgress: () -> Unit,
    onNavigateToGame: ((Int) -> Unit)? = null,
    onOpenStore: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("playground_prefs", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    // Parent preferences
    var vibrationEnabled by remember { mutableStateOf(prefs.getBoolean("pref_vibration", true)) }
    var selectedRestTimer by remember { mutableStateOf(prefs.getString("pref_rest_timer", "off") ?: "off") }
    var calmMotion by remember { mutableStateOf(prefs.getBoolean(PREF_CALM_MOTION, false)) }
    var showOldSections by remember { mutableStateOf(prefs.getBoolean("pref_old_sections", false)) }

    var showResetConfirm by remember { mutableStateOf(false) }
    var showSoundAuditDialog by remember { mutableStateOf(false) }
    var showVoiceStudio by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }

    // Gear long-press 6-second timer state
    var gearPressStartTime by remember { mutableLongStateOf(0L) }
    var isGearPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isGearPressed) {
        if (isGearPressed) {
            delay(6000L)
            if (isGearPressed) {
                soundManager.play("chime")
                showSoundAuditDialog = true
                isGearPressed = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = ShapeCard,
            color = ColorBg,
            border = BorderStroke(4.dp, ColorInk),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Заголовок (в debug-сборке 6-секундное удержание открывает аудит звуков)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (com.example.BuildConfig.DEBUG) Modifier.pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        isGearPressed = true
                                        gearPressStartTime = System.currentTimeMillis()
                                        tryAwaitRelease()
                                        isGearPressed = false
                                    }
                                )
                            } else Modifier
                        )
                        .padding(bottom = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(TablerIcons.Settings, contentDescription = null, tint = ColorInk, modifier = Modifier.size(22.dp))
                        Text(
                            text = "Настройки для родителей",
                            style = PlayTypography.titleLarge,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = ColorInk
                        )
                    }
                }

                // 🎵 Музыка: единственная настройка звука (игровые звуки включены всегда)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        IconLabel(TablerIcons.Music, "Фоновая музыка")
                        Text(
                            text = "Звуки игр, голоса и зверята остаются включёнными",
                            fontSize = 11.5.sp,
                            color = ColorInk.copy(alpha = 0.6f)
                        )
                    }
                    Switch(
                        checked = musicOn,
                        onCheckedChange = { onToggleMusic() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ColorPurple,
                            checkedTrackColor = ColorBgSoft
                        )
                    )
                }

                HorizontalDivider(color = ColorInk.copy(alpha = 0.2f), thickness = 2.dp)

                // 🌿 Спокойные анимации: меньше конфетти и мягче подсказки (действует со следующего экрана)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        IconLabel(TablerIcons.Leaf, "Спокойные анимации")
                        Text(
                            text = "Меньше конфетти и вспышек, мягкие подсказки",
                            fontSize = 11.5.sp,
                            color = ColorInk.copy(alpha = 0.6f)
                        )
                    }
                    Switch(
                        checked = calmMotion,
                        onCheckedChange = {
                            calmMotion = it
                            prefs.edit().putBoolean(PREF_CALM_MOTION, it).apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ColorPurple,
                            checkedTrackColor = ColorBgSoft
                        )
                    )
                }

                HorizontalDivider(color = ColorInk.copy(alpha = 0.2f), thickness = 2.dp)

                // 📳 Vibration Control Option
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconLabel(TablerIcons.Vibration, "Вибрация (тактильный отклик)")
                    Switch(
                        checked = vibrationEnabled,
                        onCheckedChange = {
                            vibrationEnabled = it
                            prefs.edit().putBoolean("pref_vibration", it).apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ColorPink,
                            checkedTrackColor = ColorBgSoft
                        )
                    )
                }

                HorizontalDivider(color = ColorInk.copy(alpha = 0.2f), thickness = 2.dp)

                // 🎤 Свои голоса: родитель записывает фразы сам
                Button(
                    onClick = { showVoiceStudio = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ColorOrange),
                    border = BorderStroke(2.dp, ColorInk),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(TablerIcons.Microphone, contentDescription = null, tint = ColorInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Свои голоса (записать «Молодец!»)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ColorInk)
                }

                HorizontalDivider(color = ColorInk.copy(alpha = 0.2f), thickness = 2.dp)

                // Документы на сайте разработчика (открываются в браузере; настройки уже за замком для взрослых)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val privacyUrl = if (I18n.isEnglish) LegalLinks.PRIVACY_EN else LegalLinks.PRIVACY
                    val termsUrl = if (I18n.isEnglish) LegalLinks.TERMS_EN else LegalLinks.TERMS
                    listOf(
                        "Конфиденциальность" to privacyUrl,
                        "Соглашение" to termsUrl
                    ).forEach { (title, url) ->
                        OutlinedButton(
                            onClick = { LegalLinks.open(context, url) },
                            border = BorderStroke(2.dp, ColorInk),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ColorInk)
                        }
                    }
                }

                HorizontalDivider(color = ColorInk.copy(alpha = 0.2f), thickness = 2.dp)

                // 📦 Legacy Sections Toggle ("Старые разделы")
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Старые разделы",
                                style = PlayTypography.bodyLarge,
                                fontSize = 15.sp,
                                color = ColorInk,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Альбом сюрпризов, Бегун (доступны только отсюда)",
                                fontSize = 11.5.sp,
                                color = ColorInk.copy(alpha = 0.6f)
                            )
                        }
                        Switch(
                            checked = showOldSections,
                            onCheckedChange = {
                                showOldSections = it
                                prefs.edit().putBoolean("pref_old_sections", it).apply()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ColorPurple,
                                checkedTrackColor = ColorBgSoft
                            )
                        )
                    }

                    if (showOldSections && onNavigateToGame != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onNavigateToGame(11) // BlindBox67
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ColorGreen),
                                border = BorderStroke(2.dp, ColorInk),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                IconText(TablerIcons.Gift, "Сюрпризы", 12.sp, ColorInk)
                            }

                            Button(
                                onClick = {
                                    onNavigateToGame(5) // Booba Runner
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ColorBlue),
                                border = BorderStroke(2.dp, ColorInk),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                IconText(TablerIcons.Run, "Бегун", 12.sp, ColorInk)
                            }
                        }
                    }
                }

                HorizontalDivider(color = ColorInk.copy(alpha = 0.2f), thickness = 2.dp)

                // ⏱️ Rest Timer: "Off / 10 / 20 / 30 mins"
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Таймер ограничения:",
                        style = PlayTypography.bodyLarge,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = ColorInk,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val timers = listOf("off" to "Выкл", "10" to "10 м", "20" to "20 м", "30" to "30 м")
                        timers.forEach { (key, label) ->
                            AgeGroupButton(
                                text = label,
                                selected = selectedRestTimer == key,
                                onClick = {
                                    selectedRestTimer = key
                                    prefs.edit().putString("pref_rest_timer", key).apply()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = ColorInk.copy(alpha = 0.2f), thickness = 2.dp)

                if (onOpenStore != null) {
                    Button(
                        onClick = onOpenStore,
                        colors = ButtonDefaults.buttonColors(containerColor = ColorGreen),
                        border = BorderStroke(2.dp, ColorInk),
                        shape = ShapeSmall,
                        modifier = Modifier.fillMaxWidth().testTag("parent_open_store")
                    ) {
                        Text("Убрать рекламу / лицензия", color = ColorInk, fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                    // Напоминание только здесь, в родительской зоне; ребёнок его не видит.
                    Text(
                        "Смотрите рекламу? Уберите её навсегда.",
                        color = ColorInk.copy(alpha = 0.7f), fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }

                TextButton(onClick = { showCredits = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Благодарности и лицензии", color = ColorInk, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }

                // 🗑️ Reset Progress Trigger Button
                Button(
                    onClick = { showResetConfirm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFEBEE)),
                    border = BorderStroke(2.dp, Color(0xFFE57373)),
                    shape = ShapeSmall,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(TablerIcons.Trash, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Сбросить прогресс",
                        color = Color(0xFFC62828),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                // Done Button to exit Parent panel
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = ColorYellow),
                    border = BorderStroke(3.dp, ColorInk),
                    shape = ShapeButton,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = "Готово",
                        color = ColorInk,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp
                    )
                }
            }
        }
    }

    // Confirmation dialog for Progress Reset
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = {
                Text(
                    text = "Вы уверены?",
                    fontWeight = FontWeight.Black,
                    color = ColorInk
                )
            },
            text = {
                Text(
                    text = "Весь прогресс, рекорды и коллекции будут удалены. Настройки, язык, покупки и записи голосов сохранятся.",
                    color = ColorInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetProgress()
                        showResetConfirm = false
                    }
                ) {
                    Text("Да, удалить", color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Отмена", color = ColorInk)
                }
            }
        )
    }

    if (showCredits) {
        CreditsDialog(onDismiss = { showCredits = false })
    }

    if (showVoiceStudio) {
        VoiceStudioDialog(soundManager = soundManager, onDismiss = { showVoiceStudio = false })
    }

    // 🔍 Secret Debug Sound Audit Dialog
    if (showSoundAuditDialog) {
        SoundAuditDialog(
            soundManager = soundManager,
            onDismiss = { showSoundAuditDialog = false }
        )
    }
}

@Composable
fun AgeGroupButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .border(
                border = BorderStroke(
                    width = if (selected) 3.dp else 1.5.dp,
                    color = if (selected) ColorInk else ColorInk.copy(alpha = 0.3f)
                ),
                shape = ShapeSmall
            )
            .background(
                color = if (selected) ColorYellow else Color.White,
                shape = ShapeSmall
            )
            .clip(ShapeSmall)
            .plasticineClickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = text,
            style = PlayTypography.labelMedium,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
            color = if (selected) ColorInk else ColorInk.copy(alpha = 0.6f)
        )
    }
}
