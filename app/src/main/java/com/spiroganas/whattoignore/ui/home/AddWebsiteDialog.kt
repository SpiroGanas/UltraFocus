package com.spiroganas.whattoignore.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spiroganas.whattoignore.R
import com.spiroganas.whattoignore.core.DomainError
import com.spiroganas.whattoignore.core.DomainNormalizer
import com.spiroganas.whattoignore.core.NormalizedDomain

/** One text field with live validation and a preview of the normalised domain. */
@Composable
fun AddWebsiteDialog(
    error: AddWebsiteError?,
    onInputChanged: () -> Unit,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val normalized = DomainNormalizer.normalize(input)
    val liveError = (normalized as? NormalizedDomain.Invalid)?.error?.takeIf { input.isNotBlank() }
    val message =
        when {
            error is AddWebsiteError.AlreadyListed -> stringResource(R.string.add_website_already_listed, error.domain)
            error is AddWebsiteError.Invalid -> domainErrorText(error.error)
            liveError != null -> domainErrorText(liveError)
            else -> null
        }
    val submit = { if (normalized is NormalizedDomain.Valid) onSubmit(input) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_website_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        onInputChanged()
                    },
                    label = { Text(stringResource(R.string.add_website_label)) },
                    placeholder = { Text(stringResource(R.string.add_website_placeholder)) },
                    singleLine = true,
                    isError = message != null,
                    supportingText = if (message != null) ({ Text(message) }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                if (normalized is NormalizedDomain.Valid && message == null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.add_website_preview, normalized.domain),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = submit, enabled = normalized is NormalizedDomain.Valid) {
                Text(stringResource(R.string.add))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun domainErrorText(error: DomainError): String =
    stringResource(
        when (error) {
            DomainError.EMPTY -> R.string.domain_error_empty
            DomainError.INVALID_CHARACTERS -> R.string.domain_error_invalid_characters
            DomainError.SINGLE_LABEL -> R.string.domain_error_single_label
            DomainError.LABEL_TOO_LONG -> R.string.domain_error_label_too_long
            DomainError.TOO_LONG -> R.string.domain_error_too_long
            DomainError.IP_ADDRESS -> R.string.domain_error_ip_address
        },
    )
