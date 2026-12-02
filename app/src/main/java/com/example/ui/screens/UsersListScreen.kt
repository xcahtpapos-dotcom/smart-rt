package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CitizenEntity
import com.example.data.model.ComplaintEntity
import com.example.data.model.LetterEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaSearchBar
import com.example.ui.components.DesaTopAppBar
import com.example.ui.components.RoleBadge
import com.example.ui.components.UserAvatar
import com.example.ui.theme.*

@Composable
fun UsersListScreen(
    currentUser: UserEntity,
    users: List<UserEntity>,
    selectedUser: UserEntity? = null,
    citizens: List<CitizenEntity> = emptyList(),
    complaints: List<ComplaintEntity> = emptyList(),
    letters: List<LetterEntity> = emptyList(),
    onSelectUser: (UserEntity?) -> Unit = {},
    onBack: () -> Unit,
    onChangeUserRole: (user: UserEntity, newRole: String) -> Unit = { _, _ -> },
    onDeleteUser: (user: UserEntity) -> Unit = {},
    onStartChat: (userName: String) -> Unit = {}
) {
    // Resolve live user from list so role changes reflect immediately on detail screen
    val activeSelectedUser = selectedUser?.let { sel ->
        users.find { (sel.uid.isNotBlank() && it.uid == sel.uid) || it.id == sel.id }
    }

    if (activeSelectedUser != null && activeSelectedUser.uid != currentUser.uid && activeSelectedUser.id != currentUser.id) {
        UserDetailScreen(
            user = activeSelectedUser,
            currentUser = currentUser,
            citizens = citizens,
            complaints = complaints,
            letters = letters,
            onBack = { onSelectUser(null) },
            onStartChat = onStartChat,
            onChangeUserRole = onChangeUserRole,
            onDeleteUser = onDeleteUser
        )
        return
    }

    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }

    val filteredUsers = users.filter {
        it.fullName.contains(searchQuery, ignoreCase = true) ||
            it.role.contains(searchQuery, ignoreCase = true) ||
            it.phone.contains(searchQuery) ||
            it.address.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Pengguna Aplikasi",
                onBackClick = onBack,
                userAvatarUrl = currentUser.avatarUrl,
                userName = currentUser.fullName
            )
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
            DesaSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholderText = "Cari pengguna...",
                modifier = Modifier.padding(bottom = 2.dp)
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Slate200),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("banner_users_vs_citizens")
            ) {
                Text(
                    text = "Akun Pengguna Terdaftar • Menampilkan akun yang masuk/mendaftar di aplikasi (terpisah dari Data Warga yang hanya diisi Admin).",
                    fontSize = 11.sp,
                    color = Slate600,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            if (filteredUsers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada pengguna yang sesuai",
                        color = Slate500,
                        fontSize = 14.sp
                    )
                }
            } else {
                filteredUsers.forEach { user ->
                    key(user.id) {
                        val isAdmin = user.role.equals("ADMIN", ignoreCase = true)

                        Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectUser(user) }
                            .testTag("user_item_${user.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                avatarUrl = user.avatarUrl,
                                name = user.fullName,
                                size = 52.dp,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (isAdmin) Color(0xFF7C3AED) else VillageGreen
                                )
                            )

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = user.fullName,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate900
                                    )
                                    if (user.id == currentUser.id) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "(Saya)",
                                            fontSize = 12.sp,
                                            color = VillageGreenDark,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = user.phone.ifBlank {
                                        user.username.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "Akun Terdaftar"
                                    },
                                    fontSize = 13.sp,
                                    color = Slate500
                                )
                            }

                            RoleBadge(role = user.role)

                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Lihat detail ${user.fullName}",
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
}
