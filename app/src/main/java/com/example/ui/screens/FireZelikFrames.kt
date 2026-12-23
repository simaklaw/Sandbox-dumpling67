package com.example.ui.screens

// Файл сделан tools/alien_model/bake_fire.py — руками не править.
// Точки даны в долях стороны кадра fz_zelik (4×2 кадра по 384 px).
internal object FireZelikFrames {
    const val SIZE = 384
    val angle = floatArrayOf(-5.0174f, 8.0231f, 20.9436f, 33.5829f, 45.8570f, 57.7739f, 69.4259f)
    val tipU = floatArrayOf(0.8423f, 0.8410f, 0.8287f, 0.8061f, 0.7744f, 0.7350f, 0.6901f)
    val tipV = floatArrayOf(0.6626f, 0.6083f, 0.5556f, 0.5074f, 0.4661f, 0.4337f, 0.4121f)
    const val MID_U = 0.6039f
    const val MID_V = 0.6417f
    const val HOSE_U = 0.0401f
    const val HOSE_V = 0.8604f
    const val GROUND_V = 0.8875f
}
