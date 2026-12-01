package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Committee
import com.example.data.ContributionStatus
import com.example.data.CurrencyFmt
import com.example.data.Member
import com.example.data.MemberCategory
import com.example.data.MemberContact
import com.example.data.MemberStatus
import com.example.data.MonthlyContribution
import com.example.data.ReceiptPreviewBundle
import com.example.data.ReceiptSlipHelper
import com.example.ui.theme.MadinahGold
import com.example.ui.theme.SemanticError
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticWarning
import com.example.util.ImageUtils
import com.example.util.ReportAndReceiptEngine

private enum class LedgerFilter(
    val key: String,
    val labelBn: String,
    val pdfButtonLabel: String
) {
    ALL("all", "সকল", "সকল লেজার PDF"),
    DUE("due", "বকেয়া", "বকেয়া লেজার PDF"),
    PAID("paid", "পরিশোধিত", "পরিশোধিত লেজার PDF"),
    ADVANCE("advance", "অগ্রিম", "অগ্রিম লেজার PDF")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemberLedgerDialog(
    committee: Committee?,
    member: Member,
    contact: MemberContact?,
    canViewPoorPii: Boolean,
    canWrite: Boolean,
    allMemberContribs: List<MonthlyContribution>,
    onDismiss: () -> Unit,
    onOpenReceipt: (ReceiptPreviewBundle) -> Unit,
    onOpenCollect: (() -> Unit)? = null,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isPoorProtected = (member.categoryEnum == MemberCategory.POOR ||
        member.categoryEnum == MemberCategory.EXTREMELY_POOR) && !canViewPoorPii

    val entries = remember(member, allMemberContribs) {
        ReceiptSlipHelper.buildMemberLedgerEntries(member, allMemberContribs)
    }

    val totalDueBdt = remember(entries) { entries.sumOf { it.dueAmountBdt } }
    val totalPaidBdt = remember(entries) { entries.sumOf { it.paidAmountBdt } }
    val totalOutstandingBdt = remember(entries) {
        entries.filter { it.isCurrentOrPastDue }.sumOf { it.outstandingBdt }
    }
    val totalAdvanceBdt = remember(entries) {
        entries.filter { it.isAdvance }.sumOf { it.paidAmountBdt }
    }

    val dueEntries = remember(entries) {
        entries.filter { it.isCurrentOrPastDue && it.outstandingBdt > 0L }
    }
    val paidEntries = remember(entries) {
        entries.filter { !it.isAdvance && it.paidAmountBdt > 0L }
    }
    val advanceEntries = remember(entries) {
        entries.filter { it.isAdvance && it.paidAmountBdt > 0L }
    }

    var activeFilter by remember { mutableStateOf(LedgerFilter.ALL) }
    val filteredEntries = remember(entries, dueEntries, paidEntries, advanceEntries, activeFilter) {
        when (activeFilter) {
            LedgerFilter.ALL -> entries
            LedgerFilter.DUE -> dueEntries
            LedgerFilter.PAID -> paidEntries
            LedgerFilter.ADVANCE -> advanceEntries
        }
    }

    fun exportFilteredLedger(openImmediately: Boolean) {
        if (committee == null) return
        val targetEntries = filteredEntries
        if (targetEntries.isEmpty()) {
            onMessage("${activeFilter.labelBn} অংশে কোনো লেজার তথ্য নেই")
            return
        }
        if (openImmediately) {
            val file = ReportAndReceiptEngine.exportMemberLedgerPdf(
                context = context,
                committee = committee,
                member = member,
                contact = contact,
                isPoorProtected = isPoorProtected,
                entries = targetEntries,
                totalDueBdt = totalDueBdt,
                totalPaidBdt = totalPaidBdt,
                totalOutstandingBdt = totalOutstandingBdt,
                totalAdvanceBdt = totalAdvanceBdt,
                filterLabel = activeFilter.labelBn,
                filterTagKey = activeFilter.key,
                openImmediately = true
            )
            onMessage("${activeFilter.labelBn} লেজার PDF তৈরি হয়েছে: ${file.name}")
        } else {
            ReportAndReceiptEngine.printMemberLedgerPdf(
                context = context,
                committee = committee,
                member = member,
                contact = contact,
                isPoorProtected = isPoorProtected,
                entries = targetEntries,
                totalDueBdt = totalDueBdt,
                totalPaidBdt = totalPaidBdt,
                totalOutstandingBdt = totalOutstandingBdt,
                totalAdvanceBdt = totalAdvanceBdt,
                filterLabel = activeFilter.labelBn,
                filterTagKey = activeFilter.key
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .heightIn(max = 680.dp)
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bmp = remember(member.photoData) { ImageUtils.decodeBase64ToImageBitmap(member.photoData) }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = member.fullName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(42.dp)
                            )
                        } else {
                            Text(
                                text = member.fullName.take(1),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "সদস্য লেজার — ${member.fullName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (member.fatherName.isNotBlank()) {
                            Text(
                                text = "পিতা: ${member.fatherName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${member.memberCode} • ${member.categoryEnum.bnLabel} • মাসিক: ${CurrencyFmt.formatBdt(member.monthlyContribution)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Mobile & Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPoorProtected) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = SemanticWarning, modifier = Modifier.size(14.dp))
                            Text(
                                "মোবাইল: গোপনীয়তা সুরক্ষিত",
                                style = MaterialTheme.typography.labelSmall,
                                color = SemanticWarning
                            )
                        }
                    } else {
                        Text(
                            text = "মোবাইল: ${contact?.mobile?.takeIf { it.isNotBlank() } ?: "যুক্ত নেই"} • যোগ: ${member.joiningDateStr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = member.statusEnum.bnLabel,
                        color = if (member.statusEnum == MemberStatus.ACTIVE) SemanticSuccess else SemanticError
                    )
                }

                // 2x2 KPI summary grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LedgerKpiTile(
                        label = "মোট নির্ধারিত",
                        value = CurrencyFmt.formatBdt(totalDueBdt),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    LedgerKpiTile(
                        label = "মোট পরিশোধ",
                        value = CurrencyFmt.formatBdt(totalPaidBdt),
                        color = SemanticSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LedgerKpiTile(
                        label = "মোট বকেয়া",
                        value = CurrencyFmt.formatBdt(totalOutstandingBdt),
                        color = if (totalOutstandingBdt > 0L) SemanticError else SemanticSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    LedgerKpiTile(
                        label = "মোট অগ্রিম",
                        value = CurrencyFmt.formatBdt(totalAdvanceBdt),
                        color = SemanticInfo,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Single-row Filter Chips: সকল, বকেয়া, পরিশোধিত, অগ্রিম
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(LedgerFilter.entries, key = { it.key }) { f ->
                        val count = when (f) {
                            LedgerFilter.ALL -> entries.size
                            LedgerFilter.DUE -> dueEntries.size
                            LedgerFilter.PAID -> paidEntries.size
                            LedgerFilter.ADVANCE -> advanceEntries.size
                        }
                        FilterChip(
                            selected = activeFilter == f,
                            onClick = { activeFilter = f },
                            label = { Text("${f.labelBn} ($count)") },
                            modifier = Modifier.testTag("ledger_filter_${f.key}")
                        )
                    }
                }

                // Active Filter Ledger Action Strip (visible right below সকল/বকেয়া/পরিশোধিত/অগ্রিম!)
                if (committee != null) {
                    val activeAmountBdt = remember(filteredEntries, activeFilter) {
                        when (activeFilter) {
                            LedgerFilter.ALL -> totalPaidBdt
                            LedgerFilter.DUE -> filteredEntries.sumOf { it.outstandingBdt }
                            LedgerFilter.PAID -> filteredEntries.sumOf { it.paidAmountBdt }
                            LedgerFilter.ADVANCE -> filteredEntries.sumOf { it.paidAmountBdt }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeFilter.labelBn} লেজার (${filteredEntries.size} টি)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (activeFilter == LedgerFilter.DUE) {
                                        "মোট বকেয়া: ${CurrencyFmt.formatBdt(activeAmountBdt)}"
                                    } else {
                                        "মোট পরিশোধিত: ${CurrencyFmt.formatBdt(activeAmountBdt)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    enabled = filteredEntries.isNotEmpty(),
                                    onClick = { exportFilteredLedger(openImmediately = true) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("filter_ledger_pdf_button")
                                ) {
                                    Icon(AppIcons.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("লেজার PDF", style = MaterialTheme.typography.labelMedium)
                                }
                                IconButton(
                                    enabled = filteredEntries.isNotEmpty(),
                                    onClick = { exportFilteredLedger(openImmediately = false) },
                                    modifier = Modifier.testTag("filter_ledger_print_button")
                                ) {
                                    Icon(
                                        AppIcons.Print,
                                        contentDescription = "লেজার প্রিন্ট",
                                        tint = if (filteredEntries.isNotEmpty()) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Scrollable list using weight(1f, fill = false) so bottom buttons are NEVER clipped off-screen
                if (filteredEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "এই ফিল্টারে কোনো লেনদেন পাওয়া যায়নি",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .testTag("member_ledger_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredEntries, key = { it.id }) { entry ->
                            val statusLabel = when {
                                entry.isAdvance && entry.status == ContributionStatus.PAID -> "অগ্রিম পরিশোধিত"
                                entry.isAdvance && entry.status == ContributionStatus.PARTIAL -> "আংশিক অগ্রিম"
                                else -> entry.status.bnLabel
                            }
                            val statusColor = when {
                                entry.status == ContributionStatus.PAID -> SemanticSuccess
                                entry.status == ContributionStatus.PARTIAL -> SemanticWarning
                                entry.isAdvance -> SemanticInfo
                                else -> SemanticError
                            }
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                entry.monthLabel,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            StatusPill(entry.typeTagBn, MadinahGold)
                                            StatusPill(statusLabel, statusColor)
                                        }
                                        Text(
                                            "নির্ধারিত: ${CurrencyFmt.formatBdt(entry.dueAmountBdt)} • পরিশোধ: ${CurrencyFmt.formatBdt(entry.paidAmountBdt)} • বাকি: ${CurrencyFmt.formatBdt(entry.outstandingBdt)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (entry.paidAmountBdt > 0L) {
                                            Text(
                                                "রশিদ: ${entry.receiptNumber.ifBlank { "—" }} • ${entry.paymentDateStr} (${entry.paymentMethod.bnLabel})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val contrib = entry.contribution
                                        if (contrib != null && entry.paidAmountBdt > 0L) {
                                            IconButton(
                                                onClick = {
                                                    val related = ReceiptSlipHelper.findRelatedContributions(
                                                        clicked = contrib,
                                                        allMemberContribs = allMemberContribs
                                                    )
                                                    val bundle = ReceiptSlipHelper.buildFromContributions(
                                                        primary = contrib,
                                                        slipItems = related,
                                                        allMemberContribs = allMemberContribs,
                                                        member = member
                                                    )
                                                    onOpenReceipt(bundle)
                                                },
                                                modifier = Modifier.testTag("ledger_receipt_${entry.monthKey}")
                                            ) {
                                                Icon(
                                                    AppIcons.Receipt,
                                                    contentDescription = "পে-স্লিপ দেখুন",
                                                    tint = MadinahGold
                                                )
                                            }
                                        }
                                        if (entry.outstandingBdt > 0L && canWrite && onOpenCollect != null) {
                                            TextButton(
                                                onClick = onOpenCollect,
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                                modifier = Modifier.testTag("ledger_row_collect_${entry.monthKey}")
                                            ) {
                                                Text("আদায়", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Pinned Bottom Action Bar (ALWAYS visible in সকল, বকেয়া, পরিশোধিত, অগ্রিম)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (committee != null) {
                        OutlinedButton(
                            enabled = filteredEntries.isNotEmpty(),
                            onClick = { exportFilteredLedger(openImmediately = true) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("export_member_ledger_pdf")
                        ) {
                            Icon(AppIcons.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                activeFilter.pdfButtonLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (canWrite && onOpenCollect != null) {
                        Button(
                            onClick = onOpenCollect,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("ledger_collect_button")
                        ) {
                            Text(
                                "আদায় / অগ্রিম",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_ledger_button")
                    ) {
                        Text("বন্ধ করুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerKpiTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.10f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}
