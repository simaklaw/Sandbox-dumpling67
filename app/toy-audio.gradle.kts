import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.*

// Do not capture the Gradle script in the task action: configuration cache is enabled.
abstract class RenderToyAudio : DefaultTask() {
    @get:OutputDirectory abstract val resourceDir: DirectoryProperty

    @TaskAction fun renderSounds() {
        val raw = resourceDir.get().dir("raw").asFile.apply { mkdirs() }
        val hz = 24000
        fun pcm(name: String, n: Int, signal: (Int) -> Double) {
            val wav = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
            wav.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray())
            wav.putInt(16).putShort(1).putShort(1).putInt(hz).putInt(hz * 2).putShort(2).putShort(16)
            wav.put("data".toByteArray()).putInt(n * 2)
            var peak = 0
            repeat(n) { i ->
                val sample = (signal(i) * 17400).roundToInt()
                require(sample in -19000..19000) { "$name: excessive peak at sample $i" }
                peak = max(peak, abs(sample))
                wav.putShort(sample.toShort())
            }
            check(peak > 0) { "$name: empty signal" }
            raw.resolve("toy_$name.wav").writeBytes(wav.array())
        }
        fun render(name: String, ms: Int, start: Double, end: Double, air: Double = 0.0) {
            val n = hz * ms / 1000
            val random = Random(67L)
            var wind = 0.0
            var phase = 0.0
            pcm(name, n) { i ->
                val x = i.toDouble() / (n - 1)
                phase += 2 * PI * (start + (end - start) * x) / hz
                val attack = sin(PI * 0.5 * min(1.0, i / 192.0))
                val envelope = attack * attack * (1 - x).pow(2) * exp(-1.8 * x)
                wind += 0.19 * (random.nextDouble() * 2 - 1 - wind)
                val note = 0.78 * sin(phase) + 0.16 * sin(phase * 2.01) * exp(-7 * x)
                (1 - air) * note * envelope + air * wind * sin(PI * x).pow(2)
            }
        }
        render("hop", 185, 235.0, 515.0)
        render("puff", 210, 160.0, 110.0, 0.97)
        render("pad", 135, 195.0, 92.0, 0.24)
        render("wood", 95, 340.0, 285.0, 0.12)
        render("coin", 175, 392.0, 392.0)
        render("prize", 325, 523.25, 523.25)

        // One SoundPool event: two throat pulses with a 95 ms breath in between.
        fun croak(ms: Int, pitch: Double, pulseHz: Double, seed: Long): DoubleArray {
            val n = hz * ms / 1000
            val rng = Random(seed)
            var phase = 0.0
            var breath = 0.0
            return DoubleArray(n) { i ->
                val t = i.toDouble() / hz
                val x = i.toDouble() / (n - 1)
                val open = 1 - exp(-t / 0.033)
                val pulse = sin(2 * PI * pulseHz * t)
                phase += 2 * PI * (pitch + 89 * open - 112 * x + 6 * pulse) / hz
                val throat = 0.26 * sin(phase) + 0.19 * sin(2 * phase) +
                    0.29 * open * sin(3 * phase) + 0.15 * open * sin(5 * phase)
                breath += 0.34 * (rng.nextDouble() * 2 - 1 - breath)
                val attack = sin(PI / 2 * min(1.0, t / 0.014)).pow(2)
                val release = sin(PI / 2 * min(1.0, (1 - x) / 0.52)).pow(2)
                attack * release * (throat * (0.78 + 0.22 * pulse) + 0.18 * breath * exp(-t / 0.021))
            }
        }
        val first = croak(195, 208.0, 32.0, 74L)
        val second = croak(230, 186.0, 28.0, 75L)
        val offset = first.size + hz * 95 / 1000
        pcm("frog_pair", offset + second.size) { i ->
            when {
                i < first.size -> first[i]
                i < offset -> 0.0
                else -> 0.92 * second[i - offset]
            }
        }
    }
}

val toyRes = layout.buildDirectory.dir("generated/toyAudio/res")
tasks.register<RenderToyAudio>("renderToyAudio") {
    resourceDir.set(toyRes)
}
