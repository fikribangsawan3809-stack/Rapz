package com.example.game.engine

class BotModels(
    val torso: Mesh,
    val head: Mesh,
    val visor: Mesh,
    val leg: Mesh,
    val armAndGun: Mesh,
    val shadowDisc: Mesh,
) {
    fun release() {
        torso.release(); head.release(); visor.release(); leg.release(); armAndGun.release(); shadowDisc.release()
    }

    companion object {
        fun build(): BotModels {
            val torsoB = MeshBuilder()
            torsoB.addCenteredBox(0f, 1.12f, 0f, 0.56f, 0.64f, 0.34f, 0.92f, 0.94f, 0.96f, aoBottom = 0.72f, aoTop = 1.0f)
            torsoB.addCenteredBox(0f, 1.16f, 0.18f, 0.44f, 0.44f, 0.08f, 0.24f, 0.27f, 0.32f)
            torsoB.addCenteredBox(-0.36f, 1.32f, 0f, 0.22f, 0.24f, 0.30f, 0.88f, 0.90f, 0.94f)
            torsoB.addCenteredBox(0.36f, 1.32f, 0f, 0.22f, 0.24f, 0.30f, 0.88f, 0.90f, 0.94f)
            torsoB.addCenteredBox(0f, 0.78f, 0f, 0.46f, 0.16f, 0.30f, 0.22f, 0.25f, 0.29f)
            torsoB.addCenteredBox(0f, 1.18f, -0.22f, 0.36f, 0.46f, 0.14f, 0.32f, 0.35f, 0.40f)

            val headB = MeshBuilder()
            headB.addCenteredBox(0f, 1.66f, 0.02f, 0.34f, 0.34f, 0.36f, 0.94f, 0.95f, 0.98f)
            headB.addCenteredBox(0f, 1.86f, 0.0f, 0.10f, 0.08f, 0.28f, 0.26f, 0.29f, 0.34f)
            headB.addCenteredBox(0f, 1.46f, 0f, 0.16f, 0.10f, 0.16f, 0.20f, 0.22f, 0.26f)

            val visorB = MeshBuilder()
            visorB.addCenteredBox(0f, 1.66f, 0.21f, 0.28f, 0.10f, 0.04f, 1f, 1f, 1f)
            visorB.addCenteredBox(0f, 1.18f, 0.23f, 0.16f, 0.16f, 0.03f, 1f, 1f, 1f)
            visorB.addCenteredBox(-0.36f, 1.38f, 0.16f, 0.14f, 0.05f, 0.04f, 1f, 1f, 1f)
            visorB.addCenteredBox(0.36f, 1.38f, 0.16f, 0.14f, 0.05f, 0.04f, 1f, 1f, 1f)

            val legB = MeshBuilder()
            legB.addCenteredBox(0f, -0.34f, 0f, 0.20f, 0.62f, 0.22f, 0.28f, 0.31f, 0.36f)
            legB.addCenteredBox(0f, -0.32f, 0.11f, 0.18f, 0.18f, 0.06f, 0.85f, 0.88f, 0.92f)
            legB.addCenteredBox(0f, -0.68f, 0.05f, 0.21f, 0.14f, 0.30f, 0.16f, 0.18f, 0.22f)

            val armB = MeshBuilder()
            armB.addCenteredBox(0.34f, 0f, 0.26f, 0.14f, 0.16f, 0.44f, 0.26f, 0.29f, 0.34f)
            armB.addCenteredBox(-0.24f, -0.02f, 0.28f, 0.14f, 0.15f, 0.42f, 0.26f, 0.29f, 0.34f)
            armB.addCenteredBox(0.14f, -0.02f, 0.56f, 0.08f, 0.11f, 0.68f, 0.16f, 0.18f, 0.22f)
            armB.addCylinderZ(0.14f, 0.0f, 0.88f, 1.18f, 0.022f, 6, 0.12f, 0.14f, 0.18f)

            val shadowB = MeshBuilder()
            shadowB.addDiscXZ(0f, 0.03f, 0f, 0.62f, 16, 0.02f, 0.02f, 0.03f)

            return BotModels(
                torso = torsoB.build(TexId.BOT_ARMOR, roughness = 0.38f, metallic = 0.42f, bumpStrength = 0.4f),
                head = headB.build(TexId.BOT_ARMOR, roughness = 0.32f, metallic = 0.48f, bumpStrength = 0.3f),
                visor = visorB.build(TexId.WHITE_GLOW, emissiveR = 1.6f, emissiveG = 0.28f, emissiveB = 0.32f, unlit = true),
                leg = legB.build(TexId.GUNMETAL, roughness = 0.52f, metallic = 0.32f, bumpStrength = 0.35f),
                armAndGun = armB.build(TexId.GUNMETAL, roughness = 0.36f, metallic = 0.72f, bumpStrength = 0.35f),
                shadowDisc = shadowB.build(TexId.WHITE_GLOW, unlit = true),
            )
        }
    }
}
