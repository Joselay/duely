package app.duely

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import java.io.File
import java.util.concurrent.Executors

class SubscriptionsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SubscriptionStore(File(application.filesDir, "subscriptions.json"))
    private val writer = Executors.newSingleThreadExecutor()

    var subscriptions by mutableStateOf(store.load() ?: sampleSubscriptions())
        private set

    var sortOrder by mutableStateOf(SortOrder.DATE)

    fun save(subscription: Subscription) {
        val exists = subscriptions.any { it.id == subscription.id }
        update(
            if (exists) subscriptions.map { if (it.id == subscription.id) subscription else it }
            else subscriptions + subscription,
        )
    }

    fun delete(id: String) = update(subscriptions.filterNot { it.id == id })

    private fun update(next: List<Subscription>) {
        subscriptions = next
        writer.execute { store.save(next) }
    }

    override fun onCleared() {
        writer.shutdown()
    }
}
