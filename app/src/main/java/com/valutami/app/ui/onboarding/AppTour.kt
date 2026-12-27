package com.valutami.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class TourTarget { ADD_GRADE, HELP, TAB_AGENDA, QUICK_ADD, TAB_SUBJECTS, TAB_ANALYSIS, TAB_STUDY, SETTINGS }

/**
 * A step of the tour, on the real app: something lights up and the student touches it. [tab] is the
 * screen the step is shown on.
 */
enum class TourStep(val tab: Int, val target: TourTarget?, val title: String, val text: String) {
    WELCOME(0, null, "Facciamo un giro?", "Un minuto per vedere dove sta tutto. Puoi saltarlo e rifarlo quando vuoi."),
    ADD_GRADE(0, TourTarget.ADD_GRADE, "I tuoi voti", "Quando prendi un voto, parti da qui. La media si aggiorna da sola. Tocca il pulsante illuminato."),
    HELP(0, TourTarget.HELP, "Non capisci qualcosa?", "Tocca il punto di domanda: ti spiego in due righe, con un esempio."),
    GO_AGENDA(0, TourTarget.TAB_AGENDA, "Agenda e orario", "Qui ci sono verifiche, compiti e lezioni. Tocca Agenda."),
    QUICK_ADD(1, TourTarget.QUICK_ADD, "Scrivi e basta", "Scrivi per esempio «verifica mate venerdì»: capisco da solo materia e giorno."),
    GO_SUBJECTS(1, TourTarget.TAB_SUBJECTS, "Materie", "Ogni materia con i suoi voti, e le assenze. Tocca Materie."),
    GO_ANALYSIS(2, TourTarget.TAB_ANALYSIS, "Quanto ti serve", "Che voto devi prendere per arrivare dove vuoi? Te lo dico qui. Tocca Analisi."),
    GO_STUDY(3, TourTarget.TAB_STUDY, "Studiare meglio", "Un timer per concentrarti e un piano per non ridurti all'ultimo giorno. Tocca Studio."),
    SETTINGS(0, TourTarget.SETTINGS, "Fatto!", "Aspetto, notifiche e guida sono qui dentro. Da qui puoi anche rifare questo giro.");

    fun next(): TourStep? = entries.getOrNull(ordinal + 1)
}

class TourState {
    var step by mutableStateOf<TourStep?>(null)
    internal val bounds = mutableStateMapOf<TourTarget, Rect>()
}

val LocalTour = staticCompositionLocalOf { TourState() }

/** Marks where a step of the tour points. */
fun Modifier.tourTarget(target: TourTarget): Modifier = composed {
    val tour = LocalTour.current
    onGloballyPositioned { tour.bounds[target] = it.boundsInRoot() }
}

@Composable
fun AppTourOverlay(tour: TourState, onTab: (Int) -> Unit, onFinish: () -> Unit) {
    val step = tour.step ?: return
    var root by remember { mutableStateOf(Rect.Zero) }
    val target = step.target?.let { tour.bounds[it] }?.takeIf { it.width > 0f && it.height > 0f }
    fun advance() {
        // Read from the state, not from the composition: the touch handler outlives the single step.
        val next = tour.step?.next()
        if (next == null) {
            tour.step = null
            onFinish()
        } else {
            onTab(next.tab)
            tour.step = next
        }
    }
    fun leave() {
        tour.step = null
        onTab(0)
        onFinish()
    }
    BackHandler { leave() }
    val currentTarget by rememberUpdatedState(target)
    val currentAdvance by rememberUpdatedState(::advance)

    val hole = target?.let { Rect(it.left - 12f, it.top - 12f, it.right + 12f, it.bottom + 12f).translate(-root.left, -root.top) }
    val left by animateFloatAsState(hole?.left ?: root.width / 2, spring(stiffness = 300f), label = "l")
    val top by animateFloatAsState(hole?.top ?: root.height / 2, spring(stiffness = 300f), label = "t")
    val right by animateFloatAsState(hole?.right ?: root.width / 2, spring(stiffness = 300f), label = "r")
    val bottom by animateFloatAsState(hole?.bottom ?: root.height / 2, spring(stiffness = 300f), label = "b")

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { root = it.boundsInRoot() }
            .pointerInput(Unit) {
                // The app underneath stays still: only the lit spot, touched, moves the tour on.
                detectTapGestures { point -> if (currentTarget?.translate(-root.left, -root.top)?.inflate(24f)?.contains(point) == true) currentAdvance() }
            }
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.68f))
            if (right > left) {
                val radius = minOf(28.dp.toPx(), (bottom - top) / 2)
                drawRoundRect(Color.Transparent, Offset(left, top), Size(right - left, bottom - top), CornerRadius(radius), blendMode = BlendMode.Clear)
            }
        }
        // The card stays on the side of the screen the light does not use.
        val targetLow = hole != null && hole.center.y > root.height / 2
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .align(if (hole == null) Alignment.Center else if (targetLow) Alignment.TopCenter else Alignment.BottomCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp)
                .fillMaxWidth()
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(step.title, style = MaterialTheme.typography.headlineSmall)
                    Text(step.text, style = MaterialTheme.typography.bodyLarge)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (step != TourStep.WELCOME) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TourStep.entries.drop(1).forEach { s ->
                                Box(
                                    Modifier.size(if (s == step) 10.dp else 6.dp).align(Alignment.CenterVertically)
                                        .background(if (s.ordinal <= step.ordinal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                )
                            }
                        }
                    } else {
                        Box(Modifier.weight(1f))
                    }
                    if (step.next() != null) TextButton(onClick = { leave() }) { Text("Salta") }
                    Button(onClick = { advance() }) { Text(if (step == TourStep.WELCOME) "Inizia" else if (step.next() == null) "Ho finito" else "Avanti") }
                }
            }
        }
    }
}
