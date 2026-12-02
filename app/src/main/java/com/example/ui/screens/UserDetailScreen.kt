package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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

@Composable
fun UserDetailScreen(
    user: UserEntity,
    currentUser: UserEntity,
    citizens: List<CitizenEntity>,
    complaints: List<ComplaintEntity>,
    letters: List<LetterEntity>,
    onBack: () -> Unit,
    onStartChat: (userName: String) -> Unit,
    onChangeUserRole: (user: UserEntity, newRole: String) -> Unit,
    onDeleteUser: (user: UserEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val isTargetAdmin = user.role.equals("ADMIN", ignoreCase = true)
    val isTargetPrimaryAdmin = com.example.isPrimaryAdmin(user)
    val isCurrentUserAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)
    val isSelf = (user.uid.isNotBlank() && user.uid == currentUser.uid) || user.id == currentUser.id

    var roleChangeTarget by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    val matchedCitizen = remember(citizens, user.fullName) {
        citizens.firstOrNull { it.name.equals(user.fullName, ignoreCase = true) }
    }
    val userComplaintsCount = remember(complaints, user.fullName) {
        complaints.count { it.authorName.equals(user.fullName, ignoreCase = true) }
    }
    val userLettersCount = remember(letters, user.fullName) {
        letters.count { it.citizenName.equals(user.fullName, ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Detail Pengguna",
                onBackClick = onBack,
                actions = {
                    IconButton(
                        onClick = { onStartChat(user.fullName) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_send_message_icon")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(VillageGreenSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Kirim Pesan",
                                tint = VillageGreenDark,
                                modifier = Modifier.size(20.dp)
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
            // 1. Hero Profile Card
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
                            avatarUrl = user.avatarUrl,
                            name = user.fullName,
                            size = 92.dp,
                            textSize = 34.sp,
                            border = BorderStroke(
                                2.dp,
                                if (isTargetAdmin) Color(0xFF7C3AED) else VillageGreen
                            )
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = user.fullName,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            if (isSelf) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "(Saya)",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = VillageGreenDark
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = when {
                                user.username.isNotBlank() -> "@${user.username}"
                                user.phone.isNotBlank() -> user.phone
                                else -> "Warga Desa Ukir"
                            },
                            fontSize = 13.sp,
                            color = Slate500
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (user.isVerified) {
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
                            RoleBadge(role = user.role)
                        }
                    }
            }

            // 2. Complete Profile & Contact Information Card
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
                        Text(
                            text = "PROFIL LENGKAP PENGGUNA",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.8.sp
                        )

                        ProfileDetailRow(
                            icon = Icons.Outlined.Badge,
                            label = "ID Pengguna",
                            value = "#USR-${user.id.toString().padStart(4, '0')}"
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Person,
                            label = "Nama Lengkap",
                            value = user.fullName
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Phone,
                            label = "No. Telepon / WhatsApp",
                            value = user.phone.ifBlank { "-" }
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Email,
                            label = "Akun / Username",
                            value = user.username.ifBlank { user.phone.ifBlank { "-" } }
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Home,
                            label = "Alamat Domisili",
                            value = user.address.ifBlank { "-" }
                        )
                        HorizontalDivider(color = Slate100)

                        ProfileDetailRow(
                            icon = Icons.Outlined.Security,
                            label = "Peran Sistem",
                            value = when {
                                isTargetPrimaryAdmin -> "Admin Utama Desa"
                                isTargetAdmin -> "Administrator Desa"
                                else -> "Warga Desa"
                            }
                        )
                    }
            }

            // 3. Linked Citizen Data Card (if available in citizens table)
            if (matchedCitizen != null) {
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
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

                            if (isCurrentUserAdmin) {
                                ProfileDetailRow(
                                    icon = Icons.Outlined.CreditCard,
                                    label = "NIK",
                                    value = matchedCitizen.nik.ifBlank { "-" }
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
                                value = matchedCitizen.occupation
                            )
                            HorizontalDivider(color = Slate100)

                            ProfileDetailRow(
                                icon = Icons.Outlined.Cake,
                                label = "Tempat / Tgl Lahir",
                                value = matchedCitizen.birthInfo
                            )
                            HorizontalDivider(color = Slate100)

                            ProfileDetailRow(
                                icon = Icons.Outlined.VolunteerActivism,
                                label = "Status Bansos",
                                value = matchedCitizen.bansosStatus
                            )
                        }
                }
            }

            // 4. Activity Summary Card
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

            // 5. ADMIN CONTROLS: Jadikan Admin & Hapus Pengguna
            if (isCurrentUserAdmin) {
                Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFDDD6FE)),
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEDE9FE)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = Color(0xFF7C3AED),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Kontrol Administrator",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF5B21B6)
                                    )
                                    Text(
                                        text = "Kelola hak akses peran & akun pengguna ini",
                                        fontSize = 12.sp,
                                        color = Slate500
                                    )
                                }
                            }

                            if (isSelf) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = VillageGreenSoft,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Ini adalah akun Anda sendiri yang sedang aktif sebagai Administrator Utama.",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = VillageGreenDeep,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else if (isTargetPrimaryAdmin) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFEDE9FE),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("primary_admin_protected_notice")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = Color(0xFF6D28D9),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Akun ini adalah Admin Utama desa. Perannya bersifat permanen dan tidak dapat diubah oleh siapa pun.",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF5B21B6),
                                            lineHeight = 17.sp
                                        )
                                    }
                                }
                            } else {
                                if (!isTargetAdmin) {
                                    Button(
                                        onClick = { roleChangeTarget = "ADMIN" },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("btn_make_admin_detail")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Security,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Jadikan Admin",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { roleChangeTarget = "WARGA" },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, Color(0xFF7C3AED)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF6D28D9)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("btn_demote_warga_detail")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PersonRemove,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Ubah Menjadi Warga Biasa",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { showDeleteConfirmDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFFFFF1F2),
                                        contentColor = Color(0xFFDC2626)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("btn_delete_user_detail")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteForever,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Hapus Pengguna",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Confirm Role Change Dialog
    if (!isTargetPrimaryAdmin) {
        roleChangeTarget?.let { newRole ->
        val isPromote = newRole == "ADMIN"
        AlertDialog(
            onDismissRequest = { roleChangeTarget = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isPromote) Icons.Default.Security else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isPromote) Color(0xFF7C3AED) else Color(0xFFE11D48)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPromote) "Jadikan Admin Desa" else "Ubah Menjadi Warga",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Text(
                    text = if (isPromote)
                        "Apakah Anda yakin ingin mengangkat '${user.fullName}' menjadi Administrator Desa? Pengguna ini akan memiliki akses penuh ke validasi surat, pengelolaan pengaduan, dan data APBDes."
                    else
                        "Apakah Anda yakin ingin mencabut hak akses admin '${user.fullName}' dan mengubahnya kembali menjadi Warga biasa?",
                    fontSize = 13.sp,
                    color = Slate700,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onChangeUserRole(user, newRole)
                        roleChangeTarget = null
                        val message = if (isPromote)
                            "Berhasil mengangkat ${user.fullName} menjadi Admin Desa!"
                        else
                            "Hak akses ${user.fullName} diubah menjadi Warga."
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPromote) Color(0xFF7C3AED) else Color(0xFFE11D48)
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isPromote) "Ya, Jadikan Admin" else "Ya, Ubah Jadi Warga",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { roleChangeTarget = null }) {
                    Text("Batal")
                }
            }
        )
        }
    }

    // Confirm Delete User Dialog
    if (showDeleteConfirmDialog && !isTargetPrimaryAdmin) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = Color(0xFFDC2626)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Hapus Pengguna?", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Text(
                    text = "Apakah Anda yakin ingin menghapus akun '${user.fullName}' secara permanen dari daftar pengguna aplikasi?",
                    fontSize = 13.sp,
                    color = Slate700,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onDeleteUser(user)
                        Toast.makeText(
                            context,
                            "Pengguna ${user.fullName} telah dihapus.",
                            Toast.LENGTH_SHORT
                        ).show()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Ya, Hapus Pengguna", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
