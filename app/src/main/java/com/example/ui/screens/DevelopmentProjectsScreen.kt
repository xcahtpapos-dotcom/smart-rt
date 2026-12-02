package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DevelopmentProjectEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaTopAppBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DevelopmentProjectsScreen(
    currentUser: UserEntity,
    projects: List<DevelopmentProjectEntity>,
    onBack: () -> Unit,
    onAddProject: (title: String, location: String, budget: Long, progress: Int, status: String, targetDate: String, funds: String) -> Unit,
    onUpdateProgress: (project: DevelopmentProjectEntity, progress: Int, status: String) -> Unit
) {
    BackHandler(onBack = onBack)
    val isAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)
    val totalBudget = projects.sumOf { it.budget }
    val completedCount = projects.count { it.status == "SELESAI" }
    val ongoingCount = projects.count { it.status == "BERJALAN" }
    val avgProgress = if (projects.isNotEmpty()) projects.map { it.progressPercent }.average().toInt() else 0

    var projectToEdit by remember { mutableStateOf<DevelopmentProjectEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Pembangunan Desa",
                onBackClick = onBack,
                userAvatarUrl = currentUser.avatarUrl,
                userName = currentUser.fullName,
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("btn_add_project")
                        ) {
                            Icon(Icons.Default.AddBusiness, contentDescription = "Tambah Proyek", tint = VillageGreen)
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
                    text = { Text("Tambah Proyek", fontWeight = FontWeight.Bold) }
                )
            }
        },
        containerColor = Slate50
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Hero Analytics Dashboard Card
            Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF047857),
                                    Color(0xFF10B981)
                                )
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MONITORING PEMBANGUNAN FISIK",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.85f),
                                letterSpacing = 1.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "REAL-TIME",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Rp " + NumberFormat.getNumberInstance(Locale("id", "ID")).format(totalBudget),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Total Alokasi Anggaran Pembangunan TA 2026",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )

                        Spacer(modifier = Modifier.height(18.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Rata-rata Progres", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                                Text("$avgProgress%", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Column {
                                Text("Sedang Berjalan", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                                Text("$ongoingCount Lokasi", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Column {
                                Text("Selesai 100%", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                                Text("$completedCount Lokasi", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }

            Text(
                text = "DAFTAR PROYEK PEMBANGUNAN DESA",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Slate500,
                letterSpacing = 1.sp
            )

            projects.forEach { project ->
                key(project.id) {
                    Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(status = project.status)
                            Text(
                                text = "${project.progressPercent}% Selesai",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (project.progressPercent == 100) Color(0xFF16A34A) else Color(0xFFD97706)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = project.title,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Place, contentDescription = null, tint = Slate400, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = project.location, fontSize = 13.sp, color = Slate600)
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Progress Bar
                        LinearProgressIndicator(
                            progress = { project.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = if (project.progressPercent == 100) Color(0xFF16A34A) else VillageGreen,
                            trackColor = Slate100
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Sumber Dana", fontSize = 11.sp, color = Slate400)
                                Text(project.sourceOfFunds, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Slate700)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Anggaran", fontSize = 11.sp, color = Slate400)
                                Text(
                                    text = "Rp " + NumberFormat.getNumberInstance(Locale("id", "ID")).format(project.budget),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = VillageGreenDeep
                                )
                            }
                        }

                        if (isAdmin) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = Slate100)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { projectToEdit = project }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Perbarui Progres", color = VillageGreenDark, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    // Modal Edit Progress (Admin)
    projectToEdit?.takeIf { isAdmin }?.let { proj ->
        var sliderValue by remember { mutableFloatStateOf(proj.progressPercent.toFloat()) }
        AlertDialog(
            onDismissRequest = { projectToEdit = null },
            title = { Text("Perbarui Progres Pembangunan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(proj.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Progres Saat Ini: ${sliderValue.toInt()}%", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = VillageGreen)
                    Slider(
                        value = sliderValue,
                        onValueChange = { sliderValue = it },
                        valueRange = 0f..100f,
                        steps = 19
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newProg = sliderValue.toInt()
                        val newStatus = if (newProg >= 100) "SELESAI" else "BERJALAN"
                        onUpdateProgress(proj, newProg, newStatus)
                        projectToEdit = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VillageGreen)
                ) {
                    Text("Simpan Perubahan")
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToEdit = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // Modal Add Project (Admin)
    if (showAddDialog && isAdmin) {
        var title by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("") }
        var budgetStr by remember { mutableStateOf("") }
        var progressStr by remember { mutableStateOf("0") }
        var targetDate by remember { mutableStateOf("31 Desember 2026") }
        var funds by remember { mutableStateOf("Dana Desa (DDS) TA 2026") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Proyek Pembangunan Baru", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nama Pekerjaan / Proyek") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Lokasi (RT / RW / Dusun)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = budgetStr,
                        onValueChange = { budgetStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Pagu Anggaran (Rp)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetDate,
                        onValueChange = { targetDate = it },
                        label = { Text("Target Selesai") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val budget = budgetStr.toLongOrNull() ?: 0L
                        if (title.isNotBlank() && budget > 0) {
                            onAddProject(title, location.ifBlank { "Desa Ukir" }, budget, 0, "BERJALAN", targetDate, funds)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VillageGreen)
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
