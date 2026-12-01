package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Committee
import com.example.data.CurrencyFmt
import com.example.data.LocalAppLanguage
import com.example.data.MonthlyCashflowReport
import com.example.ui.theme.SemanticError
import com.example.ui.theme.SemanticSuccess
import com.example.util.ReportAndReceiptEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyCashflowReportDialog(
    committee: Committee?,
    report: MonthlyCashflowReport,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isEn = LocalAppLanguage.current.isEn
    val accent = if (report.isIncome) SemanticSuccess else SemanticError

    val titleText = when {
        isEn && report.isIncome -> "This Month Income Details"
        isEn -> "This Month Expense Details"
        report.isIncome -> "চলতি মাসের আয়-বিবরণী"
        else -> "চলতি মাসের ব্যয়-বিবরণী"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${report.monthLabel} • ${report.transactions.size} টি লেনদেন",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(
                    label = CurrencyFmt.formatBdt(report.totalAmountBdt),
                    color = accent
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Category Summary (Where)
                if (report.categoryBreakdown.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = accent.copy(alpha = 0.08f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (report.isIncome) {
                                    "কোথায় / কোন খাত থেকে আয়:"
                                } else {
                                    "কোথায় / কোন খাতে ব্যয়:"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            val denom = report.totalAmountBdt.coerceAtLeast(1L).toDouble()
                            report.categoryBreakdown.forEach { cat ->
                                val pct = String.format(java.util.Locale.US, "%.0f%%", (cat.totalBdt * 100.0) / denom)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "• ${cat.category} (${cat.count} টি)",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${CurrencyFmt.formatBdt(cat.totalBdt)} ($pct)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Channel Summary (How)
                if (report.channelBreakdown.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        report.channelBreakdown.forEach { ch ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "${ch.channel.bnLabel}: ${CurrencyFmt.formatBdt(ch.totalBdt)} (${ch.count})",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                if (report.isIncome && report.memberReceipts.isNotEmpty()) {
                    Surface(
                        color = SemanticSuccess.copy(alpha = 0.08f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "PDF ওপেন করলে ১ থেকে ${report.memberReceipts.size} নং পেইজে প্রতিজন সদস্যের আলাদা আলাদা রসিদ (প্রিন্ট উপযোগী) এবং শেষ পেইজে মোট আয়ের সারসংক্ষেপ থাকবে।",
                            style = MaterialTheme.typography.labelSmall,
                            color = SemanticSuccess,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                if (report.transactions.isEmpty() && report.memberReceipts.isEmpty()) {
                    Text(
                        text = if (report.isIncome) {
                            "এই মাসে (${report.monthLabel}) এখনো কোনো আয় রেকর্ড করা হয়নি।"
                        } else {
                            "এই মাসে (${report.monthLabel}) এখনো কোনো ব্যয় রেকর্ড করা হয়নি।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val displayedTxs = if (report.isIncome && report.memberReceipts.isNotEmpty()) {
                        report.otherIncomeTransactions
                    } else {
                        report.transactions
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (report.isIncome && report.memberReceipts.isNotEmpty()) {
                            item(key = "member_receipts_header") {
                                Text(
                                    text = "সদস্যদের আলাদা রসিদ (ক্রমিক ১–${report.memberReceipts.size}):",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                            items(report.memberReceipts, key = { "mr_${it.serialNumber}_${it.memberId}" }) { mr ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${mr.serialNumber}. ${mr.memberName} (${mr.memberCode})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = CurrencyFmt.formatBdt(mr.totalPaidBdt),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accent
                                            )
                                        }
                                        if (mr.pastDuePaidBdt > 0L && mr.pastDuePaidMonthNames.isNotBlank()) {
                                            Text(
                                                text = "বকেয়া (${CurrencyFmt.formatBdt(mr.pastDuePaidBdt)}): ${mr.pastDuePaidMonthNames}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = com.example.ui.theme.SemanticWarning
                                            )
                                        }
                                        if (mr.currentMonthPaidBdt > 0L && mr.currentMonthPaidMonthNames.isNotBlank()) {
                                            Text(
                                                text = "চলতি (${CurrencyFmt.formatBdt(mr.currentMonthPaidBdt)}): ${mr.currentMonthPaidMonthNames}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = accent
                                            )
                                        }
                                        if (mr.advancePaidBdt > 0L && mr.advancePaidMonthNames.isNotBlank()) {
                                            Text(
                                                text = "অগ্রিম (${CurrencyFmt.formatBdt(mr.advancePaidBdt)}): ${mr.advancePaidMonthNames}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = com.example.ui.theme.SemanticInfo
                                            )
                                        }
                                        mr.lines.forEach { line ->
                                            Text(
                                                text = "• ${line.monthLabel} (${line.typeTagBn}): ${CurrencyFmt.formatBdt(line.paidAmountBdt)}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Text(
                                            text = "রশিদ: ${mr.receiptNumbersSummary} • ${mr.paymentDatesSummary}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (displayedTxs.isNotEmpty()) {
                                item(key = "all_tx_header") {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "অন্যান্য আয় ও দান / সদকা (${displayedTxs.size} টি):",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        items(displayedTxs, key = { it.id }) { tx ->
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = tx.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = CurrencyFmt.formatBdt(tx.amountBdt),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accent
                                        )
                                    }
                                    Text(
                                        text = "খাত: ${tx.category.ifBlank { "সাধারণ" }} • মাধ্যম: ${tx.channelEnum.bnLabel} • ${tx.transactionDateStr}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val partyLabel = if (report.isIncome) "দাতা/সদস্য" else "প্রাপক/স্থান"
                                    val metaParts = buildList {
                                        if (tx.donorOrPayeeName.isNotBlank()) add("$partyLabel: ${tx.donorOrPayeeName}")
                                        if (tx.receiptNumber.isNotBlank()) add("রশিদ: ${tx.receiptNumber}")
                                        if (tx.recordedByName.isNotBlank()) add("এন্ট্রি: ${tx.recordedByName}")
                                    }
                                    if (metaParts.isNotEmpty()) {
                                        Text(
                                            text = metaParts.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val noteText = tx.notes?.trim().orEmpty()
                                    if (noteText.isNotEmpty()) {
                                        Text(
                                            text = "বিবরণ: $noteText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val c = committee ?: Committee(name = "মসজিদ কেয়ার")
                        val opened = ReportAndReceiptEngine.openMonthlyCashflowPdf(context, c, report)
                        onMessage(
                            if (opened) {
                                "PDF তৈরি হয়ে ওপেন করা হয়েছে (Downloads/MasjidCare-এ সংরক্ষিত)।"
                            } else {
                                "PDF Downloads/MasjidCare-এ সংরক্ষিত হয়েছে ও শেয়ার অপশন খোলা হয়েছে।"
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_cashflow_pdf_button")
                ) {
                    Icon(
                        imageVector = AppIcons.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isEn) "Open PDF Report" else "PDF ওপেন করুন")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val c = committee ?: Committee(name = "মসজিদ কেয়ার")
                            ReportAndReceiptEngine.shareMonthlyCashflowPdf(context, c, report)
                            onMessage("PDF Downloads/MasjidCare-এ সেভ ও শেয়ার করা হয়েছে।")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_cashflow_pdf_button")
                    ) {
                        Icon(AppIcons.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isEn) "Share" else "শেয়ার")
                    }
                    OutlinedButton(
                        onClick = {
                            val c = committee ?: Committee(name = "মসজিদ কেয়ার")
                            ReportAndReceiptEngine.printMonthlyCashflowPdf(context, c, report)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("print_cashflow_pdf_button")
                    ) {
                        Icon(AppIcons.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isEn) "Print" else "প্রিন্ট")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("close_cashflow_dialog_button")
                    ) {
                        Text(if (isEn) "Close" else "বন্ধ করুন")
                    }
                }
            }
        }
    )
}
