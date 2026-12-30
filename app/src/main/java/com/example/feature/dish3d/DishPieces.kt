package com.example.feature.dish3d

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONObject

/**
 * A dish cut into its parts by tools/dish_pieces. Sizes and places are in dots of the picture on the menu,
 * which is [PICTURE] wide.
 */
internal class DishPieces(
    val picture: String,
    val vessel: Vessel,
    val pieces: List<Piece>,
    val labels: List<Label>,
    /** Roti, kuih and whatever has gravy poured over it rise gently; the rest burst apart. */
    val isCalm: Boolean = false,
    /** The stream that falls into the bowl or the cup. */
    val pour: Pour? = null,
    /** The kinds of loose bits that fly out as the dish bursts. */
    val crumbs: List<String> = emptyList(),
) {
    enum class Kind { PUFF, HALF, DISC, LEAF, POOL, DOME, BOX }

    /** The stream on the sheet, how tall it falls and, for a cup, where in the picture it lands. */
    class Pour(val cut: Cut, val tall: Float, val foot: Pair<Float, Float>?)

    /** The plate or bowl: an oval in the picture, round in fact. A drink has its pictured cup instead. */
    class Vessel(
        val isBowl: Boolean,
        val x: Float,
        val y: Float,
        val radius: Float,
        /** Sine of the angle the picture was taken from: 1 is straight above. */
        val seenFrom: Float,
        /** Half the width of the soup and how deep it lies, against the rim. */
        val surface: Pair<Float, Float>,
        val gravy: Cut?,
        /** The drink as pictured, on the sheet. It stays whole and upright. */
        val cup: Cut? = null,
    ) {
        val isCup get() = cup != null
    }

    /** Where a part lies on the sheet. */
    class Cut(val x: Int, val y: Int, val width: Int, val height: Int)

    class Piece(
        val kind: Kind,
        val name: String?,
        /** Middle and size in the picture. */
        val x: Float,
        val y: Float,
        val width: Float,
        val height: Float,
        val thickness: Float,
        /** How far it lies above the plate in the picture. */
        val lift: Float,
        val relief: Float,
        /** Colour of the back or of the rim, where the picture does not show it. */
        val back: FloatArray?,
        val side: FloatArray?,
        val box: FloatArray,
        val turn: Float,
        val isTumbling: Boolean,
        val cut: Cut?,
        val place: Place,
        /** A liquid: its picture is shown flat, so that drops and soft edges stay as they are. */
        val isFlat: Boolean = false,
    )

    /** Where a piece floats when the dish is apart. Angle 0 is in front; [height] is above the plate. */
    class Place(
        val angle: Float, val radius: Float, val height: Float, val scale: Float,
        val tiltX: Float, val tiltY: Float, val tiltZ: Float, val wait: Float,
    )

    /**
     * A name beside the dish: on the right or the left, at a height above the plate. Its line runs to [part], which is
     * another one where the ingredient is worked into it, such as the ghee in the rice.
     */
    class Label(val name: String, val isRight: Boolean, val height: Float, val part: String = name)

    companion object {
        const val PICTURE = 512f
        private const val FOLDER = "dishes/pieces"

        /** The name under which the parts of a menu picture are kept, or null when it has none. */
        fun find(assets: AssetManager, image: String?): String? {
            val name = image?.substringAfterLast('/')?.substringBeforeLast('.') ?: return null
            return name.takeIf { "$it.json" in DishCache.bundledPieces(assets) }
        }

        fun sheet(name: String) = "$FOLDER/$name.webp"
        const val RICE = "$FOLDER/rice.webp"

        fun read(assets: AssetManager, name: String): DishPieces =
            parse(name, assets.open("$FOLDER/$name.json").bufferedReader().use { it.readText() })

        fun parse(name: String, text: String): DishPieces {
            val json = JSONObject(text)
            val vessel = json.getJSONObject("vessel")
            val rim = vessel.getJSONArray("rim").floats()
            val labels = json.getJSONObject("labels")
            return DishPieces(
                picture = name,
                vessel = Vessel(
                    isBowl = vessel.getString("kind") == "bowl",
                    x = rim[0], y = rim[1], radius = rim[2], seenFrom = rim[3] / rim[2],
                    surface = vessel.optJSONArray("surface")?.floats()?.let { it[0] to it[1] } ?: (0f to 0f),
                    gravy = vessel.optJSONArray("gravy")?.cut(),
                    cup = vessel.optJSONArray("cup")?.cut(),
                ),
                pieces = json.getJSONArray("pieces").let { list -> List(list.length()) { piece(list.getJSONObject(it)) } },
                labels = labels.keys().asSequence().map { key ->
                    val label = labels.getJSONArray(key)
                    Label(key, isRight = label.getDouble(0) > 0, label.getDouble(1).toFloat(), part = label.optString(2).ifEmpty { key })
                }.toList(),
                isCalm = json.optInt("calm") == 1,
                pour = json.optJSONObject("pour")?.let { pour ->
                    val foot = pour.optJSONArray("foot")?.floats()
                    Pour(pour.getJSONArray("cut").cut(), pour.getDouble("tall").toFloat(), foot?.let { it[0] to it[1] })
                },
                crumbs = json.optJSONArray("crumbs")?.let { list -> List(list.length()) { list.getString(it) } }.orEmpty(),
            )
        }

        private fun piece(json: JSONObject): Piece {
            val home = json.getJSONArray("home").floats()
            val to = json.getJSONArray("to").floats()
            fun number(name: String) = json.optDouble(name, 0.0).toFloat()
            fun colour(name: String) = json.optJSONArray(name)?.floats()?.let { it.map { part -> part / 255f }.toFloatArray() }
            return Piece(
                kind = Kind.valueOf(json.getString("kind").uppercase()),
                name = json.optString("name").ifEmpty { null },
                x = home[0] + home[2] / 2, y = home[1] + home[3] / 2, width = home[2], height = home[3],
                thickness = number("thick"),
                lift = number("lift"),
                relief = number("relief"),
                back = colour("back"),
                side = colour("side"),
                box = json.optJSONArray("size")?.floats() ?: FloatArray(3),
                turn = number("turn"),
                isTumbling = json.optInt("tumbles") == 1,
                cut = json.optJSONArray("cut")?.cut(),
                place = Place(to[0], to[1], to[2], to[3], to[4], to[5], to[6], to[7]),
                isFlat = json.optInt("flat") == 1,
            )
        }

        private fun JSONArray.floats() = FloatArray(length()) { getDouble(it).toFloat() }

        private fun JSONArray.cut() = Cut(getInt(0), getInt(1), getInt(2), getInt(3))
    }
}
