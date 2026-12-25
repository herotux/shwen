package io.github.herotux.shwen.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import io.github.herotux.shwen.data.bank.BankCardRules
import io.github.herotux.shwen.R
import io.github.herotux.shwen.data.database.entity.BankCardEntity
import io.github.herotux.shwen.data.database.entity.DocumentEntity
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import io.github.herotux.shwen.data.database.entity.PersonEntity
import io.github.herotux.shwen.data.database.entity.PersonFieldEntity
import io.github.herotux.shwen.data.attachment.EncryptedAttachmentStore
import io.github.herotux.shwen.security.VaultSession
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonProfilePage(
    modifier: Modifier,
    person: PersonEntity,
    documents: List<DocumentEntity>,
    files: List<DocumentFileEntity>,
    fields: List<PersonFieldEntity>,
    bankCards: List<BankCardEntity>,
    session: VaultSession,
    attachmentStore: EncryptedAttachmentStore,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onPickPhoto: () -> Unit,
    onOpenDocument: (DocumentEntity) -> Unit,
    onAddField: (PersonFieldEntity) -> Unit,
    onDeleteField: (PersonFieldEntity) -> Unit,
    onAddBankCard: (BankCardEntity, File?) -> Unit,
    onDeleteBankCard: (BankCardEntity) -> Unit,
    onCameraActivityStarted: () -> Unit,
    onCameraActivityFinished: () -> Unit
) {
    val context = LocalContext.current
    var showFieldDialog by remember { mutableStateOf(false) }
    var showCardDialog by remember { mutableStateOf(false) }
    var scannedCardNumber by remember { mutableStateOf("") }
    var scannedIban by remember { mutableStateOf("") }
    var scanStatus by remember { mutableStateOf<String?>(null) }
    var scanUri by remember { mutableStateOf<Uri?>(null) }
    var scanFile by remember { mutableStateOf<File?>(null) }
    var scannedPhotoFile by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        onCameraActivityFinished()
        val uri = scanUri
        if (saved && uri != null) {
            try {
                val image = InputImage.fromFilePath(context, uri)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        val text = result.text
                        val normalizedText = text.map { ch ->
                            when (ch) {
                                in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
                                in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
                                else -> ch
                            }
                        }.joinToString("")
                        val card = Regex("(?<!\\d)(?:\\d[ \\-]?){15}\\d(?!\\d)")
                            .find(normalizedText)?.value?.let { BankCardRules.normalizeDigits(it).filter(Char::isDigit) }.orEmpty()
                        val iban = Regex("(?i)IR[ \\-]*\\d(?:[ \\-]*\\d){23}")
                            .find(normalizedText)?.value?.let { BankCardRules.normalizeIban(it) }.orEmpty()
                        scannedCardNumber = card
                        scannedIban = iban
                        scanStatus = if (card.isNotBlank() || iban.isNotBlank()) {
                            "اطلاعات از تصویر خوانده شد؛ قبل از ذخیره آن‌ها را بررسی کن."
                        } else {
                            "شماره کارت به‌طور خودکار پیدا نشد؛ اطلاعات را دستی وارد کن."
                        }
                        showCardDialog = true
                        recognizer.close()
                        scannedPhotoFile?.delete()
                        scannedPhotoFile = scanFile
                        scanFile = null
                        scanUri = null
                    }
                    .addOnFailureListener {
                        scanStatus = "خواندن تصویر ناموفق بود؛ اطلاعات را دستی وارد کن."
                        recognizer.close()
                        scannedPhotoFile?.delete()
                        scannedPhotoFile = scanFile
                        scanFile = null
                        scanUri = null
                        showCardDialog = true
                    }
            } catch (_: Exception) {
                scanStatus = "بازکردن تصویر اسکن‌شده ناموفق بود."
                scanFile?.delete()
                scanFile = null
                scanUri = null
            }
        } else {
            scanFile?.delete()
            scanFile = null
            scanUri = null
            scanStatus = "اسکن لغو شد."
        }
    }

    fun startCardScan() {
        try {
            val scanDirectory = File(context.cacheDir, "shared-images").apply { mkdirs() }
            val file = File.createTempFile("shwen-bank-card-", ".jpg", scanDirectory)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            scanFile = file
            scanUri = uri
            onCameraActivityStarted()
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            onCameraActivityFinished()
            scanStatus = "بازکردن دوربین انجام نشد."
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Text("→", style = MaterialTheme.typography.headlineMedium) }
                Column(Modifier.weight(1f)) {
                    Text("پروفایل شخص", style = MaterialTheme.typography.titleLarge)
                    Text("مدارک، اطلاعات هویتی و کارت‌های بانکی", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Box {
                    Box(
                        Modifier.fillMaxWidth().height(116.dp).background(
                            Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))
                        )
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(18.dp).padding(top = 48.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box {
                            PersonProfileAvatar(person, session, attachmentStore, Modifier.size(82.dp))
                            Surface(
                                modifier = Modifier.align(Alignment.BottomEnd).size(28.dp).clickable(onClick = onPickPhoto),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) { Box(contentAlignment = Alignment.Center) { Text("✎", style = MaterialTheme.typography.labelLarge) } }
                        }
                        Column(Modifier.weight(1f).padding(bottom = 5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(person.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                            Text("${documents.size} مدرک  •  ${bankCards.size} کارت بانکی", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    ProfileSectionHeader("اطلاعات هویتی", "اطلاعات ثابت این شخص")
                }
                TextButton(onClick = onEditProfile) { Text("ویرایش اطلاعات") }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ProfileValueRow("نام", person.firstName)
                    ProfileValueRow("نام خانوادگی", person.lastName)
                    ProfileValueRow("کد ملی", person.nationalId.orEmpty())
                    ProfileValueRow("شماره شناسنامه", person.birthCertificateNumber.orEmpty())
                    ProfileValueRow("تاریخ تولد", ShwenPersianDate.formatEpochDay(person.birthDateEpochDay))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { ProfileSectionHeader("فیلدهای دلخواه", "اطلاعات تکمیلی مخصوص این شخص") }
                TextButton(onClick = { showFieldDialog = true }) { Text("＋ افزودن") }
            }
            if (fields.isEmpty()) Text("هنوز فیلد اختصاصی ثبت نشده است.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        items(fields, key = { it.id }) { field ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(field.displayLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(field.value, style = MaterialTheme.typography.bodyLarge)
                    }
                    IconButton(onClick = {
                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText(field.displayLabel, field.value))
                    }) { Text("▣") }
                    IconButton(onClick = { onDeleteField(field) }) { Text("×", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { ProfileSectionHeader("کارت‌های بانکی", "شماره کارت، شبا و حساب این شخص") }
                TextButton(onClick = {
                    scannedCardNumber = ""
                    scannedIban = ""
                    showCardDialog = true
                }) { Text("＋ افزودن") }
            }
            OutlinedButton(onClick = ::startCardScan, modifier = Modifier.fillMaxWidth()) {
                Text("▧  اسکن کارت بانکی با دوربین")
            }
            scanStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (bankCards.isEmpty()) Text("هنوز کارت بانکی ثبت نشده است.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        items(bankCards, key = { it.id }) { card ->
            BankCardVisual(card, session, attachmentStore, onDelete = { onDeleteBankCard(card) })
        }
        item {
            ProfileSectionHeader("مدارک این شخص", "${documents.size} مدرک ثبت‌شده")
            if (documents.isEmpty()) {
                Text("مدرکی برای این شخص ثبت نشده است.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        items(documents, key = { it.id }) { document ->
            val count = files.count { it.documentId == document.id }
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onOpenDocument(document) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(46.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
                        Text("▤", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(document.title, style = MaterialTheme.typography.titleMedium)
                        Text("$count فایل پیوست", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("←", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (showFieldDialog) {
        AddPersonFieldDialog(
            onDismiss = { showFieldDialog = false },
            onSave = { label, value ->
                val key = label.trim().lowercase().replace(Regex("\\s+"), "_")
                onAddField(PersonFieldEntity(UUID.randomUUID().toString(), person.id, key, label.trim(), value.trim(), fields.size))
                showFieldDialog = false
            }
        )
    }
    if (showCardDialog) {
        BankCardDialog(
            person = person,
            initialCardNumber = scannedCardNumber,
            initialIban = scannedIban,
            hasScannedPhoto = scannedPhotoFile != null,
            onDismiss = { showCardDialog = false; scannedPhotoFile?.delete(); scannedPhotoFile = null },
            onSave = { number, holder, iban, account, keepPhoto ->
                val bank = BankCardRules.detect(number, iban)
                val now = System.currentTimeMillis()
                onAddBankCard(BankCardEntity(UUID.randomUUID().toString(), person.id, bank.code, bank.name, BankCardRules.normalizeDigits(number).filter(Char::isDigit), holder.trim(), iban.trim().takeIf(String::isNotBlank)?.let(BankCardRules::normalizeIban), account.trim().takeIf(String::isNotBlank), now, now), scannedPhotoFile.takeIf { keepPhoto })
                if (!keepPhoto) scannedPhotoFile?.delete()
                scannedPhotoFile = null
                showCardDialog = false
                scannedCardNumber = ""
                scannedIban = ""
            }
        )
    }
}

@Composable
private fun ProfileSectionHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "ثبت نشده" }, style = MaterialTheme.typography.bodyMedium, fontWeight = if (value.isBlank()) FontWeight.Normal else FontWeight.Medium)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@Composable
private fun BankCardVisual(card: BankCardEntity, session: VaultSession, attachmentStore: EncryptedAttachmentStore, onDelete: () -> Unit) {
    val identity = BankCardRules.byCode(card.bankCode)
    val color = Color(identity.colorHex)
    val logoResource = bankLogoResource(card.bankCode)
    var menu by remember { mutableStateOf(false) }
    var showPhoto by remember { mutableStateOf(false) }
    var photoBitmap by remember(card.photoEncryptedId) { mutableStateOf<Bitmap?>(null) }
    var photoLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth().clickable { shareBankCard(context, card) },
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = color),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = Color.White, modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (logoResource != null) {
                            Image(painter = painterResource(logoResource), contentDescription = card.bankName, modifier = Modifier.fillMaxSize().padding(4.dp))
                        } else {
                            Text(card.bankName.take(1), color = color, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(card.bankName, color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(card.holderName, color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Text("⋮", color = Color.White) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("کپی شماره کارت") }, onClick = {
                            menu = false
                            copyBankValue(context, "شماره کارت", card.cardNumber)
                        })
                        if (!card.iban.isNullOrBlank()) DropdownMenuItem(text = { Text("کپی شبا") }, onClick = { menu = false; copyBankValue(context, "شماره شبا", card.iban) })
                        if (!card.accountNumber.isNullOrBlank()) DropdownMenuItem(text = { Text("کپی شماره حساب") }, onClick = { menu = false; copyBankValue(context, "شماره حساب", card.accountNumber) })
                        if (card.photoEncryptedId != null) DropdownMenuItem(text = { Text("نمایش تصویر کارت") }, onClick = { menu = false; showPhoto = true })
                        DropdownMenuItem(text = { Text("اشتراک‌گذاری شماره کارت") }, onClick = {
                            menu = false
                            shareBankCard(context, card)
                        })
                        DropdownMenuItem(text = { Text("حذف کارت", color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
            Text(
                card.cardNumber.chunked(4).joinToString("  "),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Ltr),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth()
            )
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("شماره شبا", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                        Text(card.iban?.chunked(4)?.joinToString(" ") ?: "ثبت نشده", color = Color.White, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr))
                    }
                    TextButton(onClick = { copyBankValue(context, "شماره کارت", card.cardNumber) }) { Text("کپی کارت", color = Color.White) }
                }
                if (!card.accountNumber.isNullOrBlank()) {
                    Text("شماره حساب: ${card.accountNumber}", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr))
                }
            }
        }
    }
    if (showPhoto) {
        LaunchedEffect(card.photoEncryptedId) {
            val id = card.photoEncryptedId ?: return@LaunchedEffect
            photoLoading = true
            photoBitmap = try {
                withContext(Dispatchers.IO) {
                    attachmentStore.decryptToTemporaryFile(session, id).use { decrypted ->
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(decrypted.file.absolutePath, bounds)
                        var sample = 1
                        while (bounds.outWidth > 0 && bounds.outHeight > 0 &&
                            (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600)
                        ) sample *= 2
                        BitmapFactory.decodeFile(decrypted.file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }
            } catch (_: Exception) {
                null
            } finally {
                photoLoading = false
            }
        }
        AlertDialog(
            onDismissRequest = { showPhoto = false; photoBitmap = null },
            title = { Text("تصویر کارت بانکی") },
            text = {
                when {
                    photoLoading -> CircularProgressIndicator()
                    photoBitmap != null -> Image(photoBitmap!!.asImageBitmap(), contentDescription = "تصویر کارت بانکی", modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp))
                    else -> Text("تصویر ذخیره‌شده قابل نمایش نیست.")
                }
            },
            confirmButton = { TextButton(onClick = { showPhoto = false; photoBitmap = null }) { Text("بستن") } }
        )
    }
}

private fun copyBankValue(context: Context, label: String, value: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
        .setPrimaryClip(ClipData.newPlainText(label, value))
}

@Composable
private fun AddPersonFieldDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var label by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("فیلد دلخواه شخص") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(label, { label = it }, label = { Text("عنوان فیلد") }, singleLine = true)
                OutlinedTextField(value, { value = it }, label = { Text("مقدار") }, minLines = 2)
            }
        },
        confirmButton = { TextButton(enabled = label.isNotBlank() && value.isNotBlank(), onClick = { onSave(label, value) }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun BankCardDialog(
    person: PersonEntity,
    initialCardNumber: String,
    initialIban: String,
    onDismiss: () -> Unit,
    hasScannedPhoto: Boolean,
    onSave: (String, String, String, String, Boolean) -> Unit
) {
    var number by remember(initialCardNumber) { mutableStateOf(initialCardNumber) }
    var holder by remember(person.displayName) { mutableStateOf(person.displayName) }
    var iban by remember(initialIban) { mutableStateOf(initialIban) }
    var account by remember { mutableStateOf("") }
    var keepPhoto by remember(hasScannedPhoto) { mutableStateOf(false) }
    val bank = BankCardRules.detect(number, iban)
    val cardValid = BankCardRules.isValidCardNumber(number)
    val ibanValid = iban.isBlank() || BankCardRules.isValidIranianIban(iban)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افزودن کارت بانکی") },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(number, { number = it }, modifier = Modifier.fillMaxWidth(), label = { Text("شماره کارت") }, singleLine = true, supportingText = { Text(if (number.isBlank()) "۱۶ رقم کارت را وارد کن." else if (cardValid) "شماره کارت معتبر است." else "شماره کارت باید ۱۶ رقم و دارای رقم کنترلی معتبر باشد.") })
                Text(bank.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(holder, { holder = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نام صاحب کارت") }, singleLine = true)
                OutlinedTextField(iban, { iban = it }, modifier = Modifier.fillMaxWidth(), label = { Text("شماره شبا") }, singleLine = true, supportingText = { if (!ibanValid) Text("شماره شبا معتبر نیست.") })
                OutlinedTextField(account, { account = it }, modifier = Modifier.fillMaxWidth(), label = { Text("شماره حساب") }, singleLine = true)
                if (hasScannedPhoto) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = keepPhoto, onCheckedChange = { keepPhoto = it })
                    Text("ذخیره تصویر کارت به‌صورت رمزگذاری‌شده")
                }
            }
        },
        confirmButton = { Button(enabled = cardValid && ibanValid && holder.isNotBlank(), onClick = { onSave(number, holder, iban, account, keepPhoto) }) { Text("ذخیره کارت") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun EditPersonProfileDialog(person: PersonEntity, onDismiss: () -> Unit, onSave: (PersonEntity) -> Unit) {
    var firstName by remember(person.id) { mutableStateOf(person.firstName.ifBlank { person.displayName.trim().substringBefore(" ") }) }
    var lastName by remember(person.id) { mutableStateOf(person.lastName.ifBlank { person.displayName.trim().substringAfter(" ", "") }) }
    var nationalId by remember(person.id) { mutableStateOf(person.nationalId.orEmpty()) }
    var birthCertificate by remember(person.id) { mutableStateOf(person.birthCertificateNumber.orEmpty()) }
    var birthDate by remember(person.id) { mutableStateOf(ShwenPersianDate.formatEpochDay(person.birthDateEpochDay)) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ویرایش پروفایل") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(firstName, { firstName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نام") }, singleLine = true)
                OutlinedTextField(lastName, { lastName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نام خانوادگی") }, singleLine = true)
                OutlinedTextField(nationalId, { nationalId = it }, modifier = Modifier.fillMaxWidth(), label = { Text("کد ملی") }, singleLine = true)
                OutlinedTextField(birthCertificate, { birthCertificate = it }, modifier = Modifier.fillMaxWidth(), label = { Text("شماره شناسنامه") }, singleLine = true)
                ShwenJalaliDateField("تاریخ تولد", birthDate, { birthDate = it })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(enabled = firstName.isNotBlank(), onClick = {
                try {
                    val fullName = listOf(firstName.trim(), lastName.trim()).filter(String::isNotBlank).joinToString(" ")
                    val epochDay = ShwenPersianDate.parseToEpochDay(birthDate)
                    onSave(person.copy(
                        displayName = fullName,
                        firstName = firstName.trim(),
                        lastName = lastName.trim(),
                        nationalId = nationalId.trim().ifBlank { null },
                        birthCertificateNumber = birthCertificate.trim().ifBlank { null },
                        birthDateEpochDay = epochDay,
                        updatedAtEpochMillis = System.currentTimeMillis()
                    ))
                } catch (failure: Exception) {
                    error = failure.message ?: "اطلاعات واردشده معتبر نیست."
                }
            }) { Text("ذخیره تغییرات") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

private fun bankLogoResource(code: String): Int? = when (code) {
    "melli" -> R.drawable.bank_logo_melli
    "mellat" -> R.drawable.bank_logo_mellat
    "tejarat" -> R.drawable.bank_logo_tejarat
    "sepah" -> R.drawable.bank_logo_sepah
    "pasargad" -> R.drawable.bank_logo_pasargad
    "saman" -> R.drawable.bank_logo_saman
    "saderat" -> R.drawable.bank_logo_saderat
    "parsian" -> R.drawable.bank_logo_parsian
    "keshavarzi" -> R.drawable.bank_logo_keshavarzi
    "maskan" -> R.drawable.bank_logo_maskan
    "refah" -> R.drawable.bank_logo_refah
    "shahr" -> R.drawable.bank_logo_shahr
    "eghtesad_novin" -> R.drawable.bank_logo_eghtesad_novin
    "karafarin" -> R.drawable.bank_logo_karafarin
    "sina" -> R.drawable.bank_logo_sina
    "gardeshgari" -> R.drawable.bank_logo_gardeshgari
    "iran_zamin" -> R.drawable.bank_logo_iran_zamin
    "khavarmianeh" -> R.drawable.bank_logo_khavarmianeh
    "dey" -> R.drawable.bank_logo_dey
    "ayandeh" -> R.drawable.bank_logo_ayandeh
    "sarmayeh" -> R.drawable.bank_logo_sarmayeh
    "post" -> R.drawable.bank_logo_post
    "resalat" -> R.drawable.bank_logo_resalat
    "tosee_taavon" -> R.drawable.bank_logo_tosee_taavon
    "tosee_saderat" -> R.drawable.bank_logo_tosee_saderat
    "sanat_madan" -> R.drawable.bank_logo_sanat_madan
    "mehr_iran" -> R.drawable.bank_logo_mehr_iran
    "melal" -> R.drawable.bank_logo_melal
    "noor" -> R.drawable.bank_logo_noor
    "bankino" -> R.drawable.bank_logo_bankino
    "blubank" -> R.drawable.bank_logo_blubank
    "banket" -> R.drawable.bank_logo_banket
    "abank" -> R.drawable.bank_logo_abank
    "tobank" -> R.drawable.bank_logo_tobank
    "omidbank" -> R.drawable.bank_logo_omidbank
    "wepod" -> R.drawable.bank_logo_wepod
    else -> null
}

private fun shareBankCard(context: Context, card: BankCardEntity) {
    val text = "شماره کارت: ${card.cardNumber}\nصاحب کارت: ${card.holderName}"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری شماره کارت"))
}
