package com.valutami.app.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.valutami.app.MainActivity
import com.valutami.app.system.AlarmKind
import com.valutami.app.system.ExactAlarmScheduler
import com.valutami.app.system.UrgentAlarmService
import com.valutami.app.system.ValutaMiDeepLinks

private data class UrgentAlertPayload(
    val eventId: String?,
    val careerId: String?,
    val title: String,
    val subject: String,
    val timeLabel: String,
    val notificationId: Int,
    val attempt: Int,
    val isSample: Boolean
)

/**
 * Lock-screen-safe Activity for urgent call-style study reminders.
 * Runs in an isolated task (taskAffinity="", excludeFromRecents="true") so it never bypasses
 * MainActivity's BiometricLockScreen.
 */
class UrgentAlertActivity : ComponentActivity() {
    private val alertState = mutableStateOf(
        UrgentAlertPayload(
            eventId = null,
            careerId = null,
            title = "Avviso importante",
            subject = "ValutaMi",
            timeLabel = "Adesso",
            notificationId = 0,
            attempt = 0,
            isSample = true
        )
    )

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        alertState.value = parsePayload(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        alertState.value = parsePayload(intent)

        setContent {
            val alert = alertState.value
            val pulse by rememberInfiniteTransition(label = "urgentPulse").animateFloat(
                initialValue = 0.94f,
                targetValue = 1.08f,
                animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                label = "pulseScale"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF312E81))
                        )
                    )
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.25f)
                    ) {
                        Text(
                            text = "AVVISO URGENTE • ${alert.timeLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(132.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(128.dp)
                                    .graphicsLayer { scaleX = pulse; scaleY = pulse }
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444).copy(alpha = 0.24f))
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(42.dp)
                                )
                            }
                        }
                        Text(
                            text = alert.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = alert.subject,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                dismissAlert(alert.notificationId)
                                finish()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFEF4444),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        ) {
                            Icon(Icons.Default.AlarmOff, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Spegni", fontWeight = FontWeight.Bold)
                        }

                        if (!alert.isSample && !alert.eventId.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    dismissAlert(alert.notificationId)
                                    ExactAlarmScheduler.scheduleSnooze(
                                        context = applicationContext,
                                        kind = AlarmKind.URGENT_CALL,
                                        entityId = alert.eventId,
                                        snoozeMinutes = 10,
                                        attempt = alert.attempt + 1,
                                        notificationId = alert.notificationId
                                    )
                                    finish()
                                },
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                Icon(Icons.Default.Snooze, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Posticipa 10 min", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                dismissAlert(alert.notificationId)
                                val mainIntent = Intent(this@UrgentAlertActivity, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(ValutaMiDeepLinks.EXTRA_NAV_TAB, 1)
                                    if (!alert.eventId.isNullOrBlank()) putExtra(ValutaMiDeepLinks.EXTRA_OPEN_EVENT_ID, alert.eventId)
                                    if (!alert.careerId.isNullOrBlank()) putExtra(ValutaMiDeepLinks.EXTRA_CAREER_ID, alert.careerId)
                                }
                                startActivity(mainIntent)
                                finish()
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.9f)),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Apri in ValutaMi")
                        }
                    }
                }
            }
        }
    }

    private fun parsePayload(source: Intent?): UrgentAlertPayload {
        val eventId = source?.getStringExtra(EXTRA_EVENT_ID)
        val isSample = source?.getBooleanExtra(EXTRA_IS_SAMPLE, eventId.isNullOrBlank()) ?: true
        return UrgentAlertPayload(
            eventId = eventId,
            careerId = source?.getStringExtra(EXTRA_CAREER_ID),
            title = source?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "Avviso importante" },
            subject = source?.getStringExtra(EXTRA_SUBJECT).orEmpty().ifBlank { "ValutaMi" },
            timeLabel = source?.getStringExtra(EXTRA_TIME_LABEL).orEmpty().ifBlank { "Adesso" },
            notificationId = source?.getIntExtra(EXTRA_NOTIFICATION_ID, 0) ?: 0,
            attempt = source?.getIntExtra(EXTRA_ATTEMPT, 0) ?: 0,
            isSample = isSample
        )
    }

    private fun dismissAlert(notificationId: Int) {
        UrgentAlarmService.dismiss(this, notificationId)
    }

    companion object {
        const val EXTRA_EVENT_ID = "urgent_event_id"
        const val EXTRA_CAREER_ID = "urgent_career_id"
        const val EXTRA_TITLE = "urgent_title"
        const val EXTRA_SUBJECT = "urgent_subject"
        const val EXTRA_TIME_LABEL = "urgent_time_label"
        const val EXTRA_NOTIFICATION_ID = "urgent_notification_id"
        const val EXTRA_ATTEMPT = "urgent_attempt"
        const val EXTRA_IS_SAMPLE = "urgent_is_sample"
    }
}
