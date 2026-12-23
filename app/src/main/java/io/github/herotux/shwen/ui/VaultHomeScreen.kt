package io.github.herotux.shwen.ui

import android.net.Uri
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.herotux.shwen.data.attachment.EncryptedAttachmentStore
import io.github.herotux.shwen.data.database.VaultDatabaseHandle
import io.github.herotux.shwen.data.database.entity.DocumentEntity
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import io.github.herotux.shwen.data.database.entity.DocumentTypeEntity
import io.github.herotux.shwen.data.database.entity.PersonEntity
import io.github.herotux.shwen.security.VaultSession
import io.github.herotux.shwen.security.BiometricVaultKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun VaultHomeScreen(session: VaultSession, onLock: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var database by remember { mutableStateOf<VaultDatabaseHandle?>(null) }
    val currentDatabase by rememberUpdatedState(database)
    var attachmentPickerActive by remember { mutableStateOf(false) }
    val currentAttachmentPickerActive by rememberUpdatedState(attachmentPickerActive)
    var people by remember { mutableStateOf(emptyList<PersonEntity>()) }
    var documents by remember { mutableStateOf(emptyList<DocumentEntity>()) }
    var files by remember { mutableStateOf(emptyList<DocumentFileEntity>()) }
    var personName by remember { mutableStateOf("") }
    var documentTitle by remember { mutableStateOf("") }
    var documentNumber by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("در حال آماده‌سازی گاوصندوق…") }
    val onboardingPreferences = remember(context) { context.getSharedPreferences("shwen_onboarding", android.content.Context.MODE_PRIVATE) }
    var tourCompleted by remember { mutableStateOf(onboardingPreferences.getBoolean("dashboard_tour_completed", false)) }
    var tourStep by remember { mutableStateOf<Int?>(null) }
    val tourTargets = remember { mutableStateMapOf<String, Rect>() }
    val tourRequesters = remember {
        mapOf(
            "dashboard" to BringIntoViewRequester(),
            "summary" to BringIntoViewRequester(),
            "family" to BringIntoViewRequester(),
            "add-document" to BringIntoViewRequester(),
            "documents" to BringIntoViewRequester()
        )
    }
    var biometricAvailable by remember { mutableStateOf(false) }
    var biometricEnrolled by remember { mutableStateOf(false) }
    val biometricStore = remember(context) { BiometricVaultKeyStore(context.applicationContext) }
    val activity = context as? FragmentActivity
    var pendingDocumentId by remember { mutableStateOf<String?>(null) }
    val attachmentStore = remember(context) {
        EncryptedAttachmentStore(
            encryptedDirectory = java.io.File(context.noBackupFilesDir, "attachments"),
            temporaryDirectory = java.io.File(context.cacheDir, "attachment-previews")
        )
    }

    LaunchedEffect(Unit) {
        biometricAvailable = BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        ) == BiometricManager.BIOMETRIC_SUCCESS
        biometricEnrolled = biometricStore.isEnrolled()
    }

    LaunchedEffect(session) {
        try {
            val opened = withContext(Dispatchers.IO) {
                attachmentStore.cleanupTemporaryFiles()
                VaultDatabaseHandle.open(context.applicationContext, session)
            }
            database = opened
            withContext(Dispatchers.IO) {
                if (opened.documentTypes.findById("builtin-other") == null) {
                    val now = System.currentTimeMillis()
                    opened.documentTypes.insert(
                        DocumentTypeEntity("builtin-other", "other", "سایر مدارک", "general", true, now, now)
                    )
                }
            }
            status = "گاوصندوق آماده است. برای آزمایش از اطلاعات ساختگی استفاده کن."
        } catch (_: Exception) {
            status = "بازکردن فضای مدارک انجام نشد. گاوصندوق را قفل و دوباره باز کن."
        }
    }

    LaunchedEffect(tourStep) {
        val activeStep = tourStep ?: return@LaunchedEffect
        kotlinx.coroutines.delay(100)
        tourRequesters[GuidedTourSteps[activeStep].targetKey]?.bringIntoView()
    }

    LaunchedEffect(database) {
        val db = database ?: return@LaunchedEffect
        launch { db.people.observeActive().collect { people = it } }
        launch { db.documents.observeActive().collect { documents = it } }
        launch { db.documentFiles.observeAll().collect { files = it } }
        if (!tourCompleted) {
            kotlinx.coroutines.delay(650)
            tourStep = 0
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !currentAttachmentPickerActive) {
                if (currentDatabase != null) currentDatabase?.close() else session.close()
                database = null
                onLock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentDatabase?.close()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        // Returning from the system document picker is not a vault-background lock.
        attachmentPickerActive = false
        val documentId = pendingDocumentId
        pendingDocumentId = null
        if (uri != null && documentId != null) {
            val db = database
            if (db != null) scope.launch {
                var newId: String? = null
                try {
                    withContext(Dispatchers.IO) {
                        val id = UUID.randomUUID().toString().replace("-", "")
                        newId = id
                        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open selected file")
                        val encrypted = input.use { attachmentStore.encrypt(session, id, it) }
                        val name = uri.lastPathSegment?.substringAfterLast('/')?.take(120)?.takeIf { it.isNotBlank() } ?: "پیوست"
                        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                        try {
                            db.documentFiles.insert(
                                DocumentFileEntity(id, documentId, id, name, mime, (encrypted.length() - 37L).coerceAtLeast(0L), System.currentTimeMillis())
                            )
                        } catch (failure: Exception) {
                            attachmentStore.delete(id)
                            throw failure
                        }
                    }
                    status = "پیوست با موفقیت رمزگذاری و ذخیره شد."
                } catch (_: Exception) {
                    newId?.let { withContext(Dispatchers.IO) { attachmentStore.delete(it) } }
                    status = "ذخیرهٔ پیوست انجام نشد. فایل دیگری را امتحان کن."
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().bringIntoViewRequester(tourRequesters.getValue("dashboard")).onGloballyPositioned { tourTargets["dashboard"] = it.boundsInRoot() },
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("SHWEN", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                Text("جای امن چیزهای مهم")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { tourStep = 0 }) { Text("راهنما") }
            OutlinedButton(onClick = {
                val activeDatabase = database
                if (activeDatabase != null) activeDatabase.close() else session.close()
                database = null
                onLock()
            }) { Text("قفل گاوصندوق") }
            }
        }
        Card(modifier = Modifier.bringIntoViewRequester(tourRequesters.getValue("summary")).onGloballyPositioned { tourTargets["summary"] = it.boundsInRoot() }) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                SummaryValue("اعضای خانواده", people.size.toString())
                SummaryValue("مدارک", documents.size.toString())
                SummaryValue("پیوست‌ها", files.size.toString())
            }
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        if (!biometricEnrolled && biometricAvailable && activity != null) {
            OutlinedButton(
                onClick = {
                    try {
                        val cipher = biometricStore.prepareEnrollment()
                        val prompt = BiometricPrompt(
                            activity,
                            ContextCompat.getMainExecutor(context),
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    val authenticatedCipher = result.cryptoObject?.cipher
                                    if (authenticatedCipher == null) {
                                        status = "تأیید زیست‌سنجی ناموفق بود؛ از رمز اصلی استفاده کن."
                                        biometricStore.clearEnrollment()
                                        return
                                    }
                                    try {
                                        session.useKey { key -> biometricStore.completeEnrollment(authenticatedCipher, key) }
                                        biometricEnrolled = biometricStore.isEnrolled()
                                        status = "ورود با اثر انگشت فعال شد."
                                    } catch (_: Exception) {
                                        biometricStore.clearEnrollment()
                                        status = "فعال‌سازی اثر انگشت انجام نشد."
                                    }
                                }

                                override fun onAuthenticationError(code: Int, message: CharSequence) {
                                    biometricStore.clearEnrollment()
                                    status = "ورود زیست‌سنجی فعال نشد؛ رمز اصلی همچنان در دسترس است."
                                }
                            }
                        )
                        prompt.authenticate(
                            BiometricPrompt.PromptInfo.Builder()
                                .setTitle("فعال‌سازی ورود زیست‌سنجی")
                                .setSubtitle("برای فعال‌سازی، هویت خود را تأیید کن")
                                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                                .setNegativeButtonText("انصراف")
                                .build(),
                            BiometricPrompt.CryptoObject(cipher)
                        )
                    } catch (_: Exception) {
                        biometricStore.clearEnrollment()
                        status = "این دستگاه امکان فعال‌سازی امن زیست‌سنجی را فراهم نکرد."
                    }
                }
            ) { Text("فعال‌سازی ورود با اثر انگشت") }
        } else if (biometricEnrolled) {
            Text("ورود با اثر انگشت روی این دستگاه فعال است.", style = MaterialTheme.typography.bodySmall)
        }

        Card(modifier = Modifier.bringIntoViewRequester(tourRequesters.getValue("family")).onGloballyPositioned { tourTargets["family"] = it.boundsInRoot() }) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("افزودن عضو خانواده", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(personName, { personName = it }, Modifier.fillMaxWidth(), label = { Text("نام و نام خانوادگی") }, singleLine = true)
                Button(
                    enabled = database != null && personName.isNotBlank(),
                    onClick = {
                        val name = personName.trim()
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    val now = System.currentTimeMillis()
                                    database?.people?.insert(PersonEntity(UUID.randomUUID().toString(), name, null, now, now))
                                }
                                personName = ""
                                status = "عضو خانواده ثبت شد."
                            } catch (_: Exception) { status = "ثبت عضو خانواده انجام نشد." }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("ثبت عضو") }
            }
        }

        Card(modifier = Modifier.bringIntoViewRequester(tourRequesters.getValue("add-document")).onGloballyPositioned { tourTargets["add-document"] = it.boundsInRoot() }) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ثبت مدرک", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(documentTitle, { documentTitle = it }, Modifier.fillMaxWidth(), label = { Text("عنوان مدرک") }, singleLine = true)
                OutlinedTextField(documentNumber, { documentNumber = it }, Modifier.fillMaxWidth(), label = { Text("شماره مدرک (اختیاری)") }, singleLine = true)
                Button(
                    enabled = database != null && documentTitle.isNotBlank(),
                    onClick = {
                        val title = documentTitle.trim()
                        val number = documentNumber.trim().ifBlank { null }
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    val now = System.currentTimeMillis()
                                    database?.documents?.insert(
                                        DocumentEntity(UUID.randomUUID().toString(), "builtin-other", null, title, number, null, null, null, null, now, now)
                                    )
                                }
                                documentTitle = ""
                                documentNumber = ""
                                status = "مدرک ثبت شد. حالا می‌توانی فایل آن را اضافه کنی."
                            } catch (_: Exception) { status = "ثبت مدرک انجام نشد." }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("ثبت مدرک") }
            }
        }

        Text(
            "مدارک ثبت‌شده",
            modifier = Modifier.bringIntoViewRequester(tourRequesters.getValue("documents")).onGloballyPositioned { tourTargets["documents"] = it.boundsInRoot() },
            style = MaterialTheme.typography.titleLarge
        )
        if (documents.isEmpty()) Text("هنوز مدرکی ثبت نشده است.", color = MaterialTheme.colorScheme.secondary)
        documents.forEach { document ->
            val attachments = files.filter { it.documentId == document.id }
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(document.title, style = MaterialTheme.typography.titleMedium)
                    document.documentNumber?.let { Text("شماره: $it", style = MaterialTheme.typography.bodySmall) }
                    Text("پیوست رمزگذاری‌شده: ${attachments.size}", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(
                        enabled = database != null,
                        onClick = {
                            pendingDocumentId = document.id
                            attachmentPickerActive = true
                            try {
                                importLauncher.launch(arrayOf("*/*"))
                            } catch (failure: Exception) {
                                attachmentPickerActive = false
                                pendingDocumentId = null
                                status = "بازکردن انتخاب‌گر فایل انجام نشد."
                            }
                        }
                    ) { Text("افزودن فایل") }
                    attachments.forEach { attachment ->
                        Text("• ${attachment.displayName} (${attachment.sizeBytes} بایت)")
                    }
                }
            }
        }
        if (people.isNotEmpty()) {
            HorizontalDivider()
            Text("اعضای خانواده", style = MaterialTheme.typography.titleLarge)
            people.forEach { Text("• ${it.displayName}") }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "این نسخه برای آزمایش با اطلاعات ساختگی است. پشتیبان‌گیری و بازیابی هنوز آماده نیست؛ مدارک واقعی را وارد نکن.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
    tourStep?.let { activeStep ->
        GuidedTourOverlay(
            step = activeStep,
            target = tourTargets[GuidedTourSteps[activeStep].targetKey],
            onPrevious = { tourStep = (activeStep - 1).coerceAtLeast(0) },
            onNext = {
                if (activeStep == GuidedTourSteps.lastIndex) {
                    tourStep = null
                    tourCompleted = true
                    onboardingPreferences.edit().putBoolean("dashboard_tour_completed", true).apply()
                } else tourStep = activeStep + 1
            },
            onSkip = {
                tourStep = null
                tourCompleted = true
                onboardingPreferences.edit().putBoolean("dashboard_tour_completed", true).apply()
            }
        )
    }
    }
}

private data class GuidedTourStep(val targetKey: String, val title: String, val description: String)

private val GuidedTourSteps = listOf(
    GuidedTourStep("dashboard", "داشبورد شوون", "از این بخش به فضای شخصی خود دسترسی داری و هر زمان بخواهی می‌توانی گاوصندوق را قفل کنی."),
    GuidedTourStep("summary", "نمای کلی گاوصندوق", "تعداد اعضای خانواده، مدارک و فایل‌های ذخیره‌شده را در یک نگاه می‌بینی."),
    GuidedTourStep("family", "اعضای خانواده", "می‌توانی اعضای خانواده را اضافه کنی تا مدارک هر شخص در جای درست خودش ثبت شود."),
    GuidedTourStep("add-document", "ثبت مدرک تازه", "عنوان مدرک و در صورت نیاز شماره آن را وارد کن؛ بعد فایل مربوط را به‌صورت رمزگذاری‌شده اضافه کن."),
    GuidedTourStep("documents", "فهرست مدارک", "مدارک ثبت‌شده و تعداد پیوست‌های رمزگذاری‌شده هرکدام در این بخش نمایش داده می‌شوند.")
)

@Composable
private fun GuidedTourOverlay(
    step: Int,
    target: Rect?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val current = GuidedTourSteps[step]
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.70f))
            target?.let {
                val left = (it.left - 10.dp.toPx()).coerceAtLeast(0f)
                val top = (it.top - 8.dp.toPx()).coerceAtLeast(0f)
                val width = (it.width + 20.dp.toPx()).coerceAtMost(size.width - left)
                val height = (it.height + 16.dp.toPx()).coerceAtMost(size.height - top)
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = androidx.compose.ui.geometry.Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(width, height),
                    cornerRadius = CornerRadius(22.dp.toPx()),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = Color(0xFFD8C19A),
                    topLeft = androidx.compose.ui.geometry.Offset(left, top),
                    size = androidx.compose.ui.geometry.Size(width, height),
                    cornerRadius = CornerRadius(22.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
        )
        Card(
            modifier = Modifier.align(if (step >= 3) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("راهنمای شروع · ${step + 1} از ${GuidedTourSteps.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(current.title, style = MaterialTheme.typography.titleLarge)
                Text(current.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onSkip) { Text("رد کردن راهنما") }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (step > 0) OutlinedButton(onClick = onPrevious) { Text("قبلی") }
                        Button(onClick = onNext) { Text(if (step == GuidedTourSteps.lastIndex) "پایان" else "بعدی") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryValue(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
