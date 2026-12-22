package com.impostor.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.impostor.domain.online.OnlineSessionRepository
import impostor.composeapp.generated.resources.*
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.stringResource

private enum class PrivacyStep { INFO, CONFIRM, DELETING, DELETED, FAILED }

@Composable
internal fun OnlinePrivacyDialog(
    service: OnlineSessionRepository,
    consent: Boolean,
    onConsent: (Boolean) -> Unit,
    onDeleted: () -> Unit,
    onDismiss: () -> Unit,
) {
    var step by remember { mutableStateOf(PrivacyStep.INFO) }
    val uri = LocalUriHandler.current
    LaunchedEffect(step) {
        if (step != PrivacyStep.DELETING) return@LaunchedEffect
        val deleted = try {
            service.deleteAccount()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            false
        }
        if (deleted) onDeleted()
        step = if (deleted) PrivacyStep.DELETED else PrivacyStep.FAILED
    }
    Dialog(onDismissRequest = { if (step != PrivacyStep.DELETING) onDismiss() }) {
        Column(
            Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.online_privacy_title), color = Cyan, fontSize = 19.sp,
                textAlign = TextAlign.Center)
            when (step) {
                PrivacyStep.INFO -> {
                    Text(stringResource(Res.string.online_privacy_body), color = Frost, fontSize = 15.sp)
                    TextButton(onClick = { uri.openUri(PrivacyPolicyUrl) }) {
                        Text(stringResource(Res.string.privacy_policy), color = Cyan)
                    }
                    if (!consent) {
                        TextButton(onClick = { onConsent(true); onDismiss() }) {
                            Text(stringResource(Res.string.online_privacy_accept), color = Cyan)
                        }
                    } else {
                        TextButton(onClick = { onConsent(false); onDismiss() }) {
                            Text(stringResource(Res.string.online_privacy_withdraw), color = Frost)
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(if (consent) Res.string.close else Res.string.online_privacy_decline), color = Frost)
                    }
                    TextButton(onClick = { step = PrivacyStep.CONFIRM }) {
                        Text(stringResource(Res.string.online_delete_account), color = Color(0xFFFFA5B3))
                    }
                }
                PrivacyStep.CONFIRM -> {
                    Text(stringResource(Res.string.online_delete_warning), color = Frost)
                    TextButton(onClick = { step = PrivacyStep.INFO }) {
                        Text(stringResource(Res.string.black_friday_cancel), color = Cyan)
                    }
                    TextButton(onClick = {
                        // Block ranking loads before deletion, including on subsequent launches.
                        onConsent(false)
                        step = PrivacyStep.DELETING
                    }) {
                        Text(stringResource(Res.string.online_delete_account), color = Color(0xFFFFA5B3))
                    }
                }
                PrivacyStep.DELETING -> CircularProgressIndicator(color = Cyan)
                PrivacyStep.DELETED, PrivacyStep.FAILED -> {
                    Text(stringResource(if (step == PrivacyStep.DELETED) Res.string.online_deleted
                        else Res.string.online_delete_failed), color = Frost)
                    TextButton(onClick = onDismiss) { Text(stringResource(Res.string.close), color = Cyan) }
                }
            }
        }
    }
}
