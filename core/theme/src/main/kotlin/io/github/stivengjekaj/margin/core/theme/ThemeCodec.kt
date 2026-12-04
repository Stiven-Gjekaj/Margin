package io.github.stivengjekaj.margin.core.theme

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Reads and writes themes as JSON and as a compact share string. */
object ThemeCodec {
    const val CURRENT_SCHEMA = 2

    /** The prefix of a share string. The number is the format of the string, not of the theme. */
    const val SHARE_PREFIX = "margin1:"

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
        classDiscriminator = "type"
    }

    private val compactJson = Json(json) { prettyPrint = false }

    fun encode(theme: ThemeSpec): String = json.encodeToString(ThemeSpec.serializer(), theme.copy(schemaVersion = CURRENT_SCHEMA))

    /** Decodes a theme file. It migrates old schemas. It throws [ThemeFormatException] for a bad file. */
    fun decode(text: String): ThemeSpec {
        val root = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: IllegalArgumentException) {
            throw ThemeFormatException("The file is not JSON.", e)
        }
        val version = (root["schemaVersion"] as? JsonPrimitive)?.int ?: 1
        if (version > CURRENT_SCHEMA) {
            throw ThemeFormatException("The theme is from a newer version of the app (schema $version).")
        }
        val migrated = migrate(root, version)
        return try {
            json.decodeFromJsonElement(ThemeSpec.serializer(), migrated).copy(schemaVersion = CURRENT_SCHEMA)
        } catch (e: IllegalArgumentException) {
            throw ThemeFormatException("The theme has missing or bad values.", e)
        }
    }

    /** Applies each migration step from [from] up to [CURRENT_SCHEMA]. */
    internal fun migrate(root: JsonObject, from: Int): JsonObject {
        var obj = root
        var v = from
        while (v < CURRENT_SCHEMA) {
            obj = when (v) {
                1 -> migrate1to2(obj)
                else -> obj
            }
            v++
        }
        return obj
    }

    /**
     * Schema 1 kept one "cornerRadius" number at the top level and had no "icons".
     * Schema 2 moves it into "shape" and adds the icon settings with defaults.
     */
    private fun migrate1to2(obj: JsonObject): JsonObject {
        val map = obj.toMutableMap()
        val radius = map.remove("cornerRadius")
        if (radius != null) {
            val shape = (map["shape"] as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            shape["cornerRadiusDp"] = JsonPrimitive(radius.jsonPrimitive.content.toFloatOrNull() ?: 16f)
            map["shape"] = JsonObject(shape)
        }
        map["schemaVersion"] = JsonPrimitive(2)
        return JsonObject(map)
    }

    /** Makes a short string that a user can paste in a chat. */
    fun toShareString(theme: ThemeSpec): String {
        val bytes = compactJson.encodeToString(ThemeSpec.serializer(), theme.copy(schemaVersion = CURRENT_SCHEMA)).toByteArray()
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setInput(bytes)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
        deflater.end()
        return SHARE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    }

    fun fromShareString(text: String): ThemeSpec {
        val body = text.trim().removePrefix(SHARE_PREFIX)
        if (body.length == text.trim().length) throw ThemeFormatException("This is not a Margin theme string.")
        val raw = try {
            Base64.getUrlDecoder().decode(body)
        } catch (e: IllegalArgumentException) {
            throw ThemeFormatException("The theme string is damaged.", e)
        }
        val inflater = Inflater(true)
        inflater.setInput(raw)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        try {
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, n)
                if (out.size() > MAX_THEME_BYTES) throw ThemeFormatException("The theme string is too large.")
            }
        } catch (e: java.util.zip.DataFormatException) {
            throw ThemeFormatException("The theme string is damaged.", e)
        } finally {
            inflater.end()
        }
        return decode(out.toString(Charsets.UTF_8.name()))
    }

    private const val MAX_THEME_BYTES = 256 * 1024
}

class ThemeFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
