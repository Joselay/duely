package app.duely

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

fun Context.subscriptionStore() = SubscriptionStore(File(filesDir, "subscriptions.json"))

class SubscriptionStore(file: File) {
    private val atomic = AtomicFile(file)

    fun load(): List<Subscription> {
        if (!atomic.baseFile.exists()) return emptyList()
        val array = JSONArray(atomic.readFully().decodeToString())
        return List(array.length()) { index ->
            val item = array.getJSONObject(index)
            Subscription(
                id = item.getString("id"),
                name = item.getString("name"),
                brand = Brand.entries.firstOrNull { it.name == item.getString("brand") } ?: Brand.CUSTOM,
                cents = item.getLong("cents"),
                start = LocalDate.parse(item.getString("start")),
                cycle = Cycle.valueOf(item.getString("cycle")),
            )
        }
    }

    fun save(subscriptions: List<Subscription>) {
        val array = JSONArray()
        subscriptions.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("brand", it.brand.name)
                    .put("cents", it.cents)
                    .put("start", it.start.toString())
                    .put("cycle", it.cycle.name),
            )
        }
        val stream = atomic.startWrite()
        try {
            stream.write(array.toString().encodeToByteArray())
            atomic.finishWrite(stream)
        } catch (error: Exception) {
            atomic.failWrite(stream)
            throw error
        }
    }
}
