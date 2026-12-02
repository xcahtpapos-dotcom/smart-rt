package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.data.model.NewsEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaTopAppBar
import com.example.ui.theme.*

@Composable
fun NewsScreen(
    currentUser: UserEntity,
    newsList: List<NewsEntity>,
    onBack: () -> Unit,
    onAddNews: (title: String, content: String, category: String) -> Unit,
    onDeleteNews: (Long) -> Unit,
    onUserClick: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val isAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Berita",
                onBackClick = onBack,
                userAvatarUrl = currentUser.avatarUrl,
                userName = currentUser.fullName,
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("btn_add_news")
                        ) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = "Tambah Berita", tint = Color(0xFF0EA5E9))
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (isAdmin) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = Color(0xFF0EA5E9),
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.Campaign, contentDescription = null) },
                    text = { Text("Buat Pengumuman", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("fab_add_news")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            newsList.forEach { news ->
                key(news.id) {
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
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = news.title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = news.date,
                                fontSize = 12.sp,
                                color = Slate400
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = news.content,
                            fontSize = 14.sp,
                            color = Slate700,
                            lineHeight = 22.sp
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = Slate100)
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onUserClick(news.publisher) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("news_publisher_${news.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Campaign,
                                    contentDescription = null,
                                    tint = Color(0xFF0EA5E9),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = news.publisher,
                                    fontSize = 12.sp,
                                    color = VillageGreenDark,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            if (isAdmin) {
                                IconButton(
                                    onClick = { onDeleteNews(news.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus", tint = Slate400, modifier = Modifier.size(18.dp))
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

    if (showAddDialog && isAdmin) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Umum") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Terbitkan Berita / Pengumuman Desa", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Pengumuman") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Isi Berita Lengkap") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && content.isNotBlank()) {
                            onAddNews(title, content, category)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9))
                ) {
                    Text("Terbitkan & Kirim Notifikasi")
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
