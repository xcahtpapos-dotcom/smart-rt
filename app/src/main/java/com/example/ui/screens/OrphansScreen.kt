package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OrphanEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaSearchBar
import com.example.ui.components.DesaTopAppBar
import com.example.ui.theme.*

@Composable
fun OrphansScreen(
    currentUser: UserEntity,
    orphans: List<OrphanEntity>,
    onBack: () -> Unit,
    onAddOrphan: (name: String, age: String, edu: String, status: String, guardian: String, bansos: String) -> Unit,
    onDeleteOrphan: (Long) -> Unit
) {
    BackHandler(onBack = onBack)
    val isAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedOrphan by remember { mutableStateOf<OrphanEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredList = orphans.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
                it.guardianName.contains(searchQuery, ignoreCase = true) ||
                it.bansosType.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Data Anak Yatim",
                onBackClick = onBack,
                userAvatarUrl = currentUser.avatarUrl,
                userName = currentUser.fullName,
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("btn_add_orphan")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Tambah Data", tint = Color(0xFFEC4899))
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (isAdmin) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = Color(0xFFEC4899),
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
                    text = { Text("Tambah Data", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("fab_add_orphan")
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
                    // Search input matching screenshot: "Cari nama..."
                    DesaSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholderText = "Cari nama..."
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Bansos Info Banner
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFFFDF2F8),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFBCFE8)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolunteerActivism,
                                contentDescription = null,
                                tint = Color(0xFFDB2777),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Data terhubung langsung dengan penyaluran santunan sosial & beasiswa pendidikan desa.",
                                fontSize = 12.sp,
                                color = Color(0xFF9D174D)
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
                    Text(
                        text = "Tidak ada data anak yatim ditemukan",
                        color = Slate500,
                        fontSize = 14.sp
                    )
                }
            } else {
                filteredList.forEach { orphan ->
                    key(orphan.id) {
                        Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedOrphan = orphan }
                            .testTag("orphan_item_${orphan.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Purple initial circle matching screenshot
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEDE9FE)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = orphan.name.take(1).uppercase(),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF7C3AED)
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = orphan.name,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${orphan.age} • ${orphan.education}",
                                    fontSize = 13.sp,
                                    color = Slate500
                                )
                            }

                            // Green SEKOLAH pill matching screenshot
                            val isSchool = orphan.schoolStatus.equals("SEKOLAH", ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSchool) Color(0xFFDCFCE7) else Color(0xFFFEF3C7))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = orphan.schoolStatus.uppercase(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSchool) Color(0xFF15803D) else Color(0xFFB45309)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = Slate300,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(72.dp))
        }
    }

    // Detail Dialog
    selectedOrphan?.let { orphan ->
        AlertDialog(
            onDismissRequest = { selectedOrphan = null },
            title = {
                Text(orphan.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Usia: ${orphan.age}", fontSize = 13.sp)
                    Text("Pendidikan: ${orphan.education}", fontSize = 13.sp)
                    Text("Status: ${orphan.schoolStatus}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D))
                    Text("Wali / Pengasuh: ${orphan.guardianName}", fontSize = 13.sp)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Integrasi Layanan Bansos:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate700)
                    Text(orphan.bansosType, fontSize = 13.sp, color = Color(0xFFDB2777), fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedOrphan = null }) {
                    Text("Tutup", color = Color(0xFFEC4899))
                }
            },
            dismissButton = {
                if (isAdmin) {
                    TextButton(
                        onClick = {
                            onDeleteOrphan(orphan.id)
                            selectedOrphan = null
                        }
                    ) {
                        Text("Hapus", color = Color.Red)
                    }
                }
            }
        )
    }

    // Modal Add Orphan (Admin)
    if (showAddDialog && isAdmin) {
        var name by remember { mutableStateOf("") }
        var age by remember { mutableStateOf("1 Tahun") }
        var edu by remember { mutableStateOf("SD") }
        var status by remember { mutableStateOf("SEKOLAH") }
        var guardian by remember { mutableStateOf("") }
        var bansos by remember { mutableStateOf("Santunan Yatim & Beasiswa Desa") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Data Anak Yatim / Bansos", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Lengkap") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = age,
                        onValueChange = { age = it },
                        label = { Text("Usia (e.g. 7 Tahun)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = edu,
                        onValueChange = { edu = it },
                        label = { Text("Pendidikan (e.g. SD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = status == "SEKOLAH",
                            onClick = { status = "SEKOLAH" },
                            label = { Text("SEKOLAH") }
                        )
                        FilterChip(
                            selected = status == "BELUM SEKOLAH",
                            onClick = { status = "BELUM SEKOLAH" },
                            label = { Text("BELUM SEKOLAH") }
                        )
                    }
                    OutlinedTextField(
                        value = guardian,
                        onValueChange = { guardian = it },
                        label = { Text("Nama Wali / Pendamping") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bansos,
                        onValueChange = { bansos = it },
                        label = { Text("Jenis Bantuan Sosial Terpadu") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddOrphan(name, age, edu, status, guardian.ifBlank { "Wali Desa" }, bansos)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEC4899))
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
