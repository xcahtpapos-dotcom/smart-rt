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
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NotificationItemEntity
import com.example.ui.components.DesaTopAppBar
import com.example.ui.theme.*

@Composable
fun NotificationsScreen(
    notifications: List<NotificationItemEntity>,
    onBack: () -> Unit = {},
    onMarkAllAsRead: () -> Unit,
    onNotificationClick: (NotificationItemEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Notifikasi",
                onBackClick = onBack,
                actions = {
                    IconButton(
                        onClick = onMarkAllAsRead,
                        modifier = Modifier.testTag("btn_mark_all_read")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DoneAll,
                            contentDescription = "Tandai semua dibaca",
                            tint = VillageGreenDark
                        )
                    }
                }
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
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada notifikasi baru",
                        color = Slate400,
                        fontSize = 15.sp
                    )
                }
            } else {
                notifications.forEach { item ->
                    key(item.id) {
                        val (circleBg, iconColor, icon) = when (item.type) {
                            "COMPLAINT" -> Triple(Color(0xFFDCFCE7), Color(0xFF16A34A), Icons.Default.ChatBubble)
                            "LETTER" -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), Icons.Default.Description)
                            "ANNOUNCEMENT" -> Triple(Color(0xFFE0F2FE), Color(0xFF0284C7), Icons.Default.Campaign)
                            "ROLE_CHANGE" -> Triple(Color(0xFFEDE9FE), Color(0xFF7C3AED), Icons.Default.AdminPanelSettings)
                            else -> Triple(Color(0xFFEDE9FE), Color(0xFF7C3AED), Icons.Default.Notifications)
                        }

                        Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNotificationClick(item) }
                            .testTag("notif_item_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(circleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = iconColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.message,
                                    fontSize = 14.sp,
                                    fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.SemiBold,
                                    color = Slate900,
                                    lineHeight = 20.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.timeAgo,
                                    fontSize = 12.sp,
                                    color = Slate400
                                )
                            }

                            if (!item.isRead) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEF4444))
                                )
                            }
                        }
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}
