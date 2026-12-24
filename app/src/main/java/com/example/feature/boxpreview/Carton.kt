package com.example.feature.boxpreview

import com.example.core.scene3d.GlScene

/** The kraft box as parts that fold. */
internal class Carton(private val scene: LitScene) {
    private lateinit var body: GlScene.Mesh
    private lateinit var left: GlScene.Mesh
    private lateinit var right: GlScene.Mesh
    private lateinit var front: GlScene.Mesh
    private lateinit var back: GlScene.Mesh
    private lateinit var tab: GlScene.Mesh

    fun create() {
        body = scene.mesh(KraftBox.body())
        left = scene.mesh(KraftBox.leftFlap())
        right = scene.mesh(KraftBox.rightFlap())
        front = scene.mesh(KraftBox.frontFlap())
        back = scene.mesh(KraftBox.backFlap())
        tab = scene.mesh(KraftBox.backTab())
    }

    fun draw(program: Int, pose: FoldPose, lift: Float) {
        val hinge = KraftBox.HEIGHT + lift
        scene.place(program, 0f, lift, 0f)
        scene.draw(program, body)
        scene.place(program, -KraftBox.RIM_X, hinge - 0.012f, 0f, -pose.sides, aboutZ = true)
        scene.draw(program, left)
        scene.place(program, KraftBox.RIM_X, hinge - 0.012f, 0f, pose.sides, aboutZ = true)
        scene.draw(program, right)
        scene.place(program, 0f, hinge, KraftBox.RIM_Z, pose.front)
        scene.draw(program, front)
        placeBackFlap(program, pose, lift)
        scene.draw(program, back)
        scene.placeOn(program, KraftBox.BACK_FLAP_LENGTH + KraftBox.TAB_NECK, pose.tab)
        scene.draw(program, tab)
    }

    fun placeBackFlap(program: Int, pose: FoldPose, lift: Float) =
        scene.place(program, 0f, KraftBox.HEIGHT + KraftBox.BACK_FLAP_LIFT + lift, -KraftBox.RIM_Z, pose.back)
}
