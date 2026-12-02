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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessageEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaSearchBar
import com.example.ui.components.DesaTopAppBar
import com.example.ui.components.RoleBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.*

@Composable
fun NewMessageScreen(
    currentUser: UserEntity,
    users: List<UserEntity>,
    allMessages: List<ChatMessageEntity>,
    onBack: () -> Unit,
    onSelectRecipient: (UserEntity) -> Unit,
    onUserClick: (UserEntity) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedRoleFilter by remember { mutableStateOf("SEMUA") }

    val availableRecipients = remember(users, currentUser.id) {
        users.filter { it.id != currentUser.id }
            .sortedWith(
                compareByDescending<UserEntity> { it.role.equals("ADMIN", ignoreCase = true) }
                    .thenBy { it.fullName.lowercase() }
            )
    }

    val lastMessageByPartner = remember(allMessages, users) {
        allMessages.groupBy { com.example.resolveCanonicalChatPartner(it.conversationWith, users) }
            .mapValues { entry -> entry.value.maxByOrNull { it.id } }
    }

    val filteredUsers = remember(availableRecipients, searchQuery, selectedRoleFilter) {
        availableRecipients.filter { user ->
            val matchesRole = when (selectedRoleFilter) {
                "ADMIN" -> user.role.equals("ADMIN", ignoreCase = true)
                "WARGA" -> !user.role.equals("ADMIN", ignoreCase = true)
                else -> true
            }
            val matchesQuery = searchQuery.isBlank() ||
                user.fullName.contains(searchQuery, ignoreCase = true) ||
                user.username.contains(searchQuery, ignoreCase = true) ||
                user.phone.contains(searchQuery, ignoreCase = true) ||
                user.address.contains(searchQuery, ignoreCase = true)
            matchesRole && matchesQuery
        }
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Pesan Baru",
                onBackClick = onBack
            )
        },
        containerColor = Slate50
    ) { padding ->
        val adminCount = availableRecipients.count { it.role.equals("ADMIN", ignoreCase = true) }
        val wargaCount = availableRecipients.count { !it.role.equals("ADMIN", ignoreCase = true) }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        placeholderText = "Cari nama, nomor HP, atau alamat..."
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Role Filter Pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecipientFilterChip(
                            label = "Semua (${availableRecipients.size})",
                            selected = selectedRoleFilter == "SEMUA",
                            onClick = { selectedRoleFilter = "SEMUA" },
                            testTag = "filter_recipient_all"
                        )
                        RecipientFilterChip(
                            label = "Admin Desa ($adminCount)",
                            selected = selectedRoleFilter == "ADMIN",
                            onClick = { selectedRoleFilter = "ADMIN" },
                            testTag = "filter_recipient_admin"
                        )
                        RecipientFilterChip(
                            label = "Warga ($wargaCount)",
                            selected = selectedRoleFilter == "WARGA",
                            onClick = { selectedRoleFilter = "WARGA" },
                            testTag = "filter_recipient_warga"
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }

            if (filteredUsers.isEmpty()) {
                Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Slate100),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PersonSearch,
                                    contentDescription = null,
                                    tint = Slate400,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Penerima tidak ditemukan",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate700
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Coba ubah kata kunci pencarian atau pilih filter peran lainnya.",
                                fontSize = 13.sp,
                                color = Slate500
                            )
                        }
                    }
            } else {
                Text(
                    text = "DAFTAR KONTAK (${filteredUsers.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate500,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(bottom = 2.dp)
                )

                filteredUsers.forEach { user ->
                    key(user.id) {
                        val isAdmin = user.role.equals("ADMIN", ignoreCase = true)
                        val previousLastMsg = lastMessageByPartner[user.fullName]
                        val hasHistory = previousLastMsg != null

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRecipient(user) }
                            .testTag("new_msg_user_${user.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                avatarUrl = user.avatarUrl,
                                name = user.fullName,
                                size = 50.dp,
                                textSize = 18.sp,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (isAdmin) Color(0xFF7C3AED) else VillageGreen
                                )
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = user.fullName,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate900,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .testTag("new_msg_user_name_${user.id}")
                                    )
                                    RoleBadge(role = user.role)
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = user.phone.ifBlank { "@${user.username}" },
                                    fontSize = 12.sp,
                                    color = Slate600
                                )

                                if (user.address.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = Slate400,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = user.address,
                                            fontSize = 11.sp,
                                            color = Slate500,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (hasHistory && previousLastMsg != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val preview = when {
                                        previousLastMsg.imageUrl.isNotBlank() && previousLastMsg.message.isBlank() -> "[Gambar]"
                                        previousLastMsg.imageUrl.isNotBlank() -> "[Foto] ${previousLastMsg.message}"
                                        else -> previousLastMsg.message
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = VillageGreenDark,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Lanjutkan: $preview",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = VillageGreenDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(VillageGreenSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Mulai chat dengan ${user.fullName}",
                                    tint = VillageGreenDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun RecipientFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) VillageGreen else Color.White,
        border = BorderStroke(1.dp, if (selected) VillageGreen else Slate200),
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
