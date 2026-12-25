package io.github.herotux.shwen.ui

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.font.FontWeight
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
    val onboardingPreferences = remember(context) { context.getSharedPreferences("shwen_onboarding", Context.MODE_PRIVATE) }
    var welcomeCompleted by remember { mutableStateOf(onboardingPreferences.getBoolean("welcome_completed", false)) }
    var session by remember { mutableStateOf<VaultSession?>(null) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var biometricAvailable by remember { mutableStateOf(false) }
    var biometricEnrolled by remember { mutableStateOf(biometricStore.isEnrolled()) }
    var autoBiometricAttempted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        biometricAvailable = BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    LaunchedEffect(initialized, biometricEnrolled, biometricAvailable, session, activity) {
        if (session != null) {
            autoBiometricAttempted = false
            return@LaunchedEffect
        }
        if (!initialized || !biometricEnrolled || !biometricAvailable || activity == null || autoBiometricAttempted) {
            return@LaunchedEffect
        }
        autoBiometricAttempted = true
        var unlockRequest: io.github.herotux.shwen.security.BiometricUnlockRequest? = null
        try {
            val request = biometricStore.prepareUnlock()
            unlockRequest = request
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(context),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        try {
                            session = request.complete()
                            error = null
                        } catch (_: Exception) {
                            biometricStore.clearEnrollment()
                            biometricEnrolled = false
                            error = "ورود زیست‌سنجی معتبر نبود؛ با رمز اصلی وارد شوید."
                        }
                    }

                    override fun onAuthenticationError(code: Int, message: CharSequence) {
                        unlockRequest?.close()
                        error = "ورود با اثر انگشت انجام نشد؛ می‌توانید رمز اصلی را وارد کنید."
                    }
                }
            )
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle("بازکردن گاوصندوق")
                    .setSubtitle("برای ورود، اثر انگشت خود را تأیید کنید")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                    .setNegativeButtonText("استفاده از رمز اصلی")
                    .build(),
                BiometricPrompt.CryptoObject(request.cipher)
            )
        } catch (_: BiometricEnrollmentInvalidatedException) {
            unlockRequest?.close()
            biometricStore.clearEnrollment()
            biometricEnrolled = false
            error = "اطلاعات زیست‌سنجی دستگاه تغییر کرده است؛ با رمز اصلی وارد شوید."
        } catch (_: Exception) {
            unlockRequest?.close()
            error = "ورود با اثر انگشت در دسترس نیست؛ با رمز اصلی وارد شوید."
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                password = ""
                confirmation = ""
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The gate scrolls while locked. Once unlocked, VaultHomeScreen owns the
    // scrolling container; keeping this parent scrollable would nest two
    // vertical scrollables and measure the inner one with infinite height.
    CompositionLocalProvider(LocalContentColor provides if (session == null) Color.White else MaterialTheme.colorScheme.onBackground) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(
                if (session == null) {
                    Modifier.verticalScroll(rememberScrollState()).padding(24.dp)
                } else {
                    Modifier
                }
            ),
        verticalArrangement = if (session == null) Arrangement.Center else Arrangement.Top
    ) {
        if (session == null && (initialized || welcomeCompleted)) {
            Text(
                text = "SHWEN",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Text("جای امن چیزهای مهم", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(28.dp))
        }

        if (session == null && !initialized && !welcomeCompleted) {
            WelcomeScreen(onStart = {
                onboardingPreferences.edit().putBoolean("welcome_completed", true).apply()
                welcomeCompleted = true
            })
        } else if (session != null) {
            VaultHomeScreen(session = checkNotNull(session)) {
                session = null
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = Color.White, unfocusedLabelColor = Color.LightGray, focusedBorderColor = Color.White, unfocusedBorderColor = Color.LightGray, cursorColor = Color.White)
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
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = Color.White, unfocusedLabelColor = Color.LightGray, focusedBorderColor = Color.White, unfocusedBorderColor = Color.LightGray, cursorColor = Color.White)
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
                    } catch (_: Exception) {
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
                                        } catch (_: Exception) {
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
                        } catch (_: BiometricEnrollmentInvalidatedException) {
                            biometricStore.clearEnrollment()
                            biometricEnrolled = false
                            error = "اطلاعات زیست‌سنجی دستگاه تغییر کرده است؛ با رمز اصلی وارد شوید."
                        } catch (_: Exception) {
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
        if (session == null && (initialized || welcomeCompleted)) {
            Spacer(Modifier.height(24.dp))
            Text(
                "شوون آفلاین است. رمز اصلی را فراموش نکنید؛ ورود زیست‌سنجی جایگزین رمز بازیابی نیست.",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Start,
                color = Color.LightGray
            )
        }
    }
    }
}


@Composable
private fun WelcomeScreen(onStart: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .width(76.dp)
                .height(76.dp)
                .background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.RoundedCornerShape(24.dp)),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            Text("ش", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Text("به شوون خوش آمدید", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "جای امن چیزهای مهم",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        Text(
            "مدارک مهم خود و خانواده‌تان را در یک گاوصندوق شخصی، امن و منظم نگه دارید.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        WelcomeFeature(
            marker = "۱",
            title = "همه مدارک، یک‌جا",
            description = "مدارک هویتی، اسناد و فایل‌های مهم را برای خود و اعضای خانواده مرتب کنید."
        )
        Spacer(Modifier.height(12.dp))
        WelcomeFeature(
            marker = "۲",
            title = "حریم خصوصی در اولویت",
            description = "اطلاعات و فایل‌ها در فضای خصوصی برنامه و به‌صورت رمزگذاری‌شده نگهداری می‌شوند."
        )
        Spacer(Modifier.height(12.dp))
        WelcomeFeature(
            marker = "۳",
            title = "همراه شما، حتی بدون اینترنت",
            description = "شوون برای نگهداری مدارک به حساب کاربری یا اتصال اینترنت نیاز ندارد."
        )
        Spacer(Modifier.height(24.dp))
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "یک نکته مهم: رمز اصلی را در جای امنی نگه دارید. بدون آن امکان بازکردن گاوصندوق وجود ندارد.",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start
            )
        }
        Spacer(Modifier.height(28.dp))
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text("آشنایی تمام شد؛ شروع کنیم")
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "در قدم بعد، گاوصندوق شخصی خود را می‌سازید.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun WelcomeFeature(marker: String, title: String, description: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = androidx.compose.ui.Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(34.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                Text(marker, color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
