package com.sumoward.eggtimer

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val store by lazy { TimerStore.get(this) }
    private var showNotificationWarning by mutableStateOf(false)
    private val notificationPromptResolved: Boolean
        get() = getPreferences(MODE_PRIVATE).getBoolean("asked", false)
    private val requestNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        getPreferences(MODE_PRIVATE).edit().putBoolean("asked", true).apply()
        refreshNotificationWarning()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TimerDurationOverride.read(intent)
        updateAlarmWindow()
        enableEdgeToEdge()
        setContent {
            val timer by store.timer.collectAsStateWithLifecycle()
            LaunchedEffect(timer?.ringing) { updateAlarmWindow() }
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkKitchenColors else lightKitchenColors) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    TimerScreen(
                        timer = timer,
                        showNotificationWarning = showNotificationWarning,
                        openNotificationSettings = ::openNotificationSettings,
                        openPrivacyPolicy = ::openPrivacyPolicy,
                        startCook = { TimerService.startCook(this, it) },
                        startIceBath = { TimerService.startIceBath(this) },
                        pause = { TimerService.pause(this) },
                        resume = { TimerService.resume(this) },
                        cancel = { TimerService.cancel(this) },
                        stopAlarm = { TimerService.stopAlarm(this) },
                        dismissCompletion = { TimerService.dismissCompletion(this) },
                    )
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null && !notificationPromptResolved) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        TimerDurationOverride.read(intent)
        updateAlarmWindow()
    }

    override fun onResume() {
        super.onResume()
        TimerService.restore(this)
        refreshNotificationWarning()
    }

    private fun refreshNotificationWarning() {
        showNotificationWarning = (Build.VERSION.SDK_INT < 33 || notificationPromptResolved) &&
            !getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    private fun updateAlarmWindow() {
        val showAlarm = intent.getBooleanExtra(EXTRA_SHOW_ALARM, false) && store.timer.value?.ringing == true
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(showAlarm)
            setTurnScreenOn(showAlarm)
        } else {
            val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            if (showAlarm) window.addFlags(flags) else window.clearFlags(flags)
        }
    }

    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        )
    }

    private fun openPrivacyPolicy() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://sumoward.github.io/egg-timer-site/privacy.html")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.privacy_browser_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        internal const val EXTRA_SHOW_ALARM = "show_alarm"
    }
}

private val lightKitchenColors = lightColorScheme(
    primary = Color(0xFF845000),
    onPrimary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDF9E),
    onSecondaryContainer = Color(0xFF322008),
    background = Color(0xFFFFF9ED),
    onBackground = Color(0xFF2D2117),
    surface = Color(0xFFFFFCF6),
    onSurface = Color(0xFF2D2117),
    surfaceVariant = Color(0xFFF5E9D7),
    onSurfaceVariant = Color(0xFF5E4B36),
    outline = Color(0xFF8A7359),
)

private val darkKitchenColors = darkColorScheme(
    primary = Color(0xFFFFCB77),
    onPrimary = Color(0xFF432700),
    secondaryContainer = Color(0xFF563818),
    onSecondaryContainer = Color(0xFFFFDDAF),
    background = Color(0xFF201911),
    onBackground = Color(0xFFF5E9D7),
    surface = Color(0xFF261E14),
    onSurface = Color(0xFFF5E9D7),
    surfaceVariant = Color(0xFF382A1D),
    onSurfaceVariant = Color(0xFFE0CBB2),
    outline = Color(0xFFAA937C),
)

@Composable
private fun TimerScreen(
    timer: Timer?,
    showNotificationWarning: Boolean,
    openNotificationSettings: () -> Unit,
    openPrivacyPolicy: () -> Unit,
    startCook: (Preset) -> Unit,
    startIceBath: () -> Unit,
    pause: () -> Unit,
    resume: () -> Unit,
    cancel: () -> Unit,
    stopAlarm: () -> Unit,
    dismissCompletion: () -> Unit,
) {
    var preset by rememberSaveable { mutableStateOf(timer?.preset ?: Preset.SOFT) }
    var showRecipes by rememberSaveable { mutableStateOf(false) }
    var recipePreset by rememberSaveable { mutableStateOf(preset) }
    val activePreset = timer?.preset ?: preset
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(painterResource(R.drawable.ic_launcher), null, Modifier.size(44.dp))
                Column {
                    Text(
                        stringResource(R.string.kicker),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.8.sp,
                    )
                    Text(
                        stringResource(R.string.app_name),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (timer == null) {
                PresetPicker(preset) { preset = it }
            }

            Countdown(timer, preset)
            when {
                timer == null -> {
                    Button(onClick = { startCook(preset) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.start_cooking))
                    }
                    Instruction(R.string.recipe_title, R.string.recipe)
                }
                timer.isActive -> {
                    Button(
                        onClick = if (timer.pausedMillis != null) resume else pause,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(if (timer.pausedMillis != null) R.string.resume_timer else R.string.pause_timer))
                    }
                    OutlinedButton(onClick = cancel, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.cancel_timer))
                    }
                    Instruction(
                        timer.title(),
                        timer.countdownInstructions(),
                    )
                }
                else -> {
                    Instruction(
                        timer.title(),
                        if (timer.phase == Phase.COOK) R.string.cook_done_instructions else R.string.cool_done_instructions,
                        live = true,
                    )
                    if (timer.ringing) {
                        Button(onClick = stopAlarm, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.stop_alarm))
                        }
                    }
                    if (timer.phase == Phase.COOK) {
                        OutlinedButton(onClick = startIceBath, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.start_ice_bath))
                        }
                        if (!timer.ringing) {
                            TextButton(onClick = dismissCompletion, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.skip_ice_bath))
                            }
                        }
                    } else if (!timer.ringing) {
                        Button(onClick = dismissCompletion, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.cook_another))
                        }
                    }
                }
            }
            TextButton(
                onClick = {
                    recipePreset = activePreset
                    showRecipes = true
                },
            ) {
                Text(stringResource(activePreset.recipeLinkLabel()))
            }
            if (showNotificationWarning) {
                Text(stringResource(R.string.notifications_disabled), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = openNotificationSettings) {
                    Text(stringResource(R.string.notification_settings))
                }
            }
            TextButton(onClick = openPrivacyPolicy) {
                Text(stringResource(R.string.privacy))
            }
        }
    }
    if (showRecipes) {
        RecipesDialog(
            selected = recipePreset,
            onSelect = { recipePreset = it },
            onDismiss = { showRecipes = false },
        )
    }
}

@Composable
private fun PresetPicker(preset: Preset, select: (Preset) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.choose_doneness), style = MaterialTheme.typography.titleMedium)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 300.dp || LocalDensity.current.fontScale >= 1.3f) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Preset.entries.forEach { choice ->
                        PresetChip(choice, preset == choice, { select(choice) }, Modifier.fillMaxWidth(), stacked = true)
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Preset.entries.forEach { choice ->
                        PresetChip(choice, preset == choice, { select(choice) }, Modifier.weight(1f), stacked = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(choice: Preset, selected: Boolean, onClick: () -> Unit, modifier: Modifier, stacked: Boolean) {
    FilterChip(
        modifier = modifier,
        selected = selected,
        onClick = onClick,
        label = {
            val name = stringResource(choice.label())
            val duration = stringResource(R.string.minutes, choice.seconds / 60)
            if (stacked) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, fontWeight = FontWeight.SemiBold)
                    Text(duration, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Column(Modifier.padding(vertical = 7.dp)) {
                    Text(name, fontWeight = FontWeight.SemiBold)
                    Text(duration, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
    )
}

@Composable
private fun Countdown(timer: Timer?, preset: Preset) {
    var now by remember(timer?.endAtElapsedMillis) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(timer?.endAtElapsedMillis) {
        now = SystemClock.elapsedRealtime()
        while (timer?.endAtElapsedMillis != null && timer.millisLeft(now) > 0) {
            val left = timer.millisLeft(now)
            delay((left % 1000L).takeIf { it > 0 } ?: 1000L)
            now = SystemClock.elapsedRealtime()
        }
    }
    val total = timer?.totalSeconds ?: preset.seconds
    val left = timer?.millisLeft(now) ?: total * 1000L
    val seconds = ((left + 999L) / 1000L).toInt()
    val time = stringResource(R.string.countdown_display, seconds / 60, seconds % 60)
    val spokenTime = stringResource(R.string.countdown_accessible, seconds / 60, seconds % 60)
    val label = stringResource(timer?.title() ?: R.string.ready_to_cook)
    val clockStyle = if (LocalDensity.current.fontScale >= 1.3f) {
        MaterialTheme.typography.headlineMedium
    } else {
        MaterialTheme.typography.displayMedium
    }
    Box(Modifier.size(216.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { (left / (total * 1000f)).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxSize(),
            strokeWidth = 10.dp,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(
                text = time,
                modifier = Modifier.clearAndSetSemantics { contentDescription = spokenTime },
                style = clockStyle,
                maxLines = 1,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Instruction(title: Int, text: Int, live: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth().semantics {
            if (live) liveRegion = LiveRegionMode.Polite
        },
        colors = CardDefaults.cardColors(
            containerColor = if (live) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun RecipesDialog(
    selected: Preset,
    onSelect: (Preset) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 480.dp)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.recipes_title),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.recipes_close))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Preset.entries.forEach { choice ->
                        FilterChip(
                            modifier = Modifier.weight(1f),
                            selected = selected == choice,
                            onClick = { onSelect(choice) },
                            label = {
                                Text(
                                    stringResource(choice.label()),
                                    maxLines = 1,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            },
                        )
                    }
                }
                val listScroll = rememberScrollState()
                LaunchedEffect(selected) { listScroll.scrollTo(0) }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(listScroll),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    recipesFor(selected).forEach { recipe ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (recipe.featured) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (recipe.featured) {
                                    Text(
                                        stringResource(R.string.recipes_start_here),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    recipe.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(recipe.summary, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    stringResource(R.string.recipes_need, recipe.ingredients),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    stringResource(R.string.recipes_make_it, recipe.steps),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Preset.label(): Int = when (this) {
    Preset.SOFT -> R.string.soft
    Preset.MEDIUM -> R.string.medium
    Preset.HARD -> R.string.hard
}

private fun Preset.recipeLinkLabel(): Int = when (this) {
    Preset.SOFT -> R.string.recipes_link_soft
    Preset.MEDIUM -> R.string.recipes_link_medium
    Preset.HARD -> R.string.recipes_link_hard
}

internal fun Timer.title(): Int = when {
    pausedMillis != null -> R.string.timer_paused
    phase == Phase.COOK -> if (isActive) R.string.cooking else R.string.cook_done
    else -> if (isActive) R.string.cooling else R.string.cool_done
}

internal fun Timer.countdownInstructions(): Int = when (phase) {
    Phase.COOK -> if (pausedMillis != null) R.string.paused_cooking else R.string.cooking_instructions
    Phase.ICE_BATH -> if (pausedMillis != null) R.string.paused_cooling else R.string.cooling_instructions
}
