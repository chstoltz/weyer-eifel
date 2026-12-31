package de.weyer_eifel.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import de.weyer_eifel.app.data.Event
import de.weyer_eifel.app.data.Events
import de.weyer_eifel.app.data.Feed
import de.weyer_eifel.app.data.Post
import de.weyer_eifel.app.data.Site
import de.weyer_eifel.app.data.Store
import de.weyer_eifel.app.work.Reminders
import java.time.LocalDate

/** Aktuelles: die Meldungen der Internetseite, darüber der nächste Termin. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun News(store: Store, nav: Nav) {
    var reload by remember { mutableIntStateOf(0) }
    val posts by rememberLoaded(store, Site.FEED, reload) { Feed.parse(it) }
    val events by rememberLoaded(store, Site.EVENTS, reload) { Events.parse(it) }
    val today = LocalDate.now()
    val next = (events as? Load.Ready)?.value.orEmpty().filter { !it.day.isBefore(today) }.take(3)

    when (val state = posts) {
        Load.Busy -> Busy()
        is Load.Failed -> Failed(state.message) { reload++ }
        is Load.Ready -> PullToRefreshBox(isRefreshing = state.refreshing && reload > 0, onRefresh = { reload++ }, modifier = Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                if (state.offline) item { OfflineNote(state.time) }
                item { UpdateCard(always = false, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) }
                if (next.isNotEmpty()) item { NextEvents(next, next.first().day == today) { nav.category = ""; nav.tab = Tab.Dates } }
                if (state.value.isEmpty()) item { Text("Zurzeit gibt es keine Meldungen.", Modifier.padding(24.dp)) }
                items(state.value, key = { it.link }) { post -> PostCard(post) { nav.link(post.link) } }
            }
        }
    }
}

/** Die nächsten Termine über den Meldungen: „Heute in Weyer“, wenn heute etwas ist. */
@Composable
private fun NextEvents(events: List<Event>, today: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.Event, null, Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (today) "Heute in Weyer" else "Demnächst in Weyer", style = MaterialTheme.typography.labelLarge)
                for (event in events) Column {
                    Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(Reminders.text(event), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun PostCard(post: Post, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(verticalArrangement = Arrangement.Top) {
            if (post.image != null) AsyncImage(Site.image(post.image), null, Modifier.fillMaxWidth().aspectRatio(16f / 9f), contentScale = ContentScale.Crop)
            Column(Modifier.padding(14.dp)) {
                Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (post.date != null) Text(date(post.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
