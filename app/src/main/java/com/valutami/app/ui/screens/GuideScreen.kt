package com.valutami.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.valutami.app.domain.help.HelpSection
import com.valutami.app.domain.help.HelpTopic
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.HelpBody
import com.valutami.app.ui.theme.LocalValutaMiVisuals

/** The guide: the same words of every "?", all in one place and searchable. */
fun LazyListScope.guideItems(query: String, onQuery: (String) -> Unit, openTopic: HelpTopic?, onOpenTopic: (HelpTopic?) -> Unit) {
    item(key = "guide-search") {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            placeholder = { Text("Cerca, per esempio: pagella") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Default.Close, contentDescription = "Cancella la ricerca") } },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
    val found = HelpTopic.search(query)
    if (found.isEmpty()) item(key = "guide-empty") { EmptyStateCard("Non trovo niente", "Prova con una parola sola, come media, orario o timer.") }
    HelpSection.entries.forEach { section ->
        val topics = found.filter { it.section == section }
        if (topics.isNotEmpty()) {
            item(key = "guide-${section.name}") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(section.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
                    TopicCard(topics, openTopic, onOpenTopic)
                }
            }
        }
    }
}

@Composable
private fun TopicCard(topics: List<HelpTopic>, openTopic: HelpTopic?, onOpenTopic: (HelpTopic?) -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
    ) {
        topics.forEachIndexed { index, topic ->
            if (index > 0) HorizontalDivider(color = visuals.cardBorderColor)
            val open = topic == openTopic
            Row(
                Modifier.fillMaxWidth().clickable { onOpenTopic(if (open) null else topic) }.heightIn(min = 56.dp).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(topic.title, style = MaterialTheme.typography.bodyLarge, fontWeight = if (open) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.weight(1f))
                Icon(
                    if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (open) "Chiudi" else "Apri",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(open) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { HelpBody(topic) }
            }
        }
    }
}
