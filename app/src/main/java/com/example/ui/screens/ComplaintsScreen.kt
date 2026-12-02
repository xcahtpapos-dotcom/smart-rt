package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.MainViewModel
import com.example.data.model.ComplaintEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaSearchBar
import com.example.ui.components.DesaTopAppBar
import com.example.ui.components.PhotoSourceChooserDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.*
import com.example.util.ImageStorageHelper
import com.example.util.OpenImageFileManagerContract
import kotlinx.coroutines.launch

@Composable
fun ComplaintsScreen(
    viewModel: MainViewModel,
    currentUser: UserEntity,
    complaints: List<ComplaintEntity>,
    onBack: () -> Unit
) {
    val selectedComplaint by viewModel.selectedComplaint.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()

    // If a complaint is selected, show the full-screen Forum Detail Page
    val activeSelected = selectedComplaint?.let { selected ->
        complaints.find { it.id == selected.id } ?: selected
    }

    if (activeSelected != null) {
        ComplaintDetailScreen(
            complaint = activeSelected,
            viewModel = viewModel,
            currentUser = currentUser,
            users = users,
            onBack = { viewModel.closeComplaintDetail() }
        )
        return
    }

    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filteredList = complaints.filter {
        it.title.contains(searchQuery, ignoreCase = true) ||
            it.authorName.contains(searchQuery, ignoreCase = true) ||
            it.description.contains(searchQuery, ignoreCase = true) ||
            it.category.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Pengaduan Warga",
                onBackClick = onBack,
                userAvatarUrl = currentUser.avatarUrl,
                userName = currentUser.fullName,
                actions = {
                    IconButton(
                        onClick = { viewModel.triggerCloudSync() },
                        modifier = Modifier.testTag("btn_sync_cloud_complaints")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Sinkronisasi Cloud",
                            tint = VillageGreen
                        )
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
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                    DesaSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholderText = "Cari laporan atau topik diskusi...",
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VillageGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("btn_buat_laporan")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Buat Laporan",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Text(
                        text = "FORUM DISKUSI PENGADUAN",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate500,
                        letterSpacing = 1.sp
                    )
            }

            if (filteredList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada laporan pengaduan",
                        color = Slate500,
                        fontSize = 15.sp
                    )
                }
            } else {
                filteredList.forEach { complaint ->
                    key(complaint.id) {
                        val authorAvatar = complaint.authorAvatarUrl.ifBlank {
                            users.firstOrNull {
                                it.fullName.equals(complaint.authorName, ignoreCase = true)
                            }?.avatarUrl ?: ""
                        }
                        ComplaintCardItem(
                            complaint = complaint,
                            authorAvatarUrl = authorAvatar,
                            canDelete = currentUser.role.equals("ADMIN", ignoreCase = true) ||
                                complaint.authorName == currentUser.fullName,
                            onDelete = { viewModel.deleteComplaint(complaint.id) },
                            onOpenForum = { viewModel.selectComplaint(complaint) },
                            onAuthorClick = { viewModel.openUserDetailByName(complaint.authorName) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(72.dp))
        }
    }

    // Modal Create Complaint Dialog with optional Photo Picker
    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Infrastruktur") }
        var attachedImageUrl by remember { mutableStateOf("") }
        var isCopyingImage by remember { mutableStateOf(false) }
        var showPhotoSourceDialog by remember { mutableStateOf(false) }
        val categories = listOf("Infrastruktur", "Layanan", "Keamanan", "Sistem", "Bansos")

        val createPhotoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri: Uri? ->
            uri?.let { picked ->
                isCopyingImage = true
                coroutineScope.launch {
                    attachedImageUrl = ImageStorageHelper.savePickedImageToInternalStorage(context, picked)
                    isCopyingImage = false
                }
            }
        }

        val createFileManagerPicker = rememberLauncherForActivityResult(
            contract = OpenImageFileManagerContract()
        ) { uri: Uri? ->
            uri?.let { picked ->
                isCopyingImage = true
                coroutineScope.launch {
                    attachedImageUrl = ImageStorageHelper.savePickedImageToInternalStorage(context, picked)
                    isCopyingImage = false
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Buat Laporan Pengaduan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Laporan") },
                        placeholder = { Text("Misal: Lampu jalan mati / Perbaikan selokan") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_complaint_title")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Deskripsi / Detail Masalah") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_complaint_desc")
                    )

                    Text("Kategori:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Slate700)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(categories) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, fontSize = 11.sp) }
                            )
                        }
                    }

                    // Optional photo attachment
                    if (attachedImageUrl.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, Slate200, RoundedCornerShape(12.dp))
                        ) {
                            AsyncImage(
                                model = attachedImageUrl,
                                contentDescription = "Foto bukti laporan",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = { attachedImageUrl = "" },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(30.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hapus foto",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showPhotoSourceDialog = true },
                            enabled = !isCopyingImage,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VillageGreen),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = VillageGreenDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_attach_complaint_photo")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isCopyingImage) "Memuat foto..." else "Lampirkan Foto Bukti (Opsional)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && !isCopyingImage) {
                            viewModel.submitComplaint(
                                title = title.trim(),
                                description = description.trim(),
                                category = category,
                                imageUrl = attachedImageUrl
                            )
                            showCreateDialog = false
                        }
                    },
                    enabled = title.isNotBlank() && !isCopyingImage,
                    colors = ButtonDefaults.buttonColors(containerColor = VillageGreen),
                    modifier = Modifier.testTag("btn_submit_complaint")
                ) {
                    Text("Kirim Laporan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Batal")
                }
            }
        )

        if (showPhotoSourceDialog) {
            PhotoSourceChooserDialog(
                onDismiss = { showPhotoSourceDialog = false },
                onPickFromFileManager = {
                    try {
                        createFileManagerPicker.launch(Unit)
                    } catch (_: Exception) {
                        createPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                },
                onPickFromGallery = {
                    createPhotoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )
        }
    }
}

@Composable
private fun ComplaintCardItem(
    complaint: ComplaintEntity,
    authorAvatarUrl: String,
    canDelete: Boolean,
    onDelete: () -> Unit,
    onOpenForum: () -> Unit,
    onAuthorClick: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenForum)
            .testTag("complaint_card_${complaint.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(status = complaint.status)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Slate100
                    ) {
                        Text(
                            text = complaint.category,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Slate600,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = complaint.date,
                        fontSize = 12.sp,
                        color = Slate400
                    )
                    if (canDelete) {
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Hapus",
                                tint = Slate400,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = complaint.title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Slate900
            )

            if (complaint.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = complaint.description,
                    fontSize = 13.sp,
                    color = Slate600,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 19.sp
                )
            }

            if (complaint.imageUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                AsyncImage(
                    model = complaint.imageUrl,
                    contentDescription = "Foto laporan",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Slate200, RoundedCornerShape(14.dp))
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAuthorClick)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("complaint_author_${complaint.id}")
                ) {
                    UserAvatar(
                        avatarUrl = authorAvatarUrl,
                        name = complaint.authorName,
                        size = 26.dp,
                        textSize = 11.sp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = complaint.authorName,
                        fontSize = 13.sp,
                        color = Slate700,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(VillageGreenSoft)
                        .clickable(onClick = onOpenForum)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("btn_open_forum_${complaint.id}")
                ) {
                    if (complaint.imageUrl.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = VillageGreenDark,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Icon(
                        imageVector = Icons.Outlined.Forum,
                        contentDescription = null,
                        tint = VillageGreenDark,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (complaint.repliesCount > 0) "${complaint.repliesCount} Komentar" else "Diskusi",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = VillageGreenDark
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = VillageGreenDark,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
