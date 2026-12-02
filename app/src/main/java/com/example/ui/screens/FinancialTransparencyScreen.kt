package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FinanceEntity
import com.example.ui.components.DesaTopAppBar
import com.example.ui.theme.*
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.shape.rounded
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import java.text.NumberFormat
import java.util.Locale

private data class MonthlyBudgetPoint(
    val label: String,
    val fullMonth: String,
    val income: Long,
    val expense: Long
)

private data class AllocationSlice(
    val name: String,
    val amount: Long,
    val color: Color
)

@Composable
fun FinancialTransparencyScreen(
    finances: List<FinanceEntity>,
    onBack: () -> Unit,
    onOpenTransactions: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedMode by remember { mutableStateOf("APBDES") } // "APBDES" or "KAS"

    val formatRupiah = remember {
        { amount: Long ->
            "Rp " + NumberFormat.getNumberInstance(Locale("id", "ID")).format(amount)
        }
    }

    val formatShortAxis = remember {
        { value: Double ->
            val v = value.toLong()
            when {
                v >= 1_000_000_000L -> String.format(Locale("id", "ID"), "%.1fM", v / 1_000_000_000.0)
                v >= 1_000_000L -> "${v / 1_000_000L}jt"
                v >= 1_000L -> "${v / 1_000L}rb"
                else -> v.toString()
            }
        }
    }

    // Build chart dataset depending on selected mode
    val chartPoints = remember(finances, selectedMode) {
        if (selectedMode == "APBDES") {
            val extraSepIncome = finances.filter { it.type == "PEMASUKAN" }.sumOf { it.amount }
            val extraSepExpense = finances.filter { it.type == "PENGELUARAN" }.sumOf { it.amount }
            listOf(
                MonthlyBudgetPoint("Apr", "April 2026", 145_000_000L, 98_000_000L),
                MonthlyBudgetPoint("Mei", "Mei 2026", 120_000_000L, 112_000_000L),
                MonthlyBudgetPoint("Jun", "Juni 2026", 210_000_000L, 134_500_000L),
                MonthlyBudgetPoint("Jul", "Juli 2026", 165_000_000L, 128_000_000L),
                MonthlyBudgetPoint("Agu", "Agustus 2026", 140_000_000L, 115_000_000L),
                MonthlyBudgetPoint(
                    "Sep",
                    "September 2026",
                    133_000_000L + extraSepIncome,
                    93_000_000L + extraSepExpense
                )
            )
        } else {
            val grouped = finances.groupBy { entity ->
                extractShortMonthLabel(entity.date, entity.period)
            }
            if (grouped.isEmpty()) {
                listOf(MonthlyBudgetPoint("Sep", "September 2026", 0L, 0L))
            } else {
                grouped.entries.map { (label, list) ->
                    MonthlyBudgetPoint(
                        label = label,
                        fullMonth = list.firstOrNull()?.period ?: label,
                        income = list.filter { it.type == "PEMASUKAN" }.sumOf { it.amount },
                        expense = list.filter { it.type == "PENGELUARAN" }.sumOf { it.amount }
                    )
                }
            }
        }
    }

    val totalIncome = remember(chartPoints) { chartPoints.sumOf { it.income } }
    val totalExpense = remember(chartPoints) { chartPoints.sumOf { it.expense } }
    val balance = totalIncome - totalExpense
    val absorptionPercent = remember(totalIncome, totalExpense) {
        if (totalIncome > 0L) {
            ((totalExpense.toDouble() / totalIncome.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else 0
    }

    val allocationSlices = remember(finances, selectedMode, totalExpense) {
        if (selectedMode == "APBDES") {
            val baseTotal = totalExpense.coerceAtLeast(1L)
            listOf(
                AllocationSlice("Pembangunan & Infrastruktur", (baseTotal * 0.45).toLong(), Color(0xFF4F46E5)),
                AllocationSlice("Bantuan Sosial (BLT & Yatim)", (baseTotal * 0.25).toLong(), Color(0xFF10B981)),
                AllocationSlice("Pemberdayaan & UMKM", (baseTotal * 0.20).toLong(), Color(0xFFF59E0B)),
                AllocationSlice("Operasional Pemerintahan", (baseTotal * 0.10).toLong(), Color(0xFF0EA5E9))
            )
        } else {
            val expenseItems = finances.filter { it.type == "PENGELUARAN" }
            val palette = listOf(
                Color(0xFF4F46E5),
                Color(0xFF10B981),
                Color(0xFFF59E0B),
                Color(0xFFEF4444),
                Color(0xFF0EA5E9)
            )
            if (expenseItems.isNotEmpty()) {
                expenseItems.groupBy { it.category.ifBlank { "Lainnya" } }
                    .entries
                    .mapIndexed { idx, (cat, items) ->
                        AllocationSlice(
                            name = cat,
                            amount = items.sumOf { it.amount },
                            color = palette[idx % palette.size]
                        )
                    }
            } else {
                // Show income source proportions when no expenses recorded yet in Kas mode
                finances.groupBy { it.category.ifBlank { "Kas Desa" } }
                    .entries
                    .mapIndexed { idx, (cat, items) ->
                        AllocationSlice(
                            name = "$cat (Masuk)",
                            amount = items.sumOf { it.amount },
                            color = palette[idx % palette.size]
                        )
                    }
            }
        }
    }

    // Vico Model Producers
    val columnModelProducer = remember { CartesianChartModelProducer() }
    val lineModelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(chartPoints) {
        val incomeValues = chartPoints.map { it.income.toDouble() }
        val expenseValues = chartPoints.map { it.expense.toDouble() }

        columnModelProducer.runTransaction {
            columnSeries {
                series(incomeValues)
                series(expenseValues)
            }
        }

        var runningBalance = 0.0
        val trendValues = chartPoints.map { pt ->
            runningBalance += (pt.income - pt.expense).toDouble()
            runningBalance
        }
        lineModelProducer.runTransaction {
            lineSeries {
                series(trendValues)
            }
        }
    }

    val monthLabels = remember(chartPoints) { chartPoints.map { it.label } }
    val bottomFormatter = remember(monthLabels) {
        CartesianValueFormatter { _, value, _ ->
            monthLabels.getOrElse(value.toInt()) { "" }
        }
    }
    val startFormatter = remember(formatShortAxis) {
        CartesianValueFormatter { _, value, _ ->
            formatShortAxis(value)
        }
    }

    Scaffold(
        topBar = {
            DesaTopAppBar(
                title = "Transparansi Keuangan",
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
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            // 1. Mode Switcher: APBDes TA 2026 vs Kas Desa Real-Time
            Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Slate100,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TransparencyModeTab(
                            label = "APBDes TA 2026",
                            selected = selectedMode == "APBDES",
                            onClick = { selectedMode = "APBDES" },
                            modifier = Modifier.weight(1f),
                            testTag = "tab_mode_apbdes"
                        )
                        TransparencyModeTab(
                            label = "Kas Desa (${finances.size} Data)",
                            selected = selectedMode == "KAS",
                            onClick = { selectedMode = "KAS" },
                            modifier = Modifier.weight(1f),
                            testTag = "tab_mode_kas"
                        )
                    }
            }

            // 2. Hero Financial Summary Card
            Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF4338CA), Color(0xFF6366F1))
                            )
                        )
                        .padding(22.dp)
                        .testTag("card_transparency_summary")
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedMode == "APBDES") {
                                    "SURPLUS / SISA ANGGARAN APBDES"
                                } else {
                                    "SALDO KAS DESA REAL-TIME"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.85f),
                                letterSpacing = 0.7.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "Serapan $absorptionPercent%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = formatRupiah(balance),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TOTAL PEMASUKAN",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF4ADE80))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = formatRupiah(totalIncome),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TOTAL PENGELUARAN",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFCA5A5))
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = formatRupiah(totalExpense),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
            }

            // 3. Vico Grouped Bar Chart: Pemasukan vs Pengeluaran
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_vico_bar_chart")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Grafik Pemasukan & Pengeluaran",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900
                                )
                                Text(
                                    text = "Perbandingan bulanan anggaran desa",
                                    fontSize = 12.sp,
                                    color = Slate500
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = null,
                                tint = ServiceKeuangan
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Legend
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChartLegendItem(color = Color(0xFF10B981), label = "Pemasukan")
                            ChartLegendItem(color = Color(0xFFF43F5E), label = "Pengeluaran")
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        ProvideVicoTheme(rememberM3VicoTheme()) {
                            CartesianChartHost(
                                chart = rememberCartesianChart(
                                    rememberColumnCartesianLayer(
                                        columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                                            rememberLineComponent(
                                                fill = fill(Color(0xFF10B981)),
                                                thickness = 12.dp,
                                                shape = CorneredShape.rounded(topLeftPercent = 30, topRightPercent = 30)
                                            ),
                                            rememberLineComponent(
                                                fill = fill(Color(0xFFF43F5E)),
                                                thickness = 12.dp,
                                                shape = CorneredShape.rounded(topLeftPercent = 30, topRightPercent = 30)
                                            )
                                        )
                                    ),
                                    startAxis = VerticalAxis.rememberStart(
                                        valueFormatter = startFormatter
                                    ),
                                    bottomAxis = HorizontalAxis.rememberBottom(
                                        valueFormatter = bottomFormatter
                                    )
                                ),
                                modelProducer = columnModelProducer,
                                scrollState = rememberVicoScrollState(scrollEnabled = false),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            )
                        }
                    }
            }

            // 4. Vico Line Chart: Cumulative Surplus / Cash Trend
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_vico_line_chart")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tren Akumulasi Saldo Kas",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Slate900
                                )
                                Text(
                                    text = "Pertumbuhan saldo bersih desa per periode",
                                    fontSize = 12.sp,
                                    color = Slate500
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                contentDescription = null,
                                tint = VillageGreenDark
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        ProvideVicoTheme(rememberM3VicoTheme()) {
                            CartesianChartHost(
                                chart = rememberCartesianChart(
                                    rememberLineCartesianLayer(
                                        lineProvider = LineCartesianLayer.LineProvider.series(
                                            LineCartesianLayer.rememberLine(
                                                fill = LineCartesianLayer.LineFill.single(fill(ServiceKeuangan)),
                                                areaFill = LineCartesianLayer.AreaFill.single(
                                                    fill(ServiceKeuangan.copy(alpha = 0.16f))
                                                )
                                            )
                                        )
                                    ),
                                    startAxis = VerticalAxis.rememberStart(
                                        valueFormatter = startFormatter
                                    ),
                                    bottomAxis = HorizontalAxis.rememberBottom(
                                        valueFormatter = bottomFormatter
                                    )
                                ),
                                modelProducer = lineModelProducer,
                                scrollState = rememberVicoScrollState(scrollEnabled = false),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                            )
                        }
                    }
            }

            // 5. Donut Chart: Alokasi Anggaran / Kategori
            if (allocationSlices.isNotEmpty()) {
                val totalAlloc = allocationSlices.sumOf { it.amount }.coerceAtLeast(1L)
                Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_allocation_donut")
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (selectedMode == "APBDES") {
                                            "Alokasi Belanja Publik APBDes"
                                        } else {
                                            "Distribusi Kategori Kas Desa"
                                        },
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate900
                                    )
                                    Text(
                                        text = "Proporsi penggunaan dana desa",
                                        fontSize = 12.sp,
                                        color = Slate500
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.PieChart,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B)
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(132.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    DonutAllocationChart(
                                        slices = allocationSlices,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "Total",
                                            fontSize = 10.sp,
                                            color = Slate400
                                        )
                                        Text(
                                            text = formatShortAxis(totalAlloc.toDouble()),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Slate900
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(18.dp))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    allocationSlices.forEach { slice ->
                                        val pct = ((slice.amount.toDouble() / totalAlloc.toDouble()) * 100.0).toInt()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(slice.color)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = slice.name,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Slate800,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${formatRupiah(slice.amount)} ($pct%)",
                                                    fontSize = 11.sp,
                                                    color = Slate500
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                }
            }

            // 6. Monthly Cashflow Breakdown Table
            Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "RINCIAN PER PERIODE",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500,
                            letterSpacing = 0.8.sp
                        )

                        chartPoints.reversed().forEachIndexed { idx, pt ->
                            if (idx > 0) HorizontalDivider(color = Slate100)
                            val net = pt.income - pt.expense
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = pt.fullMonth,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Slate900
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (net >= 0) VillageGreenSoft else Color(0xFFFFE4E6)
                                    ) {
                                        Text(
                                            text = (if (net >= 0) "Surplus " else "Defisit ") + formatRupiah(kotlin.math.abs(net)),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (net >= 0) VillageGreenDeep else Color(0xFFE11D48),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Masuk: ${formatRupiah(pt.income)}",
                                        fontSize = 12.sp,
                                        color = VillageGreenDark
                                    )
                                    Text(
                                        text = "Keluar: ${formatRupiah(pt.expense)}",
                                        fontSize = 12.sp,
                                        color = Color(0xFFE11D48)
                                    )
                                }
                            }
                        }
                    }
            }

            // 7. Action CTA to Full Transaction Ledger
            OutlinedButton(
                    onClick = onOpenTransactions,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ServiceKeuangan),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ServiceKeuangan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("btn_open_finance_ledger")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buka Buku Kas & Riwayat Transaksi",
                        fontWeight = FontWeight.Bold
                    )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TransparencyModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color.White else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) ServiceKeuangan else Slate600,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Slate700
        )
    }
}

@Composable
private fun DonutAllocationChart(
    slices: List<AllocationSlice>,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.amount }.coerceAtLeast(1L).toFloat()
    var targetProgress by remember { mutableStateOf(0f) }
    LaunchedEffect(slices) { targetProgress = 1f }
    val animProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 700),
        label = "donut_sweep"
    )

    Canvas(modifier = modifier.padding(10.dp)) {
        val strokeWidth = 22.dp.toPx()
        val diameter = size.minDimension
        val topLeft = Offset(
            (size.width - diameter) / 2f,
            (size.height - diameter) / 2f
        )
        val arcSize = Size(diameter, diameter)

        var startAngle = -90f
        slices.forEach { slice ->
            val sweep = (slice.amount.toFloat() / total) * 360f * animProgress
            if (sweep > 0f) {
                drawArc(
                    color = slice.color,
                    startAngle = startAngle,
                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
            }
            startAngle += sweep
        }
    }
}

private fun extractShortMonthLabel(dateStr: String, periodStr: String): String {
    val p = periodStr.trim().lowercase()
    return when {
        p.contains("jan") -> "Jan"
        p.contains("feb") -> "Feb"
        p.contains("mar") -> "Mar"
        p.contains("apr") -> "Apr"
        p.contains("mei") || p.contains("may") -> "Mei"
        p.contains("jun") -> "Jun"
        p.contains("jul") -> "Jul"
        p.contains("agu") || p.contains("aug") -> "Agu"
        p.contains("sep") -> "Sep"
        p.contains("okt") || p.contains("oct") -> "Okt"
        p.contains("nov") -> "Nov"
        p.contains("des") || p.contains("dec") -> "Des"
        else -> {
            val parts = dateStr.split("/")
            when (parts.getOrNull(1)) {
                "01" -> "Jan"
                "02" -> "Feb"
                "03" -> "Mar"
                "04" -> "Apr"
                "05" -> "Mei"
                "06" -> "Jun"
                "07" -> "Jul"
                "08" -> "Agu"
                "09" -> "Sep"
                "10" -> "Okt"
                "11" -> "Nov"
                "12" -> "Des"
                else -> "Sep"
            }
        }
    }
}
