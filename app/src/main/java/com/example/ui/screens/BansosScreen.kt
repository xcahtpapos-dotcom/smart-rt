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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BansosProgramEntity
import com.example.data.model.CitizenEntity
import com.example.data.model.OrphanEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaSearchBar
import com.example.ui.components.DesaTopAppBar
import com.example.ui.theme.*

@Composable
fun BansosScreen(
    currentUser: UserEntity,
    bansosPrograms: List<BansosProgramEntity>,
    citizens: List<CitizenEntity>,
    orphans: List<OrphanEntity>,
    onBack: () -> Unit,
    onAddProgram: (
        name: String,
        category: String,
        benefitAmount: String,
        schedule: String,
        distributionLocation: String,
        status: String,
        quota: Int,
        criteria: String,
        requiredDocuments: String,
        description: String
    ) -> Unit,
    onUpdateStatus: (program: BansosProgramEntity, newStatus: String, newDisbursedCount: Int) -> Unit,
    onDeleteProgram: (Long) -> Unit,
    onAskAdmin: () -> Unit,
    onRequestSktm: () -> Unit,
    onUserClick: (String) -> Unit = {}
) {
    var selectedProgramId by remember { mutableStateOf<Long?>(null) }
    val selectedProgram = remember(bansosPrograms, selectedProgramId) {
        bansosPrograms.firstOrNull { it.id == selectedProgramId }
    }

    val matchedCitizen = remember(citizens, currentUser.fullName) {
        citizens.firstOrNull { it.name.equals(currentUser.fullName, ignoreCase = true) }
    }

    if (selectedProgram != null) {
        BansosProgramDetailView(
            program = selectedProgram,
            currentUser = currentUser,
            matchedCitizen = matchedCitizen,
            citizens = citizens,
            orphans = orphans,
            onBack = { selectedProgramId = null },
            onUpdateStatus = { newStatus, newDisbursed ->
                onUpdateStatus(selectedProgram, newStatus, newDisbursed)
            },
            onDelete = {
                onDeleteProgram(selectedProgram.id)
                selectedProgramId = null
            },
            onAskAdmin = onAskAdmin,
            onRequestSktm = onRequestSktm
        )
    } else {
        BackHandler(onBack = onBack)

        val isAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)
        var activeTab by remember { mutableStateOf("DAFTAR") } // "DAFTAR" or "PENERIMA"
        var searchQuery by remember { mutableStateOf("") }
        var statusFilter by remember { mutableStateOf("SEMUA") }
        var recipientFilter by remember { mutableStateOf("PENERIMA") } // "PENERIMA", "NON_BANSOS", "SEMUA"
        var showAddDialog by remember { mutableStateOf(false) }

        val userBansosText = matchedCitizen?.bansosStatus.orEmpty()
        val userIsRecipient = userBansosText.isNotBlank() &&
            !userBansosText.contains("Non-Bansos", ignoreCase = true) &&
            !userBansosText.contains("Mampu", ignoreCase = true)

        val totalQuota = remember(bansosPrograms) { bansosPrograms.sumOf { it.quota } }
        val totalDisbursed = remember(bansosPrograms) { bansosPrograms.sumOf { it.disbursedCount } }
        val recipientCount = remember(citizens) {
            citizens.count {
                it.bansosStatus.isNotBlank() &&
                    !it.bansosStatus.contains("Non-Bansos", ignoreCase = true) &&
                    !it.bansosStatus.contains("Mampu", ignoreCase = true)
            }
        }

        Scaffold(
            topBar = {
                DesaTopAppBar(
                    title = "Bantuan Sosial (Bansos)",
                    onBackClick = onBack,
                    actions = {
                        if (isAdmin) {
                            IconButton(
                                onClick = { showAddDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_add_bansos")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Tambah Program Bansos",
                                    tint = ServiceBansos
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (isAdmin && activeTab == "DAFTAR") {
                    ExtendedFloatingActionButton(
                        onClick = { showAddDialog = true },
                        containerColor = ServiceBansos,
                        contentColor = Color.White,
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text("Program Baru", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("fab_add_bansos")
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
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // 1. Personal Citizen Bansos Status Card
                PersonalBansosStatusCard(
                    currentUser = currentUser,
                    matchedCitizen = matchedCitizen,
                    userIsRecipient = userIsRecipient,
                    onCheckCriteriaClick = { activeTab = "DAFTAR" },
                    onAskAdmin = onAskAdmin,
                    onUserClick = onUserClick
                )

                // 2. Summary Statistics Row
                Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BansosStatCard(
                            label = "Program",
                            value = "${bansosPrograms.size}",
                            icon = Icons.Outlined.VolunteerActivism,
                            tint = ServiceBansos,
                            bgColor = Color(0xFFEFF6FF),
                            modifier = Modifier.weight(1f)
                        )
                        BansosStatCard(
                            label = "Warga Terdata",
                            value = "$recipientCount",
                            icon = Icons.Outlined.Groups,
                            tint = VillageGreenDark,
                            bgColor = VillageGreenSoft,
                            modifier = Modifier.weight(1f)
                        )
                        BansosStatCard(
                            label = "Tersalurkan",
                            value = "$totalDisbursed/$totalQuota",
                            icon = Icons.Outlined.CheckCircle,
                            tint = Color(0xFF7C3AED),
                            bgColor = Color(0xFFF5F3FF),
                            modifier = Modifier.weight(1f)
                        )
                }

                // 3. Section Tabs: Daftar Bantuan vs Data Penerima
                Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Slate100,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BansosTabButton(
                                title = "Daftar Bantuan",
                                selected = activeTab == "DAFTAR",
                                onClick = {
                                    activeTab = "DAFTAR"
                                    searchQuery = ""
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "tab_bansos_programs"
                            )
                            BansosTabButton(
                                title = "Status Penerima",
                                selected = activeTab == "PENERIMA",
                                onClick = {
                                    activeTab = "PENERIMA"
                                    searchQuery = ""
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "tab_bansos_recipients"
                            )
                        }
                }

                // 4. Search Bar
                DesaSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholderText = if (activeTab == "DAFTAR") {
                        "Cari program bansos atau kriteria..."
                    } else if (isAdmin) {
                        "Cari nama warga, NIK, atau jenis bansos..."
                    } else {
                        "Cari nama warga atau jenis bansos..."
                    }
                )

                if (activeTab == "DAFTAR") {
                    // Status Filter Pills
                    Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "SEMUA" to "Semua",
                                "DISALURKAN" to "Disalurkan",
                                "TERJADWAL" to "Terjadwal",
                                "DIBUKA" to "Dibuka",
                                "SELESAI" to "Selesai"
                            ).forEach { (key, label) ->
                                BansosFilterChip(
                                    label = label,
                                    selected = statusFilter == key,
                                    onClick = { statusFilter = key },
                                    testTag = "filter_bansos_$key"
                                )
                            }
                    }

                    val filteredPrograms = bansosPrograms.filter { program ->
                        val matchesStatus = statusFilter == "SEMUA" ||
                            program.status.equals(statusFilter, ignoreCase = true)
                        val matchesQuery = searchQuery.isBlank() ||
                            program.name.contains(searchQuery, ignoreCase = true) ||
                            program.category.contains(searchQuery, ignoreCase = true) ||
                            program.criteria.contains(searchQuery, ignoreCase = true) ||
                            program.benefitAmount.contains(searchQuery, ignoreCase = true)
                        matchesStatus && matchesQuery
                    }

                    if (filteredPrograms.isEmpty()) {
                        BansosEmptyState(
                            title = "Program bantuan tidak ditemukan",
                            subtitle = "Coba ubah kata kunci pencarian atau filter status."
                        )
                    } else {
                        filteredPrograms.forEach { program ->
                            key(program.id) {
                                val isUserMatchedProgram = userIsRecipient && isCitizenMatchedToProgram(userBansosText, program.name)
                                BansosProgramCard(
                                    program = program,
                                    isUserMatched = isUserMatchedProgram,
                                    onClick = { selectedProgramId = program.id }
                                )
                            }
                        }
                    }
                } else {
                    // Data Penerima Tab
                    Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "PENERIMA" to "Penerima Bansos",
                                "NON_BANSOS" to "Non-Bansos",
                                "SEMUA" to "Semua Warga"
                            ).forEach { (key, label) ->
                                BansosFilterChip(
                                    label = label,
                                    selected = recipientFilter == key,
                                    onClick = { recipientFilter = key },
                                    testTag = "filter_recipient_$key"
                                )
                            }
                    }

                    val filteredCitizens = citizens.filter { citizen ->
                        val isRecipient = citizen.bansosStatus.isNotBlank() &&
                            !citizen.bansosStatus.contains("Non-Bansos", ignoreCase = true) &&
                            !citizen.bansosStatus.contains("Mampu", ignoreCase = true)
                        val matchesTab = when (recipientFilter) {
                            "PENERIMA" -> isRecipient
                            "NON_BANSOS" -> !isRecipient
                            else -> true
                        }
                        val matchesQuery = searchQuery.isBlank() ||
                            citizen.name.contains(searchQuery, ignoreCase = true) ||
                            citizen.bansosStatus.contains(searchQuery, ignoreCase = true) ||
                            (isAdmin && citizen.nik.contains(searchQuery, ignoreCase = true))
                        matchesTab && matchesQuery
                    }

                    if (filteredCitizens.isEmpty()) {
                        BansosEmptyState(
                            title = "Data penerima tidak ditemukan",
                            subtitle = "Belum ada warga yang sesuai dengan pencarian atau filter."
                        )
                    } else {
                        filteredCitizens.forEach { citizen ->
                            key(citizen.id) {
                                CitizenBansosRowCard(
                                    citizen = citizen,
                                    isCurrentUser = citizen.name.equals(currentUser.fullName, ignoreCase = true)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(76.dp))
            }
        }

        if (showAddDialog && isAdmin) {
            AddBansosProgramDialog(
                onDismiss = { showAddDialog = false },
                onConfirm = { name, cat, amount, schedule, loc, status, quota, criteria, docs, desc ->
                    onAddProgram(name, cat, amount, schedule, loc, status, quota, criteria, docs, desc)
                    showAddDialog = false
                }
            )
        }
    }
}

@Composable
private fun PersonalBansosStatusCard(
    currentUser: UserEntity,
    matchedCitizen: CitizenEntity?,
    userIsRecipient: Boolean,
    onCheckCriteriaClick: () -> Unit,
    onAskAdmin: () -> Unit,
    onUserClick: (String) -> Unit = {}
) {
    val gradientColors = if (userIsRecipient) {
        listOf(Color(0xFF059669), Color(0xFF10B981))
    } else {
        listOf(Color(0xFF1E40AF), Color(0xFF2563EB))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(gradientColors))
            .padding(20.dp)
            .testTag("card_personal_bansos_status")
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STATUS PENERIMAAN ANDA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f),
                    letterSpacing = 0.8.sp
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = if (userIsRecipient) "TERDAFTAR" else "NON-BANSOS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (userIsRecipient) Icons.Default.Verified else Icons.Default.Info,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentUser.fullName,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onUserClick(currentUser.fullName) }
                            .testTag("bansos_personal_user_name")
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (userIsRecipient) {
                            matchedCitizen?.bansosStatus ?: "Terdaftar sebagai penerima bantuan"
                        } else if (matchedCitizen != null) {
                            "Status kependudukan: ${matchedCitizen.bansosStatus}"
                        } else {
                            "Belum terdaftar dalam daftar penerima bantuan aktif"
                        },
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }

            if (matchedCitizen != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "NIK: ${matchedCitizen.nik} • RT ${matchedCitizen.rt}/RW ${matchedCitizen.rw}",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier
                        .clickable { onCheckCriteriaClick() }
                        .testTag("btn_check_criteria_banner")
                ) {
                    Text(
                        text = if (userIsRecipient) "Lihat Jadwal & Kriteria" else "Cek Syarat & Kriteria",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (userIsRecipient) VillageGreenDeep else Color(0xFF1E40AF),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                if (!userIsRecipient) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.2f),
                        modifier = Modifier
                            .clickable { onAskAdmin() }
                            .testTag("btn_ask_admin_bansos")
                    ) {
                        Text(
                            text = "Ajukan Verifikasi",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BansosStatCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Slate900
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = Slate500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BansosTabButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color.White else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) ServiceBansos else Slate600
            )
        }
    }
}

@Composable
private fun BansosFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) ServiceBansos else Color.White,
        border = BorderStroke(1.dp, if (selected) ServiceBansos else Slate200),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Slate700,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun BansosProgramCard(
    program: BansosProgramEntity,
    isUserMatched: Boolean,
    onClick: () -> Unit
) {
    val progress = if (program.quota > 0) {
        (program.disbursedCount.toFloat() / program.quota.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val criteriaLines = remember(program.criteria) {
        program.criteria.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        border = if (isUserMatched) BorderStroke(1.5.dp, VillageGreen) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("bansos_program_card_${program.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEFF6FF)
                ) {
                    Text(
                        text = program.category,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ServiceBansos,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                BansosStatusBadge(status = program.status)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = program.name,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Slate900
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = program.benefitAmount,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = VillageGreenDark
            )

            if (isUserMatched) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(VillageGreenSoft)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = VillageGreenDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Anda terdaftar sebagai penerima bantuan ini",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = VillageGreenDeep
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    tint = Slate400,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = program.schedule,
                    fontSize = 12.sp,
                    color = Slate600
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = Slate400,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = program.distributionLocation,
                    fontSize = 12.sp,
                    color = Slate600
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quota & Realization Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Realisasi Penyaluran",
                    fontSize = 11.sp,
                    color = Slate500
                )
                Text(
                    text = "${program.disbursedCount} / ${program.quota} KPM",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate800
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = ServiceBansos,
                trackColor = Slate100
            )

            if (criteriaLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Slate50,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Ringkasan Kriteria (${criteriaLines.size} syarat):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate700
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "• ${criteriaLines.first()}",
                            fontSize = 12.sp,
                            color = Slate600,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lihat Detail & Kriteria Lengkap",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ServiceBansos
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = ServiceBansos,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CitizenBansosRowCard(
    citizen: CitizenEntity,
    isCurrentUser: Boolean
) {
    val isRecipient = citizen.bansosStatus.isNotBlank() &&
        !citizen.bansosStatus.contains("Non-Bansos", ignoreCase = true) &&
        !citizen.bansosStatus.contains("Mampu", ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        border = if (isCurrentUser) BorderStroke(1.5.dp, VillageGreen) else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("citizen_bansos_card_${citizen.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (isRecipient) VillageGreenSoft else Slate100),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = citizen.name.trim().take(1).uppercase().ifBlank { "W" },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isRecipient) VillageGreenDark else Slate500
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = citizen.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrentUser) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VillageGreenLight
                        ) {
                            Text(
                                text = "ANDA",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = VillageGreenDeep,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "RT ${citizen.rt}/RW ${citizen.rw} • ${citizen.occupation}",
                    fontSize = 12.sp,
                    color = Slate500
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = citizen.bansosStatus.ifBlank { "Belum terdata" },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isRecipient) ServiceBansos else Slate600
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isRecipient) Color(0xFFDCFCE7) else Slate100
            ) {
                Text(
                    text = if (isRecipient) "PENERIMA" else "NON-BANSOS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isRecipient) Color(0xFF15803D) else Slate600,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun BansosProgramDetailView(
    program: BansosProgramEntity,
    currentUser: UserEntity,
    matchedCitizen: CitizenEntity?,
    citizens: List<CitizenEntity>,
    orphans: List<OrphanEntity>,
    onBack: () -> Unit,
    onUpdateStatus: (newStatus: String, newDisbursedCount: Int) -> Unit,
    onDelete: () -> Unit,
    onAskAdmin: () -> Unit,
    onRequestSktm: () -> Unit
) {
    BackHandler(onBack = onBack)

    val isAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)
    var showEditStatusDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val userBansosText = matchedCitizen?.bansosStatus.orEmpty()
    val userMatchedProgram = userBansosText.isNotBlank() &&
        !userBansosText.contains("Non-Bansos", ignoreCase = true) &&
        isCitizenMatchedToProgram(userBansosText, program.name)

    val relatedCitizens = remember(citizens, program.name) {
        citizens.filter {
            it.bansosStatus.isNotBlank() &&
                !it.bansosStatus.contains("Non-Bansos", ignoreCase = true) &&
                isCitizenMatchedToProgram(it.bansosStatus, program.name)
        }
    }

    val isOrphanProgram = program.name.contains("Yatim", ignoreCase = true)
    val criteriaList = remember(program.criteria) {
        program.criteria.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
    val docsList = remember(program.requiredDocuments) {
        program.requiredDocuments.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }
    val progress = if (program.quota > 0) {
        (program.disbursedCount.toFloat() / program.quota.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Detail Bantuan & Kriteria",
                onBackClick = onBack,
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_delete_bansos_program")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Hapus program",
                                tint = Color(0xFFE11D48)
                            )
                        }
                    }
                }
            )
        },
        containerColor = Slate50
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // 1. Hero Program Overview
            Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEFF6FF)
                            ) {
                                Text(
                                    text = program.category,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ServiceBansos,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            BansosStatusBadge(status = program.status)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = program.name,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate900
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = program.benefitAmount,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = VillageGreenDark
                        )

                        if (program.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = program.description,
                                fontSize = 13.sp,
                                color = Slate600,
                                lineHeight = 19.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = Slate100)
                        Spacer(modifier = Modifier.height(14.dp))

                        DetailInfoRow(
                            icon = Icons.Outlined.Event,
                            label = "Jadwal Penyaluran",
                            value = program.schedule
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        DetailInfoRow(
                            icon = Icons.Outlined.LocationOn,
                            label = "Lokasi Pengambilan",
                            value = program.distributionLocation
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Kuota & Realisasi Penyaluran",
                                fontSize = 12.sp,
                                color = Slate500
                            )
                            Text(
                                text = "${program.disbursedCount} / ${program.quota} KPM",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = ServiceBansos,
                            trackColor = Slate100
                        )
                    }
            }

            // 2. Citizen Eligibility / Reception Status for This Program
            Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (userMatchedProgram) VillageGreenSoft else Color(0xFFFFFBEB),
                    border = BorderStroke(
                        1.dp,
                        if (userMatchedProgram) VillageGreenLight else Color(0xFFFDE68A)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (userMatchedProgram) Icons.Default.CheckCircle else Icons.Outlined.Info,
                            contentDescription = null,
                            tint = if (userMatchedProgram) VillageGreenDark else Color(0xFFD97706),
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (userMatchedProgram) {
                                    "Status Anda: Penerima Terdaftar"
                                } else {
                                    "Status Anda: Belum Terdaftar"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (userMatchedProgram) VillageGreenDeep else Color(0xFF92400E)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (userMatchedProgram) {
                                    "Nama Anda tercatat sebagai penerima ${matchedCitizen?.bansosStatus}. Pastikan membawa KTP & KK asli saat penyaluran."
                                } else {
                                    "Periksa kriteria di bawah ini. Jika Anda memenuhi syarat, hubungi Admin Desa atau ajukan SKTM."
                                },
                                fontSize = 12.sp,
                                color = if (userMatchedProgram) VillageGreenDark else Color(0xFFB45309),
                                lineHeight = 17.sp
                            )
                        }
                    }
            }

            // 3. Detailed Criteria Card
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.FactCheck,
                                contentDescription = null,
                                tint = ServiceBansos,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SYARAT & KRITERIA PENERIMA",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate500,
                                letterSpacing = 0.8.sp
                            )
                        }

                        criteriaList.forEachIndexed { index, criterion ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEFF6FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ServiceBansos
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = criterion,
                                    fontSize = 13.sp,
                                    color = Slate800,
                                    lineHeight = 19.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
            }

            // 4. Required Documents Card
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = VillageGreenDark,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "DOKUMEN PERSYARATAN",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate500,
                                letterSpacing = 0.8.sp
                            )
                        }

                        docsList.forEach { doc ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = VillageGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = doc,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Slate800
                                )
                            }
                        }
                    }
            }

            // 5. Related Registered Recipients Card
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "WARGA PENERIMA TERDATA",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.8.sp
                        )

                        if (isOrphanProgram && orphans.isNotEmpty()) {
                            orphans.forEach { orphan ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = orphan.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Slate900
                                        )
                                        Text(
                                            text = "Wali: ${orphan.guardianName} • ${orphan.education}",
                                            fontSize = 12.sp,
                                            color = Slate500
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFDCFCE7)
                                    ) {
                                        Text(
                                            text = "PENERIMA",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF15803D),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        } else if (relatedCitizens.isNotEmpty()) {
                            relatedCitizens.forEach { citizen ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = citizen.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Slate900
                                        )
                                        Text(
                                            text = "RT ${citizen.rt}/RW ${citizen.rw} • ${citizen.bansosStatus}",
                                            fontSize = 12.sp,
                                            color = Slate500
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFDCFCE7)
                                    ) {
                                        Text(
                                            text = "PENERIMA",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF15803D),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Data penerima per KK akan diperbarui oleh Admin Desa setelah verifikasi tahap berjalan.",
                                fontSize = 13.sp,
                                color = Slate500
                            )
                        }
                    }
            }

            // 6. Action Buttons (Admin Update OR Citizen Inquiries)
            if (isAdmin) {
                    Button(
                        onClick = { showEditStatusDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ServiceBansos),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("btn_update_bansos_status")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Perbarui Status & Realisasi Penyaluran", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onAskAdmin,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VillageGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("btn_chat_admin_bansos")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tanya / Konsultasi ke Admin Desa", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onRequestSktm,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ServiceBansos),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ServiceBansos),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_request_sktm_bansos")
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ajukan Surat Keterangan / SKTM", fontWeight = FontWeight.Bold)
                        }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showEditStatusDialog) {
        var selectedStatus by remember { mutableStateOf(program.status) }
        var disbursedText by remember { mutableStateOf(program.disbursedCount.toString()) }

        AlertDialog(
            onDismissRequest = { showEditStatusDialog = false },
            title = { Text("Perbarui Status Penyaluran", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pilih Status Program:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Slate700)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("DIBUKA", "TERJADWAL", "DISALURKAN", "SELESAI").forEach { st ->
                            FilterChip(
                                selected = selectedStatus == st,
                                onClick = { selectedStatus = st },
                                label = { Text(st, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = disbursedText,
                        onValueChange = { disbursedText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Jumlah Tersalurkan (maks ${program.quota} KPM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val count = disbursedText.toIntOrNull() ?: program.disbursedCount
                        onUpdateStatus(selectedStatus, count)
                        showEditStatusDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ServiceBansos)
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditStatusDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Program Bansos?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Program \"${program.name}\" akan dihapus dari daftar bantuan sosial desa.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48))
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun DetailInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ServiceBansos,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(text = label, fontSize = 11.sp, color = Slate400)
            Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Slate800)
        }
    }
}

@Composable
private fun BansosStatusBadge(status: String) {
    val (bg, textColor) = when (status.uppercase()) {
        "DISALURKAN" -> Color(0xFFDCFCE7) to Color(0xFF15803D)
        "TERJADWAL" -> Color(0xFFFEF3C7) to Color(0xFFB45309)
        "DIBUKA" -> Color(0xFFDBEAFE) to Color(0xFF1D4ED8)
        "SELESAI" -> Slate100 to Slate700
        else -> Slate100 to Slate700
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = status.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun BansosEmptyState(
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Slate100),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.VolunteerActivism,
                contentDescription = null,
                tint = Slate400,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Slate700
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            fontSize = 13.sp,
            color = Slate500
        )
    }
}

@Composable
private fun AddBansosProgramDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        category: String,
        benefitAmount: String,
        schedule: String,
        distributionLocation: String,
        status: String,
        quota: Int,
        criteria: String,
        requiredDocuments: String,
        description: String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Uang Tunai") }
    var benefitAmount by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("Balai Desa Ukir") }
    var status by remember { mutableStateOf("DIBUKA") }
    var quotaText by remember { mutableStateOf("30") }
    var criteria by remember { mutableStateOf("") }
    var docs by remember { mutableStateOf("KTP Asli, Kartu Keluarga (KK)") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Program Bansos", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Program Bansos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori (Uang Tunai / Pangan)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = benefitAmount,
                    onValueChange = { benefitAmount = it },
                    label = { Text("Bentuk / Nominal Bantuan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = schedule,
                    onValueChange = { schedule = it },
                    label = { Text("Jadwal Penyaluran") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi Penyaluran") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = quotaText,
                    onValueChange = { quotaText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Kuota Penerima (KPM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = criteria,
                    onValueChange = { criteria = it },
                    label = { Text("Kriteria (pisahkan baris baru)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = docs,
                    onValueChange = { docs = it },
                    label = { Text("Dokumen Persyaratan (koma)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank() && benefitAmount.isNotBlank()) {
                        onConfirm(
                            name.trim(),
                            category.ifBlank { "Bantuan Sosial" },
                            benefitAmount.trim(),
                            schedule.ifBlank { "Segera dijadwalkan" },
                            location.ifBlank { "Balai Desa Ukir" },
                            status,
                            quotaText.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                            criteria.ifBlank { "Warga ber-KTP dan KK Desa Ukir yang memenuhi syarat" },
                            docs.ifBlank { "KTP Asli, Kartu Keluarga (KK)" },
                            "Program bantuan sosial resmi Pemerintah Desa Ukir."
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ServiceBansos)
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

private fun isCitizenMatchedToProgram(citizenBansosStatus: String, programName: String): Boolean {
    val s = citizenBansosStatus.lowercase()
    val p = programName.lowercase()
    return when {
        s.contains("blt") && p.contains("blt") -> true
        s.contains("pkh") && p.contains("pkh") -> true
        (s.contains("beras") || s.contains("cpp")) && (p.contains("beras") || p.contains("cpp")) -> true
        s.contains("bpnt") && p.contains("bpnt") -> true
        s.contains("yatim") && p.contains("yatim") -> true
        else -> s.split(" ").any { word -> word.length > 3 && p.contains(word) }
    }
}
