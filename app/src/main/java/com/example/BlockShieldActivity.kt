package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.LockRepository
import com.example.data.MidnightClock
import com.example.ui.theme.AmberFlare
import com.example.ui.theme.CrimsonLock
import com.example.ui.theme.MidnightLockTheme
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import kotlinx.coroutines.delay

class BlockShieldActivity : ComponentActivity() {

    private var targetLabelState = mutableStateOf("Blocked App")
    private var isTamperState = mutableStateOf(false)
    private var tamperReasonState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readExtras(intent)

        val repo = LockRepository.getInstance(this)
        if (!repo.isCurrentlyLocked(this)) {
            finish()
            return
        }

        setContent {
            MidnightLockTheme {
                BackHandler {
                    navigateToHomeLauncher()
                }

                BlockShieldScreen(
                    targetLabel = targetLabelState.value,
                    isTamperAttempt = isTamperState.value,
                    tamperReason = tamperReasonState.value,
                    repository = repo,
                    onUnlocked = { finish() },
                    onReturnHome = { navigateToHomeLauncher() },
                    onOpenVault = {
                        val mainIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        startActivity(mainIntent)
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
    }

    private fun readExtras(intent: Intent?) {
        targetLabelState.value = intent?.getStringExtra(EXTRA_TARGET_LABEL) ?: "Selected App"
        isTamperState.value = intent?.getBooleanExtra(EXTRA_IS_TAMPER, false) ?: false
        tamperReasonState.value = intent?.getStringExtra(EXTRA_TAMPER_REASON)
    }

    private fun navigateToHomeLauncher() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    companion object {
        const val EXTRA_TARGET_LABEL = "extra_target_label"
        const val EXTRA_IS_TAMPER = "extra_is_tamper"
        const val EXTRA_TAMPER_REASON = "extra_tamper_reason"
    }
}

@Composable
private fun BlockShieldScreen(
    targetLabel: String,
    isTamperAttempt: Boolean,
    tamperReason: String?,
    repository: LockRepository,
    onUnlocked: () -> Unit,
    onReturnHome: () -> Unit,
    onOpenVault: () -> Unit
) {
    var remainingMs by remember { mutableLongStateOf(repository.getRemainingLockMillis()) }
    val unlockLabel = remember(repository.lockState.value.unlockMinutes) {
        MidnightClock.formatTimeOfDay(repository.lockState.value.unlockMinutes)
    }

    LaunchedEffect(Unit) {
        while (true) {
            val current = repository.getRemainingLockMillis()
            remainingMs = current
            if (current <= 0L) {
                onUnlocked()
                break
            }
            delay(1_000L)
        }
    }

    val accent = if (isTamperAttempt) CrimsonLock else AmberFlare

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_midnight_vault_hero_1796383304855),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.22f,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianVoid.copy(alpha = 0.72f),
                            ObsidianVoid.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = accent.copy(alpha = 0.16f),
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isTamperAttempt) Icons.Filled.GppMaybe else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = stringResource(
                    if (isTamperAttempt) R.string.block_shield_tamper_header else R.string.block_shield_header
                ),
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = tamperReason ?: targetLabel,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isTamperAttempt) {
                    stringResource(R.string.block_shield_tamper_msg, unlockLabel)
                } else {
                    stringResource(R.string.block_shield_app_msg, targetLabel, unlockLabel)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = ObsidianSurface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 20.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = MidnightClock.formatCountdown(remainingMs),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.countdown_label, unlockLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onReturnHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("shield_return_home_button"),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = ObsidianVoid
                )
            ) {
                Text(
                    text = stringResource(R.string.block_shield_return_home),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onOpenVault,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("shield_view_vault_button"),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, ObsidianBorder)
            ) {
                Text(
                    text = stringResource(R.string.block_shield_open_vault),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}
