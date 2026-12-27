package com.example.feature.dish3d

import com.example.core.scene3d.Vec3
import com.example.feature.dish3d.DishPieces.Kind
import com.example.feature.dish3d.DishPieces.Piece
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where the dish stands on the screen, in pixels from its top left corner. [plateY] is where the middle of the
 * plate is while the dish is whole and [openY] once it is apart; [picture] is the width of the picture on the menu.
 * [unit] is one step of the heights and distances in [DishPieces.Place].
 */
internal data class DishFrame(
    val width: Float, val height: Float, val plateX: Float, val plateY: Float, val openY: Float, val picture: Float, val unit: Float,
    /** How far the card goes down to make room. */
    val cardDown: Float,
)

/** What the screen asks for. [open] runs from 0, whole, to 1, apart. Lean runs from -1 to 1. */
internal data class DishView(
    val frame: DishFrame,
    val open: Float = 0f,
    val leanX: Float = 0f,
    val leanY: Float = 0f,
    /** The phone has animations switched off. */
    val instant: Boolean = false,
    /** Blend between expand stagger (0f) and mirrored collapse stagger (1f) for pop-free reversals. */
    val closeMix: Float = 0f,
)

/** Where one part is at one moment. The middle of the screen is 0, up is positive and pixels are the measure. */
internal class Pose(
    val at: Vec3,
    val turnX: Float,
    val turnY: Float,
    val turnZ: Float,
    val scale: Float,
    /** Parts start as flat as the picture they leave, and gain their thickness on the way. */
    val thin: Float,
    /** Stands on the plate, so the plate is tipped last. */
    val isStanding: Boolean,
)

/** Takes a dish apart: every part leaves the picture, rises, and swings out to its place around the middle. */
internal class DishMotion(private val dish: DishPieces) {
    private val vessel = dish.vessel
    private val seenFrom = asin(vessel.seenFrom.coerceIn(0f, 1f))
    private val latestWait = dish.pieces.asSequence()
        .filter { it.kind != Kind.POOL }
        .maxOfOrNull { it.place.wait }
        ?: 0f

    fun vessel(view: DishView): Pose {
        val tipped = smooth(view.open / 0.6f)
        val away = Vec3(
            vesselX(view) + LEAN * view.frame.unit * view.leanX, vesselY(view, tipped) - LEAN * view.frame.unit * view.leanY, 0f,
        )
        return Pose(
            away, mix(seenFrom, OPEN_ANGLE, tipped) + 0.08f * view.leanY, 0.1f * view.leanX * tipped, 0f,
            scale(view, mix(1f, PLATE_SCALE, tipped)), 1f, isStanding = true,
        )
    }

    private fun scale(view: DishView, open: Float): Float {
        val whole = view.frame.picture / DishPieces.PICTURE
        val apart = PIECE * view.frame.unit
        val share = smooth(view.open / 0.6f)
        return mix(whole, apart, share) * open
    }

    private fun vesselX(view: DishView) = view.frame.run {
        plateX - width / 2 + (vessel.x - DishPieces.PICTURE / 2) * picture / DishPieces.PICTURE * (1 - smooth(view.open / 0.6f))
    }

    private fun vesselY(view: DishView, tipped: Float) = view.frame.run {
        height / 2 - mix(plateY + (vessel.y - DishPieces.PICTURE / 2) * picture / DishPieces.PICTURE, openY, tipped)
    }

    /** [seconds] keeps small parts slowly tumbling. */
    fun piece(piece: Piece, view: DishView, seconds: Float = 0f): Pose {
        if (piece.kind == Kind.POOL) return pool(view)
        val frame = view.frame
        val place = piece.place
        val whole = frame.picture / DishPieces.PICTURE
        // Blend smoothly between authored expand wait and mirrored collapse wait so reversing
        // mid-flight never jumps a piece between schedules in a single frame.
        val stagger = mix(place.wait, latestWait - place.wait, view.closeMix.coerceIn(0f, 1f))
        val share = smooth((view.open - stagger) / 0.74f)
        val out = smooth(share * 1.15f)
        val rise = smooth(share * 1.25f)
        val swing = sin(PI.toFloat() * share)
        val isStanding = piece.kind == Kind.DOME || piece.kind == Kind.LEAF || piece.kind == Kind.BOX

        val fromX = frame.plateX - frame.width / 2 + (piece.x - DishPieces.PICTURE / 2) * whole
        val fromY = frame.height / 2 - (frame.plateY + (piece.y - DishPieces.PICTURE / 2) * whole)
        val angle = place.angle - (1 - share) * SPIRAL
        val toX = frame.plateX - frame.width / 2 + sin(angle) * place.radius * frame.unit
        val toY = frame.height / 2 - frame.openY + place.height * frame.unit
        // On the plate whatever lies nearer the front of it is nearer the eye.
        val onPlate = (piece.y - vessel.y) * cos(seenFrom) / max(0.2f, sin(seenFrom))
        val fromZ = (onPlate + piece.lift + if (isStanding) 0f else piece.thickness * 0.2f) * whole
        val toZ = cos(angle) * place.radius * frame.unit
        // Zero-endpoint springy lift arc + subtle weightless hover once floating (only when seconds > 0).
        val arc = swing * (if (isStanding) 10f else 22f) * frame.unit
        val hoverWeight = if (seconds > 0f) smooth((view.open - 0.72f) / 0.28f) else 0f
        val hoverPhase = place.angle * 1.7f + place.height * 0.02f
        val hoverY = sin(seconds * 1.65f + hoverPhase) * (if (isStanding) 1.8f else 3.6f) * frame.unit * hoverWeight
        val hoverRoll = sin(seconds * 1.15f + hoverPhase * 1.3f) * (if (isStanding) 0.012f else 0.032f) * hoverWeight
        val at = Vec3(
            mix(fromX, toX, out) + view.leanX * (LEAN * frame.unit + toZ * 0.07f * out),
            mix(fromY, toY, rise) + arc + hoverY - view.leanY * LEAN * frame.unit,
            mix(fromZ, toZ, out) + swing * 24 * frame.unit,
        )
        val scale = mix(whole, PIECE * frame.unit * place.scale, out)
        val thin = if (isStanding) 1f else mix(0.35f, 1f, smooth(view.open / 0.35f))
        if (isStanding) {
            val spin = if (piece.kind == Kind.BOX) piece.turn + (place.tiltY + swing * 1.2f) * out else place.tiltY * out
            return Pose(
                at, mix(seenFrom, OPEN_ANGLE, out) + place.tiltX * out + 0.08f * view.leanY, spin + 0.2f * view.leanX * out,
                place.tiltZ * out + hoverRoll, scale, thin, isStanding = true,
            )
        }
        // It keeps its face to the eye on the way round, so a slice is never seen as a line.
        val face = 0.45f * sin(angle - place.angle)
        val spin = if (piece.isTumbling) (1 - share) * 4.2f + seconds * 0.38f * smooth((view.open - 0.78f) / 0.22f) else 0f
        return Pose(
            at,
            place.tiltX * out + (if (piece.isTumbling) spin * out else swing * 0.42f) + 0.12f * view.leanY * out,
            place.tiltY * out + face * out + (if (piece.isTumbling) spin * out else swing * -0.52f) + 0.2f * view.leanX * out,
            place.tiltZ * out + hoverRoll, scale, thin, isStanding = false,
        )
    }

    /** Sauce is not a solid: it lies on the plate and goes where the plate goes. */
    private fun pool(view: DishView): Pose = vessel(view).let { plate ->
        val down = POOL_DEPTH * vessel.radius * plate.scale
        Pose(
            plate.at + Vec3(0f, -cos(plate.turnX) * down, -sin(plate.turnX) * down),
            plate.turnX, plate.turnY, plate.turnZ, plate.scale, 1f, isStanding = true,
        )
    }

    /** Where a named part is on the screen, for the line from its name. */
    fun anchor(name: String, view: DishView): Pair<Float, Float> {
        val named = dish.pieces.firstOrNull { it.name == name }
        val at = if (named != null) {
            piece(named, view).let { if (named.kind == Kind.DOME) it.at + Vec3(0f, named.width * it.scale * 0.2f, 0f) else it.at }
        } else {
            // What has no piece of its own is the soup.
            val pose = vessel(view)
            pose.at + Vec3(vessel.radius * pose.scale * 0.5f, -vessel.radius * pose.scale * sin(OPEN_ANGLE) * 0.3f, 0f)
        }
        val near = eyeDistance(view.frame) / (eyeDistance(view.frame) - at.z)
        return view.frame.width / 2 + at.x * near to view.frame.height / 2 - at.y * near
    }

    companion object {
        /** From here the names can be read. */
        const val APART = 0.97f

        /** The plate seen by someone who sits at the table. */
        private const val OPEN_ANGLE = 0.49f
        private const val PLATE_SCALE = 1.2f

        /** Size of the picture in the drawing that the places were made for, against its dots. */
        private const val PIECE = 220f / 512f

        /** How deep sauce lies below the rim, against half the width of the plate. */
        private const val POOL_DEPTH = 0.022f
        private const val SPIRAL = 1.85f

        /** How many units the dish moves when the phone leans; the card moves less, so the dish is nearer. */
        private const val LEAN = 14f

        /** Lowest unit, in dp, at which the parts are still worth looking at. */
        const val SMALLEST_UNIT = 0.62f

        /** How far above the plate the highest part reaches. */
        const val REACH = 512f

        /** Anything at z = 0 is as large on the screen as it says. */
        fun eyeDistance(frame: DishFrame) = max(frame.height, frame.width) * 1.2f

        fun smooth(v: Float) = v.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

        fun mix(from: Float, to: Float, share: Float) = from + (to - from) * share
    }
}
