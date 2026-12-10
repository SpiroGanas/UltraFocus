package com.spiroganas.whattoignore.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.spiroganas.whattoignore.R

enum class OnboardingStep {
    HOW_IT_WORKS,
    ACCESSIBILITY,
    NOTIFICATIONS,
}

/** Callbacks of [OnboardingScreen]. */
data class OnboardingActions(
    val onContinue: () -> Unit = {},
    val onAgree: () -> Unit = {},
    val onNotNow: () -> Unit = {},
    val onAllowNotifications: () -> Unit = {},
    val onFinish: () -> Unit = {},
)

/**
 * First-run flow (project plan, section 3.5): how it works, the accessibility
 * disclosure with explicit consent, and the optional notification permission.
 */
@Composable
fun OnboardingScreen(
    step: OnboardingStep,
    serviceEnabled: Boolean,
    notificationsAllowed: Boolean,
    /** Set after the user agreed once, so the "greyed out switch" help can be shown. */
    agreed: Boolean,
    actions: OnboardingActions,
) {
    Scaffold { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (step) {
                OnboardingStep.HOW_IT_WORKS -> {
                    HowItWorks(actions.onContinue)
                }

                OnboardingStep.ACCESSIBILITY -> {
                    if (serviceEnabled) {
                        Heading(stringResource(R.string.disclosure_title))
                        Body(stringResource(R.string.onboarding_service_on))
                        PrimaryButton(stringResource(R.string.onboarding_continue), actions.onContinue)
                    } else {
                        AccessibilityDisclosure(agreed, actions.onAgree, actions.onNotNow)
                    }
                }

                OnboardingStep.NOTIFICATIONS -> {
                    Heading(stringResource(R.string.onboarding_notifications_title))
                    Body(stringResource(R.string.onboarding_notifications_text))
                    if (notificationsAllowed) {
                        Body(stringResource(R.string.notifications_allowed))
                        PrimaryButton(stringResource(R.string.onboarding_finish), actions.onFinish)
                    } else {
                        PrimaryButton(
                            stringResource(R.string.onboarding_allow_notifications),
                            actions.onAllowNotifications,
                        )
                        SecondaryButton(stringResource(R.string.onboarding_skip), actions.onFinish)
                    }
                }
            }
        }
    }
}

@Composable
private fun HowItWorks(onContinue: () -> Unit) {
    Heading(stringResource(R.string.onboarding_welcome_title))
    Body(stringResource(R.string.onboarding_welcome_blocks))
    Body(stringResource(R.string.onboarding_welcome_delay))
    Body(stringResource(R.string.onboarding_welcome_honor))
    Body(stringResource(R.string.onboarding_welcome_webview))
    PrimaryButton(stringResource(R.string.onboarding_continue), onContinue)
}

/**
 * The prominent disclosure Google Play requires before the accessibility
 * service is turned on. Also shown on its own from the home banner and Settings.
 */
@Composable
fun AccessibilityDisclosure(
    agreed: Boolean,
    onAgree: () -> Unit,
    onNotNow: () -> Unit,
) {
    Heading(stringResource(R.string.disclosure_title))
    Body(stringResource(R.string.disclosure_intro))
    Body(stringResource(R.string.disclosure_what))
    Body(stringResource(R.string.disclosure_why))
    Body(stringResource(R.string.disclosure_privacy))
    if (agreed) {
        Text(
            text = stringResource(R.string.disclosure_restricted_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    PrimaryButton(stringResource(R.string.disclosure_agree), onAgree)
    SecondaryButton(stringResource(R.string.disclosure_not_now), onNotNow)
}

/** The disclosure as a screen of its own, for turning the service on after onboarding. */
@Composable
fun AccessibilityDisclosureScreen(
    agreed: Boolean,
    onAgree: () -> Unit,
    onNotNow: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AccessibilityDisclosure(agreed, onAgree, onNotNow)
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text = text, style = MaterialTheme.typography.headlineSmall)
}

@Composable
private fun Body(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
) {
    Spacer(Modifier.height(8.dp))
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(text) }
}

@Composable
private fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(text) }
}
