package io.github.kashish1809.geoimage.route

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Keeps recorded routes in app storage: a small list of routes in routes.json, and each route's
 * points in its own file, one line per fix, so a point is added without rewriting the file.
 * Shared by the app's screens and the recording service, which run in the same process.
 */
class RouteStore private constructor(context: Context) {
    private val dir = File(context.applicationContext.filesDir, "routes").apply { mkdirs() }
    private val index = File(dir, "routes.json")
    private val _routes = MutableStateFlow(load())
    /** Every route, newest first; the one being recorded has no end time. */
    val routes: StateFlow<List<Route>> = _routes.asStateFlow()

    val active: Route? get() = _routes.value.firstOrNull { it.recording }

    @Synchronized
    fun start(now: Long): Route {
        active?.let { return it }
        var id = now
        while (_routes.value.any { it.id == id }) id++
        val route = Route(id, now, null, emptyList())
        runCatching { pointsFile(id).writeText("") }
        _routes.value = listOf(route) + _routes.value
        saveIndex()
        return route
    }

    /** Adds a fix to the route being recorded, if it moves the route along. Returns whether it was kept. */
    @Synchronized
    fun add(point: RoutePoint): Boolean {
        val route = active ?: return false
        if (!RouteMath.keep(route.points.lastOrNull(), point)) return false
        // A full phone must not stop the recording; the point is still kept while the app runs.
        runCatching { pointsFile(route.id).appendText(encode(point) + "\n") }
        replace(route.copy(points = route.points + point))
        return true
    }

    @Synchronized
    fun stop(now: Long) {
        val route = active ?: return
        replace(route.copy(endedAt = now))
        saveIndex()
    }

    @Synchronized
    fun delete(id: Long) {
        pointsFile(id).delete()
        _routes.value = _routes.value.filterNot { it.id == id }
        saveIndex()
    }

    private fun replace(route: Route) {
        _routes.value = _routes.value.map { if (it.id == route.id) route else it }
    }

    private fun pointsFile(id: Long) = File(dir, "route_$id.txt")

    private fun load(): List<Route> {
        val array = runCatching { JSONArray(index.readText()) }.getOrNull() ?: return emptyList()
        val routes = (0 until array.length()).mapNotNull { i ->
            runCatching {
                val o = array.getJSONObject(i)
                val id = o.getLong("id")
                val points = runCatching { pointsFile(id).readLines().mapNotNull(::decode) }.getOrDefault(emptyList())
                Route(id, o.getLong("startedAt"), if (o.isNull("endedAt")) null else o.getLong("endedAt"), points)
            }.getOrNull()
        }
        // A route left recording when the app was closed ends at its last fix.
        var changed = false
        val closed = routes.map { r ->
            if (r.recording) {
                changed = true
                r.copy(endedAt = r.points.lastOrNull()?.time ?: r.startedAt)
            } else {
                r
            }
        }.sortedByDescending { it.startedAt }
        if (changed) writeIndex(closed)
        return closed
    }

    private fun saveIndex() = writeIndex(_routes.value)

    private fun writeIndex(routes: List<Route>) {
        val array = JSONArray()
        routes.forEach { r ->
            array.put(JSONObject().put("id", r.id).put("startedAt", r.startedAt).put("endedAt", r.endedAt ?: JSONObject.NULL))
        }
        val tmp = File(dir, "routes.json.tmp")
        runCatching {
            tmp.writeText(array.toString())
            tmp.renameTo(index)
        }
    }

    companion object {
        @Volatile private var instance: RouteStore? = null

        /** Restarting a stopped service mid-route isn't safe on newer Android, so the store is shared. */
        fun get(context: Context): RouteStore =
            instance ?: synchronized(this) { instance ?: RouteStore(context).also { instance = it } }

        internal fun encode(p: RoutePoint): String =
            listOf(p.latitude, p.longitude, p.time, p.altitude?.toString() ?: "", p.accuracy).joinToString(",")

        internal fun decode(line: String): RoutePoint? {
            val parts = line.split(',')
            if (parts.size < 5) return null
            return RoutePoint(
                latitude = parts[0].toDoubleOrNull() ?: return null,
                longitude = parts[1].toDoubleOrNull() ?: return null,
                time = parts[2].toLongOrNull() ?: return null,
                altitude = parts[3].toDoubleOrNull(),
                accuracy = parts[4].toFloatOrNull() ?: 0f,
            )
        }
    }
}
