package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CitizenEntity
import com.example.data.model.UserEntity
import com.example.data.sync.SyncStatus
import com.example.ui.components.DesaSearchBar
import com.example.ui.components.DesaTopAppBar
import com.example.ui.theme.*

@Composable
fun CitizenListScreen(
    citizens: List<CitizenEntity>,
    currentUser: UserEntity,
    onBack: () -> Unit,
    onAddCitizen: (
        name: String,
        nik: String,
        noKk: String,
        address: String,
        rt: String,
        rw: String,
        familyRatio: String,
        gender: String,
        birthInfo: String,
        occupation: String,
        religion: String,
        bansos: String
    ) -> Unit,
    onUpdateCitizen: (
        citizen: CitizenEntity,
        name: String,
        nik: String,
        noKk: String,
        address: String,
        rt: String,
        rw: String,
        familyRatio: String,
        gender: String,
        birthInfo: String,
        occupation: String,
        religion: String,
        bansos: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteCitizen: (CitizenEntity) -> Unit,
    onSyncCloud: () -> Unit = {},
    syncStatus: SyncStatus = SyncStatus.Idle
) {
    BackHandler(onBack = onBack)
    val isAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedCitizen by remember { mutableStateOf<CitizenEntity?>(null) }
    var editingCitizen by remember { mutableStateOf<CitizenEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredList = citizens.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
            it.address.contains(searchQuery, ignoreCase = true) ||
            (isAdmin && it.nik.contains(searchQuery))
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Daftar Warga",
                onBackClick = onBack,
                userAvatarUrl = currentUser.avatarUrl,
                userName = currentUser.fullName,
                actions = {
                    IconButton(
                        onClick = onSyncCloud,
                        modifier = Modifier.testTag("btn_sync_cloud_citizens")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Sinkronisasi Cloud",
                            tint = VillageGreen
                        )
                    }
                    if (isAdmin) {
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("btn_add_citizen")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = "Tambah Warga",
                                tint = VillageGreen
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (isAdmin) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = VillageGreen,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Tambah Warga", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("fab_add_warga")
                )
            }
        },
        containerColor = Slate50
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DesaSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholderText = "Cari nama atau wilayah...",
                    modifier = Modifier.padding(bottom = 10.dp)
                )

                // Clear distinction banner: Official Citizen Registry (Admin-only input)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isAdmin) Color(0xFFECFDF5) else Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, if (isAdmin) Color(0xFFA7F3D0) else Slate200),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .testTag("banner_citizens_admin_only")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isAdmin) Icons.Default.AdminPanelSettings else Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = if (isAdmin) Color(0xFF047857) else VillageGreenDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isAdmin) {
                                "Data Kependudukan Resmi Desa • Hanya Admin yang dapat menambah, mengubah, atau menghapus data warga."
                            } else {
                                "Data Warga Resmi Desa • Informasi kependudukan hanya diisi dan dikelola oleh Admin (terpisah dari akun Pengguna)."
                            },
                            fontSize = 11.sp,
                            color = Slate700,
                            lineHeight = 16.sp
                        )
                    }
                }

                // Cloud Sync Status Pill / Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = when (syncStatus) {
                        is SyncStatus.Syncing -> Color(0xFFEFF6FF)
                        is SyncStatus.Success -> Color(0xFFECFDF5)
                        is SyncStatus.Error -> Color(0xFFFFF1F2)
                        else -> Color(0xFFF1F5F9)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSyncCloud() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            when (syncStatus) {
                                is SyncStatus.Syncing -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF2563EB)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = syncStatus.message,
                                        fontSize = 11.sp,
                                        color = Color(0xFF1D4ED8),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                is SyncStatus.Success -> {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = Color(0xFF059669),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Sinkron Cloud: ${syncStatus.timestamp}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF047857),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                is SyncStatus.Error -> {
                                    Icon(
                                        imageVector = Icons.Default.CloudOff,
                                        contentDescription = null,
                                        tint = Color(0xFFE11D48),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Gagal sinkron (Ketuk untuk ulang)",
                                        fontSize = 11.sp,
                                        color = Color(0xFFBE123C),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.Default.CloudQueue,
                                        contentDescription = null,
                                        tint = Slate500,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Cloud Firestore Aktif (${citizens.size} warga)",
                                        fontSize = 11.sp,
                                        color = Slate600,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Sinkronkan",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = VillageGreenDark
                        )
                    }
                }
            }

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = null,
                            tint = Slate400,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (isAdmin) {
                                "Belum ada data warga. Ketuk + Tambah Warga untuk mengisi."
                            } else {
                                "Belum ada data warga yang dicatat oleh Admin."
                            },
                            color = Slate500,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                filteredList.forEach { citizen ->
                    key(citizen.id) {
                        CitizenCardItem(
                            citizen = citizen,
                            onClick = { selectedCitizen = citizen }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(72.dp))
        }
    }

    // Citizen Detail Dialog
    selectedCitizen?.let { citizen ->
        AlertDialog(
            onDismissRequest = { selectedCitizen = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(VillageGreenLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = citizen.name.take(1).uppercase(),
                            color = VillageGreenDeep,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(citizen.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Data Warga Resmi (Admin)", fontSize = 12.sp, color = VillageGreenDark)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isAdmin) {
                        DetailRow("NIK", citizen.nik.ifBlank { "-" })
                        DetailRow("No KK", citizen.noKk.ifBlank { "-" })
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Slate100,
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("citizen_sensitive_hidden_notice")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Slate600,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Informasi sensitif (NIK, No. KK, TTL) hanya dapat dilihat & diisi oleh Admin.",
                                    fontSize = 11.sp,
                                    color = Slate600
                                )
                            }
                        }
                    }
                    DetailRow("Alamat / Dusun", "${citizen.address} (RT ${citizen.rt} / RW ${citizen.rw})")
                    DetailRow("Keluarga (L / P)", citizen.familyRatio.ifBlank { "-" })
                    DetailRow("Jenis Kelamin", citizen.gender.ifBlank { "-" })
                    if (isAdmin) {
                        DetailRow("Tempat, Tgl Lahir", citizen.birthInfo.ifBlank { "-" })
                    }
                    DetailRow("Pekerjaan", citizen.occupation.ifBlank { "-" })
                    DetailRow("Agama", citizen.religion.ifBlank { "-" })
                    DetailRow("Bansos", citizen.bansosStatus.ifBlank { "Non-Bansos" })
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isAdmin) {
                        TextButton(
                            onClick = {
                                val target = citizen
                                selectedCitizen = null
                                editingCitizen = target
                            },
                            modifier = Modifier.testTag("btn_edit_citizen_detail")
                        ) {
                            Text("Edit", color = VillageGreenDark, fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(onClick = { selectedCitizen = null }) {
                        Text("Tutup", color = VillageGreen)
                    }
                }
            },
            dismissButton = {
                if (isAdmin) {
                    TextButton(
                        onClick = {
                            onDeleteCitizen(citizen)
                            selectedCitizen = null
                        },
                        modifier = Modifier.testTag("btn_delete_citizen_detail")
                    ) {
                        Text("Hapus", color = Color.Red)
                    }
                }
            }
        )
    }

    // Add Citizen Dialog (Admin only)
    if (showAddDialog && isAdmin) {
        CitizenFormDialog(
            title = "Tambah Data Warga Baru",
            initialCitizen = null,
            onDismiss = { showAddDialog = false },
            onSave = { name, nik, noKk, address, rt, rw, ratio, gender, birthInfo, occupation, religion, bansos ->
                onAddCitizen(name, nik, noKk, address, rt, rw, ratio, gender, birthInfo, occupation, religion, bansos)
                showAddDialog = false
            }
        )
    }

    // Edit Citizen Dialog (Admin only)
    editingCitizen?.let { target ->
        if (isAdmin) {
            CitizenFormDialog(
                title = "Edit Data Warga",
                initialCitizen = target,
                onDismiss = { editingCitizen = null },
                onSave = { name, nik, noKk, address, rt, rw, ratio, gender, birthInfo, occupation, religion, bansos ->
                    onUpdateCitizen(target, name, nik, noKk, address, rt, rw, ratio, gender, birthInfo, occupation, religion, bansos)
                    editingCitizen = null
                }
            )
        }
    }
}

@Composable
private fun CitizenFormDialog(
    title: String,
    initialCitizen: CitizenEntity?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        nik: String,
        noKk: String,
        address: String,
        rt: String,
        rw: String,
        familyRatio: String,
        gender: String,
        birthInfo: String,
        occupation: String,
        religion: String,
        bansos: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(initialCitizen?.name ?: "") }
    var nik by remember { mutableStateOf(initialCitizen?.nik ?: "") }
    var noKk by remember { mutableStateOf(initialCitizen?.noKk ?: "") }
    var address by remember { mutableStateOf(initialCitizen?.address ?: "") }
    var rt by remember { mutableStateOf(initialCitizen?.rt ?: "01") }
    var rw by remember { mutableStateOf(initialCitizen?.rw ?: "04") }
    var ratio by remember { mutableStateOf(initialCitizen?.familyRatio ?: "1 / 4") }
    var gender by remember { mutableStateOf(initialCitizen?.gender ?: "Laki-laki") }
    var birthInfo by remember { mutableStateOf(initialCitizen?.birthInfo ?: "") }
    var occupation by remember { mutableStateOf(initialCitizen?.occupation ?: "") }
    var religion by remember { mutableStateOf(initialCitizen?.religion ?: "Islam") }
    var bansos by remember { mutableStateOf(initialCitizen?.bansosStatus ?: "Non-Bansos") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Lengkap *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_citizen_name")
                )
                OutlinedTextField(
                    value = nik,
                    onValueChange = { nik = it.filter { ch -> ch.isDigit() }.take(16) },
                    label = { Text("NIK (16 Digit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_citizen_nik")
                )
                OutlinedTextField(
                    value = noKk,
                    onValueChange = { noKk = it.filter { ch -> ch.isDigit() }.take(16) },
                    label = { Text("No. KK (16 Digit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_citizen_nokk")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Dusun / Alamat") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_citizen_address")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rt,
                        onValueChange = { rt = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("RT") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rw,
                        onValueChange = { rw = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("RW") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = ratio,
                    onValueChange = { ratio = it },
                    label = { Text("Jumlah Keluarga (L / P)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Jenis Kelamin", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Slate600)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Laki-laki", "Perempuan").forEach { option ->
                        FilterChip(
                            selected = gender.equals(option, ignoreCase = true),
                            onClick = { gender = option },
                            label = { Text(option, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = birthInfo,
                    onValueChange = { birthInfo = it },
                    label = { Text("Tempat, Tgl Lahir") },
                    placeholder = { Text("contoh: Jepara, 12 Mei 1990") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = occupation,
                    onValueChange = { occupation = it },
                    label = { Text("Pekerjaan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Agama", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Slate600)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Islam", "Kristen", "Katolik", "Hindu", "Buddha", "Konghucu").forEach { rel ->
                        FilterChip(
                            selected = religion.equals(rel, ignoreCase = true),
                            onClick = { religion = rel },
                            label = { Text(rel, fontSize = 12.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = bansos,
                    onValueChange = { bansos = it },
                    label = { Text("Status Bansos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name.trim(),
                            nik.trim(),
                            noKk.trim(),
                            address.trim().ifBlank { "Desa Ukir" },
                            rt.trim().ifBlank { "01" },
                            rw.trim().ifBlank { "04" },
                            ratio.trim().ifBlank { "1 / 4" },
                            gender,
                            birthInfo.trim(),
                            occupation.trim(),
                            religion,
                            bansos.trim().ifBlank { "Non-Bansos" }
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = VillageGreen),
                modifier = Modifier.testTag("btn_save_citizen")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun CitizenCardItem(
    citizen: CitizenEntity,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("citizen_item_${citizen.name.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isA = citizen.name.startsWith("a", ignoreCase = true)
            val circleBg = if (isA) Color(0xFFE8F7F0) else Color(0xFFEFF6FF)
            val textColor = if (isA) Color(0xFF10B981) else Color(0xFF3B82F6)

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(circleBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = citizen.name.take(1).lowercase(),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = citizen.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate900
                    )
                    if (citizen.isVerified) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Verified",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        tint = Slate400,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${citizen.address} (RT ${citizen.rt}/RW ${citizen.rw})",
                        fontSize = 13.sp,
                        color = Slate500
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "${citizen.familyRatio} • ${citizen.bansosStatus}",
                    fontSize = 12.sp,
                    color = Slate400
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Detail",
                tint = Slate300,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 13.sp, color = Slate500)
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Slate900)
    }
}
