package com.livesklad.callerid.presentation.screens.api

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.livesklad.callerid.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiSettingsScreen(
    onBack: () -> Unit,
    viewModel: ApiSettingsViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_livesklad_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Доступ к API",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Логин и пароль создаются в LiveSklad: Настройки → Доступ к API.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = state.login,
                        onValueChange = viewModel::onLoginChange,
                        label = { Text("Логин API") },
                        singleLine = true,
                        enabled = !state.isTesting && !state.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = state.password,
                        onValueChange = viewModel::onPasswordChange,
                        label = { Text("Пароль API") },
                        singleLine = true,
                        enabled = !state.isTesting && !state.isSaving,
                        visualTransformation = if (state.passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            TextButton(
                                onClick = viewModel::togglePasswordVisibility,
                                enabled = !state.isTesting && !state.isSaving
                            ) {
                                Text(if (state.passwordVisible) "Скрыть" else "Показать")
                            }
                        },
                        supportingText = {
                            Text(
                                if (state.hasSavedCredentials) {
                                    "Пароль сохранён. Оставьте поле пустым, чтобы использовать его."
                                } else {
                                    "Пароль хранится в Android Keystore и не попадает в логи."
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = viewModel::testConnection,
                            enabled = !state.isTesting && !state.isSaving,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                            }
                            Text(if (state.isTesting) "Проверка…" else "Проверить")
                        }

                        OutlinedButton(
                            onClick = viewModel::save,
                            enabled = !state.isTesting && !state.isSaving
                        ) {
                            Text(if (state.isSaving) "Сохранение…" else "Сохранить")
                        }
                    }

                    TextButton(
                        onClick = viewModel::deleteCredentials,
                        enabled = !state.isTesting && !state.isSaving
                    ) {
                        Text(
                            text = "Удалить сохранённый ключ",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            state.message?.let { message ->
                val color = when (state.messageType) {
                    ApiMessageType.SUCCESS -> MaterialTheme.colorScheme.secondary
                    ApiMessageType.ERROR -> MaterialTheme.colorScheme.error
                    ApiMessageType.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = message,
                    color = color,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
