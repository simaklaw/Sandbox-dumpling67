package com.example.shared

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.util.Log
import com.example.audio.SoundCategory
import com.example.audio.SoundCatalog
import com.example.audio.SoundEffectPlayer
import com.example.audio.SoundResourceResolver
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.random.Random

/**
 * Handle to an actively running audio loop.
 */
class LoopHandle(
    val name: String,
    val soundId: Int,
    var streamId: Int,
    var targetVolume: Float,
    var currentVolume: Float,
    var isFadingOut: Boolean = false,
    /** Громкость, как её просил вызывающий код (0..1), без множителей каталога и мастера: от неё считается пересчёт при смене мастер-громкости. */
    var requestedVolume: Float = 1f
)

/**
 * Next-Generation Unified SoundManager for "Детская площадка" (Step 9).
 *
 * Implements:
 * - Low-latency SoundPool (USAGE_GAME, CONTENT_TYPE_SONIFICATION, maxStreams = 10)
 * - Safe missing-file handling (zero crashes on missing res/raw files)
 * - Priority-based mixing & voice ducking (40% reduction of SFX during VOICE)
 * - Group-based lazy preloading (background coroutines)
 * - Non-repeating variant randomization
 * - Pitch jitter for SFX diversity
 * - Loop stream management with 150ms smooth fade-out
 * - 3-category parent control (SFX, VOICE, ANIMAL) + Master Volume
 * - Audio focus management
 */
class SoundManager(
    private val context: Context,
    private var soundEffectPlayer: SoundEffectPlayer? = null
) {
    companion object {
        private const val TAG = "SoundManager"
        private const val PREFS_NAME = "playground_prefs"
        private const val KEY_SFX_ENABLED = "pref_sound_sfx_enabled"
        private const val KEY_VOICE_ENABLED = "pref_sound_voice_enabled"
        private const val KEY_ANIMAL_ENABLED = "pref_sound_animal_enabled"
        private const val KEY_MASTER_VOLUME = "pref_sound_master_volume"
        private const val KEY_MUTED = "pref_sound_muted"
        private const val STREAM_ACTIVE_MS = 2500L // поток моложе этого считается звучащим (для maxConcurrent)
        private const val STREAM_FORGET_MS = 6000L // записи старше выбрасываются
        private const val FOCUS_REQUEST_GAP_MS = 5000L

        /**
         * Минимальный зазор между двумя одинаковыми raw-звуками. SoundPool всё равно не различает
         * два запуска одной сэмплы ближе ~16 мс, а частые тапы (пузыри, шаги, монеты) успевали
         * забивать все каналы и «съедали» более важные звуки.
         */
        private const val RAW_STREAM_MIN_GAP_MS = 16L

        /** Страница (индекс комнаты в MainActivity) -> группы SoundCatalog, которые она играет. */
        private val ROOM_SOUND_GROUPS: Map<Int, List<String>> = mapOf(
            0 to listOf("animals"), 1 to listOf("feeding", "animals"), 3 to listOf("squish"),
            4 to listOf("archery"), 5 to listOf("runner"), 6 to listOf("grains"),
            7 to listOf("balloons"), 9 to listOf("drawing"), 10 to listOf("busyboard"),
            12 to listOf("pinball"), 16 to listOf("squish"), 20 to listOf("bubblewrap"),
            21 to listOf("smeshinki"), 28 to listOf("zelik"), 37 to listOf("kastrulya"),
            23 to listOf("animals")
        )

        @Volatile
        private var instance: SoundManager? = null

        fun getInstance(context: Context, soundEffectPlayer: SoundEffectPlayer? = null): SoundManager {
            return instance?.also {
                if (soundEffectPlayer != null && it.soundEffectPlayer == null) {
                    it.attachSoundEffectPlayer(soundEffectPlayer)
                }
            } ?: synchronized(this) {
                instance?.also {
                    if (soundEffectPlayer != null && it.soundEffectPlayer == null) {
                        it.attachSoundEffectPlayer(soundEffectPlayer)
                    }
                } ?: run {
                    val sm = SoundManager(context.applicationContext, soundEffectPlayer)
                    instance = sm
                    sm
                }
            }
        }
    }

    fun attachSoundEffectPlayer(player: SoundEffectPlayer) {
        if (this.soundEffectPlayer != player) {
            this.soundEffectPlayer = player
            applyMuteState()
        }
    }

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val managerScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    // SoundPool engine
    private var soundPool: SoundPool? = null
    private val soundIdMap = ConcurrentHashMap<String, Int>() // fileName -> soundId
    private val loadedSoundIds = ConcurrentHashMap.newKeySet<Int>()
    private val missingFilesLogged = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var isSoundPoolSupported = true
    private var consecutiveLoadFailures = 0

    // Concurrency and rate limiting
    private val lastPlayTimeMap = ConcurrentHashMap<String, Long>()

    /** Время последнего запуска raw-звука по имени — для [RAW_STREAM_MIN_GAP_MS] и minIntervalMs каталога. */
    private val rawLastPlayMap = ConcurrentHashMap<String, Long>()
    private val lastVariantIndexMap = ConcurrentHashMap<String, Int>()
    private val activeStreams = ConcurrentHashMap<Int, StreamInfo>() // streamId -> info

    // Active Loops
    // ВАЖНО: ConcurrentHashMap не принимает null-значения — activeLoops[handle] = null вызывал NPE
    // при любом startLoop() (вылет игр с зацикленными звуками). Используем синхронизированную HashMap;
    // LoopHandle — обычный класс (сравнение по ссылке), т.к. его поля меняются и хеш не должен «плыть».
    private val activeLoops: MutableMap<LoopHandle, Job?> = java.util.Collections.synchronizedMap(HashMap())

    // Ducking state
    private val duckLock = Any()
    private var activeVoiceCount = 0
    @Volatile private var isDucked = false

    // Category enable flags & Master Volume
    var isSfxEnabled: Boolean = true
        private set
    var isSoundEnabled: Boolean
        get() = isSfxEnabled
        set(value) {
            setCategoryEnabled(SoundCategory.SFX, value)
        }

    fun toggleSound(): Boolean {
        val newState = !isSoundEnabled
        isSoundEnabled = newState
        return newState
    }
    var isVoiceEnabled: Boolean = true
        private set
    var isAnimalEnabled: Boolean = true
        private set
    var masterVolume: Float = 0.7f
        private set
    private var _isMuted: Boolean = false

    init {
        // В настройках осталась только музыка, игровые звуки всегда включены. Старые сохранённые «выключено»/«тихо»
        // сбрасываем, иначе у кого-то звук остался бы выключенным без возможности это исправить.
        try {
            prefs.edit().remove(KEY_SFX_ENABLED).remove(KEY_VOICE_ENABLED).remove(KEY_ANIMAL_ENABLED)
                .remove(KEY_MASTER_VOLUME).remove(KEY_MUTED).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Sound prefs reset failed", e)
        }
    }
    val isMuted: Boolean get() = _isMuted

    data class StreamInfo(
        val name: String,
        val category: SoundCategory,
        val baseVolume: Float,
        val startTime: Long
    )

    init {
        initSoundPool()
        if (soundEffectPlayer != null) {
            try {
                soundEffectPlayer?.soundEnabled = !isMuted && isSfxEnabled
                soundEffectPlayer?.animalEnabled = !isMuted && isAnimalEnabled
            } catch (e: Exception) {
                Log.w(TAG, "Error initializing soundEnabled on soundEffectPlayer", e)
            }
        }
    }

    private fun initSoundPool() {
        try {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            soundPool = SoundPool.Builder()
                .setMaxStreams(10)
                .setAudioAttributes(audioAttributes)
                .build().apply {
                    setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) {
                            loadedSoundIds.add(sampleId)
                            startPendingLoops(sampleId)
                            consecutiveLoadFailures = 0
                        } else {
                            consecutiveLoadFailures++
                            Log.w(TAG, "Sound sample $sampleId failed to load (status: $status)")
                            if (consecutiveLoadFailures >= 2) {
                                isSoundPoolSupported = false
                                Log.i(TAG, "SoundPool codec decoding unavailable in this environment, using pure procedural audio engine.")
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "SoundPool not available, using procedural audio fallback", e)
            isSoundPoolSupported = false
        }
    }

    // ==========================================
    // 🎵 PRELOADING & LIFECYCLE
    // ==========================================

    /**
     * Preloads all sound files for a specific screen group asynchronously with safe sequential pacing.
     */
    /** Группы каталога, которые нужны комнате (кроме общих `shared`, они грузятся всегда). */
    fun preloadForRoom(pageIndex: Int) {
        val groups = ROOM_SOUND_GROUPS[pageIndex].orEmpty() + "shared"
        for (g in groups) preload(g)
    }

    fun preload(group: String) {
        if (!isSoundPoolSupported) return
        managerScope.launch(Dispatchers.IO) {
            val entriesToLoad = SoundCatalog.entries.filter { it.group == group || group == "all" }
            for (entry in entriesToLoad) {
                if (!isSoundPoolSupported) break
                for (fileName in entry.files) {
                    if (!isSoundPoolSupported) break
                    if (soundIdMap.containsKey(fileName)) continue
                    loadRawSoundFile(fileName)
                    delay(8L) // короткий интервал между загрузками: достаточно, чтобы не перегружать декодер, и не тянет старт
                }
            }
        }
    }

    fun playPelmeshHitObstacle(intensity: Float = 1.0f) {
        play("thud", volume = intensity)
    }

    fun playPelmeshCollectItem(itemType: String = "star", pitchMultiplier: Float = 1.0f) {
        play("star_collect", rate = pitchMultiplier)
    }

    /**
     * Unloads sound files for a specific screen group to reclaim memory.
     */
    fun release(group: String) {
        if (group == "shared") return // keep shared in memory
        managerScope.launch(Dispatchers.IO) {
            val entriesToUnload = SoundCatalog.entries.filter { (it.group == group || group == "all") && it.group != "shared" }
            for (entry in entriesToUnload) {
                for (fileName in entry.files) {
                    val soundId = soundIdMap.remove(fileName)
                    if (soundId != null) {
                        loadedSoundIds.remove(soundId)
                        soundPool?.unload(soundId)
                    }
                }
            }
        }
    }

    /** Заранее загружает raw-звуки (без воспроизведения), чтобы первый тап не упал в запасной звук. */
    fun preloadRaw(names: List<String>) {
        for (n in names) { try { loadRawSoundFile(n) } catch (_: Throwable) {} }
    }

    /**
     * Играет готовый OGG (res/raw/<name>.ogg) без каталога и без процедурного запасного звука.
     * Возвращает false, если файла нет или он ещё не загрузился — тогда вызывающий код играет синтез.
     */
    fun playFxRaw(name: String, volume: Float = 1.0f, rate: Float = 1.0f): Boolean =
        playFxRawStream(name, volume, rate) > 0

    /**
     * Как [playFxRaw], но возвращает номер потока SoundPool (0 — звук не сыгран).
     * Номер нужен, чтобы оборвать звук через [stopStream], когда экран закрывается или
     * ребёнок отпустил деталь («Бизиборд» не оставляет звучащих хвостов).
     */
    fun playFxRawStream(name: String, volume: Float = 1.0f, rate: Float = 1.0f): Int {
        if (isMuted || masterVolume <= 0.001f) return 0
        if (!isCategoryEnabled(SoundCategory.SFX)) return 0

        // Частотный фильтр: каталог задаёт minIntervalMs для «горячих» звуков, остальным — общий пол.
        val now = System.currentTimeMillis()
        val minGap = SoundCatalog.find(name)?.minIntervalMs?.takeIf { it > 0L } ?: RAW_STREAM_MIN_GAP_MS
        val last = rawLastPlayMap[name] ?: 0L
        if (now - last < minGap) return 0

        val id = soundIdMap[name] ?: loadRawSoundFile(name) ?: return 0
        if (!loadedSoundIds.contains(id)) return 0
        requestAudioFocus()
        val v = (volume * masterVolume).coerceIn(0f, 1f)
        val streamId = soundPool?.play(id, v, v, 1, 0, rate.coerceIn(0.5f, 2.0f)) ?: 0
        if (streamId > 0) {
            rawLastPlayMap[name] = now
            // Регистрируем поток: иначе stopAll()/stopAllSfx() его не видят и звук остаётся
            // висеть после ухода с экрана («Бизиборд» и комнаты с playFxRawStream).
            activeStreams[streamId] = StreamInfo(name, SoundCategory.SFX, v, now)
            activeStreams.entries.removeIf { now - it.value.startTime > STREAM_FORGET_MS }
        }
        return streamId
    }

    /** Сколько потоков менеджер считает активными (для тестов: lifecycle и остановка звуков). */
    internal fun activeStreamCountForTest(): Int = activeStreams.size

    /** Обрывает один поток, полученный из [playFxRawStream]. Безопасно вызывать с любым номером. */
    fun stopStream(streamId: Int) {
        if (streamId <= 0) return
        try {
            soundPool?.stop(streamId)
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping stream $streamId", e)
        } finally {
            activeStreams.remove(streamId)
        }
    }

    private val noEnglishVariant: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Все озвученные фразы (русские и английские) — загружаются заранее, чтобы звучали с первого нажатия. */
    fun preloadSpeech() {
        val base = listOf(
            "praise_1", "praise_2", "praise_3", "peekaboo_1", "peekaboo_2", "yum_voice",
            "voice_hint_tap", "voice_hint_drag", "voice_hint_look",
            "voice_arrow_normal", "voice_arrow_carrot", "voice_arrow_star",
            "voice_name_cat", "voice_name_cow", "voice_name_dog", "voice_name_duck", "voice_name_frog", "voice_name_pig",
            "voice_name_horse", "voice_name_sheep", "voice_name_piglet", "voice_name_bear", "voice_name_chick",
            "voice_name_elephant", "voice_name_robot", "voice_name_dino",
            "voice_shape_circle", "voice_shape_square", "voice_shape_triangle", "voice_shape_star", "voice_shape_heart", "voice_shape_oval",
            "phone_hi_dog", "phone_hi_cat", "phone_hi_duck", "phone_hi_cow", "phone_hi_frog", "phone_hi_pig",
            "phone_hi_horse", "phone_hi_sheep", "phone_hi_chick", "phone_hi_rooster", "phone_hi_bunny"
        )
        preloadRaw(if (com.example.shared.i18n.I18n.isEnglish) base.map { it + "_en" } + base else base)
    }

    private val customSoundIds = ConcurrentHashMap<String, Int>()

    /**
     * Id записи родителя для файла озвучки [key] (см. [CustomVoices]) или null, если записи нет
     * или она ещё грузится: тогда играет встроенный звук, а запись подхватится со следующего раза.
     */
    private fun customSoundId(key: String): Int? {
        if (!isSoundPoolSupported) return null
        val f = CustomVoices.file(appContext, key)
        if (!f.isFile) {
            customSoundIds.remove(key)
            return null
        }
        val cached = customSoundIds[key]
        if (cached != null) return cached.takeIf { loadedSoundIds.contains(it) }
        return try {
            val pool = soundPool ?: return null
            customSoundIds[key] = pool.load(f.absolutePath, 1)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Error loading custom voice $key", e)
            null
        }
    }

    /** Вызывать после новой записи или удаления: сбрасывает старый звук и грузит новый. */
    fun reloadCustomVoice(key: String) {
        customSoundIds.remove(key)?.let { id ->
            loadedSoundIds.remove(id)
            try {
                soundPool?.unload(id)
            } catch (e: Exception) {
                Log.w(TAG, "Error unloading custom voice $key", e)
            }
        }
        customSoundId(key)
    }

    private fun loadRawSoundFile(fileName: String): Int? {
        if (!isSoundPoolSupported) return null

        val existing = soundIdMap[fileName]
        if (existing != null) return existing

        val resId = SoundResourceResolver.getRawResId(appContext, fileName)
        if (resId == 0) {
            if (missingFilesLogged.add(fileName)) {
                Log.d(TAG, "Audio asset 'res/raw/$fileName.ogg' not found. Playback will use procedural fallback.")
            }
            return null
        }

        return try {
            synchronized(soundIdMap) {
                soundIdMap[fileName]?.let { return it }
                val pool = soundPool ?: return null
                val soundId = pool.load(appContext, resId, 1)
                soundIdMap[fileName] = soundId
                soundId
            }
        } catch (e: Exception) {
            consecutiveLoadFailures++
            if (consecutiveLoadFailures >= 2) {
                isSoundPoolSupported = false
            }
            Log.w(TAG, "Error loading sound file $fileName", e)
            null
        }
    }

    // ==========================================
    // 🔊 PUBLIC PLAYBACK API
    // ==========================================

    /**
     * Plays a sound by its logical catalog name.
     * Respects categories, volume, priorities, pitch jitter, and concurrent limits.
     *
     * @return true if playback was initiated, false if ignored/skipped.
     */
    fun play(name: String, volume: Float = 1.0f, rate: Float = 1.0f): Boolean {
        if (isMuted || masterVolume <= 0.001f) return false

        val entry = SoundCatalog.find(name)
        val category = entry?.category
            ?: if (name.startsWith("voice_") || name.startsWith("phone_hi_")) SoundCategory.VOICE else SoundCategory.SFX

        // 1. Check category enablement
        if (!isCategoryEnabled(category)) return false

        val now = System.currentTimeMillis()

        // 2. Check minimum interval
        if (entry != null && entry.minIntervalMs > 0) {
            val lastTime = lastPlayTimeMap[entry.name] ?: 0L
            if (now - lastTime < entry.minIntervalMs) {
                return false
            }
        }

        // 3. Check concurrent stream limits
        if (entry != null && entry.maxConcurrent > 0) {
            // SoundPool не сообщает об окончании потока, поэтому «звучащим» считаем поток не старше
            // STREAM_ACTIVE_MS, а совсем старые записи выбрасываем. Раньше записи жили до stopAll():
            // «Молодец!» (лимит 1) играл один раз за сессию, звери (лимит 2) — два раза.
            activeStreams.entries.removeIf { now - it.value.startTime > STREAM_FORGET_MS }
            val count = activeStreams.values.count { it.name == entry.name && now - it.startTime < STREAM_ACTIVE_MS }
            if (count >= entry.maxConcurrent) {
                return false
            }
        }

        // 4. Variant Selection (non-repeating)
        val fileName = if (entry != null && entry.files.isNotEmpty()) {
            val files = entry.files
            if (files.size == 1) {
                files[0]
            } else {
                val lastIdx = lastVariantIndexMap[entry.name] ?: -1
                val availableIndices = files.indices.filter { it != lastIdx }
                val selectedIdx = if (availableIndices.isNotEmpty()) {
                    availableIndices[Random.nextInt(availableIndices.size)]
                } else {
                    Random.nextInt(files.size)
                }
                lastVariantIndexMap[entry.name] = selectedIdx
                files[selectedIdx]
            }
        } else {
            name
        }

        // Update rate limiting timestamp
        if (entry != null) {
            lastPlayTimeMap[entry.name] = now
        }

        // 5. Calculate pitch / rate
        val calculatedRate = if (category == SoundCategory.SFX && entry != null && entry.pitchJitter > 0f) {
            val jitter = (Random.nextFloat() * 2f - 1f) * entry.pitchJitter
            (rate * (1.0f + jitter)).coerceIn(0.5f, 2.0f)
        } else {
            rate.coerceIn(0.5f, 2.0f)
        }

        // 6. Calculate Effective Volume
        val baseEntryVolume = entry?.volume ?: 1.0f
        val duckingFactor = if (isDucked && category == SoundCategory.SFX) 0.6f else 1.0f
        val finalVol = (volume * baseEntryVolume * masterVolume * duckingFactor).coerceIn(0f, 1f)

        // 7. Try playing from SoundPool
        // Английская озвучка: файл с суффиксом _en, если включён английский и такой файл есть
        var playFile = fileName
        if (com.example.shared.i18n.I18n.isEnglish && !noEnglishVariant.contains(fileName)) {
            val en = fileName + "_en"
            if (soundIdMap[en] != null || loadRawSoundFile(en) != null) playFile = en else noEnglishVariant.add(fileName)
        }
        // Запись родителя («Свои голоса») перекрывает встроенный звук с тем же именем.
        var soundId = customSoundId(fileName) ?: soundIdMap[playFile]
        if (soundId == null) {
            soundId = loadRawSoundFile(playFile)
        }

        if (soundId != null && loadedSoundIds.contains(soundId)) {
            requestAudioFocus()
            val priorityInt = when (category) {
                SoundCategory.VOICE -> 3
                SoundCategory.ANIMAL -> 2
                SoundCategory.SFX -> 1
            }

            val streamId = soundPool?.play(
                soundId,
                finalVol,
                finalVol,
                priorityInt,
                0, // 0 = no loop
                calculatedRate
            ) ?: 0

            if (streamId > 0) {
                activeStreams[streamId] = StreamInfo(
                    name = entry?.name ?: name,
                    category = category,
                    baseVolume = volume * baseEntryVolume * masterVolume,
                    startTime = now
                )

                // Voice ducking trigger
                if (category == SoundCategory.VOICE) {
                    onVoiceStart()
                    managerScope.launch {
                        delay(1200) // approximate voice length
                        onVoiceEnd()
                    }
                }
                return true
            }
        }

        // Procedural synthesis fallback (if soundEffectPlayer exists and file was missing)
        if (soundEffectPlayer != null && (soundId == null || !loadedSoundIds.contains(soundId))) {
            playProceduralFallback(name)
            return true
        }

        return false
    }

    private fun playProceduralFallback(name: String) {
        val player = soundEffectPlayer ?: return
        // Звери и живые голоса (похвала, «ку-ку»): пока нет файла, лучше тишина, чем синтезированный «робот».
        val low = name.lowercase().trim()
        if (low.startsWith("animal") || low.startsWith("praise") || low.startsWith("peekaboo")) return
        try {
            when (name.lowercase().trim()) {
                "tap", "click" -> player.playBubblePop()
                "pop" -> player.playPop()
                "bubble" -> player.playBubblePop()
                "success", "chime" -> player.playChime(1.2f)
                "sparkle", "magic", "star_burst" -> player.playMagicSparkle()
                "soft_no", "refuse" -> player.playSquish(0.8f)
                "whoosh", "whoosh_soft", "transition" -> player.playZoneTransition()
                "boing", "release_boing", "frog_boing" -> player.playBoing()
                "squeak", "poke" -> player.playSqueak()
                "clunk", "lever_clack" -> player.playLeverClunk()
                "switch_on", "switch_off" -> player.playSwitchClick()
                "bell", "bell_ding" -> player.playBicycleBell()
                "splash", "splash_small" -> player.playSplash()
                "squish" -> player.playSquish()
                "shoot" -> player.playBowShot()
                "arrow_hit", "thud", "wall" -> player.playPop(0.8f)
                "carrot_hit" -> player.playDullHeavyArrowImpact("CARROT")
                "star_hit", "star_collect" -> player.playSparkleChime()
                "fanfare_short", "fanfare", "rainbow_salute" -> player.playFanfare()
                "balloon_pop", "balloon_pop_1", "balloon_pop_2", "balloon_pop_3" -> player.playPop()
                "yum", "yum_voice" -> player.playMunchCrunchSound()
                "eat_in", "chew", "chew_1", "chew_2" -> player.playEatCrunch()
                "pickup", "open" -> player.playBubblePop()
                "stir" -> player.playStir()
                "glug" -> player.playGulpDrink()
                "tea_whistle", "steam" -> player.playTeaWhistle()
                "clink" -> player.playJarGlassClink()
                "confetti_rain", "firework" -> player.playLegendaryFanfare()
                "train_toot" -> player.playBicycleBell()
                "door_creak", "door_close" -> player.playDoorOpen()
                "stretch" -> player.playCatapultStretch()
                "wear", "gift" -> player.playSquishElastic()
                "giggle", "scarecrow_giggle" -> player.playTickleLaughter()
                "dizzy" -> player.playHeadDizzySpin()
                "yawn", "lullaby_short" -> player.playIdleChuckle()
                "bow_pull" -> player.playBowstringTension()
                "wobble" -> player.playScarecrowWobble()
                "bumper" -> player.playBumperHit()
                "sling" -> player.playCatapultStretch()
                "flip" -> player.playFlipperSnap()
                "draw_loop", "stamp" -> player.playCleanSponge()
                "grain_pour", "grain_scoop" -> player.playPouringGrain()
                "voice_hint_tap", "voice_hint_drag", "voice_hint_look" -> player.playChime(1.1f)
                "voice_arrow_normal", "voice_arrow_carrot", "voice_arrow_star" -> player.playChime(1.3f)
                "voice_name_cat", "voice_name_cow", "voice_name_dog", "voice_name_duck", "voice_name_frog", "voice_name_pig" -> player.playCuteCharacterSound()
                else -> {
                    val key = name.lowercase().trim()
                    when {
                        key.contains("pop") -> player.playPop()
                        key.contains("bubble") || key.contains("tap") || key.contains("click") -> player.playBubblePop()
                        key.contains("squish") -> player.playSquish()
                        key.contains("boing") -> player.playBoing()
                        key.contains("chime") || key.contains("star") -> player.playChime()
                        key.contains("animal") -> player.playAnimalSound(key)
                        key.contains("whoosh") -> player.playZoneTransition()
                        key.contains("bell") -> player.playBicycleBell()
                        else -> {
                            player.playBubblePop()
                        }
                    }
                }
            }
        } catch (_: Exception) {}
    }

    // ==========================================
    // 🔄 LOOP ENGINE
    // ==========================================

    /**
     * Starts an audio loop (e.g., bow_pull, grain_pour, draw_loop).
     */
    fun startLoop(name: String): LoopHandle? {
        if (isMuted || !isSfxEnabled || masterVolume <= 0.001f) return null

        val entry = SoundCatalog.find(name)
        val fileName = entry?.files?.firstOrNull() ?: name

        var soundId = soundIdMap[fileName]
        if (soundId == null) {
            soundId = loadRawSoundFile(fileName)
        }

        val baseVol = (entry?.volume ?: 1.0f) * masterVolume
        val handle = LoopHandle(
            name = name,
            soundId = soundId ?: 0,
            streamId = 0,
            targetVolume = baseVol,
            currentVolume = baseVol,
            requestedVolume = 1f
        )

        if (soundId != null && loadedSoundIds.contains(soundId)) {
            requestAudioFocus()
            val streamId = soundPool?.play(
                soundId,
                baseVol,
                baseVol,
                1,
                -1, // Loop indefinitely
                1.0f
            ) ?: 0
            handle.streamId = streamId
        }

        activeLoops[handle] = null
        return handle
    }

    /** false — петлю уже остановили (пауза приложения, потеря аудиофокуса): хэндл надо выбросить и запустить заново. */
    fun isLoopActive(handle: LoopHandle): Boolean = activeLoops.containsKey(handle)

    /** Петли, запрошенные до того, как файл догрузился, начинают играть сразу после загрузки. */
    private fun startPendingLoops(sampleId: Int) {
        val waiting = synchronized(activeLoops) {
            activeLoops.keys.filter { it.soundId == sampleId && it.streamId == 0 && !it.isFadingOut }
        }
        for (h in waiting) {
            requestAudioFocus()
            val v = h.currentVolume.coerceIn(0f, 1f)
            h.streamId = soundPool?.play(sampleId, v, v, 1, -1, 1.0f) ?: 0
        }
    }

    /**
     * Adjusts the volume of an active loop smoothly (e.g. based on pull force or speed).
     */
    fun setLoopVolume(handle: LoopHandle, volume: Float) {
        if (handle.isFadingOut) return
        val entry = SoundCatalog.find(handle.name)
        val baseVol = (entry?.volume ?: 1.0f) * masterVolume
        val target = (volume * baseVol).coerceIn(0f, 1f)
        handle.requestedVolume = volume
        handle.targetVolume = target
        handle.currentVolume = target

        if (handle.streamId > 0 && soundPool != null) {
            val duckingFactor = if (isDucked) 0.6f else 1.0f
            val effVol = target * duckingFactor
            soundPool?.setVolume(handle.streamId, effVol, effVol)
        }
    }

    /**
     * Stops an active loop with a smooth fade-out (default 150ms).
     */
    fun stopLoop(handle: LoopHandle, fadeMs: Int = 150) {
        if (handle.isFadingOut) return
        handle.isFadingOut = true

        val job = managerScope.launch {
            if (handle.streamId > 0 && soundPool != null && fadeMs > 0) {
                val steps = 8
                val stepTime = (fadeMs / steps).toLong()
                val startVol = handle.currentVolume
                for (i in 1..steps) {
                    delay(stepTime)
                    val v = startVol * (1f - (i.toFloat() / steps))
                    soundPool?.setVolume(handle.streamId, v, v)
                }
                soundPool?.stop(handle.streamId)
            } else if (handle.streamId > 0) {
                soundPool?.stop(handle.streamId)
            }
            activeLoops.remove(handle)
        }
        activeLoops[handle] = job
    }

    /**
     * Stops all sounds, streams, and loops immediately.
     */
    fun stopAll() {
        try {
            val snapshot = synchronized(activeLoops) { activeLoops.entries.map { it.key to it.value } }
            for ((handle, job) in snapshot) {
                job?.cancel()
                if (handle.streamId > 0) {
                    soundPool?.stop(handle.streamId)
                }
            }
            activeLoops.clear()

            for (id in activeStreams.keys.toList()) soundPool?.stop(id)
            activeStreams.clear()
            isDucked = false
            activeVoiceCount = 0
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping all audio", e)
        }
    }

    // ==========================================
    // 🦆 VOICE DUCKING SYSTEM
    // ==========================================

    private fun onVoiceStart() {
        val duck = synchronized(duckLock) {
            activeVoiceCount++
            if (!isDucked) { isDucked = true; true } else false
        }
        if (duck) applyDucking(0.6f) // Duck SFX by 40%
    }

    private fun onVoiceEnd() {
        val restore = synchronized(duckLock) {
            activeVoiceCount = max(0, activeVoiceCount - 1)
            if (activeVoiceCount == 0 && isDucked) { isDucked = false; true } else false
        }
        if (restore) applyDucking(1.0f) // Restore SFX volume
    }

    private fun applyDucking(factor: Float) {
        managerScope.launch {
            // Smoothly adjust SFX streams and loops over 80ms
            for (handle in synchronized(activeLoops) { activeLoops.keys.toList() }) {
                if (handle.streamId > 0 && !handle.isFadingOut) {
                    val v = handle.currentVolume * factor
                    soundPool?.setVolume(handle.streamId, v, v)
                }
            }
        }
    }

    // ==========================================
    // ⚙️ CATEGORY & MASTER SETTINGS
    // ==========================================

    fun setCategoryEnabled(category: SoundCategory, enabled: Boolean) {
        when (category) {
            SoundCategory.SFX -> {
                isSfxEnabled = enabled
                prefs.edit().putBoolean(KEY_SFX_ENABLED, enabled).apply()
                if (!enabled) {
                    stopAllSfx()
                }
            }
            SoundCategory.VOICE -> {
                isVoiceEnabled = enabled
                prefs.edit().putBoolean(KEY_VOICE_ENABLED, enabled).apply()
            }
            SoundCategory.ANIMAL -> {
                isAnimalEnabled = enabled
                prefs.edit().putBoolean(KEY_ANIMAL_ENABLED, enabled).apply()
            }
        }
        applyMuteState()
    }

    fun isCategoryEnabled(category: SoundCategory): Boolean {
        if (isMuted) return false
        return when (category) {
            SoundCategory.SFX -> isSfxEnabled
            SoundCategory.VOICE -> isVoiceEnabled
            SoundCategory.ANIMAL -> isAnimalEnabled
        }
    }

    fun setMasterVolume(v: Float) {
        masterVolume = v.coerceIn(0f, 1f)
        prefs.edit().putFloat(KEY_MASTER_VOLUME, masterVolume).apply()
        // Update active loops
        for (handle in synchronized(activeLoops) { activeLoops.keys.toList() }) {
            setLoopVolume(handle, handle.requestedVolume)
        }
    }

    // Backward-compatible volume wrappers
    fun setVolume(vol: Float) = setMasterVolume(vol)

    @Volatile
    private var isSyncingSoundEnabled = false

    private fun applyMuteState() {
        if (!isSyncingSoundEnabled) {
            isSyncingSoundEnabled = true
            try {
                soundEffectPlayer?.soundEnabled = !isMuted && isSfxEnabled
                soundEffectPlayer?.animalEnabled = !isMuted && isAnimalEnabled
            } catch (e: Exception) {
                Log.w(TAG, "Error syncing soundEnabled to soundEffectPlayer", e)
            } finally {
                isSyncingSoundEnabled = false
            }
        }
    }

    private fun stopAllSfx() {
        for ((handle, job) in synchronized(activeLoops) { activeLoops.entries.map { it.key to it.value } }) {
            job?.cancel()
            if (handle.streamId > 0) {
                soundPool?.stop(handle.streamId)
            }
        }
        activeLoops.clear()
    }

    // ==========================================
    // 📻 AUDIO FOCUS & LIFECYCLE
    // ==========================================

    private var focusRequest: AudioFocusRequest? = null
    @Volatile
    private var lastFocusRequestMs = 0L

    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            lastFocusRequestMs = 0L // при следующем звуке запросить фокус заново
            stopAll()
        }
    }

    /**
     * Фокус запрашивается не чаще раза в [FOCUS_REQUEST_GAP_MS] и одним и тем же объектом: раньше на КАЖДЫЙ звук
     * строился новый запрос с новым слушателем (до десятков в секунду в «Бизиборде») — лишний вызов системы
     * на главном потоке и рост списка слушателей фокуса.
     */
    private fun requestAudioFocus() {
        val now = System.currentTimeMillis()
        if (now - lastFocusRequestMs < FOCUS_REQUEST_GAP_MS) return
        lastFocusRequestMs = now
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(focusListener)
                    .build()
                    .also { focusRequest = it }
                audioManager?.requestAudioFocus(request)
            } else {
                @Suppress("DEPRECATION")
                audioManager?.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio focus request failed", e)
        }
    }

    fun onAppPause() {
        stopAll()
        abandonAudioFocus()
    }

    /** Отдаём фокус, чтобы музыка/подкаст родителя в другом приложении не оставались приглушёнными, пока малыш ничего не нажимает. */
    private fun abandonAudioFocus() {
        lastFocusRequestMs = 0L
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager?.abandonAudioFocus(focusListener)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio focus abandon failed", e)
        }
    }

    fun onAppResume() {
        // Do not auto-resume loops or sounds per section 2.7
    }

    fun releaseAll() {
        stopAll()
        abandonAudioFocus()
        // Синглтон пересоздаётся при следующем getInstance: иначе после пересоздания Activity (смена темы/языка)
        // новые экраны получили бы менеджер с отменённой областью и выгруженным пулом, и звук молчал бы до перезапуска.
        synchronized(Companion) { if (instance === this) instance = null }
        soundPool?.release()
        soundPool = null
        loadedSoundIds.clear()
        soundIdMap.clear()
        managerScope.cancel()
    }
}
