package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.MainViewModel
import com.example.data.model.ComplaintEntity
import com.example.data.model.ComplaintReplyEntity
import com.example.data.model.UserEntity
import com.example.ui.components.PhotoSourceChooserDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.*
import com.example.util.ImageStorageHelper
import com.example.util.OpenImageFileManagerContract
import kotlinx.coroutines.launch

@Composable
fun ComplaintDetailScreen(
    complaint: ComplaintEntity,
    viewModel: MainViewModel,
    currentUser: UserEntity,
    users: List<UserEntity>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val replies by viewModel.getRepliesForComplaint(complaint.id)
        .collectAsStateWithLifecycle(emptyList())

    var replyText by remember { mutableStateOf("") }
    var pendingImageUri by remember { mutableStateOf<String?>(null) }
    var isProcessingImage by remember { mutableStateOf(false) }
    var replyingTo by remember { mutableStateOf<ComplaintReplyEntity?>(null) }
    var fullscreenImageUrl by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val canDeleteComplaint =
        currentUser.role.equals("ADMIN", ignoreCase = true) ||
            complaint.authorName == currentUser.fullName

    var showPhotoSourceDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { picked ->
            isProcessingImage = true
            coroutineScope.launch {
                val savedPath = ImageStorageHelper.savePickedImageToInternalStorage(context, picked)
                pendingImageUri = savedPath
                isProcessingImage = false
            }
        }
    }

    val fileManagerPickerLauncher = rememberLauncherForActivityResult(
        contract = OpenImageFileManagerContract()
    ) { uri: Uri? ->
        uri?.let { picked ->
            isProcessingImage = true
            coroutineScope.launch {
                val savedPath = ImageStorageHelper.savePickedImageToInternalStorage(context, picked)
                pendingImageUri = savedPath
                isProcessingImage = false
            }
        }
    }

    // Auto-scroll to bottom when a new comment arrives
    LaunchedEffect(replies.size) {
        if (replies.isNotEmpty()) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    // Resolve avatar URLs from user list when available
    fun resolveAvatar(name: String, storedAvatar: String): String {
        if (storedAvatar.isNotBlank()) return storedAvatar
        return users.firstOrNull {
            it.fullName.equals(name, ignoreCase = true)
        }?.avatarUrl ?: ""
    }

    Scaffold(
        topBar = {
            Surface(
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_back_forum")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke daftar pengaduan",
                            tint = Slate900
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Forum Pengaduan",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate900,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${replies.size} Komentar • ${complaint.category}",
                            fontSize = 12.sp,
                            color = Slate500,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    StatusBadge(status = complaint.status)

                    if (canDeleteComplaint) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("btn_delete_complaint_detail")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Hapus pengaduan",
                                tint = Slate500
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            ForumCommentComposer(
                replyText = replyText,
                onReplyTextChange = { replyText = it },
                pendingImageUri = pendingImageUri,
                isProcessingImage = isProcessingImage,
                replyingTo = replyingTo,
                onCancelQuote = { replyingTo = null },
                onRemoveImage = { pendingImageUri = null },
                onPickImage = { showPhotoSourceDialog = true },
                onSend = {
                    val trimmed = replyText.trim()
                    val imageToSend = pendingImageUri.orEmpty()
                    if (trimmed.isNotEmpty() || imageToSend.isNotEmpty()) {
                        val quote = replyingTo
                        val quotePreview = when {
                            quote == null -> ""
                            quote.message.isNotBlank() -> quote.message
                            quote.imageUrl.isNotBlank() -> "[Lampiran Foto]"
                            else -> ""
                        }
                        viewModel.addComplaintReply(
                            complaintId = complaint.id,
                            message = trimmed,
                            imageUrl = imageToSend,
                            replyToSender = quote?.senderName.orEmpty(),
                            replyToMessage = quotePreview
                        )
                        replyText = ""
                        pendingImageUri = null
                        replyingTo = null
                    }
                }
            )
        },
        containerColor = Slate50
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            // Item 0: Original Thread Post Card
            val authorAvatar = resolveAvatar(complaint.authorName, complaint.authorAvatarUrl)
                val authorIsAdmin = users.firstOrNull {
                    it.fullName.equals(complaint.authorName, ignoreCase = true)
                }?.role.equals("ADMIN", ignoreCase = true)

                ThreadStarterCard(
                    complaint = complaint,
                    authorAvatarUrl = authorAvatar,
                    authorIsAdmin = authorIsAdmin,
                    isCurrentUserAdmin = currentUser.role.equals("ADMIN", ignoreCase = true),
                    onUpdateStatus = { newStatus ->
                        viewModel.updateComplaintStatus(complaint, newStatus)
                    },
                    onImageClick = { img -> fullscreenImageUrl = img },
                    onAuthorClick = { viewModel.openUserDetailByName(complaint.authorName) }
                )

            // Item 1: Discussion Section Header
            Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Forum,
                            contentDescription = null,
                            tint = VillageGreenDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "DISKUSI FORUM",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate600,
                            letterSpacing = 0.8.sp
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VillageGreenLight
                    ) {
                        Text(
                            text = "${replies.size} Komentar",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = VillageGreenDeep,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

            if (replies.isEmpty()) {
                Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(VillageGreenSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = VillageGreen,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Belum ada komentar di forum ini",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Slate800
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Mulai diskusi dengan menulis tanggapan atau melampirkan foto kondisi lapangan.",
                                fontSize = 13.sp,
                                color = Slate500
                            )
                        }
                    }
            } else {
                replies.forEach { reply ->
                    key(reply.id) {
                        val senderAvatar = resolveAvatar(reply.senderName, reply.senderAvatarUrl)
                    ForumReplyCard(
                        reply = reply,
                        senderAvatarUrl = senderAvatar,
                        isMine = reply.senderName.equals(currentUser.fullName, ignoreCase = true),
                        onQuoteReply = { replyingTo = reply },
                        onImageClick = { img -> fullscreenImageUrl = img },
                        onSenderClick = { viewModel.openUserDetailByName(reply.senderName) },
                        onQuotedUserClick = { quoted -> viewModel.openUserDetailByName(quoted) }
                        )
                    }
                }
            }
        }
    }

    // Delete Complaint Confirmation
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Pengaduan?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Laporan \"${complaint.title}\" beserta seluruh komentar diskusinya akan dihapus.",
                    fontSize = 14.sp,
                    color = Slate600
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteComplaint(complaint.id)
                        onBack()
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

    if (showPhotoSourceDialog) {
        PhotoSourceChooserDialog(
            onDismiss = { showPhotoSourceDialog = false },
            onPickFromFileManager = {
                try {
                    fileManagerPickerLauncher.launch(Unit)
                } catch (_: Exception) {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            },
            onPickFromGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    // Full-screen Image Lightbox Dialog
    fullscreenImageUrl?.let { imgUrl ->
        Dialog(
            onDismissRequest = { fullscreenImageUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .clickable { fullscreenImageUrl = null }
            ) {
                AsyncImage(
                    model = imgUrl,
                    contentDescription = "Pratinjau gambar penuh",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { fullscreenImageUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .minimumInteractiveComponentSize()
                        .testTag("btn_close_fullscreen_image")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup pratinjau gambar",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ThreadStarterCard(
    complaint: ComplaintEntity,
    authorAvatarUrl: String,
    authorIsAdmin: Boolean,
    isCurrentUserAdmin: Boolean,
    onUpdateStatus: (String) -> Unit,
    onImageClick: (String) -> Unit,
    onAuthorClick: () -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("thread_starter_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Author + Date + Category Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAuthorClick)
                        .padding(vertical = 2.dp)
                        .testTag("thread_starter_author")
                ) {
                    UserAvatar(
                        avatarUrl = authorAvatarUrl,
                        name = complaint.authorName,
                        size = 42.dp,
                        border = BorderStroke(1.5.dp, if (authorIsAdmin) Color(0xFF7C3AED) else VillageGreen)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = complaint.authorName,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (authorIsAdmin) Color(0xFFEDE9FE) else VillageGreenSoft
                            ) {
                                Text(
                                    text = if (authorIsAdmin) "ADMIN" else "PELAPOR",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (authorIsAdmin) Color(0xFF6D28D9) else VillageGreenDeep,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Diposting pada ${complaint.date}",
                            fontSize = 12.sp,
                            color = Slate400
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Slate100
                ) {
                    Text(
                        text = complaint.category,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Slate700,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Title
            Text(
                text = complaint.title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Slate900,
                lineHeight = 25.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Description
            Text(
                text = complaint.description.ifBlank {
                    "Laporan pengaduan warga untuk perbaikan tata kelola dan fasilitas desa."
                },
                fontSize = 14.sp,
                color = Slate700,
                lineHeight = 21.sp
            )

            // Attached image on original complaint
            if (complaint.imageUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 240.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Slate200, RoundedCornerShape(16.dp))
                        .clickable { onImageClick(complaint.imageUrl) }
                        .testTag("complaint_starter_image")
                ) {
                    AsyncImage(
                        model = complaint.imageUrl,
                        contentDescription = "Foto bukti pengaduan",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Perbesar",
                                fontSize = 11.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Admin Status Control Panel
            if (isCurrentUserAdmin) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Slate100)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Ubah Status Laporan (Admin):",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate600
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("MENUNGGU", "DIPROSES", "SELESAI").forEach { st ->
                        val isSelected = complaint.status.equals(st, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onUpdateStatus(st) },
                            label = {
                                Text(
                                    text = st,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VillageGreenLight,
                                selectedLabelColor = VillageGreenDeep
                            ),
                            modifier = Modifier.testTag("chip_status_$st")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumReplyCard(
    reply: ComplaintReplyEntity,
    senderAvatarUrl: String,
    isMine: Boolean,
    onQuoteReply: () -> Unit,
    onImageClick: (String) -> Unit,
    onSenderClick: () -> Unit = {},
    onQuotedUserClick: (String) -> Unit = {}
) {
    val isAdmin = reply.senderRole.equals("ADMIN", ignoreCase = true)
    val cardBg = when {
        isAdmin -> Color(0xFFF0FDF4)
        isMine -> Color(0xFFF8FAFC)
        else -> Color.White
    }
    val cardBorder = when {
        isAdmin -> BorderStroke(1.dp, Color(0xFFBBF7D0))
        isMine -> BorderStroke(1.dp, VillageGreen.copy(alpha = 0.35f))
        else -> BorderStroke(1.dp, Slate200)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = cardBorder,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("forum_reply_card_${reply.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Sender Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onSenderClick)
                    .padding(vertical = 2.dp)
                    .testTag("reply_sender_${reply.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    avatarUrl = senderAvatarUrl,
                    name = reply.senderName,
                    size = 34.dp,
                    textSize = 13.sp,
                    border = BorderStroke(1.5.dp, if (isAdmin) Color(0xFF7C3AED) else VillageGreen)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = reply.senderName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isAdmin) VillageGreenDeep else Slate900,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isAdmin) Color(0xFFDCFCE7) else Color(0xFFEDE9FE)
                        ) {
                            Text(
                                text = if (isAdmin) "ADMIN DESA" else "WARGA",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdmin) Color(0xFF15803D) else Color(0xFF6D28D9),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (isMine) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "• Anda",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = VillageGreenDark
                            )
                        }
                    }
                    Text(
                        text = reply.timestamp,
                        fontSize = 11.sp,
                        color = Slate400
                    )
                }
            }

            // Quoted parent comment (if replying to someone)
            if (reply.replyToSender.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isAdmin) Color.White.copy(alpha = 0.8f) else Slate100,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .fillMaxHeight()
                                .background(VillageGreen)
                        )
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                            Text(
                                text = "Membalas @${reply.replyToSender}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = VillageGreenDark,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onQuotedUserClick(reply.replyToSender) }
                                    .testTag("reply_quoted_user_${reply.id}")
                            )
                            if (reply.replyToMessage.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = reply.replyToMessage,
                                    fontSize = 12.sp,
                                    color = Slate600,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Comment Text
            if (reply.message.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = reply.message,
                    fontSize = 14.sp,
                    color = Slate800,
                    lineHeight = 20.sp
                )
            }

            // Comment Image Attachment
            if (reply.imageUrl.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Slate200, RoundedCornerShape(14.dp))
                        .clickable { onImageClick(reply.imageUrl) }
                        .testTag("forum_reply_image_${reply.id}")
                ) {
                    AsyncImage(
                        model = reply.imageUrl,
                        contentDescription = "Gambar dari ${reply.senderName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.5f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Perbesar gambar",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(16.dp)
                        )
                    }
                }
            }

            // Action Row: Balas
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onQuoteReply)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("btn_quote_reply_${reply.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = "Balas komentar ${reply.senderName}",
                        tint = VillageGreenDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Balas",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = VillageGreenDark
                    )
                }
            }
        }
    }
}

@Composable
private fun ForumCommentComposer(
    replyText: String,
    onReplyTextChange: (String) -> Unit,
    pendingImageUri: String?,
    isProcessingImage: Boolean,
    replyingTo: ComplaintReplyEntity?,
    onCancelQuote: () -> Unit,
    onRemoveImage: () -> Unit,
    onPickImage: () -> Unit,
    onSend: () -> Unit
) {
    val canSend = (replyText.isNotBlank() || !pendingImageUri.isNullOrBlank()) && !isProcessingImage

    Surface(
        color = Color.White,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Active quote banner
            AnimatedVisibility(visible = replyingTo != null) {
                replyingTo?.let { target ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VillageGreenSoft,
                        border = BorderStroke(1.dp, VillageGreenLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Reply,
                                contentDescription = null,
                                tint = VillageGreenDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Membalas ${target.senderName}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = VillageGreenDeep
                                )
                                Text(
                                    text = target.message.ifBlank { "[Lampiran Foto]" },
                                    fontSize = 12.sp,
                                    color = Slate600,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onCancelQuote,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Batal membalas",
                                    tint = Slate500,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Pending image thumbnail preview
            AnimatedVisibility(visible = !pendingImageUri.isNullOrBlank() || isProcessingImage) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Slate50,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isProcessingImage) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Slate100),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = VillageGreen
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Memproses gambar...",
                                fontSize = 12.sp,
                                color = Slate600
                            )
                        } else if (!pendingImageUri.isNullOrBlank()) {
                            AsyncImage(
                                model = pendingImageUri,
                                contentDescription = "Pratinjau gambar lampiran",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Foto siap dikirim",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Slate800
                                )
                                Text(
                                    text = "Tambahkan keterangan atau langsung kirim",
                                    fontSize = 11.sp,
                                    color = Slate500
                                )
                            }
                            IconButton(
                                onClick = onRemoveImage,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_remove_pending_image")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cancel,
                                    contentDescription = "Hapus gambar",
                                    tint = Color(0xFFE11D48)
                                )
                            }
                        }
                    }
                }
            }

            // Input & Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                IconButton(
                    onClick = onPickImage,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(VillageGreenSoft)
                        .testTag("btn_attach_forum_image")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = "Kirim gambar",
                        tint = VillageGreenDark
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedTextField(
                    value = replyText,
                    onValueChange = onReplyTextChange,
                    placeholder = {
                        Text(
                            text = "Tulis komentar di forum...",
                            fontSize = 13.sp,
                            color = Slate400
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VillageGreen,
                        unfocusedBorderColor = Slate200,
                        focusedContainerColor = Slate50,
                        unfocusedContainerColor = Slate50
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_forum_comment")
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onSend,
                    enabled = canSend,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (canSend) VillageGreen else Slate200)
                        .testTag("btn_send_forum_comment")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim komentar",
                        tint = if (canSend) Color.White else Slate400
                    )
                }
            }
        }
    }
}
