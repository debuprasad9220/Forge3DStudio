package com.forge3d.cad.domain.io

import com.forge3d.cad.core.localization.AppLanguage
import com.forge3d.cad.core.math.Vec3
import com.forge3d.cad.domain.model.CadSettings
import com.forge3d.cad.domain.model.MeshData
import com.forge3d.cad.domain.model.RenderMode
import com.forge3d.cad.domain.model.SceneObject
import org.json.JSONArray
import org.json.JSONObject

data class SerializedProject(
    val projectName: String,
    val settings: CadSettings,
    val objects: List<SceneObject>
)

/**
 * Zero-dependency JSON serializer for project backup/restore and SQLite local auto-save.
 */
object ProjectJsonSerializer {

    fun toJson(projectName: String, settings: CadSettings, objects: List<SceneObject>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("projectName", projectName)

        val settingsObj = JSONObject().apply {
            put("bedWidthMm", settings.bedWidthMm.toDouble())
            put("bedDepthMm", settings.bedDepthMm.toDouble())
            put("gridSnapEnabled", settings.gridSnapEnabled)
            put("gridSnapMm", settings.gridSnapMm.toDouble())
            put("rotateSnapDeg", settings.rotateSnapDeg)
            put("renderMode", settings.renderMode.name)
            put("language", settings.language.name)
        }
        root.put("settings", settingsObj)

        val objsArr = JSONArray()
        for (obj in objects) {
            val o = JSONObject().apply {
                put("id", obj.id)
                put("name", obj.name)
                put("typeLabel", obj.typeLabel)
                put("colorRgb", obj.colorRgb)
                put("isVisible", obj.isVisible)
                put("isLocked", obj.isLocked)
                put("pos", vecToArray(obj.position))
                put("rot", vecToArray(obj.rotationDeg))
                put("scale", vecToArray(obj.scale))
                put("positions", floatArrayToJson(obj.mesh.positions))
                put("normals", floatArrayToJson(obj.mesh.normals))
                put("indices", intArrayToJson(obj.mesh.indices))
            }
            objsArr.put(o)
        }
        root.put("objects", objsArr)
        return root.toString()
    }

    fun fromJson(json: String): SerializedProject {
        val root = JSONObject(json)
        val projectName = root.optString("projectName", "Untitled_Build")

        val sObj = root.optJSONObject("settings")
        val settings = if (sObj != null) {
            CadSettings(
                bedWidthMm = sObj.optDouble("bedWidthMm", 220.0).toFloat(),
                bedDepthMm = sObj.optDouble("bedDepthMm", 220.0).toFloat(),
                gridSnapEnabled = sObj.optBoolean("gridSnapEnabled", true),
                gridSnapMm = sObj.optDouble("gridSnapMm", 1.0).toFloat(),
                rotateSnapDeg = sObj.optInt("rotateSnapDeg", 15),
                renderMode = runCatching {
                    RenderMode.valueOf(sObj.optString("renderMode", RenderMode.SOLID.name))
                }.getOrDefault(RenderMode.SOLID),
                language = runCatching {
                    AppLanguage.valueOf(sObj.optString("language", AppLanguage.HINGLISH.name))
                }.getOrDefault(AppLanguage.HINGLISH)
            )
        } else {
            CadSettings()
        }

        val objects = ArrayList<SceneObject>()
        val arr = root.optJSONArray("objects") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val positions = jsonToFloatArray(o.getJSONArray("positions"))
            val normals = jsonToFloatArray(o.getJSONArray("normals"))
            val indices = jsonToIntArray(o.getJSONArray("indices"))
            objects.add(
                SceneObject(
                    id = o.optString("id"),
                    name = o.optString("name", "Object_${i + 1}"),
                    typeLabel = o.optString("typeLabel", "Mesh"),
                    mesh = MeshData(positions, normals, indices),
                    position = arrayToVec(o.optJSONArray("pos"), Vec3.ZERO),
                    rotationDeg = arrayToVec(o.optJSONArray("rot"), Vec3.ZERO),
                    scale = arrayToVec(o.optJSONArray("scale"), Vec3(1f, 1f, 1f)),
                    colorRgb = o.optInt("colorRgb", 0x9AA0A6),
                    isVisible = o.optBoolean("isVisible", true),
                    isLocked = o.optBoolean("isLocked", false)
                )
            )
        }
        return SerializedProject(projectName, settings, objects)
    }

    private fun vecToArray(v: Vec3) = JSONArray().apply {
        put(v.x.toDouble()); put(v.y.toDouble()); put(v.z.toDouble())
    }

    private fun arrayToVec(arr: JSONArray?, fallback: Vec3): Vec3 {
        if (arr == null || arr.length() < 3) return fallback
        return Vec3(
            arr.getDouble(0).toFloat(),
            arr.getDouble(1).toFloat(),
            arr.getDouble(2).toFloat()
        )
    }

    private fun floatArrayToJson(arr: FloatArray) = JSONArray().apply {
        for (f in arr) put(f.toDouble())
    }

    private fun intArrayToJson(arr: IntArray) = JSONArray().apply {
        for (i in arr) put(i)
    }

    private fun jsonToFloatArray(arr: JSONArray): FloatArray {
        val out = FloatArray(arr.length())
        for (i in 0 until arr.length()) out[i] = arr.getDouble(i).toFloat()
        return out
    }

    private fun jsonToIntArray(arr: JSONArray): IntArray {
        val out = IntArray(arr.length())
        for (i in 0 until arr.length()) out[i] = arr.getInt(i)
        return out
    }
}
