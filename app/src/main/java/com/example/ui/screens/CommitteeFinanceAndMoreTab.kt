package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import com.example.ui.components.AppIcons
import androidx.compose.material3.Button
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.data.BillingLedgerKeys
import com.example.data.Committee
import com.example.data.CommitteeFinancialSummary
import com.example.data.CommitteeInviteRole
import com.example.data.CommitteeNotice
import com.example.data.CommitteeTransaction
import com.example.data.CommitteeType
import com.example.data.ContributionCollectionSubmission
import com.example.data.ContributionStatus
import com.example.data.CurrencyFmt
import com.example.data.DhakaTime
import com.example.data.LocalAppLanguage
import com.example.data.Member
import com.example.data.MemberCategory
import com.example.data.MemberContact
import com.example.data.MonthPaymentRequest
import com.example.data.MonthlyContribution
import com.example.data.NoticeType
import com.example.data.PaymentChannel
import com.example.data.PaymentMethod
import com.example.data.PlatformSettings
import com.example.data.ReceiptPreviewBundle
import com.example.data.ReceiptSlipHelper
import com.example.data.RequestApprovalStatus
import com.example.data.RoleAssignment
import com.example.data.SubscriptionRequest
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.ui.components.AddNoticeDialog
import com.example.ui.components.AddTransactionDialog
import com.example.ui.components.CollectContributionDialog
import com.example.ui.components.DistrictSelectorField
import com.example.ui.components.InviteMemberDialog
import com.example.ui.components.MemberLedgerDialog
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.UserSubscriptionSectionCard
import com.example.ui.theme.IslamicGreenDeep
import com.example.ui.theme.MadinahGold
import com.example.ui.theme.SemanticError
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticWarning
import com.example.util.ImageUtils
import com.example.util.ReportAndReceiptEngine
import com.example.viewmodel.MemberOutstandingSummary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommitteeContributionsTab(
    committee: Committee?,
    members: List<Member>,
    contactsMap: Map<String, MemberContact> = emptyMap(),
    contributionsState: UiState<List<MonthlyContribution>>,
    outstandingList: List<MemberOutstandingSummary>,
    selectedMonthKey: String,
    canWrite: Boolean,
    canViewPoorPii: Boolean = false,
    canViewAllDueAdvance: Boolean = false,
    isCollectorRole: Boolean = false,
    currentMemberId: String? = null,
    currentUserEmail: String,
    isGeneralMemberOnly: Boolean,
    collectionSubmissions: List<ContributionCollectionSubmission> = emptyList(),
    onSelectMonth: (String) -> Unit,
    onGenerateDues: (String) -> Unit,
    onCollectPayment: (Member, String, MonthlyContribution?, Long, PaymentMethod, (ReceiptPreviewBundle) -> Unit, () -> Unit) -> Unit,
    onCollectMultiMonth: (Member, List<MonthPaymentRequest>, PaymentMethod, (ReceiptPreviewBundle) -> Unit, () -> Unit) -> Unit = { _, _, _, _, _ -> },
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isEn = LocalAppLanguage.current.isEn
    var searchQuery by remember { mutableStateOf("") }
    var showOutstandingReport by remember { mutableStateOf(false) }
    var collectTarget by remember { mutableStateOf<Pair<Member, MonthlyContribution?>?>(null) }
    var collectMonthOverride by remember { mutableStateOf<String?>(null) }
    var previewReceiptBundle by remember { mutableStateOf<ReceiptPreviewBundle?>(null) }
    var ledgerMember by remember { mutableStateOf<Member?>(null) }

    val memberMap = remember(members) { members.associateBy { it.id } }
    fun isOwnMember(m: Member): Boolean =
        (!currentMemberId.isNullOrBlank() && m.id == currentMemberId) ||
            (currentUserEmail.isNotBlank() && m.linkedEmail.equals(currentUserEmail, ignoreCase = true))

    val pendingMemberIds = remember(collectionSubmissions) {
        collectionSubmissions
            .filter { it.approvalEnum == RequestApprovalStatus.PENDING }
            .map { it.memberId }
            .toSet()
    }

    val currentMonth = remember { DhakaTime.currentMonthKey() }
    val currentYear = remember { DhakaTime.currentYear() }
    val allContribs = (contributionsState as? UiState.Success)?.data ?: emptyList()
    val yearOptions = remember(allContribs) {
        DhakaTime.yearOptions(allContribs.map { it.monthKey }, currentMonth)
    }
    var selectedYear by remember(selectedMonthKey) {
        mutableStateOf(DhakaTime.yearFromMonthKey(selectedMonthKey) ?: currentYear)
    }
    val yearMonths = remember(selectedYear) { DhakaTime.monthsOfYear(selectedYear) }
    val isPreviousDueMode = selectedMonthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY
    val isFutureSelected = DhakaTime.isFutureMonth(selectedMonthKey, currentMonth)

    val outstandingByMember = remember(outstandingList) {
        outstandingList.associateBy { it.member.id }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        // Row 1: Previous Due, Auto Multi-Year Chips (past/current/new year), and Member Full Report
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item(key = "prev_due_tab") {
                FilterChip(
                    selected = isPreviousDueMode && !showOutstandingReport,
                    onClick = {
                        showOutstandingReport = false
                        onSelectMonth(BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY)
                    },
                    label = { Text(if (isEn) "Previous Due Bills" else "পূর্বের বকেয়া বিল") }
                )
            }
            items(yearOptions, key = { it }) { yr ->
                val isSelectedYr = !showOutstandingReport && !isPreviousDueMode && selectedYear == yr
                FilterChip(
                    selected = isSelectedYr,
                    onClick = {
                        showOutstandingReport = false
                        selectedYear = yr
                        val nextMonth = if (yr == currentYear) currentMonth else "$yr-01"
                        onSelectMonth(nextMonth)
                    },
                    label = { Text("$yr") }
                )
            }
            item(key = "member_report_tab") {
                FilterChip(
                    selected = showOutstandingReport,
                    onClick = { showOutstandingReport = true },
                    label = { Text(if (isEn) "Due & Advance Report" else "সদস্য বকেয়া ও অগ্রিম রিপোর্ট") }
                )
            }
        }

        // Row 2: All 12 Months of Selected Year (Month Name + Year)
        if (!showOutstandingReport && !isPreviousDueMode) {
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(yearMonths, key = { it }) { mKey ->
                    val mName = if (isEn) DhakaTime.monthNameOnlyEn(mKey) else DhakaTime.monthNameOnlyBn(mKey)
                    FilterChip(
                        selected = selectedMonthKey == mKey,
                        onClick = {
                            showOutstandingReport = false
                            onSelectMonth(mKey)
                        },
                        label = { Text("$mName $selectedYear") }
                    )
                }
            }
        }

        if (canWrite && !showOutstandingReport && !isPreviousDueMode) {
            Spacer(modifier = Modifier.height(6.dp))
            if (isFutureSelected) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SemanticInfo.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isEn) {
                            "Advance Mode (${DhakaTime.monthLabelEn(selectedMonthKey)}): Tap Collect / Advance on any member to record advance fees."
                        } else {
                            "অগ্রিম চাঁদা সংগ্রহ মোড (${DhakaTime.monthLabelBn(selectedMonthKey)}): নিচের যেকোনো সদস্যের পাশে 'অগ্রিম আদায়' বাটনে ট্যাপ করে অগ্রিম রশিদ তৈরি করুন।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SemanticInfo,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                Button(
                    onClick = { onGenerateDues(selectedMonthKey) },
                    modifier = Modifier.fillMaxWidth().testTag("generate_dues_button")
                ) {
                    Icon(AppIcons.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${DhakaTime.monthLabelBn(selectedMonthKey)} এর স্বয়ংক্রিয় বকেয়া তৈরি করুন")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    if (isEn) "Search by name, mobile or ID..."
                    else "নাম, মোবাইল নাম্বার বা আইডি দিয়ে খুঁজুন..."
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "খুঁজুন") },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "মুছে ফেলুন")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("contribution_search_input")
        )

        if (!canViewAllDueAdvance) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "গোপনীয়তা সুরক্ষিত: এখানে শুধু আপনার নিজস্ব চাঁদার হিসাব দেখা যাবে। অন্য সদস্যদের বকেয়া বা অগ্রিম বিস্তারিত শুধুমাত্র অ্যাডমিন ও কালেকশনম্যানের জন্য।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (contributionsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Text(contributionsState.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                fun openReceiptFor(c: MonthlyContribution) {
                    val m = memberMap[c.memberId]
                    val memberContribs = allContribs.filter { it.memberId == c.memberId }
                    val related = ReceiptSlipHelper.findRelatedContributions(c, memberContribs)
                    previewReceiptBundle = ReceiptSlipHelper.buildFromContributions(
                        primary = c,
                        slipItems = related,
                        allMemberContribs = memberContribs,
                        member = m
                    )
                }

                if (showOutstandingReport) {
                    val baseRows = if (!canViewAllDueAdvance || isGeneralMemberOnly) {
                        outstandingList.filter { isOwnMember(it.member) }
                    } else outstandingList
                    val rows = baseRows.filter { item ->
                        ReceiptSlipHelper.matchesMemberSearch(
                            member = item.member,
                            contact = contactsMap[item.member.id],
                            query = searchQuery,
                            canViewPoorPii = canViewPoorPii
                        )
                    }

                    if (rows.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("অনুসন্ধানে কোনো সদস্য পাওয়া যায়নি", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                        items(rows, key = { it.member.id }) { item ->
                            val pastDueDetails = (item.pastDueItems + listOfNotNull(item.currentMonthDueItem))
                                .joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
                            val advanceDetails = item.advancePaidItems
                                .joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
                            val paidDetails = item.paidMonthItems
                                .joinToString(", ") { it.first }

                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${item.member.fullName} (${item.member.memberCode})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(
                                            label = "মোট বকেয়া: ${CurrencyFmt.formatBdt(item.totalOutstandingBdt)}",
                                            color = if (item.totalOutstandingBdt > 0L) SemanticError else SemanticSuccess
                                        )
                                    }
                                    Text(
                                        "মাসিক নির্ধারিত: ${CurrencyFmt.formatBdt(item.member.monthlyContribution)} • মোট পরিশোধিত: ${CurrencyFmt.formatBdt(item.totalPaidBdt)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = if (pastDueDetails.isBlank()) "পূর্বের ও চলতি বকেয়া মাস: কোনো বকেয়া নেই"
                                        else "পূর্বের ও চলতি বকেয়া মাস: $pastDueDetails",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (pastDueDetails.isBlank()) SemanticSuccess else SemanticError,
                                        fontWeight = if (pastDueDetails.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Text(
                                        text = if (advanceDetails.isBlank()) "অগ্রিম চাঁদার মাস: নেই"
                                        else "অগ্রিম চাঁদার মাস: $advanceDetails",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (advanceDetails.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else SemanticInfo,
                                        fontWeight = if (advanceDetails.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Text(
                                        text = "পরিশোধিত মাসের নাম: ${if (paidDetails.isBlank()) "নেই" else paidDetails}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SemanticSuccess
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(onClick = { ledgerMember = item.member }) {
                                            Icon(AppIcons.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("লেজার")
                                        }
                                        if (canWrite) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            TextButton(onClick = {
                                                collectMonthOverride = if (item.previousDueOutstandingBdt > 0L) {
                                                    BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY
                                                } else currentMonth
                                                collectTarget = item.member to item.previousDueContribution
                                            }) {
                                                Text("বকেয়া / অগ্রিম আদায় করুন")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                } else if (isPreviousDueMode) {
                    val prevContribs = contributionsState.data
                        .filter { it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY }
                        .filter { c ->
                            if (canViewAllDueAdvance) true
                            else {
                                val m = memberMap[c.memberId]
                                (m != null && isOwnMember(m)) ||
                                    (!currentMemberId.isNullOrBlank() && c.memberId == currentMemberId) ||
                                    (currentUserEmail.isNotBlank() && c.memberEmail.equals(currentUserEmail, ignoreCase = true))
                            }
                        }
                        .filter { c ->
                            val m = memberMap[c.memberId]
                            if (m != null) {
                                ReceiptSlipHelper.matchesMemberSearch(m, contactsMap[m.id], searchQuery, canViewPoorPii)
                            } else {
                                searchQuery.isBlank() ||
                                    c.memberName.contains(searchQuery, ignoreCase = true) ||
                                    c.memberCode.contains(searchQuery, ignoreCase = true)
                            }
                        }

                    if (prevContribs.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                if (searchQuery.isNotBlank()) "অনুসন্ধানে কোনো পূর্বের বকেয়া সদস্য পাওয়া যায়নি"
                                else if (!canViewAllDueAdvance) "আপনার নিজের কোনো পূর্বের বকেয়া বিল পাওয়া যায়নি।"
                                else if (isEn) "No members have opening previous due bills."
                                else "কোনো সদস্যের পূর্বের বকেয়া বিল যুক্ত নেই।\nনতুন সদস্য যোগ করার সময় বা সম্পাদনা করে বকেয়া বিল যোগ করতে পারবেন।",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(prevContribs, key = { it.id }) { c ->
                                val member = memberMap[c.memberId]
                                val contact = contactsMap[c.memberId]
                                val isPoorProtected = member != null &&
                                    (member.categoryEnum == MemberCategory.POOR || member.categoryEnum == MemberCategory.EXTREMELY_POOR) &&
                                    !canViewPoorPii
                                val summaryItem = outstandingByMember[c.memberId]
                                val status = c.statusEnum
                                val statusColor = when (status) {
                                    ContributionStatus.PAID -> SemanticSuccess
                                    ContributionStatus.PARTIAL -> SemanticWarning
                                    ContributionStatus.UNPAID -> SemanticError
                                }
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(c.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                StatusPill(status.bnLabel, statusColor)
                                            }
                                            if (!isPoorProtected && !contact?.mobile.isNullOrBlank()) {
                                                Text(
                                                    "${c.memberCode} • মোবাইল: ${contact!!.mobile}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                "পূর্বের বকেয়া: ${CurrencyFmt.formatBdt(c.dueAmountBdt)} • পরিশোধ: ${CurrencyFmt.formatBdt(c.paidAmountBdt)} • অবশিষ্ট: ${CurrencyFmt.formatBdt(c.outstandingBdt)}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            if (summaryItem != null && summaryItem.advancePaidItems.isNotEmpty()) {
                                                Text(
                                                    "অগ্রিম চাঁদা: ${summaryItem.advancePaidItems.joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SemanticInfo
                                                )
                                            }
                                            if (c.receiptNumber.isNotBlank()) {
                                                Text(
                                                    "রশিদ নং: ${c.receiptNumber} • ${c.paymentDateStr}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (c.paidAmountBdt > 0L) {
                                                    IconButton(onClick = { openReceiptFor(c) }) {
                                                        Icon(AppIcons.Receipt, contentDescription = "পে-স্লিপ দেখুন", tint = MadinahGold)
                                                    }
                                                }
                                                if (member != null) {
                                                    IconButton(onClick = { ledgerMember = member }) {
                                                        Icon(AppIcons.ReceiptLong, contentDescription = "সদস্য লেজার", tint = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                            }
                                            if (canWrite && member != null && status != ContributionStatus.PAID) {
                                                Button(onClick = {
                                                    collectMonthOverride = BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY
                                                    collectTarget = member to c
                                                }) {
                                                    Text("আদায়")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val monthContribs = contributionsState.data.filter { it.monthKey == selectedMonthKey }
                        .associateBy { it.memberId }
                    val activeMembers = members
                        .filter { it.monthlyContribution > 0L }
                        .filter { canViewAllDueAdvance || isOwnMember(it) }
                        .filter { m ->
                            ReceiptSlipHelper.matchesMemberSearch(m, contactsMap[m.id], searchQuery, canViewPoorPii)
                        }

                    if (activeMembers.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                if (searchQuery.isNotBlank()) "অনুসন্ধানে কোনো সদস্য পাওয়া যায়নি"
                                else if (!canViewAllDueAdvance) "আপনার ইমেইলের সাথে কোনো সদস্য প্রোফাইল লিংক করা নেই অথবা মাসিক চাঁদা নির্ধারিত নেই।"
                                else "চাঁদা নির্ধারিত সক্রিয় সদস্য নেই",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(activeMembers, key = { it.id }) { member ->
                                val c = monthContribs[member.id]
                                val contact = contactsMap[member.id]
                                val isPoorProtected = (member.categoryEnum == MemberCategory.POOR ||
                                    member.categoryEnum == MemberCategory.EXTREMELY_POOR) && !canViewPoorPii
                                val summaryItem = outstandingByMember[member.id]
                                val status = c?.statusEnum ?: ContributionStatus.UNPAID
                                val due = c?.dueAmountBdt ?: member.monthlyContribution
                                val paid = c?.paidAmountBdt ?: 0L
                                val statusLabel = when {
                                    isFutureSelected && status == ContributionStatus.PAID -> "অগ্রিম পরিশোধিত"
                                    isFutureSelected && status == ContributionStatus.PARTIAL -> "আংশিক অগ্রিম"
                                    isFutureSelected -> "অগ্রিম নির্ধারিত"
                                    else -> status.bnLabel
                                }
                                val statusColor = when {
                                    status == ContributionStatus.PAID -> SemanticSuccess
                                    status == ContributionStatus.PARTIAL -> SemanticWarning
                                    isFutureSelected -> SemanticInfo
                                    else -> SemanticError
                                }
                                val otherDueList = summaryItem?.let {
                                    (it.pastDueItems + listOfNotNull(it.currentMonthDueItem))
                                        .map { pair -> "${pair.first} (${CurrencyFmt.formatBdt(pair.second)})" }
                                }.orEmpty()
                                val advList = summaryItem?.advancePaidItems
                                    ?.map { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
                                    .orEmpty()

                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(member.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                StatusPill(statusLabel, statusColor)
                                                if (member.id in pendingMemberIds) {
                                                    StatusPill("অনুমোদনের অপেক্ষায়", SemanticWarning)
                                                }
                                            }
                                            if (!isPoorProtected && !contact?.mobile.isNullOrBlank()) {
                                                Text(
                                                    "${member.memberCode} • মোবাইল: ${contact!!.mobile}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                Text(
                                                    member.memberCode,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                "${DhakaTime.monthLabelBn(selectedMonthKey)} — নির্ধারিত: ${CurrencyFmt.formatBdt(due)} • পরিশোধ: ${CurrencyFmt.formatBdt(paid)}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            if (otherDueList.isNotEmpty()) {
                                                Text(
                                                    "পূর্বের ও চলতি বকেয়া: ${otherDueList.joinToString(", ")}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SemanticError
                                                )
                                            }
                                            if (advList.isNotEmpty()) {
                                                Text(
                                                    "অগ্রিম পরিশোধিত: ${advList.joinToString(", ")}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SemanticInfo
                                                )
                                            }
                                            if (c != null && c.receiptNumber.isNotBlank()) {
                                                Text(
                                                    "রশিদ নং: ${c.receiptNumber} • ${c.paymentDateStr}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (c != null && c.paidAmountBdt > 0L) {
                                                    IconButton(onClick = { openReceiptFor(c) }) {
                                                        Icon(AppIcons.Receipt, contentDescription = "পে-স্লিপ দেখুন", tint = MadinahGold)
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { ledgerMember = member },
                                                    modifier = Modifier.testTag("open_ledger_${member.id}")
                                                ) {
                                                    Icon(AppIcons.ReceiptLong, contentDescription = "সদস্য লেজার", tint = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                            if (canWrite) {
                                                if (status != ContributionStatus.PAID) {
                                                    Button(onClick = {
                                                        collectMonthOverride = null
                                                        collectTarget = member to c
                                                    }) {
                                                        Text(if (isFutureSelected) "অগ্রিম আদায়" else "আদায়")
                                                    }
                                                } else {
                                                    OutlinedButton(onClick = {
                                                        collectMonthOverride = null
                                                        collectTarget = member to c
                                                    }) {
                                                        Text("অগ্রিম / বকেয়া")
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

    collectTarget?.let { (member, existing) ->
        val effectiveMonth = collectMonthOverride ?: selectedMonthKey
        val memberContribs = allContribs.filter { it.memberId == member.id }
        val memberSummary = outstandingByMember[member.id]
        CollectContributionDialog(
            member = member,
            monthKey = effectiveMonth,
            existing = existing,
            memberContributions = memberContribs,
            outstandingSummary = memberSummary,
            requiresAdminApproval = isCollectorRole,
            onDismiss = {
                collectTarget = null
                collectMonthOverride = null
            },
            onCollect = { chosenMonthKey, chosenExisting, amt, method ->
                onCollectPayment(
                    member,
                    chosenMonthKey,
                    chosenExisting,
                    amt,
                    method,
                    { bundle ->
                        collectTarget = null
                        collectMonthOverride = null
                        previewReceiptBundle = bundle
                    },
                    {
                        collectTarget = null
                        collectMonthOverride = null
                    }
                )
            },
            onCollectMultiMonth = { requests, method ->
                onCollectMultiMonth(
                    member,
                    requests,
                    method,
                    { bundle ->
                        collectTarget = null
                        collectMonthOverride = null
                        previewReceiptBundle = bundle
                    },
                    {
                        collectTarget = null
                        collectMonthOverride = null
                    }
                )
            }
        )
    }

    val activeLedgerMember = ledgerMember
    if (activeLedgerMember != null) {
        val memberContribs = allContribs.filter { it.memberId == activeLedgerMember.id }
        MemberLedgerDialog(
            committee = committee,
            member = activeLedgerMember,
            contact = contactsMap[activeLedgerMember.id],
            canViewPoorPii = canViewPoorPii,
            canWrite = canWrite,
            allMemberContribs = memberContribs,
            onDismiss = { ledgerMember = null },
            onOpenReceipt = { bundle ->
                previewReceiptBundle = bundle
            },
            onOpenCollect = if (canWrite && activeLedgerMember.monthlyContribution > 0L) {
                {
                    val targetSummary = outstandingByMember[activeLedgerMember.id]
                    val startMonth = if ((targetSummary?.previousDueOutstandingBdt ?: 0L) > 0L) {
                        BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY
                    } else currentMonth
                    val existingDoc = memberContribs.firstOrNull { it.monthKey == startMonth }
                    ledgerMember = null
                    collectMonthOverride = startMonth
                    collectTarget = activeLedgerMember to existingDoc
                }
            } else null,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommitteeAccountsTab(
    committee: Committee?,
    summary: CommitteeFinancialSummary,
    transactionsState: UiState<List<CommitteeTransaction>>,
    outstandingList: List<MemberOutstandingSummary> = emptyList(),
    canWrite: Boolean,
    canDeleteTx: Boolean = canWrite,
    canViewAllDueAdvance: Boolean = false,
    onAddTransaction: (TransactionType, String, String, Long, PaymentChannel, String, String, String, String?) -> Unit,
    onDeleteTransaction: (CommitteeTransaction) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var filterType by remember { mutableStateOf<TransactionType?>(null) }
    var showCombinedTotal by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val dueMembers = remember(outstandingList) {
        outstandingList.filter { it.totalOutstandingBdt > 0L }.sortedByDescending { it.totalOutstandingBdt }
    }
    val advanceMembers = remember(outstandingList) {
        outstandingList.filter { it.advancePaidItems.isNotEmpty() }
    }

    Scaffold(
        floatingActionButton = {
            if (canWrite && !showCombinedTotal) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_tx_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "নতুন লেনদেন")
                }
            }
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (canViewAllDueAdvance) {
                            Text(
                                text = "নিট: ${CurrencyFmt.formatBdt(summary.netBalance)} • বকেয়া: ${CurrencyFmt.formatBdt(summary.totalOutstandingContributions)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "অগ্রিম: ${CurrencyFmt.formatBdt(summary.totalAdvanceContributions)} • বকেয়াসহ মোট: ${CurrencyFmt.formatBdt(summary.projectedTotalWithDues)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "নিট তহবিল: ${CurrencyFmt.formatBdt(summary.netBalance)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "মোট আয়: ${CurrencyFmt.formatBdt(summary.totalIncome)} • মোট ব্যয়: ${CurrencyFmt.formatBdt(summary.totalExpenses)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showCombinedTotal = !showCombinedTotal },
                        modifier = Modifier.testTag("toggle_combined_total_bottom_button")
                    ) {
                        Text(if (showCombinedTotal) "লেনদেন তালিকা" else "একত্রে টোটাল হিসাব")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("মোট আয়", style = MaterialTheme.typography.labelSmall)
                        Text(CurrencyFmt.formatBdt(summary.totalIncome), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SemanticSuccess)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("মোট ব্যয়", style = MaterialTheme.typography.labelSmall)
                        Text(CurrencyFmt.formatBdt(summary.totalExpenses), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SemanticError)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("নিট ব্যালেন্স", style = MaterialTheme.typography.labelSmall)
                        Text(CurrencyFmt.formatBdt(summary.netBalance), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !showCombinedTotal && filterType == null,
                    onClick = { showCombinedTotal = false; filterType = null },
                    label = { Text("সকল লেনদেন") }
                )
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = !showCombinedTotal && filterType == t,
                        onClick = { showCombinedTotal = false; filterType = t },
                        label = { Text(t.bnLabel) }
                    )
                }
                FilterChip(
                    selected = showCombinedTotal,
                    onClick = { showCombinedTotal = true },
                    label = { Text("টোটাল হিসাব (একত্রে)") }
                )
            }

            if (committee != null) {
                val txs = (transactionsState as? UiState.Success)?.data ?: emptyList()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            ReportAndReceiptEngine.exportFinancialReportPdf(
                                context,
                                committee,
                                summary,
                                txs,
                                if (canViewAllDueAdvance) outstandingList else emptyList()
                            )
                            onMessage("আর্থিক PDF রিপোর্ট ডাউনলোড ফোল্ডারে সেভ হয়েছে")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(AppIcons.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF রিপোর্ট")
                    }
                    OutlinedButton(
                        onClick = {
                            ReportAndReceiptEngine.exportFinancialExcelXlsx(context, committee, txs)
                            onMessage("আয়-ব্যয় Excel (.xlsx) ডাউনলোড ফোল্ডারে সেভ হয়েছে")
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(AppIcons.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Excel রিপোর্ট")
                    }
                }
            }

            if (showCombinedTotal) {
                val otherAndDonationIncome = (summary.totalIncome - summary.totalCollectedContributions).coerceAtLeast(0L)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    // 1. Income & Expense Auto-Calculation
                    item(key = "combined_income_expense") {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "১. আয় ও ব্যয়ের স্বয়ংক্রিয় টোটাল হিসাব",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                HorizontalDivider()
                                if (canViewAllDueAdvance) {
                                    SummaryCalcRow("আদায়কৃত চাঁদা (পূর্বের, চলতি ও অগ্রিমসহ)", CurrencyFmt.formatBdt(summary.totalCollectedContributions), SemanticSuccess)
                                    SummaryCalcRow("  • এর মধ্যে অগ্রিম চাঁদা আদায়", CurrencyFmt.formatBdt(summary.totalAdvanceContributions), SemanticInfo)
                                    SummaryCalcRow("দান / সদকা ও অন্যান্য আয়", CurrencyFmt.formatBdt(otherAndDonationIncome), SemanticSuccess)
                                } else {
                                    SummaryCalcRow("মোট দান / সদকা ও চাঁদা আয়", CurrencyFmt.formatBdt(summary.totalIncome), SemanticSuccess)
                                }
                                SummaryCalcRow("মোট আদায়কৃত আয় (সব খাত একত্রে)", CurrencyFmt.formatBdt(summary.totalIncome), SemanticSuccess, bold = true)
                                SummaryCalcRow("মোট ব্যয় (সব খরচ একত্রে)", "− ${CurrencyFmt.formatBdt(summary.totalExpenses)}", SemanticError, bold = true)
                                HorizontalDivider()
                                SummaryCalcRow(
                                    "বর্তমান নিট তহবিল (মোট আয় − মোট ব্যয়)",
                                    CurrencyFmt.formatBdt(summary.netBalance),
                                    if (summary.netBalance >= 0L) IslamicGreenDeep else SemanticError,
                                    bold = true
                                )
                                Text(
                                    "নগদ তহবিল: ${CurrencyFmt.formatBdt(summary.cashBalance)} + ব্যাংক ও মোবাইল: ${CurrencyFmt.formatBdt(summary.bankBalance)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (canViewAllDueAdvance) {
                        // 2. Due Fees With Member Names
                        item(key = "combined_dues_header") {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "২. বকেয়া চাঁদা (সদস্যের নামসহ — ${dueMembers.size} জন)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        StatusPill(
                                            label = CurrencyFmt.formatBdt(summary.totalOutstandingContributions),
                                            color = if (summary.totalOutstandingContributions > 0L) SemanticError else SemanticSuccess
                                        )
                                    }
                                    HorizontalDivider()
                                    if (dueMembers.isEmpty()) {
                                        Text("কোনো সদস্যের বকেয়া চাঁদা নেই।", style = MaterialTheme.typography.bodySmall, color = SemanticSuccess)
                                    } else {
                                        dueMembers.forEach { dm ->
                                            val monthText = (dm.pastDueItems + listOfNotNull(dm.currentMonthDueItem))
                                                .joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${dm.member.fullName} (${dm.member.memberCode})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                    if (monthText.isNotBlank()) {
                                                        Text(monthText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(CurrencyFmt.formatBdt(dm.totalOutstandingBdt), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = SemanticError)
                                            }
                                        }
                                    }
                                    HorizontalDivider()
                                    SummaryCalcRow("মোট বকেয়া চাঁদা (যোগ)", CurrencyFmt.formatBdt(summary.totalOutstandingContributions), SemanticError, bold = true)
                                }
                            }
                        }

                        // 3. Advance Fees With Member Names
                        item(key = "combined_advance_header") {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "৩. অগ্রিম চাঁদা (সদস্যের নামসহ — ${advanceMembers.size} জন)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        StatusPill(
                                            label = CurrencyFmt.formatBdt(summary.totalAdvanceContributions),
                                            color = SemanticInfo
                                        )
                                    }
                                    HorizontalDivider()
                                    if (advanceMembers.isEmpty()) {
                                        Text("কোনো সদস্যের অগ্রিম চাঁদা নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        advanceMembers.forEach { am ->
                                            val advAmt = am.advancePaidItems.sumOf { it.second }
                                            val advText = am.advancePaidItems.joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("${am.member.fullName} (${am.member.memberCode})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                    Text(advText, style = MaterialTheme.typography.labelSmall, color = SemanticInfo)
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(CurrencyFmt.formatBdt(advAmt), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = SemanticInfo)
                                            }
                                        }
                                    }
                                    HorizontalDivider()
                                    SummaryCalcRow("মোট অগ্রিম চাঁদা (আদায়কৃত আয়ে যুক্ত)", CurrencyFmt.formatBdt(summary.totalAdvanceContributions), SemanticInfo, bold = true)
                                }
                            }
                        }

                        // 4. Combined Grand Calculation
                        item(key = "combined_grand_total") {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = IslamicGreenDeep.copy(alpha = 0.10f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "৪. একসাথে সর্বমোট গ্র্যান্ড ক্যালকুলেশন",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = IslamicGreenDeep
                                    )
                                    HorizontalDivider()
                                    SummaryCalcRow("মোট আদায়কৃত আয় (চাঁদা + অগ্রিম + দান)", CurrencyFmt.formatBdt(summary.totalIncome), SemanticSuccess)
                                    SummaryCalcRow("+ মোট বকেয়া চাঁদা (সদস্যদের বকেয়া)", "+ ${CurrencyFmt.formatBdt(summary.totalOutstandingContributions)}", SemanticWarning)
                                    SummaryCalcRow("= সর্বমোট প্রাপ্য আয় (আদায় + বকেয়া)", CurrencyFmt.formatBdt(summary.totalIncome + summary.totalOutstandingContributions), IslamicGreenDeep, bold = true)
                                    SummaryCalcRow("− মোট ব্যয় (সকল খরচ)", "− ${CurrencyFmt.formatBdt(summary.totalExpenses)}", SemanticError)
                                    HorizontalDivider()
                                    SummaryCalcRow("বর্তমান হাতে থাকা নিট তহবিল (আয় − ব্যয়)", CurrencyFmt.formatBdt(summary.netBalance), IslamicGreenDeep, bold = true)
                                    SummaryCalcRow("বকেয়াসহ সম্ভাব্য সর্বমোট তহবিল (নিট + বকেয়া)", CurrencyFmt.formatBdt(summary.projectedTotalWithDues), IslamicGreenDeep, bold = true)
                                }
                            }
                        }
                    } else {
                        item(key = "privacy_due_advance_notice") {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                                Text(
                                    text = "গোপনীয়তা সুরক্ষিত: সদস্যভিত্তিক বকেয়া ও অগ্রিম তালিকা শুধুমাত্র কমিটি অ্যাডমিন ও কালেকশনম্যান দেখতে পারবেন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                when (transactionsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    is UiState.Error -> Text(transactionsState.message, color = MaterialTheme.colorScheme.error)
                    is UiState.Success -> {
                        val filtered = transactionsState.data.filter { filterType == null || it.typeEnum == filterType }
                        if (filtered.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("কোনো লেনদেন পাওয়া যায়নি", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 80.dp)
                            ) {
                                items(filtered, key = { it.id }) { tx ->
                                    val color = if (tx.typeEnum == TransactionType.EXPENSE) SemanticError else SemanticSuccess
                                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(tx.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                    StatusPill(tx.typeEnum.bnLabel, color)
                                                }
                                                Text(
                                                    "${tx.category} • ${tx.transactionDateStr} • ${tx.channelEnum.bnLabel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (tx.donorOrPayeeName.isNotBlank()) {
                                                    Text("ব্যক্তি/প্রতিষ্ঠান: ${tx.donorOrPayeeName} | নং: ${tx.receiptNumber}", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            Text(
                                                text = CurrencyFmt.formatBdt(tx.amountBdt),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = color
                                            )
                                            if (canDeleteTx) {
                                                IconButton(onClick = { onDeleteTransaction(tx) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = SemanticError, modifier = Modifier.size(18.dp))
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

    if (showAddDialog) {
        AddTransactionDialog(
            initialType = filterType ?: TransactionType.INCOME,
            onDismiss = { showAddDialog = false },
            onSave = { type, cat, title, amt, ch, date, donor, rcp, notes ->
                onAddTransaction(type, cat, title, amt, ch, date, donor, rcp, notes)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SummaryCalcRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@Composable
fun CommitteeMoreTab(
    committee: Committee?,
    platformSettings: PlatformSettings,
    subscriptionRequests: List<SubscriptionRequest>,
    noticesState: UiState<List<CommitteeNotice>>,
    roleAssignments: List<RoleAssignment>,
    members: List<Member> = emptyList(),
    contactsMap: Map<String, MemberContact> = emptyMap(),
    isAdminRole: Boolean,
    canWrite: Boolean,
    canWriteAdmin: Boolean = canWrite,
    onOpenRenewDialog: () -> Unit,
    onPublishNotice: (String, String, NoticeType, Boolean) -> Unit,
    onInviteMember: (String, String, String?, CommitteeInviteRole, Boolean) -> Unit,
    onRemoveInvitedUser: (String) -> Unit = {},
    onUpdateCommittee: (String, CommitteeType, String, String, String, String, String, String, String, String, String?, String?) -> Unit
) {
    val context = LocalContext.current
    var showNoticeDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var removingAssignment by remember { mutableStateOf<RoleAssignment?>(null) }
    var editMode by remember { mutableStateOf(false) }

    var name by remember(committee) { mutableStateOf(committee?.name ?: "") }
    var district by remember(committee) { mutableStateOf(committee?.district ?: "") }
    var upazila by remember(committee) { mutableStateOf(committee?.upazila ?: "") }
    var unionName by remember(committee) { mutableStateOf(committee?.unionName ?: "") }
    var address by remember(committee) { mutableStateOf(committee?.fullAddress ?: "") }
    var chairman by remember(committee) { mutableStateOf(committee?.chairmanName ?: "") }
    var secretary by remember(committee) { mutableStateOf(committee?.secretaryName ?: "") }
    var chairmanPhotoData by remember(committee) { mutableStateOf(committee?.chairmanPhotoData) }
    var secretaryPhotoData by remember(committee) { mutableStateOf(committee?.secretaryPhotoData) }
    var mobile by remember(committee) { mutableStateOf(committee?.mobile ?: "") }
    var email by remember(committee) { mutableStateOf(committee?.email ?: "") }

    val chairmanPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val encoded = ImageUtils.compressUriToBase64(context, uri, maxDim = 240)
            if (encoded != null) chairmanPhotoData = encoded
        }
    }
    val secretaryPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val encoded = ImageUtils.compressUriToBase64(context, uri, maxDim = 240)
            if (encoded != null) secretaryPhotoData = encoded
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (committee != null) {
            item {
                UserSubscriptionSectionCard(
                    committee = committee,
                    platformSettings = platformSettings,
                    requests = subscriptionRequests,
                    onOpenRenewDialog = onOpenRenewDialog
                )
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("কমিটি প্রোফাইল ও পরিচালনা পর্ষদ", style = MaterialTheme.typography.titleMedium)
                            if (canWriteAdmin) {
                                TextButton(onClick = { editMode = !editMode }) {
                                    Text(if (editMode) "বন্ধ করুন" else "সম্পাদনা")
                                }
                            }
                        }
                        Text("কমিটি কোড: ${committee.committeeCode} • ${committee.typeEnum.bnLabel}")
                        Text("সভাপতি: ${committee.chairmanName} | সেক্রেটারি: ${committee.secretaryName}")
                        Text("ঠিকানা: ${committee.fullAddress}, ${committee.district}")

                        if (editMode) {
                            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("কমিটির নাম") }, modifier = Modifier.fillMaxWidth())
                            DistrictSelectorField(
                                selectedDistrict = district,
                                onDistrictSelected = { district = it }
                            )
                            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("ঠিকানা") }, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = chairman, onValueChange = { chairman = it }, label = { Text("সভাপতির নাম") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = secretary, onValueChange = { secretary = it }, label = { Text("সেক্রেটারির নাম") }, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        chairmanPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val cBmp = remember(chairmanPhotoData) { ImageUtils.decodeBase64ToImageBitmap(chairmanPhotoData) }
                                    if (cBmp != null) {
                                        Image(cBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(20.dp).clip(CircleShape))
                                        Spacer(modifier = Modifier.width(6.dp))
                                    } else {
                                        Icon(AppIcons.CameraAlt, contentDescription = null, tint = MadinahGold, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text("সভাপতির ছবি", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        secretaryPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val sBmp = remember(secretaryPhotoData) { ImageUtils.decodeBase64ToImageBitmap(secretaryPhotoData) }
                                    if (sBmp != null) {
                                        Image(sBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(20.dp).clip(CircleShape))
                                        Spacer(modifier = Modifier.width(6.dp))
                                    } else {
                                        Icon(AppIcons.CameraAlt, contentDescription = null, tint = SemanticInfo, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text("সেক্রেটারির ছবি", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("মোবাইল") }, modifier = Modifier.fillMaxWidth())
                            Button(onClick = {
                                onUpdateCommittee(
                                    name, committee.typeEnum, district, upazila, unionName, address,
                                    chairman, secretary, mobile, email, chairmanPhotoData, secretaryPhotoData
                                )
                                editMode = false
                            }) { Text("তথ্য আপডেট করুন") }
                        }
                    }
                }
            }
        }

        if (isAdminRole) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("আমন্ত্রিত ইউজার ও অ্যাক্সেস (${roleAssignments.size})", style = MaterialTheme.typography.titleMedium)
                            if (canWriteAdmin) {
                                Button(
                                    onClick = { showInviteDialog = true },
                                    modifier = Modifier.testTag("open_invite_dialog_button")
                                ) {
                                    Icon(AppIcons.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("আমন্ত্রণ")
                                }
                            }
                        }
                        if (roleAssignments.isEmpty()) {
                            Text(
                                "এখনো কোনো ইউজারকে আমন্ত্রণ জানানো হয়নি। 'আমন্ত্রণ' বাটনে চাপ দিয়ে সেক্রেটারি, ইমাম, মুয়াজ্জিন, সদস্য বা কালেকশনম্যান যুক্ত করুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            roleAssignments.forEach { ra ->
                                val isCollector = ra.inviteRoleEnum == CommitteeInviteRole.COLLECTOR
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    ra.fullName.ifBlank { ra.email },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                StatusPill(
                                                    label = ra.inviteRoleEnum.bnLabel,
                                                    color = if (isCollector) SemanticInfo else MadinahGold
                                                )
                                            }
                                            Text(
                                                ra.email + if (ra.canViewPoorContacts) " • দরিদ্র তথ্য অনুমতি" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (canWriteAdmin && ra.roleEnum != com.example.data.UserRole.COMMITTEE_ADMIN) {
                                            IconButton(
                                                onClick = { removingAssignment = ra },
                                                modifier = Modifier.testTag("remove_invite_${ra.email}")
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "অ্যাক্সেস মুছুন",
                                                    tint = SemanticError,
                                                    modifier = Modifier.size(18.dp)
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

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("কমিটি নোটিশ বোর্ড", style = MaterialTheme.typography.titleMedium)
                if (canWrite) {
                    Button(onClick = { showNoticeDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("নতুন নোটিশ")
                    }
                }
            }
        }

        when (noticesState) {
            is UiState.Loading -> item { CircularProgressIndicator() }
            is UiState.Error -> item { Text(noticesState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                items(noticesState.data, key = { it.id }) { n ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(n.typeEnum.bnLabel, MadinahGold)
                            }
                            Text(n.body, style = MaterialTheme.typography.bodyMedium)
                            Text("প্রকাশক: ${n.authorName} • ${n.publishDateStr}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showNoticeDialog) {
        AddNoticeDialog(
            onDismiss = { showNoticeDialog = false },
            onSave = { title, body, type, pinned ->
                onPublishNotice(title, body, type, pinned)
                showNoticeDialog = false
            }
        )
    }
    if (showInviteDialog) {
        InviteMemberDialog(
            members = members,
            contactsMap = contactsMap,
            onDismiss = { showInviteDialog = false },
            onInvite = { mail, full, memberId, inviteRole, poor ->
                onInviteMember(mail, full, memberId, inviteRole, poor)
                showInviteDialog = false
            }
        )
    }
    removingAssignment?.let { target ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { removingAssignment = null },
            title = { Text("অ্যাক্সেস বাতিল করবেন?") },
            text = {
                Text("${target.fullName} (${target.inviteRoleEnum.bnLabel})\n${target.email} এর অ্যাপ অ্যাক্সেস বাতিল করতে চান?")
            },
            confirmButton = {
                Button(
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = SemanticError,
                        contentColor = Color.White
                    ),
                    onClick = {
                        onRemoveInvitedUser(target.email)
                        removingAssignment = null
                    }
                ) { Text("বাতিল করুন") }
            },
            dismissButton = {
                TextButton(onClick = { removingAssignment = null }) { Text("না") }
            }
        )
    }
}

