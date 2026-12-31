package de.weyer_eifel.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import de.weyer_eifel.app.data.Store
import de.weyer_eifel.app.ui.App
import de.weyer_eifel.app.ui.WeyerTheme
import de.weyer_eifel.app.work.Push
import de.weyer_eifel.app.work.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** Seite, die eine angetippte Erinnerung öffnen soll. */
    private val link = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) link.value = intent?.getStringExtra(Reminders.LINK)
        setContent {
            val store = remember { Store(applicationContext) }
            LaunchedEffect(Unit) {
                store.refreshPlaces()
                withContext(Dispatchers.IO) { Push.report(applicationContext) }     // falls die Anmeldung für Mitteilungen ohne Netz hängen blieb
            }
            WeyerTheme { App(store, link.value) { link.value = null } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        link.value = intent.getStringExtra(Reminders.LINK)
    }
}
