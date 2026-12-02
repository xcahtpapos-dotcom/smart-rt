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
import androidx.compose.material.icons.automirrored.filled.Send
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
import com.example.data.model.LetterEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaTopAppBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LettersScreen(
    currentUser: UserEntity,
    letters: List<LetterEntity>,
    onBack: () -> Unit,
    onSubmitLetter: (type: String, purpose: String) -> Unit,
    onUpdateLetterStatus: (letter: LetterEntity, newStatus: String, notes: String) -> Unit,
    onDeleteLetter: (Long) -> Unit,
    onUserClick: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val letterTypes = listOf(
        "Surat Pengantar KTP",
        "Surat Keterangan Usaha (SKU)",
        "Surat Keterangan Domisili",
        "Surat Keterangan Tidak Mampu (SKTM)",
        "Surat Pengantar SKCK",
        "Surat Keterangan Kematian",
        "Surat Keterangan Kelahiran",
        "Surat Keterangan Pindah"
    )

    var selectedType by remember { mutableStateOf("") }
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var purposeText by remember { mutableStateOf("") }
    var selectedLetterForPreview by remember { mutableStateOf<LetterEntity?>(null) }
    var letterToProcess by remember { mutableStateOf<LetterEntity?>(null) }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Surat Pengantar RT",
                onBackClick = onBack,
                userAvatarUrl = currentUser.avatarUrl,
                userName = currentUser.fullName
            )
        },
        containerColor = Slate50
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Green Information card matching screenshot: "Alur Pengurusan"
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFFF0FDF4),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Color(0xFF16A34A),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column {
                            Text(
                                text = "Alur Pengurusan",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF14532D)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Pilih jenis surat, lengkapi tujuan, dan klik kirim. Pengurus akan memverifikasi dan Anda akan menerima notifikasi jika surat siap dicetak.",
                                fontSize = 13.sp,
                                color = Color(0xFF166534),
                                lineHeight = 19.sp
                            )
                        }
                    }
                }

            // Form card matching screenshot: "Ajukan Surat Baru"
            Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = VillageGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Ajukan Surat Baru",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Layanan administrasi cepat untuk warga.",
                            fontSize = 13.sp,
                            color = Slate500
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // JENIS SURAT
                        Text(
                            text = "JENIS SURAT",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        ExposedDropdownMenuBox(
                            expanded = isDropdownExpanded,
                            onExpandedChange = { isDropdownExpanded = !isDropdownExpanded }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Slate100.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .clickable { isDropdownExpanded = true }
                                    .testTag("dropdown_jenis_surat")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (selectedType.isEmpty()) "Pilih Jenis Surat" else selectedType,
                                        fontSize = 15.sp,
                                        color = if (selectedType.isEmpty()) Slate400 else Slate800,
                                        fontWeight = if (selectedType.isEmpty()) FontWeight.Normal else FontWeight.Medium
                                    )
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = Slate500
                                    )
                                }
                            }

                            ExposedDropdownMenu(
                                expanded = isDropdownExpanded,
                                onDismissRequest = { isDropdownExpanded = false }
                            ) {
                                letterTypes.forEach { type ->
                                    DropdownMenuItem(
                                        text = { Text(type, fontSize = 14.sp) },
                                        onClick = {
                                            selectedType = type
                                            isDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // TUJUAN / KEPERLUAN
                        Text(
                            text = "TUJUAN / KEPERLUAN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Slate100.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            androidx.compose.foundation.text.BasicTextField(
                                value = purposeText,
                                onValueChange = { purposeText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("input_tujuan_surat"),
                                decorationBox = { innerTextField ->
                                    if (purposeText.isEmpty()) {
                                        Text(
                                            text = "Contoh: Mengurus KTP baru",
                                            fontSize = 15.sp,
                                            color = Slate400
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Kirim Pengajuan Button
                        Button(
                            onClick = {
                                if (selectedType.isNotBlank() && purposeText.isNotBlank()) {
                                    onSubmitLetter(selectedType, purposeText)
                                    selectedType = ""
                                    purposeText = ""
                                }
                            },
                            enabled = selectedType.isNotBlank() && purposeText.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF10B981),
                                disabledContainerColor = Color(0xFF10B981).copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("btn_kirim_pengajuan")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Kirim Pengajuan",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

            // RIWAYAT PENGAJUAN SURAT
            Text(
                text = "RIWAYAT PENGAJUAN SURAT",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Slate500,
                letterSpacing = 1.sp
            )

            if (letters.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Belum ada riwayat pengajuan surat", color = Slate400, fontSize = 14.sp)
                }
            } else {
                letters.forEach { letter ->
                    key(letter.id) {
                        Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(status = letter.status)
                                Text(letter.requestDate, fontSize = 12.sp, color = Slate400)
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = letter.letterType,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Keperluan: ${letter.purpose}",
                                fontSize = 13.sp,
                                color = Slate600
                            )
                            if (letter.citizenName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onUserClick(letter.citizenName) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .testTag("letter_citizen_${letter.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = VillageGreenDark,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Pemohon: ${letter.citizenName}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = VillageGreenDark
                                    )
                                }
                            }

                            if (letter.letterNumber.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "No: ${letter.letterNumber}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = VillageGreenDark
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // If ready / approved -> view digital letter
                                if (letter.status == "SELESAI") {
                                    OutlinedButton(
                                        onClick = { selectedLetterForPreview = letter },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VillageGreenDark),
                                        modifier = Modifier.padding(end = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Lihat Dokumen", fontSize = 12.sp)
                                    }
                                }

                                // Admin verification actions
                                if (currentUser.role == "ADMIN") {
                                    Button(
                                        onClick = { letterToProcess = letter },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = VillageGreen)
                                    ) {
                                        Text("Verifikasi", fontSize = 12.sp)
                                    }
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

    // Modal Admin Verifikasi Surat
    letterToProcess?.let { letter ->
        var notes by remember { mutableStateOf(letter.adminNotes) }
        AlertDialog(
            onDismissRequest = { letterToProcess = null },
            title = { Text("Verifikasi Pengajuan Surat (Admin)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pemohon: ${letter.citizenName}",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = VillageGreenDark,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                letterToProcess = null
                                onUserClick(letter.citizenName)
                            }
                            .padding(vertical = 2.dp)
                            .testTag("dialog_letter_verify_citizen")
                    )
                    Text("Jenis: ${letter.letterType}", fontSize = 13.sp, color = Slate700)
                    Text("Keperluan: ${letter.purpose}", fontSize = 13.sp, color = Slate700)

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan Verifikasi / Alasan") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            onUpdateLetterStatus(letter, "SELESAI", notes)
                            letterToProcess = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                    ) {
                        Text("Setujui & TTD")
                    }
                    Button(
                        onClick = {
                            onUpdateLetterStatus(letter, "DITOLAK", notes)
                            letterToProcess = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                    ) {
                        Text("Tolak")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { letterToProcess = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // Modal Digital Letter Document Viewer (Official Village Letter)
    selectedLetterForPreview?.let { doc ->
        AlertDialog(
            onDismissRequest = { selectedLetterForPreview = null },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("PEMERINTAH KABUPATEN POS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Slate600)
                    Text("KECAMATAN SENTRAL", fontSize = 11.sp, color = Slate600)
                    Text("KANTOR DESA DIGITAL POS", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Slate900)
                    Text("Jl. Raya Utama Desa No. 01 Telp: (021) 888-9999", fontSize = 10.sp, color = Slate500)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), thickness = 2.dp, color = Slate900)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = doc.letterType.uppercase(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Nomor: ${doc.letterNumber}",
                        fontSize = 12.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = Slate500,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Yang bertanda tangan di bawah ini Kepala Desa Ukir, dengan ini menerangkan bahwa:",
                        fontSize = 12.sp,
                        color = Slate700
                    )
                    Text(
                        text = "• Nama: ${doc.citizenName}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = VillageGreenDark,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                selectedLetterForPreview = null
                                onUserClick(doc.citizenName)
                            }
                            .padding(vertical = 2.dp)
                            .testTag("dialog_letter_preview_citizen")
                    )
                    Text("• NIK: ${doc.citizenNik}", fontSize = 12.sp)
                    Text("• Alamat: ${doc.citizenAddress}", fontSize = 12.sp)
                    Text("• Keperluan: ${doc.purpose}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Demikian surat keterangan ini dibuat untuk dipergunakan sebagaimana mestinya.",
                        fontSize = 12.sp,
                        color = Slate700
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .background(Slate100)
                                    .border(1.dp, Slate300),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.QrCode, contentDescription = "QR Verifikasi", tint = Slate800, modifier = Modifier.size(44.dp))
                            }
                            Text("Verifikasi Digital", fontSize = 9.sp, color = Slate500)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Ditetapkan di Desa Ukir", fontSize = 10.sp, color = Slate500)
                            Text("Kepala Desa Ukir", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(24.dp))
                            Text("[Tanda Tangan Elektronik]", fontSize = 10.sp, color = VillageGreenDark)
                            Text("Pemerintah Desa Ukir", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedLetterForPreview = null }) {
                    Text("Tutup", color = VillageGreen)
                }
            }
        )
    }
}
