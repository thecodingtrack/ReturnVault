package com.returnvault.offline.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview as CameraPreviewUseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.returnvault.offline.data.local.entity.CustomCategoryEntity
import com.returnvault.offline.data.local.entity.FamilyMemberEntity
import com.returnvault.offline.data.local.entity.HsaCategory
import com.returnvault.offline.data.local.entity.HsaPaymentSource
import com.returnvault.offline.domain.rules.ItemCategory
import com.returnvault.offline.domain.rules.RetailerRuleDto
import com.returnvault.offline.domain.rules.ReturnWindowCalculator
import com.returnvault.offline.ui.components.AddCustomCategoryDialog
import com.returnvault.offline.ui.components.AddCustomFieldDialog
import com.returnvault.offline.ui.theme.ReturnVaultTheme
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun ScanReceiptRoute(
    viewModel: ScanReceiptViewModel,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    onOpenPaywall: () -> Unit
) {
    val context = LocalContext.current
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    val members by viewModel.familyMembers.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val imagePath by viewModel.savedImagePath.collectAsStateWithLifecycle()
    val pdfPath by viewModel.savedPdfPath.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.copyUriToInternalReceipts(uri, isPdf = false) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.copyUriToInternalReceipts(uri, isPdf = true) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    ScanReceiptScreen(
        rules = rules,
        members = members,
        customCategories = customCategories,
        hasCameraPermission = hasCameraPermission,
        hasImageAttached = imagePath != null,
        hasPdfAttached = pdfPath != null,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onRequestCameraPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onImageCaptured = viewModel::setCapturedImageFile,
        onPickPhoto = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
        onAddCustomCategory = viewModel::addCustomCategory,
        onSave = { title, retailerId, orderNo, amount, purchaseDate, category, customCatName, customCatDays, isMember, manualDeadline, isHsa, hsaSource, hsaCat, memberId, notes, splits, customFields ->
            viewModel.saveReceipt(
                title = title,
                retailerId = retailerId,
                orderNumber = orderNo,
                amountText = amount,
                purchaseDate = purchaseDate,
                category = category,
                customCategoryName = customCatName,
                customCategoryReturnDays = customCatDays,
                isMember = isMember,
                manualDeadline = manualDeadline,
                isHsaEligible = isHsa,
                hsaPaymentSource = hsaSource,
                hsaCategory = hsaCat,
                familyMemberId = memberId,
                notes = notes,
                splitItems = splits,
                customFields = customFields,
                onSaved = onSaved,
                onLimitReached = onOpenPaywall
            )
        }
    )
}

@Composable
fun ScanReceiptScreen(
    rules: List<RetailerRuleDto>,
    members: List<FamilyMemberEntity>,
    customCategories: List<CustomCategoryEntity> = emptyList(),
    hasCameraPermission: Boolean,
    hasImageAttached: Boolean,
    hasPdfAttached: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onRequestCameraPermission: () -> Unit = {},
    onImageCaptured: (String) -> Unit = {},
    onPickPhoto: () -> Unit = {},
    onPickPdf: () -> Unit = {},
    onAddCustomCategory: (name: String, isHsaEligible: Boolean, defaultReturnDays: Int?) -> Unit = { _, _, _ -> },
    onSave: (
        title: String,
        retailerId: String,
        orderNo: String,
        amount: String,
        purchaseDate: LocalDate,
        category: ItemCategory,
        customCategoryName: String?,
        customCategoryReturnDays: Int?,
        isMember: Boolean,
        manualDeadline: LocalDate?,
        isHsa: Boolean,
        hsaSource: HsaPaymentSource,
        hsaCat: HsaCategory,
        memberId: Long?,
        notes: String,
        splits: List<DraftSplitItem>,
        customFields: List<DraftCustomField>
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showCamera by rememberSaveable { mutableStateOf(false) }
    var showAddCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var showAddFieldDialog by rememberSaveable { mutableStateOf(false) }
    var addCategoryDefaultHsa by rememberSaveable { mutableStateOf(false) }

    var title by rememberSaveable { mutableStateOf("") }
    var selectedRetailerId by rememberSaveable { mutableStateOf("best_buy") }
    var orderNumber by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var purchaseDateIso by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var manualDeadlineIso by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(ItemCategory.GENERAL) }
    var selectedCustomCatId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isMember by rememberSaveable { mutableStateOf(false) }
    var isHsaEligible by rememberSaveable { mutableStateOf(false) }
    var hsaSource by rememberSaveable { mutableStateOf(HsaPaymentSource.REIMBURSE_LATER) }
    var hsaCategory by rememberSaveable { mutableStateOf(HsaCategory.OTC_MEDS) }
    var selectedMemberId by rememberSaveable { mutableStateOf(members.firstOrNull()?.id) }
    var notes by rememberSaveable { mutableStateOf("") }
    val splitItems = remember { mutableStateListOf<DraftSplitItem>() }
    val customFields = remember { mutableStateListOf<DraftCustomField>() }

    val selectedCustomCat = customCategories.firstOrNull { it.id == selectedCustomCatId }
    val purchaseDate = runCatching { LocalDate.parse(purchaseDateIso) }.getOrDefault(LocalDate.now())
    val manualDeadline = manualDeadlineIso.takeIf { it.isNotBlank() }?.let {
        runCatching { LocalDate.parse(it) }.getOrNull()
    }
    val effectiveDeadlineOverride = manualDeadline
        ?: selectedCustomCat?.defaultReturnDays?.let { purchaseDate.plusDays(it.toLong()) }
    val activeRule = rules.firstOrNull { it.id == selectedRetailerId }
    val previewCalc = activeRule?.let {
        ReturnWindowCalculator.calculate(it, purchaseDate, selectedCategory, isMember, effectiveDeadlineOverride)
    }

    val imageCapture = remember { ImageCapture.Builder().build() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add / Scan Receipt") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (hasCameraPermission) showCamera = !showCamera else onRequestCameraPermission()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Camera")
                    }
                    OutlinedButton(onClick = onPickPhoto, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Photo")
                    }
                    OutlinedButton(onClick = onPickPdf, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF")
                    }
                }

                if (showCamera && hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FIT_CENTER
                                }
                                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                                providerFuture.addListener({
                                    val provider = providerFuture.get()
                                    val preview = CameraPreviewUseCase.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    runCatching {
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageCapture
                                        )
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            }
                        )
                        Button(
                            onClick = {
                                val dir = File(context.filesDir, "receipts").apply { mkdirs() }
                                val outFile = File(dir, "scan_${System.currentTimeMillis()}.jpg")
                                val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
                                imageCapture.takePicture(
                                    opts,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                            onImageCaptured(outFile.absolutePath)
                                            showCamera = false
                                        }
                                        override fun onError(exception: ImageCaptureException) {
                                            showCamera = false
                                        }
                                    }
                                )
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp)
                        ) {
                            Text("Capture Receipt")
                        }
                    }
                }

                if (hasImageAttached || hasPdfAttached) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasImageAttached) "Image attached · On-device OCR will run on save" else "PDF invoice attached",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Item / Receipt Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Retailer Rule", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rules, key = { it.id }) { rule ->
                        FilterChip(
                            selected = selectedRetailerId == rule.id,
                            onClick = { selectedRetailerId = rule.id },
                            label = { Text(rule.displayName) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Total ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = orderNumber,
                        onValueChange = { orderNumber = it },
                        label = { Text("Order / Receipt #") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchaseDateIso,
                        onValueChange = { purchaseDateIso = it },
                        label = { Text("Purchase (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = manualDeadlineIso,
                        onValueChange = { manualDeadlineIso = it },
                        label = { Text("Override Cutoff (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Category", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(ItemCategory.GENERAL, ItemCategory.ELECTRONICS, ItemCategory.APPLE)) { cat ->
                        FilterChip(
                            selected = selectedCustomCatId == null && selectedCategory == cat,
                            onClick = {
                                selectedCustomCatId = null
                                selectedCategory = cat
                            },
                            label = { Text(cat.label) }
                        )
                    }
                    items(customCategories, key = { "cc_${it.id}" }) { customCat ->
                        FilterChip(
                            selected = selectedCustomCatId == customCat.id,
                            onClick = {
                                selectedCustomCatId = customCat.id
                                if (customCat.isHsaEligible) isHsaEligible = true
                            },
                            label = { Text(customCat.name) }
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                addCategoryDefaultHsa = false
                                showAddCategoryDialog = true
                            },
                            leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            label = { Text("Add Category") }
                        )
                    }
                }

                if (activeRule?.membershipOption != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(activeRule.membershipOption.label, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isMember, onCheckedChange = { isMember = it })
                    }
                }

                if (previewCalc != null) {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            val deadlineStr = when {
                                previewCalc.isOpenEnded -> "Open-ended guarantee"
                                previewCalc.returnDeadline != null ->
                                    previewCalc.returnDeadline.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
                                else -> "N/A"
                            }
                            Text(
                                text = "Calculated Cutoff: $deadlineStr",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = previewCalc.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HSA / FSA Eligible Expense", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = isHsaEligible, onCheckedChange = { isHsaEligible = it })
                }

                if (isHsaEligible) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(HsaCategory.OTC_MEDS, HsaCategory.VISION, HsaCategory.DENTAL, HsaCategory.MEDICAL)) { hc ->
                            FilterChip(
                                selected = hsaCategory == hc,
                                onClick = { hsaCategory = hc },
                                label = { Text(hc.label) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = {
                                    addCategoryDefaultHsa = true
                                    showAddCategoryDialog = true
                                },
                                leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                                label = { Text("Add HSA Category") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = hsaSource == HsaPaymentSource.HSA_PAID,
                            onClick = { hsaSource = HsaPaymentSource.HSA_PAID },
                            label = { Text("HSA-Paid") }
                        )
                        FilterChip(
                            selected = hsaSource == HsaPaymentSource.REIMBURSE_LATER,
                            onClick = { hsaSource = HsaPaymentSource.REIMBURSE_LATER },
                            label = { Text("Reimburse Later") }
                        )
                    }
                }

                // Itemized Line-Item Splitting
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Itemized Splits (optional)", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { splitItems.add(DraftSplitItem()) }) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("Add Item")
                    }
                }

                splitItems.forEachIndexed { index, item ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = item.description,
                                    onValueChange = { splitItems[index] = item.copy(description = it) },
                                    label = { Text("Item Description") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f)
                                )
                                OutlinedTextField(
                                    value = item.amountText,
                                    onValueChange = { splitItems[index] = item.copy(amountText = it) },
                                    label = { Text("$") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(0.7f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = item.category == ItemCategory.ELECTRONICS,
                                    onClick = {
                                        splitItems[index] = item.copy(
                                            category = if (item.category == ItemCategory.ELECTRONICS) ItemCategory.GENERAL else ItemCategory.ELECTRONICS
                                        )
                                    },
                                    label = { Text("Electronics") }
                                )
                                FilterChip(
                                    selected = item.isHsaEligible,
                                    onClick = { splitItems[index] = item.copy(isHsaEligible = !item.isHsaEligible) },
                                    label = { Text("HSA/FSA Eligible") }
                                )
                            }
                        }
                    }
                }

                // Custom Fields section (add any missing detail)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Custom Fields (optional)", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showAddFieldDialog = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("Add Field")
                    }
                }
                if (customFields.isEmpty()) {
                    Text(
                        text = "Missing a field like Serial Number, Store Location, Warranty Plan #, or Card Last 4? Tap Add Field.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    customFields.forEachIndexed { index, field ->
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = field.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(text = field.value, style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton(onClick = { customFields.removeAt(index) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove field")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (stored locally only)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onSave(
                            title,
                            selectedRetailerId,
                            orderNumber,
                            amountText,
                            purchaseDate,
                            selectedCategory,
                            selectedCustomCat?.name,
                            selectedCustomCat?.defaultReturnDays,
                            isMember,
                            manualDeadline,
                            isHsaEligible,
                            hsaSource,
                            hsaCategory,
                            selectedMemberId,
                            notes,
                            splitItems.toList(),
                            customFields.toList()
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Receipt Locally")
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showAddCategoryDialog) {
        AddCustomCategoryDialog(
            defaultHsaEligible = addCategoryDefaultHsa,
            onDismiss = { showAddCategoryDialog = false },
            onAdd = { name, hsaEligible, returnDays ->
                onAddCustomCategory(name, hsaEligible, returnDays)
                if (hsaEligible) isHsaEligible = true
                showAddCategoryDialog = false
            }
        )
    }

    if (showAddFieldDialog) {
        AddCustomFieldDialog(
            onDismiss = { showAddFieldDialog = false },
            onAdd = { label, value ->
                customFields.add(DraftCustomField(label = label, value = value))
                showAddFieldDialog = false
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ScanReceiptPreview() {
    ReturnVaultTheme {
        ScanReceiptScreen(
            rules = listOf(RetailerRuleDto("best_buy", "Best Buy", standardReturnDays = 15)),
            members = listOf(FamilyMemberEntity(1, "Me")),
            hasCameraPermission = false,
            hasImageAttached = true,
            hasPdfAttached = false,
            onBack = {}
        )
    }
}
