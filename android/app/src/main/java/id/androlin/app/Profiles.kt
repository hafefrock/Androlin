package id.androlin.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import org.json.JSONArray
import org.json.JSONObject

/** Profil runtime: perintah yang dijalankan di setiap sesi terminal baru. */
data class Profile(val name: String, val command: String)

private fun store(context: Context) = context.getSharedPreferences("profiles", Context.MODE_PRIVATE)

private fun loadProfiles(context: Context): List<Profile> = runCatching {
    val list = JSONArray(store(context).getString("list", "[]"))
    List(list.length()) {
        val item = list.getJSONObject(it)
        Profile(item.getString("name"), item.getString("command"))
    }
}.getOrDefault(emptyList())

private fun saveProfiles(context: Context, profiles: List<Profile>) {
    val list = JSONArray()
    profiles.forEach { list.put(JSONObject().put("name", it.name).put("command", it.command)) }
    store(context).edit().putString("list", list.toString()).apply()
}

/** `null` berarti profil bawaan, tanpa perintah. */
fun activeProfile(context: Context): Profile? {
    val name = store(context).getString("active", null)
    return loadProfiles(context).find { it.name == name }
}

@Composable
fun ProfileSettings() {
    val context = LocalContext.current
    var profiles by remember { mutableStateOf(loadProfiles(context)) }
    var active by remember { mutableStateOf(activeProfile(context)?.name) }
    var name by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("") }

    fun select(value: String?) {
        active = value
        store(context).edit().putString("active", value).apply()
    }

    fun save(next: List<Profile>) {
        profiles = next
        saveProfiles(context, next)
    }

    Column {
        Text("Profil runtime", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(active == null, { select(null) })
            Text("Bawaan")
        }
        profiles.forEach { profile ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(active == profile.name, { select(profile.name) })
                Text("${profile.name}: ${profile.command}", Modifier.weight(1f))
                TextButton({
                    save(profiles - profile)
                    if (active == profile.name) select(null)
                }) { Text("Hapus") }
            }
        }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nama profil") }, singleLine = true)
        OutlinedTextField(command, { command = it }, Modifier.fillMaxWidth(), label = { Text("Perintah awal") }, singleLine = true)
        Button(
            {
                val profile = Profile(name.trim(), command.trim())
                save(profiles.filter { it.name != profile.name } + profile)
                select(profile.name)
                name = ""
                command = ""
            },
            enabled = name.isNotBlank() && command.isNotBlank(),
        ) { Text("Tambah profil") }
    }
}
