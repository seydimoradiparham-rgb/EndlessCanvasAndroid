package app.endlesscanvas

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CanvasProject(
    val id: String,
    var name: String,
    var updatedAt: Long,
    var strokeCount: Int = 0
)

class ProjectStore(context: Context) {
    private val appContext = context.applicationContext
    private val indexFile = File(appContext.filesDir, "projects-index.json")

    fun all(): MutableList<CanvasProject> {
        val result = mutableListOf<CanvasProject>()
        if (!indexFile.exists()) return result
        runCatching {
            val array = JSONArray(indexFile.readText())
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                result.add(CanvasProject(
                    o.getString("id"),
                    o.optString("name", "Untitled"),
                    o.optLong("updatedAt", System.currentTimeMillis()),
                    o.optInt("strokeCount", 0)
                ))
            }
        }
        return result.sortedByDescending { it.updatedAt }.toMutableList()
    }

    fun create(name: String): CanvasProject {
        val p = CanvasProject(
            id = "canvas_" + java.util.UUID.randomUUID().toString().replace("-", "").take(12),
            name = name.ifBlank { "Untitled Canvas" },
            updatedAt = System.currentTimeMillis()
        )
        val list = all()
        list.add(0, p)
        saveIndex(list)
        canvasFile(p.id).writeText("""{"strokes":[],"zoom":1.0,"panX":0.0,"panY":0.0}""")
        return p
    }

    fun duplicate(sourceId: String): CanvasProject? {
        val source = all().firstOrNull { it.id == sourceId } ?: return null
        val sourceFile = canvasFile(sourceId)
        if (!sourceFile.exists()) return null
        val copiedText = runCatching { sourceFile.readText() }.getOrNull() ?: return null
        val strokeCount = runCatching { JSONObject(copiedText).optJSONArray("strokes")?.length() ?: 0 }.getOrDefault(0)
        val copy = CanvasProject(
            id = "canvas_" + java.util.UUID.randomUUID().toString().replace("-", "").take(12),
            name = source.name + " copy",
            updatedAt = System.currentTimeMillis(),
            strokeCount = strokeCount
        )
        canvasFile(copy.id).writeText(copiedText)
        val list = all()
        list.add(0, copy)
        saveIndex(list)
        return copy
    }

    fun rename(id: String, name: String) {
        val list = all()
        list.firstOrNull { it.id == id }?.let {
            it.name = name.ifBlank { it.name }
            it.updatedAt = System.currentTimeMillis()
        }
        saveIndex(list)
    }

    fun delete(id: String) {
        canvasFile(id).delete()
        saveIndex(all().filterNot { it.id == id })
    }

    fun updateStats(id: String, count: Int) {
        val list = all()
        list.firstOrNull { it.id == id }?.let {
            it.strokeCount = count
            it.updatedAt = System.currentTimeMillis()
        }
        saveIndex(list)
    }

    fun fileFor(id: String): File = canvasFile(id)

    private fun canvasFile(id: String) = File(appContext.filesDir, "$id.json")

    private fun saveIndex(list: List<CanvasProject>) {
        val array = JSONArray()
        list.forEach {
            array.put(JSONObject().apply {
                put("id", it.id)
                put("name", it.name)
                put("updatedAt", it.updatedAt)
                put("strokeCount", it.strokeCount)
            })
        }
        val temp = File(indexFile.parentFile, "projects-index.tmp")
        temp.writeText(array.toString())
        if (!temp.renameTo(indexFile)) indexFile.writeText(array.toString())
    }
}
