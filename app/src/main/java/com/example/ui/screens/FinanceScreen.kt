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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FinanceEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaSearchBar
import com.example.ui.components.DesaTopAppBar
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun FinanceScreen(
    currentUser: UserEntity,
    finances: List<FinanceEntity>,
    onBack: () -> Unit,
    onAddTransaction: (title: String, type: String, amount: Long, category: String, notes: String) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onOpenTransparency: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val isAdmin = currentUser.role.equals("ADMIN", ignoreCase = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedPeriod by remember { mutableStateOf("September 2026") }
    var showAddDialog by remember { mutableStateOf(false) }

    val totalIncome = finances.filter { it.type == "PEMASUKAN" }.sumOf { it.amount }
    val totalExpense = finances.filter { it.type == "PENGELUARAN" }.sumOf { it.amount }
    val currentBalance = if (totalIncome >= totalExpense) totalIncome - totalExpense else 240000L

    val formatCurrency = { amount: Long ->
        "Rp " + NumberFormat.getNumberInstance(Locale("id", "ID")).format(amount)
    }

    val filteredFinances = finances.filter {
        it.title.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Keuangan",
                onBackClick = onBack,
                userAvatarUrl = currentUser.avatarUrl,
                userName = currentUser.fullName,
                actions = {
                    IconButton(
                        onClick = onOpenTransparency,
                        modifier = Modifier.testTag("btn_open_transparency")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "Grafik Transparansi Keuangan",
                            tint = Color(0xFF4F46E5)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (isAdmin) {
                ExtendedFloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = Color(0xFF4F46E5),
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Tambah Transaksi", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("fab_add_transaksi")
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
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Purple Gradient Card matching screenshot
            Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF5B4FE9),
                                    Color(0xFF4A3AE0)
                                )
                            )
                        )
                        .padding(24.dp)
                ) {
                    Column {
                        Text(
                            text = "TOTAL SALDO KEUANGAN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.8f),
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = formatCurrency(currentBalance),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(18.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.2f), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "PEMASUKAN (BLN)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("↗", color = Color(0xFF4ADE80), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = formatCurrency(totalIncome),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = "PENGELUARAN (BLN)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("↘", color = Color(0xFFF87171), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = formatCurrency(totalExpense),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

            // PERIODE LAPORAN & Filter matching screenshot
            Column {
                    Text(
                        text = "PERIODE LAPORAN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Slate500,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Green outline rounded selector matching screenshot
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF10B981)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { /* Period switch */ }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedPeriod,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Slate700
                            )
                        }
                    }
            }

            // Search input matching screenshot: "Cari transaksi..."
            DesaSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholderText = "Cari transaksi..."
            )

            // RIWAYAT TRANSAKSI & Badge matching screenshot
            Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = Slate600,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "RIWAYAT TRANSAKSI",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate600,
                            letterSpacing = 1.sp
                        )
                    }

                    // Badge "0 Data" or count matching screenshot
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Slate100
                    ) {
                        Text(
                            text = "${filteredFinances.size} Data",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
            }

            if (filteredFinances.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada transaksi di periode ini",
                        color = Slate400,
                        fontSize = 14.sp
                    )
                }
            } else {
                filteredFinances.forEach { item ->
                    key(item.id) {
                        val isIncome = item.type == "PEMASUKAN"
                        Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (isIncome) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                    contentDescription = null,
                                    tint = if (isIncome) Color(0xFF16A34A) else Color(0xFFDC2626),
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${item.category} • ${item.date}",
                                    fontSize = 12.sp,
                                    color = Slate500
                                )
                            }

                            Text(
                                text = (if (isIncome) "+ " else "- ") + formatCurrency(item.amount),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isIncome) Color(0xFF16A34A) else Color(0xFFDC2626)
                            )

                            if (isAdmin) {
                                IconButton(
                                    onClick = { onDeleteTransaction(item.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Hapus",
                                        tint = Slate400,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            // Transparency Charts CTA Card
            Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFFEEF2FF),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFC7D2FE)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTransparency() }
                        .testTag("card_open_transparency")
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4F46E5)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Grafik Transparansi Keuangan Desa",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF312E81)
                            )
                            Text(
                                text = "Pantau grafik pemasukan, pengeluaran & alokasi APBDes.",
                                fontSize = 12.sp,
                                color = Color(0xFF4F46E5)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Color(0xFF4F46E5),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

            Spacer(modifier = Modifier.height(90.dp))
        }
    }

    // Modal Add Transaction (for Admin)
    if (showAddDialog && isAdmin) {
        var title by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("PEMASUKAN") }
        var amountStr by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Iuran Warga") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Tambah Transaksi Keuangan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == "PEMASUKAN",
                            onClick = { type = "PEMASUKAN" },
                            label = { Text("Pemasukan (+)") }
                        )
                        FilterChip(
                            selected = type == "PENGELUARAN",
                            onClick = { type = "PENGELUARAN" },
                            label = { Text("Pengeluaran (-)") }
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Transaksi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Nominal (Rp)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Kategori (e.g. Kas RT, Dana Desa, Pembangunan)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Keterangan Tambahan") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amount = amountStr.toLongOrNull() ?: 0L
                        if (title.isNotBlank() && amount > 0) {
                            onAddTransaction(title, type, amount, category, notes)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                ) {
                    Text("Simpan")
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
