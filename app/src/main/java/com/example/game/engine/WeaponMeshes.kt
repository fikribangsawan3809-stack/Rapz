package com.example.game.engine

import com.example.game.sim.WeaponType

class WeaponModel(val body: Mesh, val accent: Mesh, val glow: Mesh) {
    fun release() { body.release(); accent.release(); glow.release() }
}

object WeaponMeshes {
    fun buildAll(): Map<WeaponType, WeaponModel> = mapOf(
        WeaponType.VANDAL to buildVandal(),
        WeaponType.SPECTRE to buildSpectre(),
        WeaponType.OPERATOR to buildOperator(),
    )

    private fun buildVandal(): WeaponModel {
        val body = MeshBuilder(); val accent = MeshBuilder(); val glow = MeshBuilder()
        body.addCenteredBox(0f, 0f, -0.10f, 0.068f, 0.088f, 0.36f, 0.32f, 0.34f, 0.38f)
        body.addCenteredBox(0f, 0.052f, -0.12f, 0.036f, 0.018f, 0.34f, 0.22f, 0.24f, 0.28f)
        body.addCenteredBox(0f, 0.008f, -0.36f, 0.058f, 0.072f, 0.24f, 0.26f, 0.28f, 0.32f)
        body.addCylinderZ(0f, 0.012f, -0.68f, -0.44f, 0.014f, 10, 0.22f, 0.24f, 0.27f)
        body.addCylinderZ(0f, 0.012f, -0.74f, -0.66f, 0.022f, 8, 0.16f, 0.18f, 0.21f)
        body.addCylinderZ(0f, 0.040f, -0.52f, -0.32f, 0.008f, 6, 0.30f, 0.32f, 0.35f)
        body.addCenteredBox(0f, -0.095f, 0.03f, 0.038f, 0.11f, 0.056f, 0.18f, 0.19f, 0.22f)
        body.addCenteredBox(0f, -0.10f, -0.16f, 0.032f, 0.14f, 0.068f, 0.20f, 0.22f, 0.26f)
        body.addCenteredBox(0f, -0.052f, -0.34f, 0.030f, 0.06f, 0.05f, 0.17f, 0.18f, 0.21f)
        body.addCenteredBox(0f, -0.012f, 0.18f, 0.046f, 0.075f, 0.24f, 0.23f, 0.25f, 0.29f)
        body.addCenteredBox(-0.024f, 0.082f, -0.06f, 0.008f, 0.048f, 0.064f, 0.15f, 0.17f, 0.20f)
        body.addCenteredBox(0.024f, 0.082f, -0.06f, 0.008f, 0.048f, 0.064f, 0.15f, 0.17f, 0.20f)
        body.addCenteredBox(0f, 0.105f, -0.06f, 0.056f, 0.008f, 0.064f, 0.15f, 0.17f, 0.20f)
        accent.addCenteredBox(0f, 0.022f, -0.14f, 0.073f, 0.016f, 0.26f, 1.0f, 0.28f, 0.34f)
        accent.addCenteredBox(0f, -0.022f, -0.34f, 0.063f, 0.012f, 0.18f, 1.0f, 0.28f, 0.34f)
        accent.addCenteredBox(0f, -0.155f, -0.16f, 0.036f, 0.018f, 0.072f, 0.96f, 0.32f, 0.36f)
        glow.addCenteredBox(0f, 0.082f, -0.06f, 0.009f, 0.009f, 0.009f, 0.2f, 1f, 0.92f)
        glow.addCenteredBox(0f, 0.044f, 0.015f, 0.028f, 0.007f, 0.055f, 0.16f, 0.95f, 0.9f)
        return WeaponModel(
            body.build(TexId.GUNMETAL, roughness = 0.32f, metallic = 0.78f, bumpStrength = 0.45f),
            accent.build(TexId.WHITE_GLOW, roughness = 0.25f, metallic = 0.35f, bumpStrength = 0f),
            glow.build(TexId.WHITE_GLOW, emissiveR = 0.25f, emissiveG = 1.6f, emissiveB = 1.5f, unlit = true),
        )
    }

    private fun buildSpectre(): WeaponModel {
        val body = MeshBuilder(); val accent = MeshBuilder(); val glow = MeshBuilder()
        body.addCenteredBox(0f, 0f, -0.10f, 0.064f, 0.086f, 0.28f, 0.28f, 0.31f, 0.36f)
        body.addCylinderZ(0f, 0.010f, -0.50f, -0.22f, 0.028f, 12, 0.20f, 0.22f, 0.26f)
        body.addCenteredBox(0f, -0.09f, 0.01f, 0.036f, 0.10f, 0.052f, 0.17f, 0.18f, 0.21f)
        body.addCenteredBox(0f, -0.075f, -0.24f, 0.026f, 0.08f, 0.036f, 0.18f, 0.19f, 0.22f)
        body.addCenteredBox(0f, -0.11f, -0.12f, 0.028f, 0.15f, 0.044f, 0.20f, 0.22f, 0.25f)
        body.addCenteredBox(0f, 0.052f, -0.10f, 0.034f, 0.014f, 0.24f, 0.24f, 0.26f, 0.30f)
        body.addCenteredBox(-0.020f, 0.075f, -0.06f, 0.007f, 0.036f, 0.05f, 0.16f, 0.18f, 0.22f)
        body.addCenteredBox(0.020f, 0.075f, -0.06f, 0.007f, 0.036f, 0.05f, 0.16f, 0.18f, 0.22f)
        accent.addCenteredBox(0f, 0.018f, -0.10f, 0.070f, 0.016f, 0.24f, 0.12f, 0.82f, 0.76f)
        accent.addCylinderZ(0f, 0.010f, -0.44f, -0.42f, 0.030f, 12, 0.12f, 0.82f, 0.76f)
        glow.addCenteredBox(0f, 0.075f, -0.06f, 0.008f, 0.008f, 0.008f, 0.15f, 1.0f, 0.9f)
        glow.addCenteredBox(0f, 0.036f, -0.02f, 0.045f, 0.008f, 0.06f, 0.15f, 1.0f, 0.92f)
        return WeaponModel(
            body.build(TexId.GUNMETAL, roughness = 0.28f, metallic = 0.80f, bumpStrength = 0.4f),
            accent.build(TexId.WHITE_GLOW, roughness = 0.22f, metallic = 0.4f, bumpStrength = 0f),
            glow.build(TexId.WHITE_GLOW, emissiveR = 0.2f, emissiveG = 1.6f, emissiveB = 1.5f, unlit = true),
        )
    }

    private fun buildOperator(): WeaponModel {
        val body = MeshBuilder(); val accent = MeshBuilder(); val glow = MeshBuilder()
        body.addCenteredBox(0f, 0f, -0.10f, 0.076f, 0.092f, 0.44f, 0.25f, 0.27f, 0.31f)
        body.addCylinderZ(0f, 0.016f, -0.98f, -0.32f, 0.016f, 10, 0.19f, 0.21f, 0.25f)
        body.addCenteredBox(0f, 0.016f, -1.01f, 0.044f, 0.040f, 0.085f, 0.15f, 0.17f, 0.20f)
        body.addCylinderZ(0f, 0.092f, -0.28f, 0.04f, 0.028f, 12, 0.16f, 0.18f, 0.22f)
        body.addCylinderZ(0f, 0.092f, -0.35f, -0.27f, 0.036f, 12, 0.14f, 0.16f, 0.20f)
        body.addCenteredBox(0f, 0.056f, -0.14f, 0.028f, 0.034f, 0.04f, 0.18f, 0.20f, 0.24f)
        body.addCenteredBox(0f, -0.015f, 0.24f, 0.052f, 0.095f, 0.28f, 0.20f, 0.22f, 0.26f)
        body.addCenteredBox(0f, -0.095f, 0.02f, 0.038f, 0.11f, 0.055f, 0.16f, 0.17f, 0.20f)
        body.addCenteredBox(0f, -0.08f, -0.15f, 0.040f, 0.095f, 0.09f, 0.18f, 0.20f, 0.24f)
        accent.addCenteredBox(0f, 0.024f, -0.10f, 0.082f, 0.018f, 0.36f, 0.96f, 0.72f, 0.24f)
        accent.addCylinderZ(0f, 0.092f, -0.34f, -0.32f, 0.038f, 12, 0.96f, 0.72f, 0.24f)
        glow.addCenteredBox(0f, 0.092f, -0.352f, 0.022f, 0.022f, 0.008f, 1.0f, 0.35f, 0.28f)
        return WeaponModel(
            body.build(TexId.GUNMETAL, roughness = 0.28f, metallic = 0.85f, bumpStrength = 0.4f),
            accent.build(TexId.WHITE_GLOW, roughness = 0.24f, metallic = 0.65f, bumpStrength = 0f),
            glow.build(TexId.WHITE_GLOW, emissiveR = 1.6f, emissiveG = 0.38f, emissiveB = 0.30f, unlit = true),
        )
    }
}
