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
import com.example.data.model.BillEntity
import com.example.data.model.UserEntity
import com.example.ui.components.DesaTopAppBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun BillsScreen(
    bills: List<BillEntity>,
    currentUser: UserEntity? = null,
    onBack: () -> Unit,
    onPayBill: (BillEntity) -> Unit
) {
    BackHandler(onBack = onBack)
    val lunasCount = bills.count { it.status == "LUNAS" }
    val pendingCount = bills.count { it.status == "PENDING" }
    var selectedBillToPay by remember { mutableStateOf<BillEntity?>(null) }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Iuran Bulanan",
                onBackClick = onBack,
                userAvatarUrl = currentUser?.avatarUrl,
                userName = currentUser?.fullName
            )
        },
        containerColor = Slate50
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Stats Cards matching screenshot: LUNAS & PENDING
            Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // LUNAS card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE8F7F0)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "LUNAS",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate500,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = lunasCount.toString(),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF10B981)
                            )
                        }
                    }

                    // PENDING card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        shadowElevation = 1.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFECEE)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "PENDING",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate500,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = pendingCount.toString(),
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEF4444)
                            )
                        }
                    }
                }

            // RIWAYAT TAGIHAN
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = Slate500,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "RIWAYAT TAGIHAN",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Slate500,
                    letterSpacing = 1.sp
                )
            }

            bills.forEach { bill ->
                key(bill.id) {
                    val formattedAmount = "Rp " + NumberFormat.getNumberInstance(Locale("id", "ID")).format(bill.amount)
                    Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (bill.status != "LUNAS") {
                                selectedBillToPay = bill
                            }
                        }
                        .testTag("bill_item_${bill.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Cyan/Teal icon container matching screenshot
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFFE0F7FA)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreditCard,
                                contentDescription = null,
                                tint = Color(0xFF00838F),
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bill.monthYear,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Slate900
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formattedAmount,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = VillageGreenDark
                            )
                        }

                        // LUNAS Badge matching screenshot
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (bill.status == "LUNAS") Color(0xFF10B981) else Color(0xFFEF4444))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = bill.status,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Slate300,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                }
            }

            // Dark Guidance Card matching screenshot: "PANDUAN"
            Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF0F172A),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "PANDUAN",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                letterSpacing = 1.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Gunakan tombol konfirmasi untuk mengirimkan bukti bayar ke pengurus melalui pesan aplikasi agar status segera divalidasi.",
                            fontSize = 13.sp,
                            color = Color(0xFF94A3B8),
                            lineHeight = 20.sp
                        )
                    }
                }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    // Payment Dialog for pending bills
    selectedBillToPay?.let { bill ->
        AlertDialog(
            onDismissRequest = { selectedBillToPay = null },
            title = { Text("Konfirmasi Pembayaran Iuran", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tagihan: ${bill.monthYear}", fontWeight = FontWeight.SemiBold)
                    Text("Total: Rp ${NumberFormat.getNumberInstance(Locale("id", "ID")).format(bill.amount)}")
                    Text("Pilihan Metode:", fontSize = 12.sp, color = Slate500)
                    Text("1. QRIS Desa Ukir (Scan & Pay)", fontSize = 13.sp)
                    Text("2. Transfer Rekening Kas RT / Desa", fontSize = 13.sp)
                    Text("3. Setor Tunai ke Bendahara RT", fontSize = 13.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPayBill(bill)
                        selectedBillToPay = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VillageGreen)
                ) {
                    Text("Bayar Sekarang")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedBillToPay = null }) {
                    Text("Batal")
                }
            }
        )
    }
}
