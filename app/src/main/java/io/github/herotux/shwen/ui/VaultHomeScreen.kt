package io.github.herotux.shwen.ui

import android.net.Uri
import android.content.ClipboardManager
import android.content.ClipData
import android.content.Intent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.herotux.shwen.data.attachment.EncryptedAttachmentStore
import io.github.herotux.shwen.data.database.VaultDatabaseHandle
import io.github.herotux.shwen.data.database.entity.DocumentCategoryEntity
import io.github.herotux.shwen.data.database.entity.DocumentEntity
import io.github.herotux.shwen.data.database.entity.DocumentFieldEntity
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import io.github.herotux.shwen.data.database.entity.DocumentTypeEntity
import io.github.herotux.shwen.data.database.entity.PersonFieldEntity
import io.github.herotux.shwen.data.database.entity.BankCardEntity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import io.github.herotux.shwen.data.database.entity.PersonEntity
import io.github.herotux.shwen.ui.components.SearchableSelectionBottomSheet
import io.github.herotux.shwen.ui.components.SearchableSelectionOption
import io.github.herotux.shwen.security.BiometricVaultKeyStore
import io.github.herotux.shwen.security.VaultSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID

private enum class CustomFieldType(val code: String, val label: String) {
    TEXT("TEXT", "متن کوتاه"),
    MULTILINE("MULTILINE", "متن چندخطی"),
    NUMBER("NUMBER", "عدد"),
    AMOUNT("AMOUNT", "مبلغ"),
    DATE("DATE", "تاریخ شمسی"),
    PHONE("PHONE", "شماره تلفن"),
    EMAIL("EMAIL", "ایمیل"),
    NATIONAL_ID("NATIONAL_ID", "کد ملی"),
    YES_NO("YES_NO", "بله / خیر");

    companion object {
        fun fromCode(code: String): CustomFieldType = entries.firstOrNull { it.code == code } ?: TEXT
    }
}

private data class CustomFieldDraft(
    val key: String,
    val value: String,
    val type: CustomFieldType = CustomFieldType.TEXT
)

private data class DocumentCategoryOption(val key: String, val label: String, val icon: ImageVector, val color: Color)

private val DOCUMENT_CATEGORIES = listOf(
    DocumentCategoryOption("identity", "هویتی", Icons.Outlined.Badge, Color(0xFF2563EB)),
    DocumentCategoryOption("financial", "مالی", Icons.Outlined.AccountBalance, Color(0xFF0F766E)),
    DocumentCategoryOption("vehicle", "خودرو", Icons.Outlined.DirectionsCar, Color(0xFFB45309)),
    DocumentCategoryOption("insurance", "بیمه", Icons.Outlined.Shield, Color(0xFF7C3AED)),
    DocumentCategoryOption("education", "تحصیلی", Icons.Outlined.School, Color(0xFF0369A1)),
    DocumentCategoryOption("medical", "پزشکی", Icons.Outlined.MedicalServices, Color(0xFFDC2626)),
    DocumentCategoryOption("property", "املاک", Icons.Outlined.Home, Color(0xFF15803D)),
    DocumentCategoryOption("employment", "شغلی", Icons.Outlined.Work, Color(0xFF475569)),
    DocumentCategoryOption("travel", "سفر", Icons.Outlined.Flight, Color(0xFF0891B2)),
    DocumentCategoryOption("family", "خانوادگی", Icons.Outlined.FamilyRestroom, Color(0xFFDB2777)),
    DocumentCategoryOption("legal", "حقوقی", Icons.Outlined.Gavel, Color(0xFF9333EA)),
    DocumentCategoryOption("bills", "قبوض و خدمات", Icons.Outlined.ReceiptLong, Color(0xFFCA8A04)),
    DocumentCategoryOption("membership", "عضویت و اشتراک", Icons.Outlined.CardMembership, Color(0xFF4F46E5)),
    DocumentCategoryOption("general", "عمومی و سایر", Icons.Outlined.Folder, Color(0xFF64748B))
)

private fun documentCategory(key: String): DocumentCategoryOption =
    DOCUMENT_CATEGORIES.firstOrNull { it.key == key.lowercase() }
        ?: if (key.startsWith("custom:")) DocumentCategoryOption(key, key.removePrefix("custom:").replace('-', ' '), Icons.Outlined.Folder, Color(0xFF64748B))
        else DOCUMENT_CATEGORIES.last()

private fun documentCategoryLabel(key: String): String = documentCategory(key).label

@Composable
private fun DocumentCategoryBadge(categoryKey: String, compact: Boolean = false) {
    val category = documentCategory(categoryKey)
    Surface(
        shape = MaterialTheme.shapes.small,
        color = category.color.copy(alpha = 0.13f),
        border = androidx.compose.foundation.BorderStroke(1.dp, category.color.copy(alpha = 0.3f))
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 4.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(category.icon, contentDescription = null, modifier = Modifier.size(if (compact) 13.dp else 15.dp), tint = category.color)
            Text(category.label, style = MaterialTheme.typography.labelSmall, color = category.color, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DocumentTagBadge(tag: String, compact: Boolean = false) {
    val tint = MaterialTheme.colorScheme.tertiary
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.82f),
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = 0.32f))
    ) {
        Row(
            Modifier.padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 3.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("#", color = tint, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
            Text(tag, color = MaterialTheme.colorScheme.onTertiaryContainer, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DocumentTagBadges(tags: List<String>, maxVisible: Int = 3, compact: Boolean = false) {
    if (tags.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tags.take(maxVisible).forEach { DocumentTagBadge(it, compact) }
        if (tags.size > maxVisible) {
            Text("+${tags.size - maxVisible}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DocumentCategoryPicker(
    selectedKey: String,
    customCategories: List<DocumentCategoryEntity>,
    onSelected: (String) -> Unit,
    onAddCategory: (String) -> String
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = documentCategory(selectedKey)
    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(selected.icon, contentDescription = null, tint = selected.color)
        Spacer(Modifier.width(8.dp))
        Text("دسته‌بندی: ${selected.label}")
    }
    if (expanded) {
        val options = DOCUMENT_CATEGORIES.map { SearchableSelectionOption(it.key, it.label) } +
            customCategories.map { SearchableSelectionOption(it.key, it.displayName, "دسته‌بندی شخصی") }
        SearchableSelectionBottomSheet(
            title = "انتخاب دسته‌بندی",
            options = options,
            selectedValue = selectedKey,
            onSelect = { onSelected(it); expanded = false },
            onDismiss = { expanded = false },
            allowCustomValue = true,
            customValueHint = "نام دسته‌بندی جدید",
            onAddCustomValue = { label ->
                val key = onAddCategory(label)
                onSelected(key)
                expanded = false
            }
        )
    }
}

@Composable
private fun DocumentTagEditor(
    tags: List<String>,
    onTagsChange: (List<String>) -> Unit,
    suggestions: List<String>
) {
    var input by remember { mutableStateOf("") }
    fun addTag(raw: String) {
        val clean = raw.trim().trimStart('#')
        if (clean.isNotBlank() && tags.none { it.equals(clean, ignoreCase = true) }) onTagsChange(tags + clean)
        input = ""
    }
    fun addCompletedTags(rawValues: List<String>) {
        val additions = rawValues.map { it.trim().trimStart('#') }
            .filter { it.isNotBlank() && tags.none { existing -> existing.equals(it, ignoreCase = true) } }
            .distinctBy { it.lowercase() }
        if (additions.isNotEmpty()) onTagsChange(tags + additions)
    }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("برچسب‌ها", style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { typed ->
                    val hasDelimiter = typed.any { it.isWhitespace() || it == ',' || it == '،' }
                    if (hasDelimiter) {
                        val parts = typed.split(Regex("[\\s,،]+"))
                        val endsWithDelimiter = typed.lastOrNull()?.let { it.isWhitespace() || it == ',' || it == '،' } == true
                        val completed = if (endsWithDelimiter) parts else parts.dropLast(1)
                        addCompletedTags(completed)
                        input = if (endsWithDelimiter) "" else parts.lastOrNull().orEmpty()
                    } else input = typed
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addTag(input) }),
                label = { Text("افزودن برچسب") },
                prefix = { Text("#", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold) },
                placeholder = { Text("مثلاً مهم یا نیازمند تمدید") }
            )
            FilledTonalButton(onClick = { addTag(input) }, enabled = input.isNotBlank()) { Text("افزودن") }
        }
        if (tags.isNotEmpty()) {
            Text("برچسب‌های انتخاب‌شده · برای حذف لمس کن", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                tags.forEach { tag ->
                    Surface(
                        modifier = Modifier.clickable { onTagsChange(tags.filterNot { it == tag }) },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
                    ) {
                        Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("#$tag", color = MaterialTheme.colorScheme.onTertiaryContainer, style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(5.dp))
                            Text("×", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            Text("برای پیدا کردن سریع‌تر مدرک، چند برچسب مرتبط اضافه کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val available = suggestions.filter { candidate ->
            candidate.isNotBlank() && tags.none { it.equals(candidate, ignoreCase = true) } &&
                candidate.contains(input, ignoreCase = true)
        }.take(6)
        if (available.isNotEmpty()) {
            Text("برچسب‌های پرکاربرد", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                available.forEach { candidate ->
                    SuggestionChip(onClick = { addTag(candidate) }, label = { Text("#$candidate", color = MaterialTheme.colorScheme.tertiary) })
                }
            }
        }
    }
}

private data class PendingImageEdit(
    val bitmap: Bitmap,
    val documentId: String,
    val displayName: String,
    val vaultSession: VaultSession,
    val encryptedStore: EncryptedAttachmentStore,
    val sourceFileId: String? = null
)

private enum class VaultTab(val title: String, val symbol: String) {
    HOME("خانه", "⌂"), DOCUMENTS("مدارک", "▤"), FAMILY("اشخاص", "♧"), SETTINGS("تنظیمات", "⚙")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultHomeScreen(
    session: VaultSession,
    appearanceMode: String,
    onAppearanceModeChange: (String) -> Unit,
    onLock: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var database by remember { mutableStateOf<VaultDatabaseHandle?>(null) }
    val currentDatabase by rememberUpdatedState(database)
    var pickerActive by remember { mutableStateOf(false) }
    val currentPickerActive by rememberUpdatedState(pickerActive)
    var people by remember { mutableStateOf(emptyList<PersonEntity>()) }
    var documents by remember { mutableStateOf(emptyList<DocumentEntity>()) }
    var files by remember { mutableStateOf(emptyList<DocumentFileEntity>()) }
    var documentTypes by remember { mutableStateOf(emptyList<DocumentTypeEntity>()) }
    var customCategories by remember { mutableStateOf(emptyList<DocumentCategoryEntity>()) }
    val pendingPeople = remember { mutableStateMapOf<String, PersonEntity>() }
    var documentFields by remember { mutableStateOf(emptyMap<String, List<DocumentFieldEntity>>()) }
    var personFields by remember { mutableStateOf(emptyMap<String, List<PersonFieldEntity>>()) }
    var bankCardsByPerson by remember { mutableStateOf(emptyMap<String, List<BankCardEntity>>()) }
    var status by remember { mutableStateOf("در حال آماده‌سازی گاوصندوق…") }
    var tab by remember { mutableStateOf(VaultTab.HOME) }
    var showDocumentDialog by remember { mutableStateOf(false) }
    var showPersonDialog by remember { mutableStateOf(false) }
    var addingContentDocumentId by remember { mutableStateOf<String?>(null) }
    var addingCustomFieldDocumentId by remember { mutableStateOf<String?>(null) }
    var selectedFieldForActions by remember { mutableStateOf<DocumentFieldEntity?>(null) }
    var selectedDocumentId by remember { mutableStateOf<String?>(null) }
    var selectedPersonId by remember { mutableStateOf<String?>(null) }
    var selectedPersonProfileId by remember { mutableStateOf<String?>(null) }
    var editingPersonProfile by remember { mutableStateOf<PersonEntity?>(null) }
    var editingDocument by remember { mutableStateOf<DocumentEntity?>(null) }
    var deletingDocument by remember { mutableStateOf<DocumentEntity?>(null) }
    var deletingFile by remember { mutableStateOf<DocumentFileEntity?>(null) }
    var editingImageMetadata by remember { mutableStateOf<DocumentFileEntity?>(null) }
    var viewerFileId by remember { mutableStateOf<String?>(null) }
    var biometricAvailable by remember { mutableStateOf(false) }
    var biometricEnrolled by remember { mutableStateOf(false) }
    val biometricPromptActive = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val biometricStore = remember(context) { BiometricVaultKeyStore(context.applicationContext) }
    val activity = context as? FragmentActivity
    var pendingDocumentId by remember { mutableStateOf<String?>(null) }
    var pendingPersonId by remember { mutableStateOf<String?>(null) }
    var pendingImageEdit by remember { mutableStateOf<PendingImageEdit?>(null) }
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
                    opened.documentTypes.insert(DocumentTypeEntity("builtin-other", "other", "سایر مدارک", "general", true, now, now))
                }
            }
            status = "گاوصندوق آماده است."
        } catch (_: Exception) {
            status = "بازکردن فضای مدارک انجام نشد. گاوصندوق را قفل و دوباره باز کن."
        }
    }
    LaunchedEffect(database) {
        val db = database ?: return@LaunchedEffect
        launch { db.people.observeActive().collect { people = it } }
        launch { db.documents.observeActive().collect { documents = it } }
        launch { db.documentFiles.observeAll().collect { files = it } }
        launch { db.documentTypes.observeAll().collect { documentTypes = it } }
        launch { db.documentCategories.observeAll().collect { customCategories = it } }
    }
    LaunchedEffect(database, documents) {
        val db = database ?: return@LaunchedEffect
        documentFields = withContext(Dispatchers.IO) {
            db.documents.fieldsForAllDocuments().groupBy { it.documentId }
        }
    }

    LaunchedEffect(database, people) {
        val db = database
        if (db == null) {
            customCategories = emptyList()
            personFields = emptyMap()
            bankCardsByPerson = emptyMap()
            return@LaunchedEffect
        }
        personFields = emptyMap()
        bankCardsByPerson = emptyMap()
        people.forEach { person ->
            launch {
                db.personFields.observeForPerson(person.id).collect { values ->
                    personFields = personFields + (person.id to values)
                }
            }
            launch {
                db.bankCards.observeForPerson(person.id).collect { values ->
                    bankCardsByPerson = bankCardsByPerson + (person.id to values)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !currentPickerActive && !biometricPromptActive.get()) {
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
        pickerActive = false
        val documentId = pendingDocumentId
        pendingDocumentId = null
        val personId = pendingPersonId
        pendingPersonId = null
        if (uri != null && personId != null) {
            val db = database
            if (db != null) scope.launch {
                var newEncryptedId: String? = null
                try {
                    withContext(Dispatchers.IO) {
                        val person = db.people.findById(personId) ?: error("شخص پیدا نشد")
                        val bitmap = decodeDocumentImage(uri, context) ?: error("تصویر قابل خواندن نیست")
                        val output = ByteArrayOutputStream()
                        check(bitmap.compress(Bitmap.CompressFormat.JPEG, 84, output)) { "فشرده‌سازی تصویر ناموفق بود" }
                        val id = UUID.randomUUID().toString().replace("-", "")
                        newEncryptedId = id
                        attachmentStore.encrypt(session, id, ByteArrayInputStream(output.toByteArray()))
                        db.people.update(person.copy(profileImageEncryptedId = id, updatedAtEpochMillis = System.currentTimeMillis()))
                        person.profileImageEncryptedId?.let { oldId -> try { attachmentStore.delete(oldId) } catch (_: Exception) { } }
                    }
                    status = "تصویر پروفایل ذخیره شد."
                } catch (_: Exception) {
                    newEncryptedId?.let { id -> withContext(Dispatchers.IO) { attachmentStore.delete(id) } }
                    status = "ذخیره تصویر پروفایل انجام نشد."
                }
            }
        } else if (uri != null && documentId != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val name = uri.lastPathSegment?.substringAfterLast('/')?.take(120)?.takeIf { it.isNotBlank() } ?: "پیوست"
            if (mime.startsWith("image/")) {
                scope.launch {
                    try {
                        val bitmap = withContext(Dispatchers.IO) { decodeDocumentImage(uri, context) }
                            ?: error("تصویر قابل خواندن نیست")
                        pendingImageEdit = PendingImageEdit(bitmap, documentId, name, session, attachmentStore, null)
                    } catch (_: Exception) {
                        status = "بازکردن تصویر برای ویرایش انجام نشد."
                    }
                }
            } else {
                val db = database
                if (db != null) scope.launch {
                    var newId: String? = null
                    try {
                        withContext(Dispatchers.IO) {
                            val id = UUID.randomUUID().toString().replace("-", "")
                            newId = id
                            val input = context.contentResolver.openInputStream(uri) ?: error("Cannot open selected file")
                            val encrypted = input.use { attachmentStore.encrypt(session, id, it) }
                            try {
                                db.documentFiles.insert(DocumentFileEntity(id, documentId, id, name, mime, (encrypted.length() - 37L).coerceAtLeast(0L), System.currentTimeMillis()))
                            } catch (failure: Exception) {
                                attachmentStore.delete(id)
                                throw failure
                            }
                        }
                        status = "فایل با موفقیت رمزگذاری و ذخیره شد."
                    } catch (_: Exception) {
                        newId?.let { id -> withContext(Dispatchers.IO) { attachmentStore.delete(id) } }
                        status = "ذخیره فایل انجام نشد. دوباره تلاش کن."
                    }
                }
            }
        }
    }
    fun pickProfilePhoto(personId: String) {
        pendingPersonId = personId
        pickerActive = true
        try {
            importLauncher.launch(arrayOf("image/*"))
        } catch (_: Exception) {
            pendingPersonId = null
            pickerActive = false
            status = "بازکردن انتخاب‌گر تصویر انجام نشد."
        }
    }
    fun pickFile(id: String) {
        pendingDocumentId = id
        pickerActive = true
        try {
            importLauncher.launch(arrayOf("*/*"))
        } catch (_: Exception) {
            pickerActive = false
            pendingDocumentId = null
            status = "بازکردن انتخاب‌گر فایل انجام نشد."
        }
    }
    fun editImage(file: DocumentFileEntity) {
        scope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    attachmentStore.decryptToTemporaryFile(session, file.encryptedFileId).use { decrypted ->
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(decrypted.file.absolutePath, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                        var sample = 1
                        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
                        BitmapFactory.decodeFile(
                            decrypted.file.absolutePath,
                            BitmapFactory.Options().apply {
                                inSampleSize = sample
                                inPreferredConfig = Bitmap.Config.ARGB_8888
                            }
                        )
                    }
                } ?: error("تصویر قابل خواندن نیست")
                pendingImageEdit = PendingImageEdit(bitmap, file.documentId, file.displayName, session, attachmentStore, file.id)
            } catch (_: Exception) {
                status = "بازکردن تصویر برای ویرایش انجام نشد."
            }
        }
    }
    fun shareImage(file: DocumentFileEntity) {
        scope.launch {
            try {
                shareEncryptedAttachment(context, session, attachmentStore, file)
                status = "پنجره اشتراک‌گذاری تصویر باز شد."
            } catch (_: Exception) {
                status = "اشتراک‌گذاری تصویر انجام نشد."
            }
        }
    }
    fun removeImage(file: DocumentFileEntity) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val db = database ?: error("گاوصندوق قفل است")
                    documents.firstOrNull { it.id == file.documentId && it.coverFileId == file.id }?.let { document ->
                        db.documents.update(document.copy(coverFileId = null, updatedAtEpochMillis = System.currentTimeMillis()))
                    }
                    db.documentFiles.delete(file.id)
                    attachmentStore.delete(file.encryptedFileId)
                }
                deletingFile = null
                status = "تصویر حذف شد."
            } catch (_: Exception) {
                status = "حذف تصویر انجام نشد."
            }
        }
    }
    fun removeDocument(document: DocumentEntity) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val db = database ?: error("گاوصندوق قفل است")
                    val attachments = files.filter { it.documentId == document.id }
                    db.documents.delete(document.id)
                    attachments.forEach {
                        db.documentFiles.delete(it.id)
                        attachmentStore.delete(it.encryptedFileId)
                    }
                }
                deletingDocument = null
                if (selectedDocumentId == document.id) selectedDocumentId = null
                status = "مدرک و فایل‌های پیوست آن حذف شدند."
            } catch (_: Exception) {
                status = "حذف مدرک انجام نشد."
            }
        }
    }
    fun markDocumentViewed(document: DocumentEntity) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val db = database ?: return@withContext
                    db.documents.update(document.copy(lastViewedAtEpochMillis = System.currentTimeMillis()))
                }
            } catch (_: Exception) { }
        }
    }
    fun toggleDocumentFavorite(document: DocumentEntity) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val db = database ?: error("گاوصندوق قفل است")
                    db.documents.update(document.copy(isFavorite = !document.isFavorite, updatedAtEpochMillis = System.currentTimeMillis()))
                }
            } catch (_: Exception) {
                status = "تغییر وضعیت نشان‌کردن مدرک انجام نشد."
            }
        }
    }

    fun lockVault() {
        database?.close()
        database = null
        onLock()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                VaultTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Text(item.symbol, style = MaterialTheme.typography.titleLarge) },
                        label = { Text(item.title) }
                    )
                }
            }
        },
        floatingActionButton = {
            when (tab) {
                VaultTab.HOME, VaultTab.DOCUMENTS -> FloatingActionButton(onClick = { showDocumentDialog = true }) { Text("+", style = MaterialTheme.typography.headlineMedium) }
                VaultTab.FAMILY -> FloatingActionButton(onClick = { showPersonDialog = true }) { Text("+", style = MaterialTheme.typography.headlineMedium) }
                VaultTab.SETTINGS -> Unit
            }
        }
    ) { padding ->
        when (tab) {
            VaultTab.HOME -> DashboardPage(
                modifier = Modifier.padding(padding), people = people, documents = documents, files = files, session = session, attachmentStore = attachmentStore, status = status,
                onDocuments = { tab = VaultTab.DOCUMENTS }, onFamily = { tab = VaultTab.FAMILY },
                onAddDocument = { showDocumentDialog = true }, onAddPerson = { showPersonDialog = true }, onLock = ::lockVault,
                onSearch = { tab = VaultTab.DOCUMENTS }, onOpenImage = { viewerFileId = it },
                onOpenDocument = { doc -> selectedPersonId = null; selectedDocumentId = doc.id; tab = VaultTab.DOCUMENTS; markDocumentViewed(doc) }
            )
            VaultTab.DOCUMENTS -> DocumentsPage(
                modifier = Modifier.padding(padding),
                documents = documents.filter { selectedPersonId == null || it.ownerPersonId == selectedPersonId },
                files = files, people = people, documentTypes = documentTypes, documentFields = documentFields,
                session = session, attachmentStore = attachmentStore,
                onAdd = { showDocumentDialog = true }, onAttach = ::pickFile,
                selectedDocumentId = selectedDocumentId, onOpenImage = { viewerFileId = it },
                onAddContent = { addingContentDocumentId = it },
                onFieldActions = { selectedFieldForActions = it },
                onCopyAllFields = { fields ->
                    val all = fields.sortedBy { it.sortOrder }.joinToString("\n") { "${it.displayLabel.ifBlank { it.fieldKey }}: ${it.value}" }
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("فیلدهای مدرک", all))
                    status = "همه فیلدها کپی شدند."
                },
                onShareAllFields = { fields ->
                    val all = fields.sortedBy { it.sortOrder }.joinToString("\n") { "${it.displayLabel.ifBlank { it.fieldKey }}: ${it.value}" }
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, all)
                    }
                    context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری فیلدهای مدرک"))
                },
                personName = people.firstOrNull { it.id == selectedPersonId }?.displayName,
                onClearPerson = { selectedPersonId = null },
                onSelectDocument = { doc -> selectedDocumentId = doc.id; markDocumentViewed(doc) },
                onBackToList = { selectedDocumentId = null },
                onToggleFavorite = ::toggleDocumentFavorite,
                onEditDocument = { editingDocument = it }, onDeleteDocument = { deletingDocument = it },
                onEditImage = ::editImage, onShareImage = ::shareImage, onDeleteImage = { deletingFile = it },
                onEditImageMetadata = { editingImageMetadata = it },
                onSetCover = { document, file ->
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                val db = database ?: error("گاوصندوق قفل است")
                                db.documents.update(document.copy(coverFileId = file.id, updatedAtEpochMillis = System.currentTimeMillis()))
                            }
                            status = "تصویر نمایشی مدرک تغییر کرد."
                        } catch (_: Exception) { status = "تغییر تصویر نمایشی انجام نشد." }
                    }
                }
            )
            VaultTab.FAMILY -> {
                val profile = selectedPersonProfileId?.let { id -> people.firstOrNull { it.id == id } }
                if (profile == null) {
                    FamilyPage(
                        Modifier.padding(padding), people, documents, session, attachmentStore, { showPersonDialog = true },
                        onSelectPerson = { person -> selectedPersonProfileId = person.id }
                    )
                } else {
                    PersonProfilePage(
                        modifier = Modifier.padding(padding),
                        person = profile,
                        documents = documents.filter { it.ownerPersonId == profile.id }.sortedByDescending { it.updatedAtEpochMillis },
                        files = files,
                        fields = personFields[profile.id].orEmpty(),
                        bankCards = bankCardsByPerson[profile.id].orEmpty(),
                        session = session,
                        attachmentStore = attachmentStore,
                        onBack = { selectedPersonProfileId = null },
                        onEditProfile = { editingPersonProfile = profile },
                        onPickPhoto = { pickProfilePhoto(profile.id) },
                        onOpenDocument = { doc ->
                            selectedPersonId = profile.id
                            selectedPersonProfileId = null
                            selectedDocumentId = doc.id
                            tab = VaultTab.DOCUMENTS
                            markDocumentViewed(doc)
                        },
                        onAddField = { field ->
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { database?.personFields?.insert(field) ?: error("گاوصندوق قفل است") }
                                    status = "فیلد شخص ذخیره شد."
                                } catch (_: Exception) { status = "ذخیره فیلد شخص انجام نشد؛ عنوان تکراری نباشد." }
                            }
                        },
                        onDeleteField = { field ->
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { database?.personFields?.delete(field.id) ?: error("گاوصندوق قفل است") }
                                } catch (_: Exception) { status = "حذف فیلد شخص انجام نشد." }
                            }
                        },
                        onAddBankCard = { card, photoFile ->
                            scope.launch {
                                var encryptedPhotoId: String? = null
                                try {
                                    withContext(Dispatchers.IO) {
                                        val photoId = photoFile?.let {
                                            UUID.randomUUID().toString().replace("-", "").also { id ->
                                                encryptedPhotoId = id
                                                java.io.FileInputStream(it).use { input -> attachmentStore.encrypt(session, id, input) }
                                            }
                                        }
                                        database?.bankCards?.insert(card.copy(photoEncryptedId = photoId)) ?: error("گاوصندوق قفل است")
                                    }
                                    status = "کارت بانکی ذخیره شد."
                                } catch (_: Exception) {
                                    encryptedPhotoId?.let { id -> withContext(Dispatchers.IO) { attachmentStore.delete(id) } }
                                    status = "ذخیره کارت بانکی انجام نشد."
                                } finally { photoFile?.delete() }
                            }
                        },
                        onDeleteBankCard = { card ->
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        database?.bankCards?.delete(card.id) ?: error("گاوصندوق قفل است")
                                        card.photoEncryptedId?.let(attachmentStore::delete)
                                    }
                                    status = "کارت بانکی حذف شد."
                                } catch (_: Exception) { status = "حذف کارت بانکی انجام نشد." }
                            }
                        }
                    )
                }
            }
            VaultTab.SETTINGS -> SettingsPage(
                Modifier.padding(padding), status, biometricAvailable, biometricEnrolled,
                appearanceMode = appearanceMode,
                onAppearanceModeChange = onAppearanceModeChange,
                onEnableBiometric = {
                    try {
                        val cipher = biometricStore.prepareEnrollment()
                        val prompt = BiometricPrompt(
                            activity ?: error("Activity unavailable"),
                            ContextCompat.getMainExecutor(context),
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    val authenticatedCipher = result.cryptoObject?.cipher
                                    if (authenticatedCipher == null) {
                                        biometricPromptActive.set(false)
                                        biometricStore.clearEnrollment()
                                        status = "تأیید زیست‌سنجی ناموفق بود؛ از رمز اصلی استفاده کن."
                                        return
                                    }
                                    try {
                                        session.useKey { key -> biometricStore.completeEnrollment(authenticatedCipher, key) }
                                        biometricEnrolled = biometricStore.isEnrolled()
                                        biometricPromptActive.set(false)
                                        status = "ورود با اثر انگشت فعال شد."
                                    } catch (_: Exception) {
                                        biometricStore.clearEnrollment()
                                        biometricPromptActive.set(false)
                                        status = "فعال‌سازی اثر انگشت انجام نشد."
                                    }
                                }
                                override fun onAuthenticationError(code: Int, message: CharSequence) {
                                    biometricStore.clearEnrollment()
                                    biometricPromptActive.set(false)
                                    status = "ورود زیست‌سنجی فعال نشد؛ رمز اصلی همچنان در دسترس است."
                                }
                            }
                        )
                        biometricPromptActive.set(true)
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
                        biometricPromptActive.set(false)
                        biometricStore.clearEnrollment()
                        status = "این دستگاه امکان فعال‌سازی امن زیست‌سنجی را فراهم نکرد."
                    }
                },
                onDisableBiometric = {
                    biometricStore.clearEnrollment()
                    biometricEnrolled = false
                    status = "ورود با اثر انگشت غیرفعال شد؛ رمز اصلی همچنان فعال است."
                },
                onLock = ::lockVault
            )
        }
    }

    selectedFieldForActions?.let { field ->
        ModalBottomSheet(onDismissRequest = { selectedFieldForActions = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(field.displayLabel.ifBlank { field.fieldKey }, style = MaterialTheme.typography.titleLarge)
                Text(field.value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ListItem(headlineContent = { Text("کپی مقدار") }, leadingContent = { Text("▣") }, modifier = Modifier.clickable {
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(field.fieldKey, field.value))
                    selectedFieldForActions = null
                    status = "مقدار فیلد کپی شد."
                })
                ListItem(headlineContent = { Text("اشتراک‌گذاری فیلد") }, leadingContent = { Text("↗") }, modifier = Modifier.clickable {
                    val value = "${field.displayLabel.ifBlank { field.fieldKey }}: ${field.value}"
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, value) }
                    context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری فیلد"))
                    selectedFieldForActions = null
                })
            }
        }
    }

    if (showDocumentDialog) {
        AddDocumentDialog(people, customCategories, database != null, { showDocumentDialog = false; pendingPeople.clear() }, initialOwnerId = selectedPersonId, suggestedTags = documents.flatMap { decodeDocumentTags(it.tagsText) }.distinct(),
            pendingPeople = pendingPeople,
            onAddCategory = { label ->
                val clean = label.trim()
                val key = "custom:" + clean
                val db = database
                if (db != null) scope.launch { try { withContext(Dispatchers.IO) { db.documentCategories.insert(DocumentCategoryEntity(key, clean, System.currentTimeMillis())) } } catch (_: Exception) { status = "این دسته‌بندی قبلاً ثبت شده است." } }
                key
            },
            onAddPerson = { name ->
                val clean = name.trim().replace(Regex("\\s+"), " ")
                val id = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                pendingPeople[id] = PersonEntity(id = id, displayName = clean, relationCode = null, createdAtEpochMillis = now, updatedAtEpochMillis = now, firstName = clean.substringBefore(" "), lastName = clean.substringAfter(" ", ""))
                id
            }) { title, number, ownerId, categoryKey, tags, issuedDay, expiresDay ->
            val db = database
            val pendingOwner = ownerId?.let { pendingPeople.remove(it) }
            if (db != null) scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val now = System.currentTimeMillis()
                        pendingOwner?.let { db.people.insert(it) }
                        db.documents.insert(DocumentEntity(UUID.randomUUID().toString(), "builtin-other", ownerId, title, number, null, issuedDay, expiresDay, null, now, now, tagsText = encodeDocumentTags(tags), categoryKey = categoryKey))
                    }
                    status = "مدرک ثبت شد. حالا می‌توانی فایل آن را اضافه کنی."
                    showDocumentDialog = false
                    tab = VaultTab.DOCUMENTS
                } catch (_: Exception) {
                    status = "ثبت مدرک انجام نشد."
                }
            }
        }
    }
    addingContentDocumentId?.let { documentId ->
        val target = documents.firstOrNull { it.id == documentId }
        if (target != null) ModalBottomSheet(onDismissRequest = { addingContentDocumentId = null }) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("افزودن به مدرک", style = MaterialTheme.typography.titleLarge)
                Text(target.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ListItem(headlineContent = { Text("افزودن تصویر یا فایل") }, supportingContent = { Text("انتخاب از حافظه و ذخیره رمزگذاری‌شده") }, leadingContent = { Text("▧") }, modifier = Modifier.clickable { addingContentDocumentId = null; pickFile(documentId) })
                HorizontalDivider()
                ListItem(headlineContent = { Text("افزودن فیلد سفارشی") }, supportingContent = { Text("ثبت شماره، تاریخ و اطلاعات اختصاصی") }, leadingContent = { Text("☷") }, modifier = Modifier.clickable { addingContentDocumentId = null; addingCustomFieldDocumentId = documentId })
            }
        }
    }
    addingCustomFieldDocumentId?.let { documentId ->
        AddCustomFieldBottomSheet(
            documentId = documentId,
            existingFields = documentFields[documentId].orEmpty(),
            onDismiss = { addingCustomFieldDocumentId = null },
            onSave = { field ->
                val target = documents.firstOrNull { it.id == documentId }
                if (target != null) scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val db = database ?: error("گاوصندوق قفل است")
                            db.documents.insertFields(listOf(field))
                            db.documents.update(target.copy(updatedAtEpochMillis = System.currentTimeMillis()))
                        }
                        addingCustomFieldDocumentId = null
                        status = "فیلد سفارشی اضافه شد."
                    } catch (failure: Exception) { status = failure.message ?: "افزودن فیلد انجام نشد." }
                }
            }
        )
    }

    editingDocument?.let { document ->
        EditDocumentDialog(
            document = document,
            fields = documentFields[document.id].orEmpty(),
            people = people,
            suggestedTags = documents.flatMap { decodeDocumentTags(it.tagsText) }.distinct(),
            customCategories = customCategories,
            pendingPeople = pendingPeople,
            onAddCategory = { label ->
                val clean = label.trim()
                val key = "custom:" + clean
                val db = database
                if (db != null) scope.launch { try { withContext(Dispatchers.IO) { db.documentCategories.insert(DocumentCategoryEntity(key, clean, System.currentTimeMillis())) } } catch (_: Exception) { status = "این دسته‌بندی قبلاً ثبت شده است." } }
                key
            },
            onAddPerson = { name ->
                val clean = name.trim().replace(Regex("\\s+"), " ")
                val id = UUID.randomUUID().toString()
                val now = System.currentTimeMillis()
                pendingPeople[id] = PersonEntity(id = id, displayName = clean, relationCode = null, createdAtEpochMillis = now, updatedAtEpochMillis = now, firstName = clean.substringBefore(" "), lastName = clean.substringAfter(" ", ""))
                id
            },
            enabled = database != null,
            onDismiss = { editingDocument = null; pendingPeople.clear() },
            onSave = { updated, updatedFields ->
                val pendingOwner = updated.ownerPersonId?.let { pendingPeople.remove(it) }
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val db = database ?: error("گاوصندوق قفل است")
                            pendingOwner?.let { db.people.insert(it) }
                            db.documents.updateWithFields(updated, updatedFields)
                        }
                        editingDocument = null
                        status = "تغییرات مدرک ذخیره شد."
                    } catch (_: Exception) {
                        status = "ویرایش مدرک انجام نشد."
                    }
                }
            }
        )
    }
    deletingDocument?.let { document ->
        AlertDialog(
            onDismissRequest = { deletingDocument = null },
            title = { Text("حذف مدرک؟") },
            text = { Text("«${document.title}» و تمام تصاویر و فایل‌های پیوست آن برای همیشه حذف می‌شوند. این کار قابل بازگشت نیست.") },
            confirmButton = { TextButton(onClick = { removeDocument(document) }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingDocument = null }) { Text("انصراف") } }
        )
    }
    editingImageMetadata?.let { file ->
        EditImageMetadataDialog(
            file = file,
            onDismiss = { editingImageMetadata = null },
            onSave = { note, tags ->
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val db = database ?: error("گاوصندوق قفل است")
                            db.documentFiles.update(file.copy(imageNote = note.trim().ifBlank { null }, imageTagsText = encodeDocumentTags(tags)))
                        }
                        editingImageMetadata = null
                        status = "یادداشت و برچسب تصویر ذخیره شد."
                    } catch (_: Exception) { status = "ذخیره اطلاعات تصویر انجام نشد." }
                }
            }
        )
    }
    deletingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { deletingFile = null },
            title = { Text("حذف تصویر؟") },
            text = { Text("تصویر «${file.displayName}» برای همیشه از گاوصندوق حذف می‌شود.") },
            confirmButton = { TextButton(onClick = { removeImage(file) }) { Text("حذف", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deletingFile = null }) { Text("انصراف") } }
        )
    }
    if (showPersonDialog) {
        AddPersonDialog(database != null, { showPersonDialog = false }) { name ->
            val db = database
            if (db != null) scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val now = System.currentTimeMillis()
                        val cleanName = name.trim().replace(Regex("\\s+"), " ")
                        val firstName = cleanName.substringBefore(" ")
                        val lastName = cleanName.substringAfter(" ", "")
                        db.people.insert(
                            PersonEntity(
                                id = UUID.randomUUID().toString(),
                                displayName = cleanName,
                                relationCode = null,
                                createdAtEpochMillis = now,
                                updatedAtEpochMillis = now,
                                firstName = firstName,
                                lastName = lastName
                            )
                        )
                    }
                    status = "عضو اشخاص ثبت شد."
                    showPersonDialog = false
                } catch (_: Exception) {
                    status = "ثبت عضو اشخاص انجام نشد."
                }
            }
        }
    }
    editingPersonProfile?.let { person ->
        EditPersonProfileDialog(
            person = person,
            onDismiss = { editingPersonProfile = null },
            onSave = { updated ->
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            database?.people?.update(updated) ?: error("گاوصندوق قفل است")
                        }
                        editingPersonProfile = null
                        status = "پروفایل شخص به‌روزرسانی شد."
                    } catch (_: Exception) {
                        status = "ذخیره پروفایل شخص انجام نشد."
                    }
                }
            }
        )
    }

    viewerFileId?.let { imageId ->
        val documentId = files.firstOrNull { it.id == imageId }?.documentId
        DocumentImageViewer(
            files = files.filter { it.documentId == documentId && it.mimeType.startsWith("image/") },
            initialFileId = imageId,
            session = session,
            attachmentStore = attachmentStore,
            onDismiss = { viewerFileId = null },
            onEdit = {
                viewerFileId = null
                files.firstOrNull { it.id == imageId }?.let(::editImage)
            },
            onShare = { files.firstOrNull { it.id == imageId }?.let(::shareImage) },
            onDelete = {
                viewerFileId = null
                files.firstOrNull { it.id == imageId }?.let { deletingFile = it }
            }
        )
    }
    pendingImageEdit?.let { edit ->
        DocumentImageEditor(
            bitmap = edit.bitmap,
            onCancel = {
                pendingImageEdit = null
            },
            onSave = { editedBitmap ->
                pendingImageEdit = null
                val db = database
                if (db != null) scope.launch {
                    var newId: String? = null
                    try {
                        val bytes = ByteArrayOutputStream().use { output ->
                            check(editedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) { "Image encoding failed" }
                            output.toByteArray()
                        }
                        try {
                            withContext(Dispatchers.IO) {
                                val id = UUID.randomUUID().toString().replace("-", "")
                                newId = id
                                try {
                                    ByteArrayInputStream(bytes).use { edit.encryptedStore.encrypt(edit.vaultSession, id, it) }
                                    val baseName = edit.displayName.substringBeforeLast('.', edit.displayName)
                                    val displayName = if (edit.sourceFileId == null) "$baseName.jpg" else "$baseName - ویرایش‌شده.jpg"
                                    db.documentFiles.insert(DocumentFileEntity(id, edit.documentId, id, displayName, "image/jpeg", bytes.size.toLong(), System.currentTimeMillis()))
                                } catch (failure: Exception) {
                                    edit.encryptedStore.delete(id)
                                    throw failure
                                }
                            }
                        } finally {
                            bytes.fill(0)
                        }
                        status = "تصویر ویرایش و به‌صورت رمزگذاری‌شده ذخیره شد."
                    } catch (_: Exception) {
                        newId?.let { withContext(Dispatchers.IO) { edit.encryptedStore.delete(it) } }
                        status = "ذخیره تصویر ویرایش‌شده انجام نشد."
                    }
                }
            }
        )
    }


}

@Composable
private fun DashboardPage(
    modifier: Modifier, people: List<PersonEntity>, documents: List<DocumentEntity>, files: List<DocumentFileEntity>,
    session: VaultSession, attachmentStore: EncryptedAttachmentStore,
    status: String, onDocuments: () -> Unit, onFamily: () -> Unit, onAddDocument: () -> Unit, onAddPerson: () -> Unit, onLock: () -> Unit,
    onSearch: () -> Unit, onOpenImage: (String) -> Unit,
    onOpenDocument: (DocumentEntity) -> Unit
) {
    var selectedDeckDocumentId by remember { mutableStateOf<String?>(null) }
    val deckDocuments = remember(documents) { documents.sortedByDescending { it.updatedAtEpochMillis } }
    val deckState = rememberLazyListState()
    LaunchedEffect(selectedDeckDocumentId, deckDocuments) {
        val selectedIndex = deckDocuments.indexOfFirst { it.id == selectedDeckDocumentId }
        if (selectedIndex >= 0) deckState.animateScrollToItem(selectedIndex)
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("SHWEN", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("جای امن چیزهای مهم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onSearch) { Text("⌕", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary) }
                    TextButton(onClick = onLock) { ActionButtonText("قفل گاوصندوق") }
                }
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(
                    Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Color(0xFF18382F), Color(0xFF102A23)))
                )
            ) {
                Box(Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 22.dp).size(118.dp).background(Color.White.copy(alpha = 0.045f), CircleShape))
                Box(Modifier.align(Alignment.TopEnd).padding(top = 39.dp, end = 43.dp).size(76.dp).background(Color.White.copy(alpha = 0.045f), CircleShape))
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(7.dp).background(Color(0xFFB69A6B), CircleShape))
                        Text("گاوصندوق خصوصی شما", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelLarge)
                    }
                    Text("جای امن چیزهای مهم.", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                    Text("مدارک و فایل‌های اشخاص، رمزگذاری‌شده و روی همین دستگاه.", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${documents.size} مدرک", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        Text("•", color = Color(0xFFB69A6B))
                        Text("${people.size} شخص", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                SummaryCard("مدرک", documents.size.toString(), Modifier.weight(1f), onDocuments)
                SummaryCard("اشخاص", people.size.toString(), Modifier.weight(1f), onFamily)
                SummaryCard("فایل", files.size.toString(), Modifier.weight(1f), onDocuments)
            }
        }
        item {
            SectionHeading("دسترسی سریع", "کارهای پرکاربرد")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction("＋", "ثبت مدرک", Modifier.weight(1f), onAddDocument)
                QuickAction("♧", "افزودن شخص", Modifier.weight(1f), onAddPerson)
            }
        }
        item {
            SectionHeading("مدارک شما", "کارت‌ها را افقی مرور کن و برای دیدن جزئیات انتخابشان کن")
            if (documents.isEmpty()) {
                EmptyState("هنوز مدرکی ثبت نشده", "اولین مدرک خود را اضافه کن تا اینجا نمایش داده شود.", "ثبت اولین مدرک", onAddDocument)
            } else {
                LazyRow(
                    state = deckState,
                    flingBehavior = rememberSnapFlingBehavior(lazyListState = deckState),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 8.dp)
                ) {
                    items(deckDocuments, key = { it.id }) { doc ->
                        val cover = files.firstOrNull { it.documentId == doc.id && it.id == doc.coverFileId && it.mimeType.startsWith("image/") }
                            ?: files.firstOrNull { it.documentId == doc.id && it.mimeType.startsWith("image/") }
                        DocumentDeckCard(
                            doc, files.count { it.documentId == doc.id }, selectedDeckDocumentId == doc.id,
                            cover, session, attachmentStore,
                            onSelect = { selectedDeckDocumentId = doc.id; onOpenDocument(doc) },
                            onOpenImage = { cover?.let { onOpenImage(it.id) } }
                        )
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("وضعیت گاوصندوق", style = MaterialTheme.typography.titleSmall)
                    Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("این نسخه آزمایشی است؛ تا آماده‌شدن پشتیبان‌گیری و بازیابی، فقط از اطلاعات ساختگی استفاده کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DocumentsPage(
    modifier: Modifier, documents: List<DocumentEntity>, files: List<DocumentFileEntity>,
    people: List<PersonEntity>, documentTypes: List<DocumentTypeEntity>,
    documentFields: Map<String, List<DocumentFieldEntity>>,
    session: VaultSession, attachmentStore: EncryptedAttachmentStore, onAdd: () -> Unit,
    onAttach: (String) -> Unit, selectedDocumentId: String?, onOpenImage: (String) -> Unit,
    onAddContent: (String) -> Unit,
    onFieldActions: (DocumentFieldEntity) -> Unit,
    onCopyAllFields: (List<DocumentFieldEntity>) -> Unit,
    onShareAllFields: (List<DocumentFieldEntity>) -> Unit,
    personName: String?, onClearPerson: () -> Unit,
    onSelectDocument: (DocumentEntity) -> Unit, onBackToList: () -> Unit,
    onToggleFavorite: (DocumentEntity) -> Unit,
    onEditDocument: (DocumentEntity) -> Unit, onDeleteDocument: (DocumentEntity) -> Unit,
    onEditImage: (DocumentFileEntity) -> Unit, onShareImage: (DocumentFileEntity) -> Unit,
    onDeleteImage: (DocumentFileEntity) -> Unit,
    onEditImageMetadata: (DocumentFileEntity) -> Unit,
    onSetCover: (DocumentEntity, DocumentFileEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var resultKind by remember { mutableStateOf(SearchResultKind.ALL) }
    val recentSearches = remember { mutableStateListOf<String>() }
    var filters by remember { mutableStateOf(DocumentLibraryFilters()) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var sortBy by remember { mutableStateOf(DocumentSort.RECENTLY_UPDATED) }
    BackHandler(enabled = selectedDocumentId != null || personName != null) {
        if (selectedDocumentId != null) onBackToList() else onClearPerson()
    }

    val normalizedQuery = normalizeDocumentSearchText(searchQuery)
    val today = remember { java.time.LocalDate.now().toEpochDay() }
    val documentById = remember(documents) { documents.associateBy { it.id } }
    val peopleById = remember(people) { people.associateBy { it.id } }
    val typesById = remember(documentTypes) { documentTypes.associateBy { it.id } }
    val filesByDocument = remember(files) { files.groupBy { it.documentId } }
    val documentSearchIndex = remember(documents, files, peopleById, typesById, documentFields) {
        documents.associate { document ->
            val owner = peopleById[document.ownerPersonId]
            val type = typesById[document.documentTypeId]
            val fields = documentFields[document.id].orEmpty()
            val attachments = filesByDocument[document.id].orEmpty()
            document.id to normalizeDocumentSearchText(
                listOfNotNull(
                    document.title, document.documentNumber, document.issuer, document.notes, document.tagsText, document.categoryKey,
                    owner?.displayName, owner?.relationCode, type?.displayName, type?.stableKey, type?.categoryKey,
                    document.issuedOnEpochDay?.let(ShwenPersianDate::formatEpochDay),
                    document.expiresOnEpochDay?.let(ShwenPersianDate::formatEpochDay)
                ).plus(fields.flatMap { listOf(it.fieldKey, it.displayLabel, it.value) })
                    .plus(attachments.flatMap { listOf(it.displayName, it.mimeType, it.imageNote, it.imageTagsText) })
                    .joinToString(" ")
            )
        }
    }
    val activeFiltersCount = filters.activeCount()
    val matchingDocuments = remember(
        documents, files, people, documentTypes, documentFields, documentSearchIndex, normalizedQuery, filters, today
    ) {
        documents.filter { document ->
            val owner = peopleById[document.ownerPersonId]
            val type = typesById[document.documentTypeId]
            val attachments = filesByDocument[document.id].orEmpty()
            val searchable = documentSearchIndex[document.id].orEmpty()
            val queryMatches = normalizedQuery.isBlank() ||
                normalizedQuery.split(Regex("\\s+")).filter(String::isNotBlank).all { token -> searchable.contains(token) }
            val ownerMatches = filters.ownerId == null || document.ownerPersonId == filters.ownerId
            val typeMatches = filters.typeId == null || document.documentTypeId == filters.typeId
            val categoryMatches = filters.categoryKey == null || document.categoryKey == filters.categoryKey
            val tagMatches = filters.tagQuery.isBlank() ||
                decodeDocumentTags(document.tagsText).any {
                    normalizeDocumentSearchText(it).contains(normalizeDocumentSearchText(filters.tagQuery))
                }
            val favoriteMatches = !filters.favoritesOnly || document.isFavorite
            val imageMatches = !filters.imagesOnly || attachments.any { it.mimeType.startsWith("image/") }
            val filesMatches = !filters.withFilesOnly || attachments.isNotEmpty()
            val expiryMatches = when (filters.expiry) {
                DocumentExpiryFilter.ALL -> true
                DocumentExpiryFilter.EXPIRED -> document.expiresOnEpochDay != null && document.expiresOnEpochDay < today
                DocumentExpiryFilter.EXPIRING_SOON -> document.expiresOnEpochDay != null &&
                    document.expiresOnEpochDay >= today && document.expiresOnEpochDay <= today + 30
                DocumentExpiryFilter.VALID -> document.expiresOnEpochDay == null || document.expiresOnEpochDay > today + 30
            }
            queryMatches && ownerMatches && typeMatches && categoryMatches && tagMatches &&
                favoriteMatches && imageMatches && filesMatches && expiryMatches
        }
    }
    val isSearchingOrFiltering = normalizedQuery.isNotBlank() || activeFiltersCount > 0
    val searchTokens = remember(normalizedQuery) { normalizedQuery.split(Regex("\\s+")).filter(String::isNotBlank).distinct() }
    val matchingFiles = remember(files, matchingDocuments, searchTokens) {
        if (searchTokens.isEmpty()) emptyList() else {
            val allowedIds = matchingDocuments.mapTo(hashSetOf()) { it.id }
            files.filter { file ->
                val searchableFile = normalizeDocumentSearchText(
                    listOf(file.displayName, file.mimeType, file.imageNote, file.imageTagsText).filterNotNull().joinToString(" ")
                )
                file.documentId in allowedIds && searchTokens.all { token -> searchableFile.contains(token) }
            }
        }
    }
    val matchingCustomFields = remember(matchingDocuments, documentFields, searchTokens) {
        if (searchTokens.isEmpty()) emptyList()
        else {
            matchingDocuments.flatMap { document ->
                documentFields[document.id].orEmpty()
                    .filter { field ->
                        val fieldText = normalizeDocumentSearchText(
                            listOf(field.fieldKey, field.displayLabel, field.value).joinToString(" ")
                        )
                        searchTokens.all { token -> fieldText.contains(token) }
                    }
                    .map { field -> document to field }
            }
        }
    }
    val sortedMatchingDocuments = remember(matchingDocuments, sortBy) {
        when (sortBy) {
            DocumentSort.RECENTLY_UPDATED -> matchingDocuments.sortedByDescending { it.updatedAtEpochMillis }
            DocumentSort.TITLE -> matchingDocuments.sortedBy { normalizeDocumentSearchText(it.title) }
            DocumentSort.EXPIRY -> matchingDocuments.sortedWith(compareBy<DocumentEntity> { it.expiresOnEpochDay ?: Long.MAX_VALUE })
        }
    }
    val sortedAllDocuments = remember(documents, sortBy) {
        when (sortBy) {
            DocumentSort.RECENTLY_UPDATED -> documents.sortedByDescending { it.updatedAtEpochMillis }
            DocumentSort.TITLE -> documents.sortedBy { normalizeDocumentSearchText(it.title) }
            DocumentSort.EXPIRY -> documents.sortedWith(compareBy<DocumentEntity, Long?>(nullsLast()) { it.expiresOnEpochDay })
        }
    }
    val recentDocuments = remember(documents) {
        if (documents.any { it.lastViewedAtEpochMillis != null }) {
            documents.filter { it.lastViewedAtEpochMillis != null }
                .sortedByDescending { it.lastViewedAtEpochMillis }.take(5)
        } else documents.sortedByDescending { it.createdAtEpochMillis }.take(5)
    }
    val favoriteDocuments = remember(documents) { documents.filter { it.isFavorite }.sortedByDescending { it.updatedAtEpochMillis }.take(6) }
    val selectedDocument = selectedDocumentId?.let { documentById[it] }

    if (selectedDocument != null) {
        Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackToList) { Text("→", style = MaterialTheme.typography.headlineMedium) }
                Column(Modifier.weight(1f)) {
                    Text("جزئیات مدرک", style = MaterialTheme.typography.titleLarge)
                    Text(selectedDocument.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onToggleFavorite(selectedDocument) }) {
                    Text(if (selectedDocument.isFavorite) "★" else "☆", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                }
                var detailMenu by remember(selectedDocument.id) { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { detailMenu = true }) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                    DropdownMenu(expanded = detailMenu, onDismissRequest = { detailMenu = false }) {
                        DropdownMenuItem(text = { Text("ویرایش مدرک") }, onClick = { detailMenu = false; onEditDocument(selectedDocument) })
                        DropdownMenuItem(text = { Text("حذف مدرک", color = MaterialTheme.colorScheme.error) }, onClick = { detailMenu = false; onDeleteDocument(selectedDocument) })
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(selectedDocument.title, style = MaterialTheme.typography.headlineSmall)
                            DocumentCategoryBadge(selectedDocument.categoryKey)
                            DocumentTagBadges(decodeDocumentTags(selectedDocument.tagsText), maxVisible = 8)
                            Text(
                                listOfNotNull(
                                    people.firstOrNull { it.id == selectedDocument.ownerPersonId }?.displayName,
                                    documentTypes.firstOrNull { it.id == selectedDocument.documentTypeId }?.displayName
                                ).joinToString("  ·  ").ifBlank { "مدرک شخصی" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!selectedDocument.documentNumber.isNullOrBlank()) Text("شماره: ${selectedDocument.documentNumber}", style = MaterialTheme.typography.bodyMedium)
                            if (!selectedDocument.issuer.isNullOrBlank()) Text("صادرکننده: ${selectedDocument.issuer}", style = MaterialTheme.typography.bodySmall)
                            if (selectedDocument.issuedOnEpochDay != null) Text("تاریخ صدور: ${ShwenPersianDate.formatEpochDay(selectedDocument.issuedOnEpochDay)}", style = MaterialTheme.typography.bodySmall)
                            if (selectedDocument.expiresOnEpochDay != null) Text("تاریخ انقضا: ${ShwenPersianDate.formatEpochDay(selectedDocument.expiresOnEpochDay)}", style = MaterialTheme.typography.bodySmall)
                            DocumentTagRow(selectedDocument)
                            val visibleFields = documentFields[selectedDocument.id].orEmpty().sortedBy { it.sortOrder }
                            if (visibleFields.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("اطلاعات اختصاصی", style = MaterialTheme.typography.titleMedium)
                                        Text("${visibleFields.size} فیلد ثبت‌شده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { onCopyAllFields(visibleFields) }) { Text("کپی همه") }
                                    TextButton(onClick = { onShareAllFields(visibleFields) }) { Text("اشتراک") }
                                }
                                visibleFields.forEach { field ->
                                    Card(Modifier.fillMaxWidth().clickable { onFieldActions(field) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)), shape = MaterialTheme.shapes.large) {
                                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(field.displayLabel.ifBlank { field.fieldKey }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(field.value, style = MaterialTheme.typography.bodyLarge)
                                        }
                                    }
                                }
                            }
                            if (!selectedDocument.notes.isNullOrBlank()) Text(selectedDocument.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    SelectedDocumentPanel(
                        selectedDocument, filesByDocument[selectedDocument.id].orEmpty(),
                        session, attachmentStore, onBackToList, onOpenImage, onEditImage, onShareImage, onDeleteImage,
                        showMetadata = false,
                        coverFileId = selectedDocument.coverFileId,
                        onEditImageMetadata = onEditImageMetadata,
                        onSetCover = { file -> onSetCover(selectedDocument, file) }
                    )
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { onAddContent(selectedDocument.id) }, modifier = Modifier.weight(1f)) { ActionButtonText("＋ افزودن") }
                        OutlinedButton(onClick = { onEditDocument(selectedDocument) }, modifier = Modifier.weight(1f)) { ActionButtonText("ویرایش مدرک") }
                    }
                }
            }
        }
        return
    }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                PageHeader(if (personName == null) "مدارک" else "مدارک ${personName}", if (personName == null) "کتابخانه امن اسناد اشخاص" else "مدارک ثبت‌شده به نام این عضو")
            }
            if (personName != null) {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = onAdd) { Text("＋ افزودن مدرک") }
                    TextButton(onClick = onClearPerson) { Text("→  همه مدارک") }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.weight(1f).height(52.dp),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                shape = MaterialTheme.shapes.large,
                placeholder = { Text("جست‌وجو", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Text("⌕", style = MaterialTheme.typography.titleLarge) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) IconButton(onClick = { searchQuery = "" }) { Text("×") }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    val query = searchQuery.trim()
                    if (query.isNotBlank()) {
                        recentSearches.remove(query)
                        recentSearches.add(0, query)
                        while (recentSearches.size > 6) recentSearches.removeAt(recentSearches.lastIndex)
                    }
                })
            )
            Box {
                IconButton(onClick = { showSortMenu = true }) { Text("⇅", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    DropdownMenuItem(text = { Text("آخرین تغییر") }, onClick = { sortBy = DocumentSort.RECENTLY_UPDATED; showSortMenu = false })
                    DropdownMenuItem(text = { Text("نام مدرک") }, onClick = { sortBy = DocumentSort.TITLE; showSortMenu = false })
                    DropdownMenuItem(text = { Text("تاریخ انقضا") }, onClick = { sortBy = DocumentSort.EXPIRY; showSortMenu = false })
                }
            }
            BadgedBox(badge = { if (activeFiltersCount > 0) Badge { Text(activeFiltersCount.toString()) } }) {
                FilledTonalIconButton(onClick = { showFilterSheet = true }) { Text("☷", style = MaterialTheme.typography.titleLarge) }
            }
        }
        if (searchQuery.isBlank() && recentSearches.isNotEmpty() && selectedDocumentId == null) {
            Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("اخیر", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                recentSearches.take(4).forEach { query ->
                    SuggestionChip(onClick = { searchQuery = query }, label = { Text(query, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                }
                TextButton(onClick = { recentSearches.clear() }) { Text("پاک‌کردن") }
            }
        }
        if (activeFiltersCount > 0 || searchQuery.isNotBlank()) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${matchingDocuments.size} نتیجه", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = { searchQuery = ""; filters = DocumentLibraryFilters() }) { ActionButtonText("پاک‌کردن جست‌وجو و فیلتر") }
            }
        } else {
            Text("${documents.size} مدرک در گاوصندوق", modifier = Modifier.padding(top = 5.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (activeFiltersCount > 0) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filters.ownerId?.let { id ->
                    FilterChip(selected = true, onClick = { filters = filters.copy(ownerId = null) }, label = { Text("${peopleById[id]?.displayName ?: "عضو"} ×") })
                }
                filters.typeId?.let { id ->
                    FilterChip(selected = true, onClick = { filters = filters.copy(typeId = null) }, label = { Text("${typesById[id]?.displayName ?: "نوع مدرک"} ×") })
                }
                filters.categoryKey?.let { key ->
                    FilterChip(selected = true, onClick = { filters = filters.copy(categoryKey = null) }, label = { Text("${documentCategoryLabel(key)} ×") })
                }
                if (filters.favoritesOnly) FilterChip(selected = true, onClick = { filters = filters.copy(favoritesOnly = false) }, label = { Text("نشان‌شده ×") })
                if (filters.imagesOnly) FilterChip(selected = true, onClick = { filters = filters.copy(imagesOnly = false) }, label = { Text("دارای تصویر ×") })
                if (filters.withFilesOnly) FilterChip(selected = true, onClick = { filters = filters.copy(withFilesOnly = false) }, label = { Text("دارای فایل ×") })
                if (filters.expiry != DocumentExpiryFilter.ALL) FilterChip(
                    selected = true,
                    onClick = { filters = filters.copy(expiry = DocumentExpiryFilter.ALL) },
                    label = { Text(when (filters.expiry) {
                        DocumentExpiryFilter.EXPIRED -> "منقضی‌شده ×"
                        DocumentExpiryFilter.EXPIRING_SOON -> "انقضای نزدیک ×"
                        DocumentExpiryFilter.VALID -> "معتبر ×"
                        else -> "همه"
                    }) }
                )
                if (filters.tagQuery.isNotBlank()) FilterChip(selected = true, onClick = { filters = filters.copy(tagQuery = "") }, label = { Text("برچسب: ${filters.tagQuery} ×") })
            }
        }

        if (documents.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState("هنوز مدرکی نداری", "مدارک هویتی و فایل‌های مهم را اینجا نگهداری کن.", "افزودن مدرک", onAdd)
            }
        } else if (isSearchingOrFiltering) {
            if (normalizedQuery.isNotBlank()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(selected = resultKind == SearchResultKind.ALL, onClick = { resultKind = SearchResultKind.ALL }, label = { Text("همه") })
                    FilterChip(selected = resultKind == SearchResultKind.DOCUMENTS, onClick = { resultKind = SearchResultKind.DOCUMENTS }, label = { Text("مدارک") })
                    FilterChip(selected = resultKind == SearchResultKind.FIELDS, onClick = { resultKind = SearchResultKind.FIELDS }, label = { Text("فیلدها") })
                    FilterChip(selected = resultKind == SearchResultKind.FILES, onClick = { resultKind = SearchResultKind.FILES }, label = { Text("فایل‌ها و تصاویر") })
                }
            }
            if (matchingDocuments.isEmpty() || (resultKind == SearchResultKind.FILES && matchingFiles.isEmpty()) || (resultKind == SearchResultKind.FIELDS && matchingCustomFields.isEmpty())) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState("نتیجه‌ای پیدا نشد", "عبارت جست‌وجو یا فیلترها را تغییر بده.", "پاک‌کردن فیلترها") { searchQuery = ""; filters = DocumentLibraryFilters() }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)) {
                    if ((resultKind == SearchResultKind.ALL || resultKind == SearchResultKind.FILES) && matchingFiles.isNotEmpty()) {
                        item { LibrarySectionHeader("فایل‌ها و تصاویر", "${matchingFiles.size} پیوست منطبق با جست‌وجو") }
                        items(matchingFiles, key = { "file-${it.id}" }) { file ->
                            val parent = documentById[file.documentId]
                            if (parent != null) Card(modifier = Modifier.fillMaxWidth().clickable { onSelectDocument(parent) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                                    Text(if (file.mimeType.startsWith("image/")) "▧" else "▤", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        SearchHighlightText(file.displayName, searchTokens, style = MaterialTheme.typography.titleSmall)
                                        Text(parent.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (!file.imageNote.isNullOrBlank()) Text(file.imageNote!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                                    }
                                    Text("بازکردن", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    if ((resultKind == SearchResultKind.ALL || resultKind == SearchResultKind.FIELDS) && matchingCustomFields.isNotEmpty()) {
                        item {
                            LibrarySectionHeader("فیلدهای سفارشی", "${matchingCustomFields.size} فیلد منطبق با جست‌وجو")
                        }
                        items(
                            matchingCustomFields,
                            key = { (document, field) -> "${document.id}:${field.id}" }
                        ) { (document, field) ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onSelectDocument(document) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f))
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SearchHighlightText(
                                            field.displayLabel.ifBlank { field.fieldKey },
                                            searchTokens,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text("فیلد سفارشی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    SearchHighlightText(field.value, searchTokens, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    SearchHighlightText(document.title, searchTokens, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("مالک: " + (peopleById[document.ownerPersonId]?.displayName ?: "بدون مالک مشخص"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant) }
                    }
                    if (resultKind == SearchResultKind.ALL || resultKind == SearchResultKind.DOCUMENTS) {
                        item {
                            LibrarySectionHeader("مدارک مرتبط", "${sortedMatchingDocuments.size} مدرک منطبق با جست‌وجو و فیلترها")
                        }
                        items(sortedMatchingDocuments, key = { it.id }) { document ->
                        DocumentLibraryRow(
                            document, filesByDocument[document.id].orEmpty(),
                            peopleById[document.ownerPersonId]?.displayName,
                            typesById[document.documentTypeId]?.displayName,
                            session, attachmentStore,
                            onClick = { onSelectDocument(document) },
                            onToggleFavorite = { onToggleFavorite(document) }
                        )
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)) {
                if (favoriteDocuments.isNotEmpty()) {
                    item { LibrarySectionHeader("نشان‌شده‌ها", "مدارک مهم و دسترسی سریع") }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                            items(favoriteDocuments, key = { it.id }) { document ->
                                FavoriteDocumentTile(
                                    document, filesByDocument[document.id].orEmpty().firstOrNull { it.id == document.coverFileId && it.mimeType.startsWith("image/") }
                                        ?: filesByDocument[document.id].orEmpty().firstOrNull { it.mimeType.startsWith("image/") },
                                    session, attachmentStore,
                                    onClick = { onSelectDocument(document) },
                                    onToggleFavorite = { onToggleFavorite(document) }
                                )
                            }
                        }
                    }
                }
                item { LibrarySectionHeader(if (recentDocuments.any { it.lastViewedAtEpochMillis != null }) "اخیراً بازشده" else "تازه اضافه‌شده", if (recentDocuments.any { it.lastViewedAtEpochMillis != null }) "مدارکی که اخیراً باز کرده‌ای" else "مدارکی که به‌تازگی ثبت شده‌اند") }
                items(recentDocuments, key = { "recent-${it.id}" }) { document ->
                    DocumentLibraryRow(
                        document, filesByDocument[document.id].orEmpty(),
                        peopleById[document.ownerPersonId]?.displayName,
                        typesById[document.documentTypeId]?.displayName,
                        session, attachmentStore,
                        onClick = { onSelectDocument(document) },
                        onToggleFavorite = { onToggleFavorite(document) }
                    )
                }
                item { LibrarySectionHeader("همه مدارک", "${documents.size} مدرک") }
                items(sortedAllDocuments, key = { "all-${it.id}" }) { document ->
                    DocumentLibraryRow(
                        document, filesByDocument[document.id].orEmpty(),
                        peopleById[document.ownerPersonId]?.displayName,
                        typesById[document.documentTypeId]?.displayName,
                        session, attachmentStore,
                        onClick = { onSelectDocument(document) },
                        onToggleFavorite = { onToggleFavorite(document) }
                    )
                }
            }
        }
    }

    if (showFilterSheet) {
        DocumentFilterSheet(
            filters = filters,
            people = people,
            types = documentTypes,
            customCategories = customCategories,
            onChange = { filters = it },
            onClear = { filters = DocumentLibraryFilters() },
            onDismiss = { showFilterSheet = false }
        )
    }
}

private enum class DocumentExpiryFilter { ALL, EXPIRED, EXPIRING_SOON, VALID }
private enum class DocumentSort { RECENTLY_UPDATED, TITLE, EXPIRY }
private enum class SearchResultKind { ALL, DOCUMENTS, FIELDS, FILES }

private data class DocumentLibraryFilters(
    val ownerId: String? = null,
    val typeId: String? = null,
    val categoryKey: String? = null,
    val favoritesOnly: Boolean = false,
    val imagesOnly: Boolean = false,
    val withFilesOnly: Boolean = false,
    val expiry: DocumentExpiryFilter = DocumentExpiryFilter.ALL,
    val tagQuery: String = ""
) {
    fun activeCount(): Int = listOf(
        ownerId != null, typeId != null, categoryKey != null, favoritesOnly,
        imagesOnly, withFilesOnly, expiry != DocumentExpiryFilter.ALL, tagQuery.isNotBlank()
    ).count { it }
}

internal fun normalizeDocumentSearchText(value: String): String = value
    .lowercase()
    .replace('ي', 'ی')
    .replace('ك', 'ک')
    .replace('‌', ' ')
    .map { ch ->
        when (ch) {
            in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
            in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
            else -> ch
        }
    }.joinToString("")
    .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
    .replace(Regex("\\s+"), " ")
    .trim()

@Composable
private fun SearchHighlightText(
    value: String, tokens: List<String>,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = Int.MAX_VALUE
) {
    val normalized = normalizeDocumentSearchText(value)
    val highlightBackground = MaterialTheme.colorScheme.tertiaryContainer
    val highlightForeground = MaterialTheme.colorScheme.onTertiaryContainer
    val highlighted = androidx.compose.ui.text.buildAnnotatedString {
        append(value)
        tokens.forEach { token ->
            if (token.isNotBlank()) {
                var start = 0
                while (start < normalized.length) {
                    val index = normalized.indexOf(token, start)
                    if (index < 0) break
                    val end = (index + token.length).coerceAtMost(value.length)
                    if (index < value.length && end > index) addStyle(
                        androidx.compose.ui.text.SpanStyle(
                            background = highlightBackground,
                            color = highlightForeground,
                            fontWeight = FontWeight.Bold
                        ), index, end
                    )
                    start = index + token.length
                }
            }
        }
    }
    Text(highlighted, style = style, color = color, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun LibrarySectionHeader(title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DocumentLibraryRow(
    document: DocumentEntity,
    attachments: List<DocumentFileEntity>,
    ownerName: String?,
    typeName: String?,
    session: VaultSession,
    attachmentStore: EncryptedAttachmentStore,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val cover = attachments.firstOrNull { it.id == document.coverFileId && it.mimeType.startsWith("image/") }
        ?: attachments.firstOrNull { it.mimeType.startsWith("image/") }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (cover != null) {
                AttachmentImageThumbnail(cover, session, attachmentStore, width = 72.dp, height = 88.dp)
            } else {
                Box(
                    Modifier.size(72.dp, 88.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(document.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                DocumentCategoryBadge(document.categoryKey, compact = true)
                Text(
                    listOfNotNull(ownerName, typeName).joinToString(" · ").ifBlank { "مدرک شخصی" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    document.expiresOnEpochDay?.let { "انقضا: ${ShwenPersianDate.formatEpochDay(it)}" }
                        ?: document.issuedOnEpochDay?.let { "صدور: ${ShwenPersianDate.formatEpochDay(it)}" }
                        ?: "بدون تاریخ ثبت‌شده",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("${attachments.size} فایل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                DocumentTagBadges(decodeDocumentTags(document.tagsText), maxVisible = 3, compact = true)
            }
            IconButton(onClick = onToggleFavorite) {
                Text(if (document.isFavorite) "★" else "☆", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun FavoriteDocumentTile(
    document: DocumentEntity,
    cover: DocumentFileEntity?,
    session: VaultSession,
    attachmentStore: EncryptedAttachmentStore,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Card(
        modifier = Modifier.width(248.dp).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (cover != null) AttachmentImageThumbnail(cover, session, attachmentStore, width = 68.dp, height = 78.dp)
            else Box(Modifier.size(68.dp, 78.dp).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(document.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                DocumentCategoryBadge(document.categoryKey, compact = true)
                DocumentTagBadges(decodeDocumentTags(document.tagsText), maxVisible = 2, compact = true)
                TextButton(onClick = onToggleFavorite, contentPadding = PaddingValues(0.dp)) { Text("برداشتن نشان") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentFilterSheet(
    filters: DocumentLibraryFilters,
    people: List<PersonEntity>,
    types: List<DocumentTypeEntity>,
    customCategories: List<DocumentCategoryEntity>,
    onChange: (DocumentLibraryFilters) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val categories = DOCUMENT_CATEGORIES.map { it.key } + customCategories.map { it.key }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 680.dp).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("فیلتر مدارک", style = MaterialTheme.typography.titleLarge)
                    Text("ترکیب چند فیلتر برای رسیدن به مدرک موردنظر", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onClear) { Text("حذف فیلترها") }
            }
            Text("صاحب مدرک", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filters.ownerId == null, onClick = { onChange(filters.copy(ownerId = null)) }, label = { Text("همه") })
                people.forEach { person ->
                    FilterChip(selected = filters.ownerId == person.id, onClick = { onChange(filters.copy(ownerId = if (filters.ownerId == person.id) null else person.id)) }, label = { Text(person.displayName) })
                }
            }
            Text("نوع مدرک", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filters.typeId == null, onClick = { onChange(filters.copy(typeId = null)) }, label = { Text("همه نوع‌ها") })
                types.forEach { type ->
                    FilterChip(selected = filters.typeId == type.id, onClick = { onChange(filters.copy(typeId = if (filters.typeId == type.id) null else type.id)) }, label = { Text(type.displayName) })
                }
            }
            Text("دسته‌بندی", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filters.categoryKey == null, onClick = { onChange(filters.copy(categoryKey = null)) }, label = { Text("همه دسته‌ها") })
                categories.forEach { category ->
                    val option = documentCategory(category)
                    val categoryLabel = customCategories.firstOrNull { it.key == category }?.displayName ?: option.label
                    FilterChip(
                        selected = filters.categoryKey == category,
                        onClick = { onChange(filters.copy(categoryKey = if (filters.categoryKey == category) null else category)) },
                        leadingIcon = { Icon(option.icon, contentDescription = null, tint = option.color, modifier = Modifier.size(16.dp)) },
                        label = { Text(categoryLabel) }
                    )
                }
            }
            Text("وضعیت تاریخ انقضا", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    DocumentExpiryFilter.ALL to "همه",
                    DocumentExpiryFilter.EXPIRED to "منقضی‌شده",
                    DocumentExpiryFilter.EXPIRING_SOON to "انقضای نزدیک",
                    DocumentExpiryFilter.VALID to "معتبر"
                ).forEach { (value, label) ->
                    FilterChip(selected = filters.expiry == value, onClick = { onChange(filters.copy(expiry = value)) }, label = { Text(label) })
                }
            }
            OutlinedTextField(
                value = filters.tagQuery,
                onValueChange = { onChange(filters.copy(tagQuery = it)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("برچسب مدرک") },
                placeholder = { Text("مثلاً هویتی یا شخصی") }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filters.favoritesOnly, onClick = { onChange(filters.copy(favoritesOnly = !filters.favoritesOnly)) }, label = { Text("فقط نشان‌شده‌ها") })
                FilterChip(selected = filters.imagesOnly, onClick = { onChange(filters.copy(imagesOnly = !filters.imagesOnly)) }, label = { Text("دارای تصویر") })
                FilterChip(selected = filters.withFilesOnly, onClick = { onChange(filters.copy(withFilesOnly = !filters.withFilesOnly)) }, label = { Text("دارای فایل") })
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) { Text("نمایش نتایج") }
        }
    }
}

@Composable
private fun FamilyPage(modifier: Modifier, people: List<PersonEntity>, documents: List<DocumentEntity>, session: VaultSession, attachmentStore: EncryptedAttachmentStore, onAdd: () -> Unit, onSelectPerson: (PersonEntity) -> Unit) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        PageHeader("اشخاص", "افرادی که مدارکشان در این گاوصندوق نگهداری می‌شود")
        if (people.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState("هنوز شخصی اضافه نشده", "افراد را معرفی کن و مدارکشان را به نام خودشان ثبت کن.", "افزودن شخص", onAdd)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                item { Text("${people.size} شخص", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(people, key = { it.id }) { person ->
                    val count = documents.count { it.ownerPersonId == person.id }
                    Card(modifier = Modifier.fillMaxWidth().clickable { onSelectPerson(person) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            PersonProfileAvatar(person, session, attachmentStore, Modifier.size(54.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(person.displayName, style = MaterialTheme.typography.titleMedium)
                                Text("${count} مدرک ثبت‌شده", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PersonProfileAvatar(
    person: PersonEntity,
    session: VaultSession,
    attachmentStore: EncryptedAttachmentStore,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(person.id, person.profileImageEncryptedId) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(person.profileImageEncryptedId, session) {
        bitmap = person.profileImageEncryptedId?.let { encryptedId ->
            try {
                withContext(Dispatchers.IO) {
                    attachmentStore.decryptToTemporaryFile(session, encryptedId).use { decrypted ->
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(decrypted.file.absolutePath, bounds)
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                        var sample = 1
                        while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) sample *= 2
                        BitmapFactory.decodeFile(decrypted.file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }
            } catch (_: Exception) { null }
        }
    }
    Surface(modifier = modifier, shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "تصویر ${person.displayName}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(person.displayName.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun SettingsPage(
    modifier: Modifier,
    status: String,
    biometricAvailable: Boolean,
    biometricEnrolled: Boolean,
    appearanceMode: String,
    onAppearanceModeChange: (String) -> Unit,
    onEnableBiometric: () -> Unit,
    onDisableBiometric: () -> Unit,
    onLock: () -> Unit
) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "نامشخص"
        }.getOrDefault("نامشخص")
    }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item { PageHeader("تنظیمات", "مدیریت ظاهر، امنیت و اطلاعات گاوصندوق") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("نمایش و ظاهر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("پوسته برنامه", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "ظاهر برنامه را مستقل از تنظیمات گوشی انتخاب کن.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = appearanceMode == "system",
                                onClick = { onAppearanceModeChange("system") },
                                label = { Text("خودکار") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = appearanceMode == "light",
                                onClick = { onAppearanceModeChange("light") },
                                label = { Text("روشن") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = appearanceMode == "dark",
                                onClick = { onAppearanceModeChange("dark") },
                                label = { Text("تیره") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            when (appearanceMode) {
                                "light" -> "پوسته روشن همیشه فعال می‌ماند."
                                "dark" -> "پوسته تیره همیشه فعال می‌ماند."
                                else -> "پوسته با حالت روشن یا تیره دستگاه هماهنگ می‌شود."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("امنیت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("⌁", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineSmall)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("ورود با اثر انگشت", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    when {
                                        biometricEnrolled -> "فعال است؛ ورود سریع و امن در دسترس است."
                                        biometricAvailable -> "غیرفعال است؛ می‌توانی آن را فعال کنی."
                                        else -> "زیست‌سنجی قوی در این دستگاه در دسترس نیست."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                if (biometricEnrolled) "فعال" else "خاموش",
                                color = if (biometricEnrolled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (biometricEnrolled) {
                            OutlinedButton(onClick = onDisableBiometric, modifier = Modifier.fillMaxWidth()) {
                                ActionButtonText("غیرفعال‌کردن اثر انگشت")
                            }
                        } else {
                            Button(
                                onClick = onEnableBiometric,
                                enabled = biometricAvailable,
                                modifier = Modifier.fillMaxWidth()
                            ) { ActionButtonText("فعال‌سازی اثر انگشت") }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("حریم خصوصی و ذخیره‌سازی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsInfoRow("ذخیره‌سازی", "اطلاعات و فایل‌ها داخل فضای خصوصی و رمزگذاری‌شده برنامه نگهداری می‌شوند.")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsInfoRow("اتصال اینترنت", "برای مشاهده و مدیریت مدارک به اینترنت نیاز نیست.")
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("درباره برنامه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsInfoRow("شوون", "جای امن چیزهای مهم")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsInfoRow("نسخه برنامه", versionName)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = MaterialTheme.shapes.large
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("وضعیت گاوصندوق", style = MaterialTheme.typography.labelLarge)
                    Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            OutlinedButton(onClick = onLock, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                ActionButtonText("قفل‌کردن گاوصندوق")
            }
        }
    }
}

@Composable
private fun SettingsInfoRow(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDocumentDialog(people: List<PersonEntity>, customCategories: List<DocumentCategoryEntity>, enabled: Boolean, onDismiss: () -> Unit, initialOwnerId: String? = null, suggestedTags: List<String> = emptyList(), onAddCategory: (String) -> String, onAddPerson: (String) -> String, pendingPeople: Map<String, PersonEntity>, onSave: (String, String?, String?, String, List<String>, Long?, Long?) -> Unit) {
    var title by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    var categoryKey by remember { mutableStateOf("general") }
    var tags by remember { mutableStateOf(emptyList<String>()) }
    var issued by remember { mutableStateOf("") }
    var expires by remember { mutableStateOf("") }
    var dateError by remember { mutableStateOf<String?>(null) }
    var ownerId by remember { mutableStateOf(initialOwnerId) }
    var menu by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 780.dp).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("ثبت مدرک تازه", style = MaterialTheme.typography.titleLarge)

            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("اطلاعات پایه مدرک را وارد کن. فایل را بعد از ثبت اضافه می‌کنی.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text("عنوان مدرک") }, singleLine = true)
                OutlinedTextField(number, { number = it }, modifier = Modifier.fillMaxWidth(), label = { Text("شماره مدرک (اختیاری)") }, singleLine = true)
                DocumentCategoryPicker(categoryKey, customCategories, { categoryKey = it }, onAddCategory)
                DocumentTagEditor(tags, { tags = it }, suggestedTags)
                ShwenJalaliDateField("تاریخ صدور", issued, { issued = it }, placeholder = "انتخاب تاریخ صدور")
                ShwenJalaliDateField("تاریخ انقضا", expires, { expires = it }, placeholder = "انتخاب تاریخ انقضا")
                dateError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("صاحب مدرک: " + (people.firstOrNull { it.id == ownerId }?.displayName ?: pendingPeople[ownerId]?.displayName ?: "بدون تعیین"))
                }
                if (menu) {
                    SearchableSelectionBottomSheet(
                        title = "انتخاب صاحب مدرک",
                        options = listOf(SearchableSelectionOption("", "بدون تعیین صاحب مدرک")) +
                            people.map { SearchableSelectionOption(it.id, it.displayName) },
                        selectedValue = ownerId.orEmpty(),
                        onSelect = { ownerId = if (it.isBlank()) null else it; menu = false },
                        onDismiss = { menu = false },
                        allowCustomValue = true,
                        customValueHint = "نام شخص جدید",
                        onAddCustomValue = { name -> ownerId = onAddPerson(name); menu = false }
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("انصراف") }
                Button(enabled = enabled && title.isNotBlank(), onClick = {
                try {
                    val issuedDay = ShwenPersianDate.parseToEpochDay(issued)
                    val expiresDay = ShwenPersianDate.parseToEpochDay(expires)
                    require(issuedDay == null || expiresDay == null || expiresDay >= issuedDay) { "تاریخ انقضا نمی‌تواند قبل از تاریخ صدور باشد." }
                    onSave(title.trim(), number.trim().ifBlank { null }, ownerId, categoryKey, tags, issuedDay, expiresDay)
                } catch (error: Exception) {
                    dateError = error.message ?: "تاریخ واردشده معتبر نیست."
                }
            }) { ActionButtonText("ثبت مدرک") }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditDocumentDialog(
    document: DocumentEntity,
    fields: List<DocumentFieldEntity>,
    people: List<PersonEntity>,
    suggestedTags: List<String> = emptyList(),
    customCategories: List<DocumentCategoryEntity>,
    onAddCategory: (String) -> String,
    onAddPerson: (String) -> String,
    pendingPeople: Map<String, PersonEntity>,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (DocumentEntity, List<DocumentFieldEntity>) -> Unit
) {
    var title by remember(document.id) { mutableStateOf(document.title) }
    val customFields = remember(document.id) {
        androidx.compose.runtime.mutableStateListOf<CustomFieldDraft>().apply {
            fields.sortedBy { it.sortOrder }.forEach { add(CustomFieldDraft(it.fieldKey, it.value, CustomFieldType.fromCode(it.fieldType))) }
        }
    }
    var number by remember(document.id) { mutableStateOf(document.documentNumber.orEmpty()) }
    var tags by remember(document.id) { mutableStateOf(decodeDocumentTags(document.tagsText)) }
    var categoryKey by remember(document.id) { mutableStateOf(document.categoryKey) }
    var ownerId by remember(document.id) { mutableStateOf(document.ownerPersonId) }
    var issued by remember(document.id) { mutableStateOf(ShwenPersianDate.formatEpochDay(document.issuedOnEpochDay)) }
    var expires by remember(document.id) { mutableStateOf(ShwenPersianDate.formatEpochDay(document.expiresOnEpochDay)) }
    var menu by remember { mutableStateOf(false) }
    var dateError by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 780.dp).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("ویرایش مدرک", style = MaterialTheme.typography.titleLarge)

            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text("عنوان مدرک") }, singleLine = true)
                OutlinedTextField(number, { number = it }, modifier = Modifier.fillMaxWidth(), label = { Text("شماره مدرک") }, singleLine = true)
                DocumentCategoryPicker(categoryKey, customCategories, { categoryKey = it }, onAddCategory)
                DocumentTagEditor(tags, { tags = it }, suggestedTags)
                OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("صاحب مدرک: " + (people.firstOrNull { it.id == ownerId }?.displayName ?: pendingPeople[ownerId]?.displayName ?: "بدون تعیین"))
                }
                if (menu) {
                    SearchableSelectionBottomSheet(
                        title = "انتخاب صاحب مدرک",
                        options = listOf(SearchableSelectionOption("", "بدون تعیین صاحب مدرک")) +
                            people.map { SearchableSelectionOption(it.id, it.displayName) },
                        selectedValue = ownerId.orEmpty(),
                        onSelect = { ownerId = if (it.isBlank()) null else it; menu = false },
                        onDismiss = { menu = false },
                        allowCustomValue = true,
                        customValueHint = "نام شخص جدید",
                        onAddCustomValue = { name -> ownerId = onAddPerson(name); menu = false }
                    )
                }
                ShwenJalaliDateField("تاریخ صدور", issued, { issued = it }, placeholder = "انتخاب تاریخ صدور")
                ShwenJalaliDateField("تاریخ انقضا", expires, { expires = it }, placeholder = "انتخاب تاریخ انقضا")
                Text("تاریخ‌ها را به شکل سال/ماه/روز وارد کن؛ اعداد فارسی و لاتین پذیرفته می‌شوند.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("فیلدهای اختصاصی", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { customFields.add(CustomFieldDraft("", "")) }) { Text("افزودن فیلد +") }
                }
                if (customFields.isEmpty()) Text("مثلاً کلید «کد ملی» و مقدار شماره ملی را اضافه کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                customFields.forEachIndexed { index, field ->
                    var typeMenuExpanded by remember(index) { mutableStateOf(false) }
                    var yesNoMenuExpanded by remember(index) { mutableStateOf(false) }
                    Column(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.large).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                field.key,
                                { customFields[index] = customFields[index].copy(key = it) },
                                modifier = Modifier.weight(1f),
                                label = { Text("عنوان فیلد") },
                                singleLine = true
                            )
                            IconButton(onClick = { customFields.removeAt(index) }) { Text("×", color = MaterialTheme.colorScheme.error) }
                        }
                        OutlinedButton(onClick = { typeMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("نوع: ${field.type.label}")
                        }
                        if (typeMenuExpanded) {
                            SearchableSelectionBottomSheet(
                                title = "نوع فیلد",
                                options = CustomFieldType.entries.map { SearchableSelectionOption(it.code, it.label) },
                                selectedValue = field.type.code,
                                onSelect = { code ->
                                    CustomFieldType.fromCode(code).let { selected -> customFields[index] = customFields[index].copy(type = selected) }
                                    typeMenuExpanded = false
                                },
                                onDismiss = { typeMenuExpanded = false }
                            )
                        }
                        if (field.type == CustomFieldType.YES_NO) {
                            OutlinedButton(onClick = { yesNoMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(field.value.ifBlank { "انتخاب کنید" })
                            }
                            if (yesNoMenuExpanded) {
                                SearchableSelectionBottomSheet(
                                    title = "انتخاب مقدار",
                                    options = listOf(SearchableSelectionOption("بله", "بله"), SearchableSelectionOption("خیر", "خیر")),
                                    selectedValue = field.value,
                                    onSelect = { customFields[index] = customFields[index].copy(value = it); yesNoMenuExpanded = false },
                                    onDismiss = { yesNoMenuExpanded = false }
                                )
                            }
                        } else if (field.type == CustomFieldType.DATE) {
                            ShwenJalaliDateField("مقدار تاریخ", field.value, { customFields[index] = customFields[index].copy(value = it) })
                        } else {
                            val keyboardType = when (field.type) {
                                CustomFieldType.NUMBER, CustomFieldType.AMOUNT, CustomFieldType.PHONE, CustomFieldType.NATIONAL_ID -> androidx.compose.ui.text.input.KeyboardType.Number
                                CustomFieldType.EMAIL -> androidx.compose.ui.text.input.KeyboardType.Email
                                else -> androidx.compose.ui.text.input.KeyboardType.Text
                            }
                            OutlinedTextField(
                                field.value,
                                { customFields[index] = customFields[index].copy(value = it) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("مقدار") },
                                placeholder = {
                                    if (field.type == CustomFieldType.DATE) Text("۱۴۰۵/۰۱/۱۵")
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
                                singleLine = field.type != CustomFieldType.MULTILINE,
                                minLines = if (field.type == CustomFieldType.MULTILINE) 2 else 1,
                                maxLines = if (field.type == CustomFieldType.MULTILINE) 4 else 1
                            )
                            if (field.type == CustomFieldType.DATE) {
                                Text("تاریخ را به تقویم شمسی وارد کن.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                dateError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("انصراف") }
                Button(enabled = enabled && title.isNotBlank(), onClick = {
                try {
                    val issuedDay = ShwenPersianDate.parseToEpochDay(issued)
                    val expiresDay = ShwenPersianDate.parseToEpochDay(expires)
                    require(issuedDay == null || expiresDay == null || expiresDay >= issuedDay) { "تاریخ انقضا نمی‌تواند قبل از تاریخ صدور باشد." }
                    val validFields = customFields.filter { it.key.isNotBlank() && it.value.isNotBlank() }
                    require(validFields.map { normalizeDocumentSearchText(it.key.trim()) }.distinct().size == validFields.size) { "کلید فیلدهای اختصاصی نباید تکراری باشد." }
                    validFields.filter { it.type == CustomFieldType.DATE }.forEach {
                        require(ShwenPersianDate.parseToEpochDay(it.value) != null) { "مقدار فیلد «${it.key}» باید تاریخ شمسی معتبر باشد." }
                    }
                    validFields.filter { it.type == CustomFieldType.NUMBER || it.type == CustomFieldType.AMOUNT }.forEach { field ->
                        val numericValue = normalizeDocumentSearchText(field.value)
                            .replace('٫', '.')
                            .replace(Regex("[,،٬\\s]"), "")
                        val pattern = if (field.type == CustomFieldType.NUMBER) Regex("\\d+") else Regex("\\d+(\\.\\d+)?")
                        require(pattern.matches(numericValue)) { "مقدار فیلد «${field.key}» باید عددی باشد." }
                    }
                    val storedFields = validFields.mapIndexed { index, field ->
                        DocumentFieldEntity(
                            UUID.randomUUID().toString(), document.id, field.key.trim(), field.key.trim(),
                            field.value.trim(), index, field.type.code
                        )
                    }
                    onSave(document.copy(
                        title = title.trim(),
                        documentNumber = number.trim().ifBlank { null },
                        ownerPersonId = ownerId,
                        categoryKey = categoryKey,
                        issuedOnEpochDay = issuedDay,
                        expiresOnEpochDay = expiresDay,
                        tagsText = encodeDocumentTags(tags),
                        updatedAtEpochMillis = System.currentTimeMillis()
                    ), storedFields)
                } catch (error: Exception) {
                    dateError = error.message ?: "تاریخ واردشده معتبر نیست."
                }
            }) { Text("ذخیره تغییرات") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCustomFieldBottomSheet(documentId: String, existingFields: List<DocumentFieldEntity>, onDismiss: () -> Unit, onSave: (DocumentFieldEntity) -> Unit) {
    var key by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(CustomFieldType.TEXT) }
    var typeMenu by remember { mutableStateOf(false) }
    var yesNoMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("فیلد سفارشی جدید", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(key, { key = it; error = null }, modifier = Modifier.fillMaxWidth(), label = { Text("عنوان فیلد") }, singleLine = true)
            OutlinedButton(onClick = { typeMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("نوع فیلد: ${type.label}") }
            if (typeMenu) {
                SearchableSelectionBottomSheet(
                    title = "نوع فیلد",
                    options = CustomFieldType.entries.map { SearchableSelectionOption(it.code, it.label) },
                    selectedValue = type.code,
                    onSelect = { code -> type = CustomFieldType.fromCode(code); value = ""; typeMenu = false },
                    onDismiss = { typeMenu = false }
                )
            }
            when (type) {
                CustomFieldType.DATE -> ShwenJalaliDateField("مقدار تاریخ", value, { value = it; error = null })
                CustomFieldType.YES_NO -> {
                    OutlinedButton(onClick = { yesNoMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(value.ifBlank { "انتخاب کنید" }) }
                    if (yesNoMenu) {
                        SearchableSelectionBottomSheet(
                            title = "انتخاب مقدار",
                            options = listOf(SearchableSelectionOption("بله", "بله"), SearchableSelectionOption("خیر", "خیر")),
                            selectedValue = value,
                            onSelect = { value = it; yesNoMenu = false },
                            onDismiss = { yesNoMenu = false }
                        )
                    }
                }
                else -> OutlinedTextField(value, { value = it; error = null }, modifier = Modifier.fillMaxWidth(), label = { Text("مقدار") }, minLines = if (type == CustomFieldType.MULTILINE) 2 else 1, maxLines = if (type == CustomFieldType.MULTILINE) 4 else 1, keyboardOptions = KeyboardOptions(keyboardType = when (type) { CustomFieldType.NUMBER, CustomFieldType.AMOUNT, CustomFieldType.PHONE, CustomFieldType.NATIONAL_ID -> androidx.compose.ui.text.input.KeyboardType.Number; CustomFieldType.EMAIL -> androidx.compose.ui.text.input.KeyboardType.Email; else -> androidx.compose.ui.text.input.KeyboardType.Text }))
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(onClick = {
                try {
                    require(key.isNotBlank()) { "عنوان فیلد را وارد کن." }
                    require(value.isNotBlank()) { "مقدار فیلد را وارد کن." }
                    val normalizedKey = normalizeDocumentSearchText(key.trim())
                    require(existingFields.none { normalizeDocumentSearchText(it.fieldKey) == normalizedKey }) { "این عنوان قبلاً برای مدرک ثبت شده است." }
                    if (type == CustomFieldType.DATE) require(ShwenPersianDate.parseToEpochDay(value) != null) { "تاریخ شمسی معتبر انتخاب کن." }
                    onSave(DocumentFieldEntity(UUID.randomUUID().toString(), documentId, key.trim(), key.trim(), value.trim(), existingFields.size, type.code))
                } catch (failure: Exception) { error = failure.message ?: "اطلاعات فیلد معتبر نیست." }
            }, modifier = Modifier.fillMaxWidth()) { Text("افزودن فیلد") }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditImageMetadataDialog(
    file: DocumentFileEntity,
    onDismiss: () -> Unit,
    onSave: (String, List<String>) -> Unit
) {
    var note by remember(file.id) { mutableStateOf(file.imageNote.orEmpty()) }
    var tags by remember(file.id) { mutableStateOf(decodeDocumentTags(file.imageTagsText)) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("اطلاعات تصویر", style = MaterialTheme.typography.titleLarge)
            Text(file.displayName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(note, { note = it }, modifier = Modifier.fillMaxWidth(), label = { Text("یادداشت تصویر") }, minLines = 2, maxLines = 4)
            DocumentTagEditor(tags, { tags = it }, emptyList())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("انصراف") }
                Button(onClick = { onSave(note, tags) }, modifier = Modifier.weight(1f)) { Text("ذخیره") }
            }
        }
    }
}

@Composable
private fun AddPersonDialog(enabled: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("افزودن شخص", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نام و نام خانوادگی") }, singleLine = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { ActionButtonText("انصراف") }
                Button(enabled = enabled && name.isNotBlank(), onClick = { onSave(name.trim()) }, modifier = Modifier.weight(1f)) { ActionButtonText("ثبت شخص") }
            }
        }
    }
}

@Composable
private fun PageHeader(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable
private fun QuickAction(symbol: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(symbol, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}
@Composable
private fun DocumentRow(document: DocumentEntity, attachmentCount: Int, onClick: (() -> Unit)?) {
    val rowModifier = if (onClick == null) Modifier else Modifier.clickable { onClick() }
    Row(Modifier.fillMaxWidth().then(rowModifier), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium), contentAlignment = Alignment.Center) {
            Text("▤", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(document.title, style = MaterialTheme.typography.titleMedium)
            Text(if (document.documentNumber.isNullOrBlank()) "مدرک شخصی" else "شماره: ${document.documentNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            DocumentTagRow(document)
        }
        Text("${attachmentCount} فایل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable
private fun ActionButtonText(value: String) {
    Text(value, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun EmptyState(title: String, description: String, action: String, onAction: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(64.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Text("▤", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { ActionButtonText(action) }
    }
}

@Composable
private fun DocumentDeckCard(document: DocumentEntity, fileCount: Int, selected: Boolean, previewFile: DocumentFileEntity?, session: VaultSession, attachmentStore: EncryptedAttachmentStore, onSelect: () -> Unit, onOpenImage: () -> Unit) {
    Card(
        modifier = Modifier.width(if (selected) 252.dp else 236.dp).height(326.dp).animateContentSize().clickable(onClick = onSelect),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (previewFile != null) {
                    AttachmentImageThumbnail(previewFile, session, attachmentStore, onClick = onOpenImage, width = 236.dp, height = 218.dp)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("▤", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
                        Text("تصویر مدرک اضافه نشده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(document.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                Text(
                    if (document.documentNumber.isNullOrBlank()) "مدرک شخصی" else "شماره: ${document.documentNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text("${fileCount} فایل  ·  ${decodeDocumentTags(document.tagsText).size} برچسب", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun SelectedDocumentPanel(
    document: DocumentEntity, files: List<DocumentFileEntity>, session: VaultSession,
    attachmentStore: EncryptedAttachmentStore, onOpenAll: () -> Unit, onOpenImage: (String) -> Unit,
    onEditImage: (DocumentFileEntity) -> Unit = {},
    onShareImage: (DocumentFileEntity) -> Unit = {},
    onDeleteImage: (DocumentFileEntity) -> Unit = {},
    showMetadata: Boolean = true,
    coverFileId: String? = null,
    onEditImageMetadata: (DocumentFileEntity) -> Unit = {},
    onSetCover: (DocumentFileEntity) -> Unit = {}
) {
    Card(modifier = Modifier.animateContentSize(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showMetadata) {
                Text("مدرک انتخاب‌شده", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(document.title, style = MaterialTheme.typography.headlineSmall)
                if (!document.documentNumber.isNullOrBlank()) Text("شماره: " + document.documentNumber, style = MaterialTheme.typography.bodyMedium)
                if (document.issuedOnEpochDay != null) Text("تاریخ صدور: ${ShwenPersianDate.formatEpochDay(document.issuedOnEpochDay)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (document.expiresOnEpochDay != null) Text("تاریخ انقضا: ${ShwenPersianDate.formatEpochDay(document.expiresOnEpochDay)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DocumentTagRow(document)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(if (files.isEmpty()) "هنوز فایلی برای این مدرک ثبت نشده." else "فایل‌های پیوست", style = MaterialTheme.typography.titleSmall)
            AttachmentGallery(files, session, attachmentStore, onOpenImage, onEditImage, onShareImage, onDeleteImage, coverFileId, onEditImageMetadata, onSetCover)
            if (showMetadata) TextButton(onClick = onOpenAll, modifier = Modifier.align(Alignment.End)) { ActionButtonText("رفتن به همه مدارک") }
        }
    }
}

@Composable
private fun AttachmentGallery(
    files: List<DocumentFileEntity>,
    session: VaultSession,
    attachmentStore: EncryptedAttachmentStore,
    onOpenImage: (String) -> Unit,
    onEditImage: (DocumentFileEntity) -> Unit = {},
    onShareImage: (DocumentFileEntity) -> Unit = {},
    onDeleteImage: (DocumentFileEntity) -> Unit = {},
    coverFileId: String? = null,
    onEditImageMetadata: (DocumentFileEntity) -> Unit = {},
    onSetCover: (DocumentFileEntity) -> Unit = {}
) {
    val imageFiles = files.filter { it.mimeType.startsWith("image/") }
    val otherFiles = files.filterNot { it.mimeType.startsWith("image/") }

    if (files.isEmpty()) {
        Text("هنوز فایلی برای این مدرک ثبت نشده.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }

    if (imageFiles.isNotEmpty()) {
        Text("تصاویر مدرک", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(imageFiles, key = { it.id }) { file ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AttachmentImageThumbnail(file, session, attachmentStore, onClick = { onOpenImage(file.id) })
                    if (!file.imageNote.isNullOrBlank()) Text(file.imageNote!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(112.dp))
                    val imageTags = decodeDocumentTags(file.imageTagsText)
                    if (imageTags.isNotEmpty()) Text(imageTags.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(112.dp))
                    var menuExpanded by remember(file.id) { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(text = { Text("ویرایش و برش") }, onClick = { menuExpanded = false; onEditImage(file) })
                            DropdownMenuItem(text = { Text("یادداشت و برچسب") }, onClick = { menuExpanded = false; onEditImageMetadata(file) })
                            DropdownMenuItem(text = { Text(if (coverFileId == file.id) "تصویر نمایشی فعلی" else "انتخاب به‌عنوان تصویر نمایشی") }, enabled = coverFileId != file.id, onClick = { menuExpanded = false; onSetCover(file) })
                            DropdownMenuItem(text = { Text("اشتراک‌گذاری") }, onClick = { menuExpanded = false; onShareImage(file) })
                            DropdownMenuItem(text = { Text("حذف تصویر", color = MaterialTheme.colorScheme.error) }, onClick = { menuExpanded = false; onDeleteImage(file) })
                        }
                    }
                }
            }
        }
    }
    if (otherFiles.isNotEmpty()) {
        Text("فایل‌های دیگر", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        otherFiles.forEach { file ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("▧", color = MaterialTheme.colorScheme.primary)
                Text(file.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AttachmentImageThumbnail(
    file: DocumentFileEntity,
    session: VaultSession,
    attachmentStore: EncryptedAttachmentStore,
    onClick: (() -> Unit)? = null,
    width: androidx.compose.ui.unit.Dp = 112.dp,
    height: androidx.compose.ui.unit.Dp = 132.dp
) {
    var bitmap by remember(file.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember(file.id) { mutableStateOf(false) }
    LaunchedEffect(file.id, session) {
        try {
            val decoded = withContext(Dispatchers.IO) {
                attachmentStore.decryptToTemporaryFile(session, file.encryptedFileId).use { decrypted ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(decrypted.file.absolutePath, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
                    var sampleSize = 1
                    while (bounds.outWidth / sampleSize > 720 || bounds.outHeight / sampleSize > 960) {
                        sampleSize *= 2
                    }
                    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    BitmapFactory.decodeFile(decrypted.file.absolutePath, options)
                }
            }
            bitmap = decoded
            failed = decoded == null
        } catch (_: Exception) {
            failed = true
        }
    }
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = file.displayName,
            modifier = Modifier.size(width = width, height = height).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            contentScale = ContentScale.Fit
        )
    } else {
        Surface(
            modifier = Modifier.size(width = width, height = height),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(if (failed) "نمایش ناموفق" else "در حال بارگذاری…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DocumentTagRow(document: DocumentEntity) {
    DocumentTagBadges(decodeDocumentTags(document.tagsText), maxVisible = 8)
}

private fun encodeDocumentTags(tags: List<String>): String =
    org.json.JSONArray(tags.map { it.trim() }.filter { it.isNotBlank() }.distinct()).toString()

private fun decodeDocumentTags(raw: String): List<String> = try {
    val json = org.json.JSONArray(raw)
    (0 until json.length()).mapNotNull { json.optString(it).takeIf(String::isNotBlank) }
} catch (_: Exception) { emptyList() }

@Composable
private fun SettingsRow(title: String, description: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


private fun decodeDocumentImage(uri: Uri, context: android.content.Context): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}
