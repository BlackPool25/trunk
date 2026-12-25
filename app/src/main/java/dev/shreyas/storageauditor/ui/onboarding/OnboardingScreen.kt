package dev.shreyas.storageauditor.ui.onboarding

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.permissions.AllFilesAccess

@Composable
fun OnboardingScreen(onGranted: () -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (AllFilesAccess.isGranted(context)) onGranted()
    }

    LifecycleResumeEffect(Unit) {
        if (AllFilesAccess.isGranted(context)) onGranted()
        onPauseOrDispose { }
    }

    fun launchSettings(intent: android.content.Intent) {
        try {
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                launcher.launch(AllFilesAccess.appDetailsIntent(context))
            } catch (_: ActivityNotFoundException) {
                // No settings handler on this device; the grant button stays available.
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(scheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_folder),
                contentDescription = null,
                tint = scheme.onPrimaryContainer,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text("Trunk", style = typography.headlineMedium, color = scheme.onBackground)
        Spacer(Modifier.height(4.dp))
        Text("Storage, accounted for.", style = typography.titleMedium, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Text(
            "See what is really using your phone’s storage, and keep what matters.",
            style = typography.bodyLarge,
            color = scheme.onBackground,
        )
        Spacer(Modifier.height(24.dp))
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("One permission", style = typography.titleMedium, color = scheme.onSurface)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Trunk needs All Files Access to read file names, sizes and dates on shared storage. " +
                        "It does not open your files during a scan and has no internet permission.",
                    style = typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { launchSettings(AllFilesAccess.manageAllFilesIntent(context)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
        ) {
            Text("Grant All Files Access", style = typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { launchSettings(AllFilesAccess.appDetailsIntent(context)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                "Can’t find the toggle? Open App Info",
                style = typography.labelMedium,
                color = scheme.primary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}
