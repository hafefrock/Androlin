package id.androlin.app

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

data class DesktopState(
    val pinned: List<String> = emptyList(),
    val recent: List<String> = emptyList(),
    val wallpaper: String? = null,
    val workspace: Int = 0,
    val panel: String = "",
    val panels: List<String> = emptyList(),
)

data class ShellStatus(val running: Boolean = false, val exit: Int? = null, val output: String = "")

/** Akses bertipe ke inti Rust. Kegagalan dicatat dan tidak menjatuhkan aplikasi. */
class CoreClient(context: Context) {
    var state = DesktopState()
        private set

    var error: String? = null
        private set

    init {
        val path = context.getDatabasePath("androlin.db")
        path.parentFile?.mkdirs()
        val started = call { NativeBridge.init(path.absolutePath) }
        if (started != null) send("get_state")
    }

    fun togglePin(key: String) = send("toggle_pin") { put("key", key) }

    fun recordLaunch(key: String) = send("record_launch") { put("key", key) }

    fun setWallpaper(uri: String?) = send("set_wallpaper") { put("uri", uri ?: JSONObject.NULL) }

    fun setWorkspace(index: Int) = send("set_workspace") { put("index", index) }

    fun setPanel(panel: String) = send("set_panel") { put("panel", panel) }

    fun resources(): String {
        val usage = call { NativeBridge.request(JSONObject().put("type", "resources").toString()) }
            ?.optJSONObject("resources") ?: return "Sumber daya tidak tersedia"
        return "Memori: ${usage.optLong("rss_kb") / 1024} MB, thread: ${usage.optLong("threads")}"
    }

    fun ask(type: String, fill: JSONObject.() -> Unit = {}): JSONObject? {
        val request = JSONObject().put("type", type).apply(fill)
        return call { NativeBridge.request(request.toString()) }
    }

    fun shell(type: String, fill: JSONObject.() -> Unit = {}): ShellStatus {
        val request = JSONObject().put("type", type).apply(fill)
        val shell = call { NativeBridge.request(request.toString()) }?.optJSONObject("shell")
            ?: return ShellStatus(output = error.orEmpty())
        return ShellStatus(
            running = shell.getBoolean("running"),
            exit = if (shell.isNull("exit")) null else shell.getInt("exit"),
            output = shell.getString("output"),
        )
    }

    private fun send(type: String, fill: JSONObject.() -> Unit = {}): DesktopState {
        val request = JSONObject().put("type", type).apply(fill)
        call { NativeBridge.request(request.toString()) }?.optJSONObject("state")?.let {
            val workspace = it.getInt("workspace")
            state = DesktopState(
                workspace = workspace,
                panel = it.getJSONArray("panels").optString(workspace),
                // Inti hanya menyimpan daftar setelah panel pertama dibuka.
                panels = List(3) { i -> it.getJSONArray("panels").optString(i) },
                pinned = it.getJSONArray("pinned").strings(),
                recent = it.getJSONArray("recent").strings(),
                wallpaper = if (it.isNull("wallpaper")) null else it.getString("wallpaper"),
            )
        }
        return state
    }

    private fun call(block: () -> String): JSONObject? = runCatching {
        val response = JSONObject(block())
        check(response.getBoolean("ok")) { response.optString("error") }
        response
    }.onFailure {
        error = it.message
        Log.e("androlin", "Panggilan inti gagal", it)
    }.getOrNull()

    private fun JSONArray.strings() = List(length()) { getString(it) }
}
