package io.github.herotux.shwen.ui

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.herotux.shwen.security.BiometricEnrollmentInvalidatedException
import io.github.herotux.shwen.security.BiometricVaultKeyStore
import io.github.herotux.shwen.security.VaultAuthenticationException
import io.github.herotux.shwen.security.VaultKeyManager
import io.github.herotux.shwen.security.VaultSession

@Composable
fun VaultGateScreen() {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val keyManager = remember(context) { VaultKeyManager(context.applicationContext) }
    val biometricStore = remember(context) { BiometricVaultKeyStore(context.applicationContext) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var initialized by remember { mutableStateOf(keyManager.isVaultInitialized()) }
    var session by remember { mutableStateOf<VaultSession?>(null) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var biometricAvailable by remember { mutableStateOf(false) }
    var biometricEnrolled by remember { mutableStateOf(biometricStore.isEnrolled()) }

    LaunchedEffect(Unit) {
        biometricAvailable = BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                session?.close()
                session = null
                password = ""
                confirmation = ""
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "SHWEN",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
        Text("جای امن چیزهای مهم", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(28.dp))

        if (session != null) {
            VaultHomeScreen(session = checkNotNull(session)) {
                session?.close()
                session = null
            }
        } else if (false) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("گاوصندوق باز است", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text("کلید گاوصندوق فقط تا زمان قفل‌شدن در حافظهٔ برنامه نگهداری می‌شود.")
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = {
                        session?.close()
                        session = null
                    }, modifier = Modifier.fillMaxWidth()) { Text("قفل‌کردن گاوصندوق") }
                    if (!biometricEnrolled && biometricAvailable && activity != null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                error = null
                                try {
                                    val cipher = biometricStore.prepareEnrollment()
                                    val prompt = BiometricPrompt(
                                        activity,
                                        ContextCompat.getMainExecutor(context),
                                        object : BiometricPrompt.AuthenticationCallback() {
                                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                                val authenticatedCipher = result.cryptoObject?.cipher
                                                if (authenticatedCipher == null) {
                                                    error = "تأیید زیست‌سنجی انجام شد اما کلید امن در دسترس نبود."
                                                    return
                                                }
                                                try {
                                                    session?.useKey { key ->
                                                        biometricStore.completeEnrollment(authenticatedCipher, key)
                                                    }
                                                    biometricEnrolled = biometricStore.isEnrolled()
                                                    error = "ورود زیست‌سنجی فعال شد."
                                                } catch (failure: Exception) {
                                                    biometricStore.clearEnrollment()
                                                    error = "فعال‌سازی ورود زیست‌سنجی انجام نشد."
                                                }
                                            }
                                            override fun onAuthenticationError(code: Int, message: CharSequence) {
                                                biometricStore.clearEnrollment()
                                                error = "ورود زیست‌سنجی فعال نشد؛ می‌توانید از رمز اصلی استفاده کنید."
                                            }
                                        }
                                    )
                                    prompt.authenticate(
                                        BiometricPrompt.PromptInfo.Builder()
                                            .setTitle("فعال‌سازی ورود زیست‌سنجی")
                                            .setSubtitle("برای فعال‌سازی، هویت خود را تأیید کنید")
                                            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                                            .setNegativeButtonText("انصراف")
                                            .build(),
                                        BiometricPrompt.CryptoObject(cipher)
                                    )
                                } catch (failure: Exception) {
                                    biometricStore.clearEnrollment()
                                    error = "این دستگاه امکان فعال‌سازی امن زیست‌سنجی را فراهم نکرد."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("فعال‌سازی ورود با اثر انگشت") }
                    } else if (biometricEnrolled) {
                        Text("ورود زیست‌سنجی روی این دستگاه ثبت شده است.")
                    }
                }
            }
        } else {
            Text(
                if (initialized) "ورود به گاوصندوق" else "ساخت گاوصندوق شخصی",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (initialized) "رمز اصلی را وارد کنید تا به مدارک خود دسترسی داشته باشید."
                else "یک رمز اصلی قوی بسازید. این رمز برای بازیابی گاوصندوق ضروری است و در برنامه ذخیره نمی‌شود."
            )
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; error = null },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("رمز اصلی") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )
            if (!initialized) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("تکرار رمز اصلی") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "رمز باید دست‌کم ۱۰ نویسه داشته باشد. از عبارت طولانی و غیرقابل‌حدس استفاده کنید.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(20.dp))
            Button(
                enabled = !busy && password.isNotEmpty(),
                onClick = {
                    busy = true
                    error = null
                    try {
                        if (!initialized && password != confirmation) {
                            error = "تکرار رمز با رمز اصلی یکسان نیست."
                        } else {
                            val opened = if (initialized) {
                                keyManager.unlock(password.toCharArray())
                            } else {
                                keyManager.createVault(password.toCharArray())
                            }
                            session = opened
                            initialized = true
                            password = ""
                            confirmation = ""
                        }
                    } catch (_: VaultAuthenticationException) {
                        error = "رمز اصلی نادرست است یا اطلاعات گاوصندوق آسیب دیده است."
                    } catch (failure: IllegalArgumentException) {
                        error = if (failure.message?.contains("10") == true) {
                            "رمز اصلی باید دست‌کم ۱۰ نویسه داشته باشد."
                        } else "رمز واردشده معتبر نیست."
                    } catch (failure: Exception) {
                        error = "عملیات انجام نشد. دوباره تلاش کنید."
                    } finally {
                        busy = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (initialized) "بازکردن گاوصندوق" else "ساخت گاوصندوق") }

            if (initialized && biometricEnrolled && biometricAvailable && activity != null) {
                TextButton(
                    onClick = {
                        error = null
                        var request: io.github.herotux.shwen.security.BiometricUnlockRequest? = null
                        try {
                            val unlockRequest = biometricStore.prepareUnlock()
                            request = unlockRequest
                            val prompt = BiometricPrompt(
                                activity,
                                ContextCompat.getMainExecutor(context),
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                        try {
                                            session = unlockRequest.complete()
                                            error = null
                                        } catch (failure: Exception) {
                                            biometricStore.clearEnrollment()
                                            biometricEnrolled = false
                                            error = "ورود زیست‌سنجی معتبر نبود؛ با رمز اصلی وارد شوید."
                                        }
                                    }
                                    override fun onAuthenticationError(code: Int, message: CharSequence) {
                                        request?.close()
                                        error = "ورود با زیست‌سنجی انجام نشد؛ از رمز اصلی استفاده کنید."
                                    }
                                }
                            )
                            prompt.authenticate(
                                BiometricPrompt.PromptInfo.Builder()
                                    .setTitle("بازکردن گاوصندوق")
                                    .setSubtitle("هویت خود را تأیید کنید")
                                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                                    .setNegativeButtonText("استفاده از رمز اصلی")
                                    .build(),
                                BiometricPrompt.CryptoObject(unlockRequest.cipher)
                            )
                        } catch (failure: BiometricEnrollmentInvalidatedException) {
                            biometricStore.clearEnrollment()
                            biometricEnrolled = false
                            error = "اطلاعات زیست‌سنجی دستگاه تغییر کرده است؛ با رمز اصلی وارد شوید."
                        } catch (failure: Exception) {
                            error = "ورود زیست‌سنجی در دسترس نیست؛ با رمز اصلی وارد شوید."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("ورود با اثر انگشت") }
            }
        }
        if (error != null && session != null) {
            Spacer(Modifier.height(12.dp))
            Text(error!!, color = MaterialTheme.colorScheme.secondary)
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "شوون آفلاین است. رمز اصلی را فراموش نکنید؛ ورود زیست‌سنجی جایگزین رمز بازیابی نیست.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Start,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}
