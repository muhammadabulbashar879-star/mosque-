package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import com.example.ui.components.AppIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.Committee
import com.example.data.CommitteeFinancialSummary
import com.example.data.CommitteeNotice
import com.example.data.CommitteeOfficial
import com.example.data.CommitteeTransaction
import com.example.data.ContributionCollectionSubmission
import com.example.data.CurrencyFmt
import com.example.data.DhakaTime
import com.example.data.GlobalAd
import com.example.data.GlobalAnnouncement
import com.example.data.LocalAppLanguage
import com.example.data.Member
import com.example.data.MemberCategory
import com.example.data.MemberContact
import com.example.data.MemberStatus
import com.example.data.MonthlyContribution
import com.example.data.ReceiptPreviewBundle
import com.example.data.ReceiptSlipHelper
import com.example.data.RequestApprovalStatus
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.ui.components.AddEditMemberDialog
import com.example.ui.components.AutoSlidingAdCarousel
import com.example.ui.components.CommitteeListDialog
import com.example.ui.components.MemberLedgerDialog
import com.example.ui.components.MonthlyCashflowReportDialog
import com.example.ui.components.MonthlyFinanceBarChart
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.ScrollingAnnouncementBanner
import com.example.ui.components.StatMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.IslamicGreenDeep
import com.example.ui.theme.MadinahGold
import com.example.ui.theme.SemanticError
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticWarning
import com.example.util.ImageUtils
import com.example.util.ImportedMemberRow
import com.example.util.ReportAndReceiptEngine
import com.example.viewmodel.MemberOutstandingSummary
import com.example.viewmodel.MonthlyChartPoint

@Composable
fun CommitteeOverviewTab(
    committee: Committee? = null,
    members: List<Member> = emptyList(),
    committeeOfficials: List<CommitteeOfficial> = emptyList(),
    contactsMap: Map<String, MemberContact> = emptyMap(),
    outstandingList: List<MemberOutstandingSummary> = emptyList(),
    canViewPoorPii: Boolean = false,
    canWrite: Boolean = false,
    isMainCommitteeAdmin: Boolean = false,
    isCollectorRole: Boolean = false,
    canViewAllDueAdvance: Boolean = false,
    currentMemberId: String? = null,
    currentUserEmail: String = "",
    currentUserUid: String = "",
    collectionSubmissions: List<ContributionCollectionSubmission> = emptyList(),
    onReviewCollectionSubmission: (ContributionCollectionSubmission, Boolean, String?) -> Unit = { _, _, _ -> },
    summary: CommitteeFinancialSummary,
    chartPoints: List<MonthlyChartPoint>,
    announcements: List<GlobalAnnouncement>,
    ads: List<GlobalAd>,
    transactions: List<CommitteeTransaction>,
    notices: List<CommitteeNotice>,
    contributions: List<MonthlyContribution> = emptyList(),
    onSaveOfficial: (CommitteeOfficial?, String, String, String, String?, Long) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteOfficial: (String) -> Unit = {},
    onNavigateTab: (Int) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val isEn = LocalAppLanguage.current.isEn
    fun isOwnMember(m: Member): Boolean =
        (!currentMemberId.isNullOrBlank() && m.id == currentMemberId) ||
            (currentUserEmail.isNotBlank() && m.linkedEmail.equals(currentUserEmail, ignoreCase = true))

    val dueMembers = remember(outstandingList) {
        outstandingList.filter { it.totalOutstandingBdt > 0L }.sortedByDescending { it.totalOutstandingBdt }
    }
    val pendingSubmissions = remember(collectionSubmissions) {
        collectionSubmissions.filter { it.approvalEnum == RequestApprovalStatus.PENDING }
    }
    val mySubmissions = remember(collectionSubmissions, currentUserUid, currentUserEmail) {
        collectionSubmissions.filter {
            (currentUserUid.isNotBlank() && it.collectorUid == currentUserUid) ||
                (currentUserEmail.isNotBlank() && it.collectorEmail.equals(currentUserEmail, ignoreCase = true))
        }
    }
    var cashflowDialogIncomeMode by remember { mutableStateOf<Boolean?>(null) }
    var showCommitteeListDialog by remember { mutableStateOf(false) }
    var rejectingSubmission by remember { mutableStateOf<ContributionCollectionSubmission?>(null) }
    var rejectionReasonInput by remember { mutableStateOf("") }

    val activeCashflowMode = cashflowDialogIncomeMode
    if (activeCashflowMode != null) {
        val visibleMembersForCashflow = remember(members, canViewAllDueAdvance, currentMemberId, currentUserEmail) {
            if (canViewAllDueAdvance) members else members.filter { isOwnMember(it) }
        }
        val report = remember(transactions, visibleMembersForCashflow, contributions, activeCashflowMode) {
            ReceiptSlipHelper.buildMonthlyCashflowReport(
                transactions = transactions,
                isIncome = activeCashflowMode,
                members = visibleMembersForCashflow,
                contributions = contributions
            )
        }
        MonthlyCashflowReportDialog(
            committee = committee,
            report = report,
            onDismiss = { cashflowDialogIncomeMode = null },
            onMessage = onMessage
        )
    }

    if (showCommitteeListDialog) {
        CommitteeListDialog(
            committee = committee,
            officials = committeeOfficials,
            members = members,
            contactsMap = contactsMap,
            canViewPoorPii = canViewPoorPii,
            canWrite = canWrite,
            onSaveOfficial = onSaveOfficial,
            onDeleteOfficial = onDeleteOfficial,
            onDismiss = { showCommitteeListDialog = false }
        )
    }

    rejectingSubmission?.let { targetSub ->
        AlertDialog(
            onDismissRequest = { rejectingSubmission = null },
            title = { Text("কালেকশন রিকোয়েস্ট বাতিল করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${targetSub.memberName} — ${CurrencyFmt.formatBdt(targetSub.totalAmountBdt)}\n(${targetSub.monthDetailsSummary})",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = { rejectionReasonInput = it },
                        label = { Text("বাতিলের কারণ (ঐচ্ছিক)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reject_submission_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = SemanticError, contentColor = Color.White),
                    onClick = {
                        onReviewCollectionSubmission(targetSub, false, rejectionReasonInput.trim().ifBlank { null })
                        rejectingSubmission = null
                        rejectionReasonInput = ""
                    },
                    modifier = Modifier.testTag("confirm_reject_submission_button")
                ) { Text("হ্যাঁ, বাতিল করুন") }
            },
            dismissButton = {
                TextButton(onClick = { rejectingSubmission = null }) { Text("বন্ধ করুন") }
            }
        )
    }

    val committeeRosterCount = remember(committee, committeeOfficials, members) {
        val names = mutableSetOf<String>()
        if (committee != null) {
            if (committee.chairmanName.isNotBlank()) names.add(committee.chairmanName.trim().lowercase())
            if (committee.secretaryName.isNotBlank()) names.add(committee.secretaryName.trim().lowercase())
        }
        committeeOfficials.forEach { if (it.fullName.isNotBlank()) names.add(it.fullName.trim().lowercase()) }
        members.forEach { if (it.fullName.isNotBlank()) names.add(it.fullName.trim().lowercase()) }
        names.size
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (announcements.isNotEmpty()) {
            item { ScrollingAnnouncementBanner(announcements) }
        }

        if (ads.isNotEmpty()) {
            item(key = "top_ad_carousel") {
                AutoSlidingAdCarousel(ads = ads)
            }
        }

        item(key = "committee_list_entry_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, IslamicGreenDeep.copy(alpha = 0.30f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCommitteeListDialog = true }
                    .testTag("committee_list_dashboard_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MadinahGold.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Groups,
                            contentDescription = if (isEn) "Committee List" else "কমিটি লিস্ট",
                            tint = MadinahGold,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isEn) "Committee List" else "কমিটি লিস্ট",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(
                                label = if (isEn) "$committeeRosterCount Total" else "$committeeRosterCount জন",
                                color = MadinahGold
                            )
                        }
                        Text(
                            text = if (isEn) "Tap to view all committee members with name & position"
                            else "সবাইকে নাম ও পদসহ দেখতে এখানে ক্লিক করুন",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = if (isEn) "Open" else "খুলুন",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (isMainCommitteeAdmin && pendingSubmissions.isNotEmpty()) {
            item(key = "pending_collection_approvals_header") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SemanticWarning.copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, SemanticWarning.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_collection_approvals_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEn) {
                                        "Pending Collector Approvals (${pendingSubmissions.size})"
                                    } else {
                                        "অপেক্ষমাণ চাঁদা আদায় অনুমোদন (${pendingSubmissions.size})"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SemanticWarning
                                )
                                Text(
                                    text = if (isEn) {
                                        "Submitted by Collection Man — approve to finalize receipt & income"
                                    } else {
                                        "কালেকশনম্যান কর্তৃক আদায়কৃত — অনুমোদন করলে রশিদ ও আয়-ব্যয়ে যুক্ত হবে"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill("${pendingSubmissions.size} টি বাকি", SemanticWarning)
                        }

                        pendingSubmissions.forEach { sub ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pending_submission_item_${sub.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${sub.memberName} (${sub.memberCode})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = CurrencyFmt.formatBdt(sub.totalAmountBdt),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = SemanticSuccess
                                        )
                                    }
                                    Text(
                                        text = "আদায়কারী: ${sub.collectorName} • ${sub.collectionDateStr} • ${sub.methodEnum.bnLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (sub.monthDetailsSummary.isNotBlank()) {
                                        Text(
                                            text = "মাসসমূহ: ${sub.monthDetailsSummary}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                rejectingSubmission = sub
                                                rejectionReasonInput = ""
                                            },
                                            modifier = Modifier.testTag("reject_submission_btn_${sub.id}")
                                        ) {
                                            Text("বাতিল", color = SemanticError)
                                        }
                                        Button(
                                            enabled = canWrite,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = SemanticSuccess,
                                                contentColor = Color.White
                                            ),
                                            onClick = { onReviewCollectionSubmission(sub, true, null) },
                                            modifier = Modifier.testTag("approve_submission_btn_${sub.id}")
                                        ) {
                                            Text("অনুমোদন করুন")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (isCollectorRole && mySubmissions.isNotEmpty()) {
            item(key = "collector_my_submissions_card") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SemanticInfo.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("collector_my_submissions_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "আমার সাবমিটকৃত কালেকশন (${mySubmissions.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val pendCount = mySubmissions.count { it.approvalEnum == RequestApprovalStatus.PENDING }
                            if (pendCount > 0) {
                                StatusPill("$pendCount টি অপেক্ষমাণ", SemanticWarning)
                            }
                        }
                        mySubmissions.take(5).forEach { sub ->
                            val stColor = when (sub.approvalEnum) {
                                RequestApprovalStatus.APPROVED -> SemanticSuccess
                                RequestApprovalStatus.REJECTED -> SemanticError
                                RequestApprovalStatus.PENDING -> SemanticWarning
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${sub.memberName} — ${CurrencyFmt.formatBdt(sub.totalAmountBdt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (sub.approvalEnum == RequestApprovalStatus.APPROVED && !sub.receiptNumber.isNullOrBlank()) {
                                            "রশিদ: ${sub.receiptNumber} • ${sub.monthDetailsSummary}"
                                        } else if (sub.approvalEnum == RequestApprovalStatus.REJECTED && !sub.rejectionReason.isNullOrBlank()) {
                                            "কারণ: ${sub.rejectionReason}"
                                        } else {
                                            sub.monthDetailsSummary
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                StatusPill(sub.approvalEnum.bnLabel, stColor)
                            }
                        }
                    }
                }
            }
        }

        // All 10 Required Dashboard Cards in 2-column grid pairs
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard(
                    title = if (isEn) "Total Members" else "মোট সদস্য",
                    value = if (isEn) "${summary.totalMembers}" else "${summary.totalMembers} জন",
                    subtitle = if (isEn) "Active: ${summary.activeMembers}" else "সক্রিয়: ${summary.activeMembers}",
                    icon = AppIcons.Groups,
                    accentColor = IslamicGreenDeep,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = if (isEn) "Total Donations" else "মোট দান / সদকা",
                    value = CurrencyFmt.formatBdt(summary.totalDonations),
                    icon = AppIcons.VolunteerActivism,
                    accentColor = MadinahGold,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard(
                    title = if (isEn) "Total Income" else "মোট আয়",
                    value = CurrencyFmt.formatBdt(summary.totalIncome),
                    subtitle = if (isEn) "Incl. Fees & Donations" else "চাঁদা ও দানসহ মোট আয়",
                    icon = AppIcons.TrendingUp,
                    accentColor = SemanticSuccess,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = if (isEn) "Total Expense" else "মোট ব্যয়",
                    value = CurrencyFmt.formatBdt(summary.totalExpenses),
                    subtitle = if (isEn) "All recorded expenses" else "মোট খরচ / ব্যয়",
                    icon = AppIcons.TrendingDown,
                    accentColor = SemanticError,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = IslamicGreenDeep.copy(alpha = 0.08f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isEn) "Net Balance (Income - Expense)" else "বর্তমান নিট তহবিল (আয় − ব্যয়)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isEn) "Cash + Bank & Mobile" else "নগদ + ব্যাংক ও মোবাইল ব্যালেন্স",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = CurrencyFmt.formatBdt(summary.netBalance),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.netBalance >= 0L) IslamicGreenDeep else SemanticError
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard(
                    title = if (isEn) "Cash Fund" else "নগদ তহবিল (Cash)",
                    value = CurrencyFmt.formatBdt(summary.cashBalance),
                    icon = AppIcons.Wallet,
                    accentColor = IslamicGreenDeep,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = if (isEn) "Bank & Mobile" else "ব্যাংক ও মোবাইল",
                    value = CurrencyFmt.formatBdt(summary.bankBalance),
                    icon = AppIcons.AccountBalance,
                    accentColor = SemanticInfo,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (canViewAllDueAdvance) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatMetricCard(
                        title = if (isEn) "Collected Fees" else "আদায়কৃত চাঁদা",
                        value = CurrencyFmt.formatBdt(summary.totalCollectedContributions),
                        subtitle = if (isEn) "Advance: ${CurrencyFmt.formatBdt(summary.totalAdvanceContributions)}" else "অগ্রিমসহ: ${CurrencyFmt.formatBdt(summary.totalAdvanceContributions)}",
                        icon = AppIcons.Payments,
                        accentColor = SemanticSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        title = if (isEn) "Total Due Fees" else "মোট বকেয়া চাঁদা",
                        value = CurrencyFmt.formatBdt(summary.totalOutstandingContributions),
                        subtitle = if (isEn) "${dueMembers.size} members due" else "${dueMembers.size} জন সদস্যের বকেয়া",
                        icon = AppIcons.PendingActions,
                        accentColor = SemanticWarning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            val ownSummary = outstandingList.firstOrNull { isOwnMember(it.member) }
            if (ownSummary != null) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        StatMetricCard(
                            title = "আমার পরিশোধিত চাঁদা",
                            value = CurrencyFmt.formatBdt(ownSummary.totalPaidBdt),
                            subtitle = "অগ্রিমসহ নিজস্ব হিসাব",
                            icon = AppIcons.Payments,
                            accentColor = SemanticSuccess,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            title = "আমার বকেয়া চাঁদা",
                            value = CurrencyFmt.formatBdt(ownSummary.totalOutstandingBdt),
                            subtitle = "শুধুমাত্র আপনার বকেয়া",
                            icon = AppIcons.PendingActions,
                            accentColor = SemanticWarning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "গোপনীয়তা সুরক্ষা: অন্য সদস্যদের বকেয়া ও অগ্রিম তথ্য শুধুমাত্র অ্যাডমিন ও কালেকশনম্যান দেখতে পারবেন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard(
                    title = if (isEn) "This Month Income" else "চলতি মাসের আয়",
                    value = CurrencyFmt.formatBdt(summary.currentMonthIncome),
                    icon = AppIcons.ArrowUpward,
                    accentColor = SemanticSuccess,
                    actionLabel = if (isEn) "Income PDF" else "আয় PDF দেখুন",
                    actionIcon = AppIcons.PictureAsPdf,
                    onClick = { cashflowDialogIncomeMode = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("current_month_income_pdf_card")
                )
                StatMetricCard(
                    title = if (isEn) "This Month Expense" else "চলতি মাসের ব্যয়",
                    value = CurrencyFmt.formatBdt(summary.currentMonthExpenses),
                    icon = AppIcons.ArrowDownward,
                    accentColor = SemanticError,
                    actionLabel = if (isEn) "Expense PDF" else "ব্যয় PDF দেখুন",
                    actionIcon = AppIcons.PictureAsPdf,
                    onClick = { cashflowDialogIncomeMode = false },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("current_month_expense_pdf_card")
                )
            }
        }

        item { MonthlyFinanceBarChart(points = chartPoints) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (isEn) "Recent Transactions" else "সাম্প্রতিক লেনদেন", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { onNavigateTab(3) }) { Text(if (isEn) "See All" else "সব দেখুন") }
            }
        }

        if (transactions.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        "এখনো কোনো লেনদেন রেকর্ড হয়নি। আয়-ব্যয় ট্যাব থেকে নতুন এন্ট্রি করুন।",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(transactions.take(5), key = { it.id }) { tx ->
                val color = if (tx.typeEnum == TransactionType.EXPENSE) SemanticError else SemanticSuccess
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${tx.category} • ${tx.transactionDateStr} • ${tx.channelEnum.bnLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = (if (tx.typeEnum == TransactionType.EXPENSE) "-" else "+") + CurrencyFmt.formatBdt(tx.amountBdt),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("গুরুত্বপূর্ণ নোটিশ", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { onNavigateTab(4) }) { Text("সব দেখুন") }
            }
        }

        if (notices.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text("কোনো সক্রিয় নোটিশ নেই।", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(notices.take(3), key = { it.id }) { n ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(AppIcons.NotificationsActive, contentDescription = null, tint = MadinahGold, modifier = Modifier.size(16.dp))
                            Text(n.title, style = MaterialTheme.typography.titleSmall)
                        }
                        Text(n.body, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                        Text("${n.typeEnum.bnLabel} • ${n.publishDateStr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommitteeMembersTab(
    committee: Committee?,
    membersState: UiState<List<Member>>,
    contactsMap: Map<String, MemberContact>,
    allContributions: List<MonthlyContribution> = emptyList(),
    outstandingList: List<MemberOutstandingSummary> = emptyList(),
    canWrite: Boolean,
    canViewPoorPii: Boolean,
    canViewAllDueAdvance: Boolean = false,
    currentMemberId: String? = null,
    currentUserEmail: String = "",
    onSaveMember: (
        existing: Member?,
        fullName: String,
        fatherName: String,
        category: MemberCategory,
        monthlyFee: Long,
        previousDueBdt: Long,
        previousDueMonthKeys: List<String>,
        joiningDate: String,
        status: MemberStatus,
        approvedForSupport: Boolean,
        photoData: String?,
        mobile: String,
        whatsapp: String,
        email: String,
        address: String,
        notes: String?
    ) -> Unit,
    onToggleStatus: (Member) -> Unit,
    onImportMembers: (List<ImportedMemberRow>) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isEn = LocalAppLanguage.current.isEn
    fun canSeeDueAdvanceFor(m: Member): Boolean =
        canViewAllDueAdvance ||
            (!currentMemberId.isNullOrBlank() && m.id == currentMemberId) ||
            (currentUserEmail.isNotBlank() && m.linkedEmail.equals(currentUserEmail, ignoreCase = true))

    var search by remember { mutableStateOf("") }
    var filterCat by remember { mutableStateOf<MemberCategory?>(null) }
    var approvedPoorOnly by remember { mutableStateOf(false) }
    var dueOnly by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var ledgerMember by remember { mutableStateOf<Member?>(null) }
    var previewReceiptBundle by remember { mutableStateOf<ReceiptPreviewBundle?>(null) }
    var expandedMemberIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val outstandingMap = remember(outstandingList) {
        outstandingList.associateBy { it.member.id }
    }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val rows = ReportAndReceiptEngine.parseMembersFromUri(context, uri)
            onImportMembers(rows)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (canWrite) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_member_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "সদস্য যোগ")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Slim pinned search bar right at the top
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .height(42.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "খুঁজুন",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (search.isEmpty()) {
                            Text(
                                text = "নাম, নাম্বার বা আইডি দিয়ে খুঁজুন...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("member_search_input")
                        )
                    }
                    if (search.isNotBlank()) {
                        IconButton(
                            onClick = { search = "" },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "মুছে ফেলুন",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            when (membersState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is UiState.Error -> Text(
                    membersState.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
                is UiState.Success -> {
                    val membersList = membersState.data
                    val filtered = membersList.filter { m ->
                        val c = contactsMap[m.id]
                        val outSummary = outstandingMap[m.id]
                        val matchesQuery = ReceiptSlipHelper.matchesMemberSearch(m, c, search, canViewPoorPii)
                        val matchesCat = when {
                            dueOnly && canViewAllDueAdvance -> (outSummary?.totalOutstandingBdt ?: 0L) > 0L
                            approvedPoorOnly -> m.approvedForSupport && (m.categoryEnum == MemberCategory.POOR || m.categoryEnum == MemberCategory.EXTREMELY_POOR)
                            else -> filterCat == null || m.categoryEnum == filterCat
                        }
                        matchesQuery && matchesCat
                    }

                    // Everything below the slim search bar slides smoothly underneath it when scrolling
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 84.dp)
                    ) {
                        item(key = "members_filter_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    FilterChip(
                                        selected = filterCat == null && !approvedPoorOnly && !dueOnly,
                                        onClick = { filterCat = null; approvedPoorOnly = false; dueOnly = false },
                                        label = { Text(if (isEn) "All" else "সকল") }
                                    )
                                    if (canViewAllDueAdvance) {
                                        FilterChip(
                                            selected = dueOnly,
                                            onClick = { dueOnly = !dueOnly; approvedPoorOnly = false; filterCat = null },
                                            label = { Text(if (isEn) "Has Due" else "বকেয়া আছে") }
                                        )
                                    }
                                    MemberCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = filterCat == cat && !approvedPoorOnly && !dueOnly,
                                            onClick = { filterCat = cat; approvedPoorOnly = false; dueOnly = false },
                                            label = { Text(cat.bnLabel) }
                                        )
                                    }
                                    FilterChip(
                                        selected = approvedPoorOnly,
                                        onClick = { approvedPoorOnly = !approvedPoorOnly; filterCat = null; dueOnly = false },
                                        label = { Text("অনুমোদিত দরিদ্র তালিকা") }
                                    )
                                }

                                if (committee != null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp)
                                    ) {
                                        if (canWrite) {
                                            OutlinedButton(
                                                onClick = {
                                                    importPicker.launch(
                                                        arrayOf(
                                                            "text/csv",
                                                            "text/comma-separated-values",
                                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                                        )
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(AppIcons.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Excel/CSV ইমপোর্ট", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                ReportAndReceiptEngine.exportMembersExcelXlsx(
                                                    context, committee, membersList, contactsMap, canViewPoorPii
                                                )
                                                onMessage("সদস্য তালিকা Excel (.xlsx) প্রস্তুত হয়েছে")
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(AppIcons.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Excel এক্সপোর্ট", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item(key = "empty_members_state") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("কোনো সদস্য পাওয়া যায়নি", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { m ->
                                val contact = contactsMap[m.id]
                                val outSummary = outstandingMap[m.id]
                                val totalDueBdt = outSummary?.totalOutstandingBdt ?: 0L
                                val prevDueBdt = outSummary?.previousDueOutstandingBdt ?: 0L
                                val isPoorProtected = (m.categoryEnum == MemberCategory.POOR || m.categoryEnum == MemberCategory.EXTREMELY_POOR) && !canViewPoorPii
                                val isExpanded = m.id in expandedMemberIds

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("member_card_${m.id}")
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        // Collapsed header row: ONLY avatar + Name + Designation (পদবি) + expand arrow
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    expandedMemberIds = if (isExpanded) {
                                                        expandedMemberIds - m.id
                                                    } else {
                                                        expandedMemberIds + m.id
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                                .testTag("member_row_toggle_${m.id}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val bmp = remember(m.photoData) { ImageUtils.decodeBase64ToImageBitmap(m.photoData) }
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (bmp != null) {
                                                    Image(bmp, contentDescription = m.fullName, contentScale = ContentScale.Crop, modifier = Modifier.size(40.dp))
                                                } else {
                                                    Text(
                                                        text = m.fullName.take(1),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = m.fullName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                StatusPill(m.categoryEnum.bnLabel, MadinahGold)
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = if (isExpanded) "বিস্তারিত বন্ধ করুন" else "বিস্তারিত দেখুন",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }

                                        // Expanded full member details on click
                                        AnimatedVisibility(visible = isExpanded) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                val canSeeDue = canSeeDueAdvanceFor(m)
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    StatusPill(
                                                        label = m.statusEnum.bnLabel,
                                                        color = if (m.statusEnum == MemberStatus.ACTIVE) SemanticSuccess else SemanticError
                                                    )
                                                    if (canSeeDue) {
                                                        if (totalDueBdt > 0L) {
                                                            StatusPill(
                                                                label = if (isEn) "Due: ${CurrencyFmt.formatBdt(totalDueBdt)}"
                                                                else "বকেয়া: ${CurrencyFmt.formatBdt(totalDueBdt)}",
                                                                color = SemanticError
                                                            )
                                                        } else if (m.monthlyContribution > 0L) {
                                                            StatusPill(
                                                                label = if (isEn) "Clear" else "বকেয়া নেই",
                                                                color = SemanticSuccess
                                                            )
                                                        }
                                                    }
                                                }
                                                if (m.fatherName.isNotBlank()) {
                                                    Text(
                                                        text = "বাবার নাম: ${m.fatherName}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                                Text(
                                                    "আইডি: ${m.memberCode} • মাসিক: ${CurrencyFmt.formatBdt(m.monthlyContribution)} • যোগ: ${m.joiningDateStr}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (canSeeDue) {
                                                    if (prevDueBdt > 0L) {
                                                        Text(
                                                            text = if (isEn) "Opening Past Due: ${CurrencyFmt.formatBdt(prevDueBdt)}"
                                                            else "চিহ্নিত পূর্বের বকেয়া বিল: ${CurrencyFmt.formatBdt(prevDueBdt)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = SemanticError
                                                        )
                                                    }
                                                    if (outSummary != null) {
                                                        val dueMonthsLabel = (outSummary.pastDueItems + listOfNotNull(outSummary.currentMonthDueItem))
                                                            .joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
                                                        if (dueMonthsLabel.isNotBlank()) {
                                                            Text(
                                                                text = "বকেয়া মাস: $dueMonthsLabel",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = SemanticError
                                                            )
                                                        }
                                                        if (outSummary.advancePaidItems.isNotEmpty()) {
                                                            val advLabel = outSummary.advancePaidItems
                                                                .joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
                                                            Text(
                                                                text = "অগ্রিম চাঁদা: $advLabel",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = SemanticInfo
                                                            )
                                                        }
                                                    }
                                                }
                                                if (isPoorProtected) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Icon(Icons.Default.Lock, contentDescription = null, tint = SemanticWarning, modifier = Modifier.size(13.dp))
                                                        Text(
                                                            "গোপনীয়তা সুরক্ষিত (শুধুমাত্র অনুমোদিত অ্যাডমিনদের জন্য)",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = SemanticWarning
                                                        )
                                                    }
                                                } else if (contact != null) {
                                                    val contactLine = if (contact.address.isNotBlank()) {
                                                        "মোবাইল: ${contact.mobile.ifBlank { "—" }} • ${contact.address}"
                                                    } else {
                                                        "মোবাইল: ${contact.mobile.ifBlank { "—" }}"
                                                    }
                                                    Text(
                                                        contactLine,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (canSeeDue) {
                                                        OutlinedButton(
                                                            onClick = { ledgerMember = m },
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                            modifier = Modifier.testTag("member_tab_ledger_${m.id}")
                                                        ) {
                                                            Icon(
                                                                AppIcons.ReceiptLong,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("লেজার", style = MaterialTheme.typography.labelMedium)
                                                        }
                                                    }
                                                    if (canWrite) {
                                                        OutlinedButton(
                                                            onClick = { editingMember = m },
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                        ) {
                                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("সম্পাদনা", style = MaterialTheme.typography.labelMedium)
                                                        }
                                                        TextButton(onClick = { onToggleStatus(m) }) {
                                                            Text(
                                                                if (m.statusEnum == MemberStatus.ACTIVE) "নিষ্ক্রিয়" else "সক্রিয়",
                                                                style = MaterialTheme.typography.labelMedium
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingMember != null) {
        val target = editingMember
        val targetSummary = target?.let { outstandingMap[it.id] }
        val prevDueRecord = targetSummary?.previousDueContribution
        AddEditMemberDialog(
            existingMember = target,
            existingContact = target?.let { contactsMap[it.id] },
            existingPreviousDueBdt = prevDueRecord?.dueAmountBdt ?: 0L,
            alreadyPaidPreviousDueBdt = prevDueRecord?.paidAmountBdt ?: 0L,
            existingPastDueContribs = targetSummary?.pastDueContributions ?: emptyList(),
            onDismiss = { showAddDialog = false; editingMember = null },
            onSave = { name, father, cat, fee, prevDue, prevDueMonths, join, st, sup, photo, mob, wa, mail, addr, notes ->
                onSaveMember(target, name, father, cat, fee, prevDue, prevDueMonths, join, st, sup, photo, mob, wa, mail, addr, notes)
                showAddDialog = false
                editingMember = null
            }
        )
    }

    val activeLedgerMember = ledgerMember
    if (activeLedgerMember != null) {
        val memberContribs = allContributions.filter { it.memberId == activeLedgerMember.id }
        MemberLedgerDialog(
            committee = committee,
            member = activeLedgerMember,
            contact = contactsMap[activeLedgerMember.id],
            canViewPoorPii = canViewPoorPii,
            canWrite = canWrite,
            allMemberContribs = memberContribs,
            onDismiss = { ledgerMember = null },
            onOpenReceipt = { bundle -> previewReceiptBundle = bundle },
            onOpenCollect = null,
            onMessage = onMessage
        )
    }

    val receiptBundle = previewReceiptBundle
    if (receiptBundle != null && committee != null) {
        ReceiptPreviewDialog(
            committee = committee,
            bundle = receiptBundle,
            onDismiss = { previewReceiptBundle = null },
            onDownloadPdf = {
                val file = ReportAndReceiptEngine.generateReceiptPdf(context, committee, receiptBundle)
                onMessage("PDF রশিদ তৈরি হয়েছে: ${file.name}")
            },
            onPrint = {
                ReportAndReceiptEngine.printReceiptPdf(context, committee, receiptBundle)
            },
            onShareEmail = {
                ReportAndReceiptEngine.shareReceiptByEmail(context, committee, receiptBundle)
            }
        )
    }
}
