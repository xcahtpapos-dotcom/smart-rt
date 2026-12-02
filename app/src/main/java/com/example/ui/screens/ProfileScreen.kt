package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CitizenEntity
import com.example.data.model.ComplaintEntity
import com.example.data.model.LetterEntity
import com.example.data.model.UserEntity
import com.example.ui.components.ActivityStatBox
import com.example.ui.components.DesaTopAppBar
import com.example.ui.components.ProfileDetailRow
import com.example.ui.components.RoleBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.*
import com.example.util.ImageStorageHelper
import com.example.util.OpenImageFileManagerContract
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    currentUser: UserEntity,
    citizens: List<CitizenEntity> = emptyList(),
    complaints: List<ComplaintEntity> = emptyList(),
    letters: List<LetterEntity> = emptyList(),
    onBack: () -> Unit = {},
    onNavigate: (String) -> Unit,
    onUpdateProfile: (
        name: String,
        username: String,
        phone: String,
        address: String
    ) -> Unit,
    onUpdateAvatar: (String) -> Unit = {},
    onLogout: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showAvatarOptionsDialog by remember { mutableStateOf(false) }

    val isAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)

    val matchedCitizen = remember(citizens, currentUser.fullName) {
        citizens.firstOrNull { it.name.equals(currentUser.fullName, ignoreCase = true) }
    }
    val userComplaintsCount = remember(complaints, currentUser.fullName) {
        complaints.count { it.authorName.equals(currentUser.fullName, ignoreCase = true) }
    }
    val userLettersCount = remember(letters, currentUser.fullName) {
        letters.count { it.citizenName.equals(currentUser.fullName, ignoreCase = true) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { picked ->
            coroutineScope.launch {
                val savedPath = ImageStorageHelper.savePickedImageToInternalStorage(context, picked)
                onUpdateAvatar(savedPath)
            }
        }
    }

    val fileManagerPickerLauncher = rememberLauncherForActivityResult(
        contract = OpenImageFileManagerContract()
    ) { uri: Uri? ->
        uri?.let { picked ->
            coroutineScope.launch {
                val savedPath = ImageStorageHelper.savePickedImageToInternalStorage(context, picked)
                onUpdateAvatar(savedPath)
            }
        }
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Profil Saya",
                onBackClick = onBack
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
            // 1. Hero Profile Card matching UserDetailScreen style
            Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        UserAvatar(
                            avatarUrl = currentUser.avatarUrl,
                            name = currentUser.fullName,
                            size = 92.dp,
                            textSize = 34.sp,
                            border = BorderStroke(
                                2.dp,
                                if (isAdmin) Color(0xFF7C3AED) else VillageGreen
                            ),
                            showUploadBadge = true,
                            onUploadClick = { showAvatarOptionsDialog = true },
                            onClick = { showAvatarOptionsDialog = true }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = { showAvatarOptionsDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, VillageGreen),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = VillageGreen),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("btn_upload_profile_photo")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (currentUser.avatarUrl.isNotBlank()) "Ubah Foto Profil" else "Unggah Foto Profil",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = currentUser.fullName,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate900,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showEditProfileDialog = true }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("profile_user_name")
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = when {
                                currentUser.username.isNotBlank() -> "@${currentUser.username}"
                                currentUser.phone.isNotBlank() -> currentUser.phone
                                else -> "Akun Terverifikasi"
                            },
                            fontSize = 13.sp,
                            color = Slate500
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (currentUser.isVerified) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFE8F7F0))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "TERVERIFIKASI",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF047857)
                                    )
                                }
                            }
                            RoleBadge(role = currentUser.role)
                        }
                    }
            }

            // 2. Complete Profile & Contact Information Card matching UserDetailScreen
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PROFIL LENGKAP PENGGUNA",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate500,
                                letterSpacing = 0.8.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showEditProfileDialog = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("btn_edit_profile_inline")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit Profil",
                                    tint = VillageGreenDark,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Edit",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = VillageGreenDark
                                )
                            }
                        }

                        ProfileDetailRow(
                            icon = Icons.Outlined.Badge,
                            label = "ID Pengguna",
                            value = "#USR-${currentUser.id.toString().padStart(4, '0')}"
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Person,
                            label = "Nama Lengkap",
                            value = currentUser.fullName
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Phone,
                            label = "No. Telepon / WhatsApp",
                            value = currentUser.phone.ifBlank { "-" }
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Email,
                            label = "Akun / Username",
                            value = currentUser.username.ifBlank { currentUser.phone.ifBlank { "-" } }
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Home,
                            label = "Alamat Domisili",
                            value = currentUser.address.ifBlank { "-" }
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Security,
                            label = "Peran Sistem",
                            value = if (isAdmin) "Administrator Desa" else "Warga Desa"
                        )
                    }
            }

            // 3. Read-only Official Citizen Data Card (populated exclusively by Admin)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AssignmentInd,
                            contentDescription = null,
                            tint = VillageGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DATA WARGA TERCATAT (DIISI ADMIN)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.8.sp
                        )
                    }

                    if (matchedCitizen != null) {
                        if (isAdmin) {
                            ProfileDetailRow(
                                icon = Icons.Outlined.CreditCard,
                                label = "NIK",
                                value = matchedCitizen.nik.ifBlank { "-" }
                            )
                            HorizontalDivider(color = Slate100)

                            ProfileDetailRow(
                                icon = Icons.Outlined.Badge,
                                label = "No. KK",
                                value = matchedCitizen.noKk.ifBlank { "-" }
                            )
                            HorizontalDivider(color = Slate100)
                        }

                        ProfileDetailRow(
                            icon = Icons.Outlined.LocationOn,
                            label = "Wilayah RT / RW",
                            value = "RT ${matchedCitizen.rt} / RW ${matchedCitizen.rw} (${matchedCitizen.address})"
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.WorkOutline,
                            label = "Pekerjaan",
                            value = matchedCitizen.occupation.ifBlank { "-" }
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.VolunteerActivism,
                            label = "Status Bansos",
                            value = matchedCitizen.bansosStatus.ifBlank { "Non-Bansos" }
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Slate50,
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum tertaut dengan data kependudukan di Daftar Warga. Informasi Daftar Warga hanya diisi dan diverifikasi oleh Admin Desa.",
                                fontSize = 12.sp,
                                color = Slate600,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // 4. Activity Summary Card matching UserDetailScreen
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "AKTIVITAS DI DESA UKIR",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ActivityStatBox(
                                label = "Pengaduan Dibuat",
                                value = "$userComplaintsCount",
                                icon = Icons.Outlined.ReportProblem,
                                tint = ServicePengaduan,
                                bgColor = Color(0xFFFFF1F2),
                                modifier = Modifier.weight(1f)
                            )
                            ActivityStatBox(
                                label = "Pengajuan Surat",
                                value = "$userLettersCount",
                                icon = Icons.Outlined.Description,
                                tint = ServiceSurat,
                                bgColor = Color(0xFFFFFBEB),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
            }

            // Keluar Button (Clean label: "Keluar")
            Button(
                    onClick = onLogout,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE11D48),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("btn_logout_profile_direct")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Keluar",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Avatar Options Dialog
    if (showAvatarOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showAvatarOptionsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = VillageGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Foto Profil", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Unggah foto profil dari File Manager, galeri HP Anda, atau pilih avatar yang akan ditampilkan di semua halaman aplikasi:",
                        fontSize = 13.sp,
                        color = Slate600
                    )

                    Button(
                        onClick = {
                            showAvatarOptionsDialog = false
                            try {
                                fileManagerPickerLauncher.launch(Unit)
                            } catch (_: Exception) {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VillageGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_pick_photo_file_manager")
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih dari File Manager / Folder", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            showAvatarOptionsDialog = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        border = BorderStroke(1.dp, VillageGreen),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = VillageGreenDark),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_pick_photo_gallery")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih dari Galeri Foto HP", fontWeight = FontWeight.SemiBold)
                    }

                    HorizontalDivider(color = Slate200)

                    Text("Atau Pilih Avatar Siap Pakai:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Slate700)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        listOf(
                            "Pria" to "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=400&auto=format&fit=crop&q=80",
                            "Wanita" to "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=400&auto=format&fit=crop&q=80",
                            "Warga" to "https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=400&auto=format&fit=crop&q=80",
                            "Aparat" to "https://images.unsplash.com/photo-1580489944761-15a19d654956?w=400&auto=format&fit=crop&q=80"
                        ).forEach { (label, url) ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onUpdateAvatar(url)
                                        showAvatarOptionsDialog = false
                                    }
                                    .padding(4.dp)
                            ) {
                                UserAvatar(
                                    avatarUrl = url,
                                    name = label,
                                    size = 48.dp,
                                    border = BorderStroke(2.dp, if (currentUser.avatarUrl == url) VillageGreen else Slate200)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(label, fontSize = 11.sp, color = Slate700)
                            }
                        }
                    }

                    if (currentUser.avatarUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                onUpdateAvatar("")
                                showAvatarOptionsDialog = false
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE11D48)),
                            border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hapus Foto (Gunakan Inisial)", fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAvatarOptionsDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    if (showEditProfileDialog) {
        var name by remember { mutableStateOf(currentUser.fullName) }
        var username by remember { mutableStateOf(currentUser.username) }
        var phone by remember { mutableStateOf(currentUser.phone) }
        var address by remember { mutableStateOf(currentUser.address) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, tint = VillageGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Edit Profil Akun", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "INFORMASI AKUN PENGGUNA",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = VillageGreenDark,
                        letterSpacing = 0.8.sp
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Lengkap") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_edit_full_name")
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.replace(" ", "").lowercase() },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_edit_username")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("No. HP / WhatsApp") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_edit_phone")
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Alamat Domisili") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_edit_address")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onUpdateProfile(name, username, phone, address)
                            showEditProfileDialog = false
                            Toast.makeText(context, "Profil akun berhasil diperbarui", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VillageGreen),
                    modifier = Modifier.testTag("btn_save_profile_changes")
                ) {
                    Text("Simpan Perubahan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
