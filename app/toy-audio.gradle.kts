import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

// Original mono PCM cues, rendered once at build time. No network, Python or device synthesis.
val toyRes = layout.buildDirectory.dir("generated/toyAudio/res")
val renderToyAudio = tasks.register("renderToyAudio") {
    inputs.file(rootProject.file("app/toy-audio.gradle.kts"))
    outputs.dir(toyRes)
    doLast {
        val raw = toyRes.get().dir("raw").asFile.apply { mkdirs() }
        val hz = 24000
        fun render(name: String, ms: Int, start: Double, end: Double, air: Double = 0.0) {
            val n = hz * ms / 1000
            val wav = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
            wav.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVEfmt ".toByteArray())
            wav.putInt(16).putShort(1).putShort(1).putInt(hz).putInt(hz * 2).putShort(2).putShort(16)
            wav.put("data".toByteArray()).putInt(n * 2)
            val random = java.util.Random(67L)
            var wind = 0.0
            var phase = 0.0
            repeat(n) { i ->
                val x = i.toDouble() / (n - 1)
                phase += 2 * PI * (start + (end - start) * x) / hz
                val attack = sin(PI * 0.5 * min(1.0, i / 192.0))
                val envelope = attack * attack * (1 - x).pow(2) * exp(-1.8 * x)
                wind += 0.19 * (random.nextDouble() * 2 - 1 - wind)
                val note = 0.78 * sin(phase) + 0.16 * sin(phase * 2.01) * exp(-7 * x)
                val sample = (1 - air) * note * envelope + air * wind * sin(PI * x).pow(2)
                wav.putShort((sample * 17400).roundToInt().toShort())
            }
            raw.resolve("toy_$name.wav").writeBytes(wav.array())
        }
        render("hop", 185, 235.0, 515.0)
        render("puff", 210, 160.0, 110.0, 0.97)
        render("pad", 135, 195.0, 92.0, 0.24)
        render("wood", 95, 340.0, 285.0, 0.12)
        render("coin", 175, 392.0, 392.0)
        render("prize", 325, 523.25, 523.25)
    }
}
extensions.configure<com.android.build.api.dsl.ApplicationExtension> {
    sourceSets.getByName("main").res.srcDir(renderToyAudio)
}
