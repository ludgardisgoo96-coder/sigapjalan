package com.example.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.EvidencePhotoStorage
import com.example.data.location.LocationHelper
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintSeverity
import com.example.data.model.LocalUserPreferences
import com.example.data.remote.AppsScriptConfig
import com.example.ui.components.CategoryIconCard
import com.example.ui.components.HazardStripeBar
import com.example.ui.components.UnsplashBannerCarousel
import com.example.ui.components.severityColor
import com.example.ui.components.severityIcon
import com.example.ui.theme.CivicAmberContainer
import com.example.ui.theme.CivicGreenContainer
import com.example.ui.theme.CivicRedContainer
import com.example.ui.theme.GpsBlue
import com.example.ui.theme.OnCivicAmberContainer
import com.example.ui.theme.OnCivicGreenContainer
import com.example.ui.theme.OnCivicRedContainer
import com.example.ui.theme.PuprAmber
import com.example.ui.theme.PuprAmberSoft
import com.example.ui.theme.PuprSlate
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportFormScreen(
    preAllocatedId: String,
    preferences: LocalUserPreferences,
    isSubmitting: Boolean,
    onSubmit: (
        reportId: String,
        category: ComplaintCategory,
        damageType: String,
        severity: ComplaintSeverity,
        roadName: String,
        district: String,
        lat: Double?,
        lng: Double?,
        accuracyMeters: Int?,
        estimatedLength: String,
        description: String,
        localPhotoName: String?,
        reporterName: String,
        reporterPhone: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf(ComplaintCategory.JALAN) }
    var damageType by remember { mutableStateOf(ComplaintCategory.JALAN.quickDamageOptions.first()) }
    var damageMenuExpanded by remember { mutableStateOf(false) }

    var severity by remember { mutableStateOf(ComplaintSeverity.BERAT) }
    var severityMenuExpanded by remember { mutableStateOf(false) }

    var roadName by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var estimatedLength by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    var latText by remember { mutableStateOf("") }
    var lngText by remember { mutableStateOf("") }
    var accuracyMeters by remember { mutableStateOf<Int?>(null) }
    var isFetchingLocation by remember { mutableStateOf(false) }
    var locationStatusMsg by remember { mutableStateOf<String?>(null) }
    var showManualCoord by remember { mutableStateOf(false) }

    var reporterName by remember(preferences.reporterName) {
        mutableStateOf(preferences.reporterName)
    }
    var reporterPhone by remember(preferences.phone) {
        mutableStateOf(preferences.phone)
    }

    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val captureGps: () -> Unit = {
        scope.launch {
            isFetchingLocation = true
            locationStatusMsg = "Mengunci titik GPS presisi…"
            val result = LocationHelper.getCurrentCoordinate(context)
            isFetchingLocation = false
            result.fold(
                onSuccess = { coord ->
                    latText = LocationHelper.format7(coord.lat)
                    lngText = LocationHelper.format7(coord.lng)
                    accuracyMeters = coord.accuracyMeters
                    locationStatusMsg = null
                },
                onFailure = { err ->
                    locationStatusMsg = err.localizedMessage ?: "Gagal mengambil GPS."
                }
            )
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            captureGps()
        } else {
            locationStatusMsg = "Izin lokasi ditolak. Aktifkan izin lokasi atau isi koordinat manual."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && pendingCameraUri != null) {
            selectedPhotoUri = pendingCameraUri
        }
    }

    val launchCamera: () -> Unit = {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                UnsplashBannerCarousel(banners = AppsScriptConfig.UNSPLASH_BANNERS)
            }

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HazardStripeBar()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            // Form Title
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(PuprAmberSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = PuprAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "FORMULIR PENGADUAN KERUSAKAN",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Isi form di bawah dan lampirkan foto kerusakan untuk ditindaklanjuti",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // 1. PILIH JENIS KERUSAKAN *
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionLabel(number = "1.", title = "PILIH JENIS KERUSAKAN", required = true)

                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    val useFourColumns = maxWidth >= 500.dp
                                    if (useFourColumns) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ComplaintCategory.entries.forEach { item ->
                                                CategoryIconCard(
                                                    category = item,
                                                    selected = category == item,
                                                    onClick = {
                                                        category = item
                                                        damageType = item.quickDamageOptions.first()
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    } else {
                                        val entries = ComplaintCategory.entries
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                entries.take(2).forEach { item ->
                                                    CategoryIconCard(
                                                        category = item,
                                                        selected = category == item,
                                                        onClick = {
                                                            category = item
                                                            damageType = item.quickDamageOptions.first()
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                entries.drop(2).forEach { item ->
                                                    CategoryIconCard(
                                                        category = item,
                                                        selected = category == item,
                                                        onClick = {
                                                            category = item
                                                            damageType = item.quickDamageOptions.first()
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Detail Kerusakan dropdown/editable
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Detail Kerusakan *",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    ExposedDropdownMenuBox(
                                        expanded = damageMenuExpanded,
                                        onExpandedChange = { damageMenuExpanded = !damageMenuExpanded }
                                    ) {
                                        OutlinedTextField(
                                            value = damageType,
                                            onValueChange = { if (it.length <= 120) damageType = it },
                                            placeholder = { Text("Pilih atau ketik detail kerusakan…") },
                                            trailingIcon = {
                                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = damageMenuExpanded)
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .menuAnchor(MenuAnchorType.PrimaryEditable)
                                                .testTag("damage_type_input")
                                        )
                                        ExposedDropdownMenu(
                                            expanded = damageMenuExpanded,
                                            onDismissRequest = { damageMenuExpanded = false }
                                        ) {
                                            category.quickDamageOptions.forEach { option ->
                                                DropdownMenuItem(
                                                    text = { Text(option) },
                                                    onClick = {
                                                        damageType = option
                                                        damageMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Tingkat Bahaya *
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Tingkat Bahaya *",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    ExposedDropdownMenuBox(
                                        expanded = severityMenuExpanded,
                                        onExpandedChange = { severityMenuExpanded = !severityMenuExpanded }
                                    ) {
                                        val sevTint = severityColor(severity)
                                        OutlinedTextField(
                                            value = severity.descriptiveLabel,
                                            onValueChange = {},
                                            readOnly = true,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = severityIcon(severity),
                                                    contentDescription = null,
                                                    tint = sevTint
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.ExpandMore,
                                                    contentDescription = null
                                                )
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                                .testTag("severity_selector")
                                        )
                                        ExposedDropdownMenu(
                                            expanded = severityMenuExpanded,
                                            onDismissRequest = { severityMenuExpanded = false }
                                        ) {
                                            ComplaintSeverity.entries.forEach { item ->
                                                val itemTint = severityColor(item)
                                                DropdownMenuItem(
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = severityIcon(item),
                                                            contentDescription = null,
                                                            tint = itemTint
                                                        )
                                                    },
                                                    text = { Text(item.descriptiveLabel) },
                                                    onClick = {
                                                        severity = item
                                                        severityMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. LOKASI JALAN & KOORDINAT GPS *
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionLabel(number = "2.", title = "LOKASI JALAN & KOORDINAT GPS", required = true)

                                OutlinedTextField(
                                    value = roadName,
                                    onValueChange = { if (it.length <= 200) roadName = it },
                                    label = { Text("Nama Jalan / Patokan Lokasi *") },
                                    placeholder = { Text("Contoh: Jl. Timor Raya KM 12 depan pasar") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Filled.LocationOn, contentDescription = null)
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("road_name_input")
                                )

                                OutlinedTextField(
                                    value = district,
                                    onValueChange = { if (it.length <= 120) district = it },
                                    label = { Text("Kecamatan / Desa (Opsional)") },
                                    placeholder = { Text("Contoh: Kec. Kelapa Lima") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Filled.LocationCity, contentDescription = null)
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("district_input")
                                )

                                OutlinedTextField(
                                    value = estimatedLength,
                                    onValueChange = { if (it.length <= 60) estimatedLength = it },
                                    label = { Text("Perkiraan Panjang Kerusakan (Opsional)") },
                                    placeholder = { Text("Contoh: 5 meter atau 3 x 2 m") },
                                    leadingIcon = {
                                        Icon(imageVector = Icons.Filled.Straighten, contentDescription = null)
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("estimated_length_input")
                                )

                                // Crisp GPS Bar matching screenshot
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.LocationOn,
                                                    contentDescription = null,
                                                    tint = PuprAmber,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column {
                                                    Text(
                                                        text = if (latText.isNotBlank() && lngText.isNotBlank()) {
                                                            "GPS: $latText, $lngText"
                                                        } else {
                                                            "Koordinat GPS belum dikunci"
                                                        },
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (accuracyMeters != null) {
                                                        val acc = accuracyMeters!!
                                                        val (bg, fg, label) = when {
                                                            acc <= 20 -> Triple(CivicGreenContainer, OnCivicGreenContainer, "Akurasi ±${acc}m (Baik)")
                                                            acc <= 50 -> Triple(CivicAmberContainer, OnCivicAmberContainer, "Akurasi ±${acc}m (Cukup)")
                                                            else -> Triple(CivicRedContainer, OnCivicRedContainer, "Akurasi ±${acc}m (Lemah)")
                                                        }
                                                        Spacer(modifier = Modifier.height(3.dp))
                                                        Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                                                            Text(
                                                                text = label,
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = fg,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Button(
                                                onClick = {
                                                    if (LocationHelper.hasLocationPermission(context)) {
                                                        captureGps()
                                                    } else {
                                                        locationPermissionLauncher.launch(
                                                            arrayOf(
                                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                                            )
                                                        )
                                                    }
                                                },
                                                enabled = !isFetchingLocation,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = GpsBlue,
                                                    contentColor = Color.White
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.testTag("capture_gps_button")
                                            ) {
                                                if (isFetchingLocation) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        color = Color.White,
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Filled.MyLocation,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isFetchingLocation) "Mencari…" else "Ambil GPS HP",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        }

                                        if (!locationStatusMsg.isNullOrBlank()) {
                                            Text(
                                                text = locationStatusMsg.orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        Text(
                                            text = if (showManualCoord) "Sembunyikan input manual" else "Input / koreksi koordinat manual",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = GpsBlue,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { showManualCoord = !showManualCoord }
                                                .padding(vertical = 2.dp)
                                        )

                                        if (showManualCoord) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedTextField(
                                                    value = latText,
                                                    onValueChange = { latText = it },
                                                    label = { Text("Latitude") },
                                                    placeholder = { Text("-8.5752400") },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                OutlinedTextField(
                                                    value = lngText,
                                                    onValueChange = { lngText = it },
                                                    label = { Text("Longitude") },
                                                    placeholder = { Text("121.2810300") },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. FOTO BUKTI KERUSAKAN
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionLabel(number = "3.", title = "FOTO BUKTI KERUSAKAN", required = false)

                                val dashBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                        .drawBehind {
                                            drawRoundRect(
                                                color = dashBorderColor,
                                                cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                                                style = Stroke(
                                                    width = 1.5.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                                                )
                                            )
                                        }
                                        .padding(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (selectedPhotoUri != null) {
                                            Box(modifier = Modifier.fillMaxWidth()) {
                                                AsyncImage(
                                                    model = selectedPhotoUri,
                                                    contentDescription = "Pratinjau foto bukti",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(190.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                )
                                                IconButton(
                                                    onClick = { selectedPhotoUri = null },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.6f))
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Close,
                                                        contentDescription = "Hapus foto",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(PuprAmberSoft),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PhotoCamera,
                                                    contentDescription = null,
                                                    tint = PuprAmber,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            Text(
                                                text = "Kamera HP / Upload Galeri",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Ambil foto langsung kondisi kerusakan di lapangan atau pilih dari galeri",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = launchCamera,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("camera_photo_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PhotoCamera,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Kamera HP")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    photoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("pick_photo_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PhotoLibrary,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Galeri")
                                            }
                                        }
                                    }
                                }
                            }

                            // Keterangan Tambahan (Opsional)
                            OutlinedTextField(
                                value = description,
                                onValueChange = { if (it.length <= 1500) description = it },
                                label = { Text("Keterangan Tambahan (Opsional)") },
                                placeholder = { Text("Misal: Sudah menimbulkan korban pengendara motor / rawan longsor susulan") },
                                minLines = 2,
                                maxLines = 5,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("complaint_description_input")
                            )

                            // 4. KONTAK PELAPOR *
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SectionLabel(number = "4.", title = "KONTAK PELAPOR", required = true)

                                    OutlinedTextField(
                                        value = reporterName,
                                        onValueChange = { if (it.length <= 80) reporterName = it },
                                        label = { Text("Nama Lengkap *") },
                                        placeholder = { Text("Masukkan nama lengkap Anda") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Filled.Person, contentDescription = null)
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("reporter_name_input")
                                    )

                                    OutlinedTextField(
                                        value = reporterPhone,
                                        onValueChange = { if (it.length <= 25) reporterPhone = it },
                                        label = { Text("Nomor WhatsApp Aktif *") },
                                        placeholder = { Text("Contoh: 081234567890") },
                                        leadingIcon = {
                                            Icon(imageVector = Icons.Filled.Phone, contentDescription = null)
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("reporter_phone_input")
                                    )
                                }
                            }

                            if (validationError != null) {
                                Text(
                                    text = validationError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Button(
                                onClick = {
                                    val cleanRoad = roadName.trim()
                                    val cleanDamageType = damageType.trim()
                                    val cleanName = reporterName.trim()
                                    val cleanPhone = reporterPhone.trim()
                                    val parsedLat = latText.trim().replace(',', '.').toDoubleOrNull()?.let {
                                        if (it in -90.0..90.0) LocationHelper.round7(it) else null
                                    }
                                    val parsedLng = lngText.trim().replace(',', '.').toDoubleOrNull()?.let {
                                        if (it in -180.0..180.0) LocationHelper.round7(it) else null
                                    }

                                    when {
                                        cleanDamageType.length < 3 ->
                                            validationError = "Detail kerusakan wajib diisi (minimal 3 karakter)."
                                        cleanRoad.length < 3 ->
                                            validationError = "Nama jalan / patokan lokasi minimal 3 karakter."
                                        (latText.isNotBlank() || lngText.isNotBlank()) && (parsedLat == null || parsedLng == null) ->
                                            validationError = "Format koordinat Latitude/Longitude tidak valid."
                                        cleanName.length < 2 ->
                                            validationError = "Nama lengkap pelapor wajib diisi."
                                        cleanPhone.length < 8 ->
                                            validationError = "Nomor WhatsApp aktif minimal 8 digit."
                                        else -> {
                                            validationError = null
                                            scope.launch {
                                                val savedPhotoName = if (selectedPhotoUri != null) {
                                                    EvidencePhotoStorage.saveEvidencePhoto(
                                                        context = context,
                                                        complaintId = preAllocatedId,
                                                        sourceUri = selectedPhotoUri!!
                                                    ).getOrNull()
                                                } else {
                                                    null
                                                }
                                                onSubmit(
                                                    preAllocatedId,
                                                    category,
                                                    cleanDamageType,
                                                    severity,
                                                    cleanRoad,
                                                    district.trim(),
                                                    parsedLat,
                                                    parsedLng,
                                                    accuracyMeters,
                                                    estimatedLength.trim(),
                                                    description.trim(),
                                                    savedPhotoName,
                                                    cleanName,
                                                    cleanPhone
                                                )
                                            }
                                        }
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PuprAmber,
                                    contentColor = PuprSlate
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("submit_complaint_button")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = PuprSlate,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Mengirim Laporan…",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Kirim Pengaduan Kerusakan",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Layanan Pengaduan Kerusakan Infrastruktur — Dinas PUPR",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Laporan Anda tersimpan aman di server dan diteruskan langsung untuk penanganan tim lapangan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(
    number: String,
    title: String,
    required: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$number $title",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (required) {
            Text(
                text = " *",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
