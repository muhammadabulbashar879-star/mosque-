package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.AdminLog
import com.example.data.AnnouncementPriority
import com.example.data.AppLanguage
import com.example.data.BillingCycle
import com.example.data.Committee
import com.example.data.CommitteeFinancialSummary
import com.example.data.CommitteeInviteRole
import com.example.data.CommitteeNotice
import com.example.data.CommitteeOfficial
import com.example.data.CommitteeRepository
import com.example.data.CommitteeTransaction
import com.example.data.CommitteeType
import com.example.data.ContributionCollectionSubmission
import com.example.data.ContributionStatus
import com.example.data.DhakaTime
import com.example.data.GlobalAd
import com.example.data.GlobalAnnouncement
import com.example.data.Member
import com.example.data.MemberCategory
import com.example.data.MemberContact
import com.example.data.MemberStatus
import com.example.data.MonthPaymentRequest
import com.example.data.MonthlyContribution
import com.example.data.NoticeType
import com.example.data.PaymentChannel
import com.example.data.PaymentMethod
import com.example.data.PlatformSettings
import com.example.data.ReceiptPreviewBundle
import com.example.data.ReceiptSlipHelper
import com.example.data.RequestApprovalStatus
import com.example.data.ResolvedSession
import com.example.data.RoleAssignment
import com.example.data.SessionRepository
import com.example.data.SubscriptionPackage
import com.example.data.SubscriptionPayment
import com.example.data.SubscriptionRequest
import com.example.data.SuperAdminRepository
import com.example.data.SuperAdminStats
import com.example.data.ThemePreferences
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserRole
import com.example.data.asUiState
import com.example.util.ImportedMemberRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import com.example.data.BillingLedgerKeys

enum class ActiveWorkspaceMode {
    SUPER_ADMIN,
    COMMITTEE
}

data class MemberOutstandingSummary(
    val member: Member,
    val paidMonths: List<String>,
    val unpaidMonths: List<String>,
    val totalOutstandingBdt: Long,
    val totalPaidBdt: Long,
    val previousDueOutstandingBdt: Long = 0L,
    val previousDueContribution: MonthlyContribution? = null,
    val pastDueItems: List<Pair<String, Long>> = emptyList(),
    val pastDueContributions: List<MonthlyContribution> = emptyList(),
    val currentMonthDueItem: Pair<String, Long>? = null,
    val advancePaidItems: List<Pair<String, Long>> = emptyList(),
    val paidMonthItems: List<Pair<String, Long>> = emptyList()
)

object FinancialCalculator {
    fun computeSummary(
        members: List<Member>,
        txs: List<CommitteeTransaction>,
        contribs: List<MonthlyContribution>,
        currentMonth: String = DhakaTime.currentMonthKey()
    ): CommitteeFinancialSummary {
        var totalIncome = 0L
        var totalExpenses = 0L
        var totalDonations = 0L
        var cashIn = 0L
        var cashOut = 0L
        var bankIn = 0L
        var bankOut = 0L
        var curMonthInc = 0L
        var curMonthExp = 0L

        txs.forEach { tx ->
            val txMonth = if (tx.transactionDateStr.isNotBlank()) {
                DhakaTime.parseMonthKey(tx.transactionDateStr)
            } else {
                tx.monthKey
            }
            val isDonationCategory = tx.category.contains("দান") ||
                tx.category.contains("সদকা") ||
                tx.category.contains("যাকাত") ||
                tx.category.contains("Donation", ignoreCase = true) ||
                tx.category.contains("Zakat", ignoreCase = true)

            when (tx.typeEnum) {
                TransactionType.INCOME -> {
                    totalIncome += tx.amountBdt
                    if (isDonationCategory) totalDonations += tx.amountBdt
                    if (txMonth == currentMonth) curMonthInc += tx.amountBdt
                    if (tx.channelEnum == PaymentChannel.CASH) cashIn += tx.amountBdt else bankIn += tx.amountBdt
                }
                TransactionType.DONATION -> {
                    totalIncome += tx.amountBdt
                    totalDonations += tx.amountBdt
                    if (txMonth == currentMonth) curMonthInc += tx.amountBdt
                    if (tx.channelEnum == PaymentChannel.CASH) cashIn += tx.amountBdt else bankIn += tx.amountBdt
                }
                TransactionType.EXPENSE -> {
                    totalExpenses += tx.amountBdt
                    if (txMonth == currentMonth) curMonthExp += tx.amountBdt
                    if (tx.channelEnum == PaymentChannel.CASH) cashOut += tx.amountBdt else bankOut += tx.amountBdt
                }
            }
        }

        val collectedContribs = contribs.sumOf { it.paidAmountBdt }
        val advanceContribs = contribs
            .filter { DhakaTime.isFutureMonth(it.monthKey, currentMonth) }
            .sumOf { it.paidAmountBdt }
        val existingDuePairs = contribs.map { "${it.memberId}_${it.monthKey}" }.toSet()
        val memberIds = members.map { it.id }.toSet()
        val ungeneratedCurrentMonthDues = members
            .filter { it.statusEnum == MemberStatus.ACTIVE && it.monthlyContribution > 0L }
            .sumOf { m ->
                if (existingDuePairs.contains("${m.id}_$currentMonth")) 0L else m.monthlyContribution
            }
        val outstandingContribs = contribs
            .filter { it.memberId in memberIds }
            .sumOf { it.outstandingBdt } + ungeneratedCurrentMonthDues

        return CommitteeFinancialSummary(
            totalMembers = members.size,
            activeMembers = members.count { it.statusEnum == MemberStatus.ACTIVE },
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            totalDonations = totalDonations,
            totalCollectedContributions = collectedContribs,
            totalAdvanceContributions = advanceContribs,
            totalOutstandingContributions = outstandingContribs,
            cashBalance = cashIn - cashOut,
            bankBalance = bankIn - bankOut,
            currentMonthIncome = curMonthInc,
            currentMonthExpenses = curMonthExp
        )
    }

    fun computeMemberOutstandingList(
        members: List<Member>,
        contribs: List<MonthlyContribution>,
        currentMonth: String = DhakaTime.currentMonthKey()
    ): List<MemberOutstandingSummary> {
        val byMember = contribs.groupBy { it.memberId }
        return members.map { m ->
            val list = byMember[m.id].orEmpty().sortedBy { it.monthKey }
            val prevContrib = list.firstOrNull { it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY }
            val curDoc = list.firstOrNull { it.monthKey == currentMonth }
            val hasCurrentDoc = curDoc != null
            val ungeneratedCurrentDue = if (!hasCurrentDoc && m.statusEnum == MemberStatus.ACTIVE && m.monthlyContribution > 0L) {
                m.monthlyContribution
            } else {
                0L
            }

            val paidMonths = list.filter { it.statusEnum == ContributionStatus.PAID }
                .map { it.monthLabel.ifBlank { DhakaTime.monthLabelBn(it.monthKey) } }
            val unpaidMonths = list
                .filter { it.statusEnum != ContributionStatus.PAID && it.outstandingBdt > 0L }
                .map { it.monthLabel.ifBlank { DhakaTime.monthLabelBn(it.monthKey) } } +
                if (ungeneratedCurrentDue > 0L) listOf(DhakaTime.monthLabelBn(currentMonth)) else emptyList()

            val pastDueItems = list
                .filter {
                    (it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY || DhakaTime.isPastMonth(it.monthKey, currentMonth)) &&
                        it.outstandingBdt > 0L
                }
                .map { it.monthLabel.ifBlank { DhakaTime.monthLabelBn(it.monthKey) } to it.outstandingBdt }

            val currentDueAmt = curDoc?.outstandingBdt ?: ungeneratedCurrentDue
            val currentMonthDueItem = if (currentDueAmt > 0L) {
                DhakaTime.monthLabelBn(currentMonth) to currentDueAmt
            } else null

            val advancePaidItems = list
                .filter { DhakaTime.isFutureMonth(it.monthKey, currentMonth) && it.paidAmountBdt > 0L }
                .map { it.monthLabel.ifBlank { DhakaTime.monthLabelBn(it.monthKey) } to it.paidAmountBdt }

            val paidMonthItems = list
                .filter {
                    (it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY || !DhakaTime.isFutureMonth(it.monthKey, currentMonth)) &&
                        it.paidAmountBdt > 0L
                }
                .map { it.monthLabel.ifBlank { DhakaTime.monthLabelBn(it.monthKey) } to it.paidAmountBdt }

            val totalDue = list.sumOf { it.outstandingBdt } + ungeneratedCurrentDue
            val totalPaid = list.sumOf { it.paidAmountBdt }
            val prevOutstanding = prevContrib?.outstandingBdt ?: 0L

            val pastDueContribs = list.filter {
                it.monthKey != BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY &&
                    DhakaTime.isPastMonth(it.monthKey, currentMonth) &&
                    it.outstandingBdt > 0L
            }

            MemberOutstandingSummary(
                member = m,
                paidMonths = paidMonths,
                unpaidMonths = unpaidMonths,
                totalOutstandingBdt = totalDue,
                totalPaidBdt = totalPaid,
                previousDueOutstandingBdt = prevOutstanding,
                previousDueContribution = prevContrib,
                pastDueItems = pastDueItems,
                pastDueContributions = pastDueContribs,
                currentMonthDueItem = currentMonthDueItem,
                advancePaidItems = advancePaidItems,
                paidMonthItems = paidMonthItems
            )
        }
    }
}

data class MonthlyChartPoint(
    val monthKey: String,
    val label: String,
    val income: Long,
    val expense: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val sessionRepo: SessionRepository,
    private val superRepo: SuperAdminRepository,
    private val committeeRepo: CommitteeRepository,
    private val themePrefs: ThemePreferences,
    private val currentUserId: String
) : ViewModel() {

    private val _sessionState = MutableStateFlow<UiState<ResolvedSession>>(UiState.Loading)
    val sessionState: StateFlow<UiState<ResolvedSession>> = _sessionState.asStateFlow()

    private val _workspaceMode = MutableStateFlow(ActiveWorkspaceMode.COMMITTEE)
    val workspaceMode: StateFlow<ActiveWorkspaceMode> = _workspaceMode.asStateFlow()

    private val _selectedCommitteeId = MutableStateFlow<String?>(null)
    val selectedCommitteeId: StateFlow<String?> = _selectedCommitteeId.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(DhakaTime.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val isDarkTheme: StateFlow<Boolean?> = themePrefs.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val appLanguage: StateFlow<AppLanguage> = themePrefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.BN)

    val notificationsEnabled: StateFlow<Boolean> = themePrefs.notificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val platformSettings: StateFlow<PlatformSettings> = sessionRepo.observePlatformSettings()
        .asUiState("AppVM", "সেটিংস লোড হয়নি")
        .map { (it as? UiState.Success)?.data ?: PlatformSettings() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    val globalAnnouncements: StateFlow<List<GlobalAnnouncement>> = sessionRepo.observeGlobalAnnouncements()
        .asUiState("AppVM", "ঘোষণা লোড হয়নি")
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val globalAds: StateFlow<List<GlobalAd>> = sessionRepo.observeGlobalAds()
        .asUiState("AppVM", "বিজ্ঞাপন লোড হয়নি")
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activePackages: StateFlow<List<SubscriptionPackage>> = sessionRepo.observeActiveSubscriptionPackages()
        .asUiState("AppVM", "প্যাকেজ লোড হয়নি")
        .map { (it as? UiState.Success)?.data ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- Active Committee Real-Time Streams ---
    val activeCommittee: StateFlow<Committee?> = _selectedCommitteeId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(null)
            else committeeRepo.observeCommittee(cid)
                .asUiState("AppVM", "কমিটি তথ্য লোড হয়নি")
                .map { (it as? UiState.Success)?.data }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val membersState: StateFlow<UiState<List<Member>>> = _selectedCommitteeId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else committeeRepo.observeMembers(cid).asUiState("AppVM", "সদস্য তালিকা লোড করা যায়নি")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contactsMap: StateFlow<Map<String, MemberContact>> = combine(_selectedCommitteeId, _sessionState) { cid, sess ->
        cid to (sess as? UiState.Success)?.data
    }.flatMapLatest { (cid, session) ->
        if (cid.isNullOrBlank() || session == null) flowOf(emptyMap())
        else {
            val canViewPoor = session.isSuperAdmin ||
                session.role == UserRole.COMMITTEE_ADMIN ||
                session.isCollector ||
                session.canViewPoorContacts
            committeeRepo.observeMemberContacts(cid, canViewPoor)
                .asUiState("AppVM", "যোগাযোগ তথ্য লোড হয়নি")
                .map { (it as? UiState.Success)?.data ?: emptyMap() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val transactionsState: StateFlow<UiState<List<CommitteeTransaction>>> = _selectedCommitteeId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else committeeRepo.observeTransactions(cid).asUiState("AppVM", "লেনদেন লোড করা যায়নি")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contributionsState: StateFlow<UiState<List<MonthlyContribution>>> = combine(_selectedCommitteeId, _sessionState) { cid, sess ->
        cid to (sess as? UiState.Success)?.data
    }.flatMapLatest { (cid, session) ->
        if (cid.isNullOrBlank() || session == null) flowOf(UiState.Success(emptyList()))
        else {
            committeeRepo.observeContributions(
                committeeId = cid,
                canViewAll = session.canViewAllDueAdvance,
                memberId = session.memberId,
                emailLower = session.email
            ).asUiState("AppVM", "চাঁদার হিসাব লোড করা যায়নি")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val collectionSubmissions: StateFlow<List<ContributionCollectionSubmission>> = combine(_selectedCommitteeId, _sessionState) { cid, sess ->
        val session = (sess as? UiState.Success)?.data
        if (cid.isNullOrBlank() || session == null || !session.canManageCommittee) null else cid
    }.flatMapLatest { cid ->
        if (cid == null) flowOf(emptyList())
        else committeeRepo.observeCollectionSubmissions(cid)
            .asUiState("AppVM", "কালেকশন অনুমোদন তালিকা লোড হয়নি")
            .map { (it as? UiState.Success)?.data ?: emptyList() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val noticesState: StateFlow<UiState<List<CommitteeNotice>>> = _selectedCommitteeId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else committeeRepo.observeNotices(cid).asUiState("AppVM", "নোটিশ লোড করা যায়নি")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val committeeRoleAssignments: StateFlow<List<RoleAssignment>> = combine(_selectedCommitteeId, _sessionState) { cid, sess ->
        val session = (sess as? UiState.Success)?.data
        val isAdmin = session != null && (session.isSuperAdmin || session.role == UserRole.COMMITTEE_ADMIN)
        if (cid.isNullOrBlank() || !isAdmin) null else cid
    }.flatMapLatest { cid ->
        if (cid == null) flowOf(emptyList())
        else committeeRepo.observeCommitteeRoleAssignments(cid)
            .asUiState("AppVM", "অনুমোদন তালিকা লোড হয়নি")
            .map { (it as? UiState.Success)?.data ?: emptyList() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val committeeSubscriptionRequests: StateFlow<List<SubscriptionRequest>> = _selectedCommitteeId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(emptyList())
            else committeeRepo.observeSubscriptionRequests(cid)
                .asUiState("AppVM", "নবায়ন রিকোয়েস্ট লোড হয়নি")
                .map { (it as? UiState.Success)?.data ?: emptyList() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val committeeOfficials: StateFlow<List<CommitteeOfficial>> = _selectedCommitteeId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(emptyList())
            else committeeRepo.observeCommitteeOfficials(cid)
                .asUiState("AppVM", "কমিটি লিস্ট লোড হয়নি")
                .map { (it as? UiState.Success)?.data ?: emptyList() }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val financialSummary: StateFlow<CommitteeFinancialSummary> = combine(
        membersState,
        transactionsState,
        contributionsState
    ) { mState, txState, cState ->
        val members = (mState as? UiState.Success)?.data ?: emptyList()
        val txs = (txState as? UiState.Success)?.data ?: emptyList()
        val contribs = (cState as? UiState.Success)?.data ?: emptyList()
        FinancialCalculator.computeSummary(members, txs, contribs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CommitteeFinancialSummary())

    val monthlyChartSeries: StateFlow<List<MonthlyChartPoint>> = transactionsState.map { state ->
        val txs = (state as? UiState.Success)?.data ?: emptyList()
        val months = DhakaTime.recentMonthKeys(6)
        months.map { mKey ->
            val inc = txs.filter {
                val txMonth = if (it.transactionDateStr.isNotBlank()) DhakaTime.parseMonthKey(it.transactionDateStr) else it.monthKey
                txMonth == mKey && it.typeEnum != TransactionType.EXPENSE
            }.sumOf { it.amountBdt }
            val exp = txs.filter {
                val txMonth = if (it.transactionDateStr.isNotBlank()) DhakaTime.parseMonthKey(it.transactionDateStr) else it.monthKey
                txMonth == mKey && it.typeEnum == TransactionType.EXPENSE
            }.sumOf { it.amountBdt }
            MonthlyChartPoint(mKey, DhakaTime.shortMonthBn(mKey), inc, exp)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val memberOutstandingList: StateFlow<List<MemberOutstandingSummary>> = combine(
        membersState,
        contributionsState
    ) { mState, cState ->
        val members = (mState as? UiState.Success)?.data ?: emptyList()
        val contribs = (cState as? UiState.Success)?.data ?: emptyList()
        FinancialCalculator.computeMemberOutstandingList(members, contribs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- Super Admin Streams (Strictly Gated Behind isSuperAdmin) ---
    private val isSuperFlow = _sessionState.map { (it as? UiState.Success)?.data?.isSuperAdmin == true }

    val allCommitteesState: StateFlow<UiState<List<Committee>>> = isSuperFlow.flatMapLatest { isSuper ->
        if (!isSuper) flowOf(UiState.Success(emptyList()))
        else superRepo.observeAllCommittees().asUiState("AppVM", "কমিটি তালিকা লোড হয়নি")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allPackages: StateFlow<List<SubscriptionPackage>> = isSuperFlow.flatMapLatest { isSuper ->
        if (!isSuper) flowOf(emptyList())
        else superRepo.observeAllPackages()
            .asUiState("AppVM", "প্যাকেজ লোড হয়নি")
            .map { (it as? UiState.Success)?.data ?: emptyList() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val subscriptionPayments: StateFlow<List<SubscriptionPayment>> = isSuperFlow.flatMapLatest { isSuper ->
        if (!isSuper) flowOf(emptyList())
        else superRepo.observeSubscriptionPayments()
            .asUiState("AppVM", "পেমেন্ট হিস্ট্রি লোড হয়নি")
            .map { (it as? UiState.Success)?.data?.sortedByDescending { p -> p.createdAt?.seconds ?: 0L } ?: emptyList() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allSubscriptionRequests: StateFlow<List<SubscriptionRequest>> = isSuperFlow.flatMapLatest { isSuper ->
        if (!isSuper) flowOf(emptyList())
        else superRepo.observeAllSubscriptionRequests()
            .asUiState("AppVM", "নবায়ন রিকোয়েস্ট লোড হয়নি")
            .map { (it as? UiState.Success)?.data ?: emptyList() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminAnnouncements: StateFlow<List<GlobalAnnouncement>> = isSuperFlow.flatMapLatest { isSuper ->
        if (!isSuper) flowOf(emptyList())
        else superRepo.observeAllAnnouncements()
            .asUiState("AppVM", "ঘোষণা লোড হয়নি")
            .map { (it as? UiState.Success)?.data ?: emptyList() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminAds: StateFlow<List<GlobalAd>> = isSuperFlow.flatMapLatest { isSuper ->
        if (!isSuper) flowOf(emptyList())
        else superRepo.observeAllAds()
            .asUiState("AppVM", "বিজ্ঞাপন লোড হয়নি")
            .map { (it as? UiState.Success)?.data ?: emptyList() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminLogs: StateFlow<List<AdminLog>> = isSuperFlow.flatMapLatest { isSuper ->
        if (!isSuper) flowOf(emptyList())
        else superRepo.observeAdminLogs()
            .asUiState("AppVM", "লগ লোড হয়নি")
            .map { (it as? UiState.Success)?.data ?: emptyList() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val superAdminStats: StateFlow<SuperAdminStats> = combine(
        allCommitteesState,
        subscriptionPayments
    ) { cState, payments ->
        val committees = (cState as? UiState.Success)?.data ?: emptyList()
        // Strictly count ONLY SaaS subscription payments (never committee donations or contributions!)
        val monthlyRev = payments.filter { it.billingCycle == "MONTHLY" }.sumOf { it.amountBdt }
        val annualRev = payments.filter { it.billingCycle == "ANNUAL" }.sumOf { it.amountBdt }
        val totalRev = payments.sumOf { it.amountBdt }

        SuperAdminStats(
            totalCommittees = committees.size,
            activeCommittees = committees.count { it.accountStatus == AccountStatus.ACTIVE.name },
            inactiveCommittees = committees.count { it.accountStatus == AccountStatus.INACTIVE.name || it.accountStatus == AccountStatus.SUSPENDED.name },
            expiredCommittees = committees.count { it.accountStatus == AccountStatus.EXPIRED.name || it.accountStatus == AccountStatus.GRACE.name },
            trialCommittees = committees.count { it.accountStatus == AccountStatus.TRIAL.name },
            mosqueCommittees = committees.count { it.committeeType == CommitteeType.MOSQUE.name || it.committeeType == CommitteeType.BOTH.name },
            cemeteryCommittees = committees.count { it.committeeType == CommitteeType.CEMETERY.name || it.committeeType == CommitteeType.BOTH.name },
            totalRegisteredMembers = committees.sumOf { it.memberCount },
            monthlyRevenueBdt = monthlyRev,
            annualRevenueBdt = annualRev,
            totalSubscriptionIncomeBdt = totalRev,
            outstandingSubscriptionsBdt = committees.sumOf { it.outstandingSubscriptionBdt }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SuperAdminStats())

    init {
        refreshSession()
    }

    fun refreshSession() {
        viewModelScope.launch {
            _sessionState.value = UiState.Loading
            sessionRepo.syncProfileAndResolveSession()
                .onSuccess { resolved ->
                    _sessionState.value = UiState.Success(resolved)
                    if (resolved.isSuperAdmin) {
                        _workspaceMode.value = ActiveWorkspaceMode.SUPER_ADMIN
                        superRepo.ensureDefaultPackagesExist()
                    } else {
                        _workspaceMode.value = ActiveWorkspaceMode.COMMITTEE
                    }
                    if (!resolved.assignedCommitteeId.isNullOrBlank()) {
                        _selectedCommitteeId.value = resolved.assignedCommitteeId
                    }
                }
                .onFailure { err ->
                    Log.w("AppVM", "Session resolution failed for $currentUserId", err)
                    _sessionState.value = UiState.Error(err.localizedMessage ?: "সেশন লোড ব্যর্থ হয়েছে")
                }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(msg: String) {
        _feedbackMessage.value = msg
    }

    fun toggleDarkMode(currentDark: Boolean) {
        viewModelScope.launch { themePrefs.setDarkMode(!currentDark) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { themePrefs.setLanguage(language) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { themePrefs.setNotificationsEnabled(enabled) }
    }

    fun updateUserProfile(displayName: String, phone: String, photoData: String?) {
        val cleanName = displayName.trim()
        if (cleanName.isBlank()) {
            _feedbackMessage.value = "অনুগ্রহ করে নাম লিখুন"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            sessionRepo.updateOwnProfile(cleanName, phone, photoData)
                .onSuccess {
                    val cur = (_sessionState.value as? UiState.Success)?.data
                    if (cur != null) {
                        _sessionState.value = UiState.Success(
                            cur.copy(
                                displayName = cleanName,
                                phone = phone.trim(),
                                photoUrl = photoData ?: cur.photoUrl
                            )
                        )
                    }
                    _feedbackMessage.value = if (appLanguage.value.isEn) "Profile updated" else "প্রোফাইল তথ্য হালনাগাদ হয়েছে"
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "প্রোফাইল আপডেট ব্যর্থ হয়েছে"
                }
            _isBusy.value = false
        }
    }

    fun deleteOwnAccount(
        reauthenticate: suspend () -> Result<Unit>,
        finalizeAuthDelete: suspend () -> Result<Unit>
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val reauthRes = reauthenticate()
            if (reauthRes.isFailure) {
                _feedbackMessage.value = reauthRes.exceptionOrNull()?.localizedMessage
                    ?: "অ্যাকাউন্ট ডিলিট বাতিল করা হয়েছে"
                _isBusy.value = false
                return@launch
            }

            val dataRes = sessionRepo.deleteCurrentAccountPreservingFinancials()
            if (dataRes.isFailure) {
                _feedbackMessage.value = dataRes.exceptionOrNull()?.localizedMessage
                    ?: "অ্যাকাউন্টের তথ্য ডিলিট করতে সমস্যা হয়েছে"
                _isBusy.value = false
                return@launch
            }

            val authRes = finalizeAuthDelete()
            if (authRes.isFailure) {
                _feedbackMessage.value = authRes.exceptionOrNull()?.localizedMessage
                    ?: "অ্যাকাউন্ট লগ-ইন ডিলিট করতে সমস্যা হয়েছে"
            }
            _isBusy.value = false
        }
    }

    fun switchWorkspaceMode(mode: ActiveWorkspaceMode) {
        _workspaceMode.value = mode
    }

    fun openCommitteeAsSuperAdmin(committeeId: String) {
        _selectedCommitteeId.value = committeeId
        _workspaceMode.value = ActiveWorkspaceMode.COMMITTEE
    }

    fun selectMonthKey(monthKey: String) {
        _selectedMonthKey.value = monthKey
    }

    fun registerNewTrialCommittee(
        name: String,
        type: CommitteeType,
        district: String,
        upazila: String,
        unionName: String,
        fullAddress: String,
        chairmanName: String,
        secretaryName: String,
        mobile: String
    ) {
        runAction("নতুন কমিটি নিবন্ধিত হয়েছে (১৪ দিনের ট্রায়াল)") {
            val res = sessionRepo.registerNewTrialCommittee(
                name, type, district, upazila, unionName, fullAddress, chairmanName, secretaryName, mobile
            )
            res.onSuccess { newId ->
                _selectedCommitteeId.value = newId
                refreshSession()
            }.map { }
        }
    }

    // --- Committee Actions ---
    fun saveMember(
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
    ) {
        val cid = _selectedCommitteeId.value ?: return
        val count = (membersState.value as? UiState.Success)?.data?.size ?: 0
        val contribs = (contributionsState.value as? UiState.Success)?.data ?: emptyList()
        val existingPrevDue = if (existing != null) {
            contribs.firstOrNull {
                it.memberId == existing.id && it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY
            }
        } else null
        val currentMonth = DhakaTime.currentMonthKey()
        val existingPastDueDocs = if (existing != null) {
            contribs.filter {
                it.memberId == existing.id &&
                    it.monthKey != BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY &&
                    DhakaTime.isPastMonth(it.monthKey, currentMonth)
            }
        } else emptyList()
        val collectorName = (_sessionState.value as? UiState.Success)?.data?.displayName ?: "কমিটি অ্যাডমিন"
        runAction(if (existing == null) "নতুন সদস্য যোগ করা হয়েছে" else "সদস্যের তথ্য হালনাগাদ হয়েছে") {
            committeeRepo.saveMember(
                committeeId = cid,
                existingMember = existing,
                fullName = fullName,
                fatherName = fatherName,
                category = category,
                monthlyContribution = monthlyFee,
                previousDueBdt = previousDueBdt,
                previousDueMonthKeys = previousDueMonthKeys,
                existingPrevDue = existingPrevDue,
                existingPastDueDocs = existingPastDueDocs,
                collectorName = collectorName,
                joiningDateStr = joiningDate,
                status = status,
                approvedForSupport = approvedForSupport,
                photoData = photoData,
                mobile = mobile,
                whatsapp = whatsapp,
                email = email,
                address = address,
                notes = notes,
                currentTotalCount = count
            ).map { }
        }
    }

    fun saveCommitteeOfficial(
        existing: CommitteeOfficial?,
        fullName: String,
        designation: String,
        mobile: String,
        linkedMemberId: String? = null,
        displayOrder: Long = 10L
    ) {
        val cid = _selectedCommitteeId.value ?: return
        runAction(if (existing == null) "কমিটি লিস্টে পদসহ যোগ হয়েছে" else "কমিটি পদাধিকারীর তথ্য আপডেট হয়েছে") {
            committeeRepo.saveCommitteeOfficial(
                committeeId = cid,
                existing = existing,
                fullName = fullName,
                designation = designation,
                mobile = mobile,
                linkedMemberId = linkedMemberId,
                displayOrder = displayOrder
            )
        }
    }

    fun deleteCommitteeOfficial(officialId: String) {
        val cid = _selectedCommitteeId.value ?: return
        runAction("কমিটি লিস্ট থেকে মুছে ফেলা হয়েছে") {
            committeeRepo.deleteCommitteeOfficial(cid, officialId)
        }
    }

    fun toggleMemberStatus(member: Member) {
        val cid = _selectedCommitteeId.value ?: return
        val next = if (member.statusEnum == MemberStatus.ACTIVE) MemberStatus.INACTIVE else MemberStatus.ACTIVE
        runAction("সদস্যের অবস্থা পরিবর্তন হয়েছে: ${next.bnLabel}") {
            committeeRepo.toggleMemberStatus(cid, member.id, next)
        }
    }

    fun importMembersFromRows(rows: List<ImportedMemberRow>) {
        val cid = _selectedCommitteeId.value ?: return
        if (rows.isEmpty()) {
            _feedbackMessage.value = "ফাইলে কোনো বৈধ সদস্য তথ্য পাওয়া যায়নি"
            return
        }
        val count = (membersState.value as? UiState.Success)?.data?.size ?: 0
        runAction("${rows.size} জন সদস্য সফলভাবে ইমপোর্ট করা হয়েছে") {
            committeeRepo.importMembersBatch(cid, rows, count).map { }
        }
    }

    fun generateMonthlyDuesForMonth(monthKey: String) {
        val cid = _selectedCommitteeId.value ?: return
        val members = (membersState.value as? UiState.Success)?.data ?: emptyList()
        val contribs = (contributionsState.value as? UiState.Success)?.data ?: emptyList()
        val collectorName = (_sessionState.value as? UiState.Success)?.data?.displayName ?: "কমিটি অ্যাডমিন"
        viewModelScope.launch {
            _isBusy.value = true
            committeeRepo.generateMonthlyDues(cid, monthKey, members, contribs, collectorName)
                .onSuccess { created ->
                    _feedbackMessage.value = if (created > 0) "$created জন সদস্যের বকেয়া তৈরি হয়েছে" else "এই মাসের সব সক্রিয় সদস্যের বকেয়া আগেই তৈরি আছে"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "বকেয়া তৈরি ব্যর্থ হয়েছে" }
            _isBusy.value = false
        }
    }

    fun collectContributionPayment(
        member: Member,
        monthKey: String,
        existingContribution: MonthlyContribution?,
        amountBdt: Long,
        method: PaymentMethod,
        onReceiptCreated: (ReceiptPreviewBundle) -> Unit,
        onPendingSubmitted: () -> Unit = {}
    ) {
        val cid = _selectedCommitteeId.value ?: return
        val session = (_sessionState.value as? UiState.Success)?.data
        val collectorName = session?.displayName ?: "কমিটি অ্যাডমিন"
        viewModelScope.launch {
            _isBusy.value = true
            if (session != null && session.isCollector) {
                val singleReq = listOf(
                    MonthPaymentRequest(
                        monthKey = monthKey,
                        existingContribution = existingContribution,
                        amountBdt = amountBdt
                    )
                )
                committeeRepo.submitCollectionForApproval(
                    committeeId = cid,
                    member = member,
                    requests = singleReq,
                    paymentMethod = method,
                    collectorName = collectorName,
                    collectorEmail = session.email
                ).onSuccess {
                    _feedbackMessage.value = "চাঁদা আদায় সাবমিট হয়েছে — মেইন কমিটি ইউজারের অনুমোদনের অপেক্ষায়"
                    onPendingSubmitted()
                }.onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "চাঁদা সাবমিট ব্যর্থ হয়েছে"
                }
            } else {
                committeeRepo.recordContributionPayment(cid, member, monthKey, existingContribution, amountBdt, method, collectorName)
                    .onSuccess { receipt ->
                        val allMemberContribs = ((contributionsState.value as? UiState.Success)?.data ?: emptyList())
                            .filter { it.memberId == member.id }
                        val prevPaid = existingContribution?.paidAmountBdt ?: 0L
                        val paidNow = (receipt.paidAmountBdt - prevPaid).coerceAtLeast(0L).let {
                            if (it > 0L) it else receipt.paidAmountBdt
                        }
                        val bundle = ReceiptSlipHelper.buildFromContributions(
                            primary = receipt,
                            slipItems = listOf(receipt),
                            allMemberContribs = allMemberContribs,
                            member = member,
                            paidNowOverrides = mapOf(receipt.monthKey to paidNow)
                        )
                        _feedbackMessage.value = "পেমেন্ট সফল! রশিদ নং: ${receipt.receiptNumber}"
                        onReceiptCreated(bundle)
                    }
                    .onFailure { _feedbackMessage.value = it.localizedMessage ?: "পেমেন্ট সংরক্ষণ ব্যর্থ হয়েছে" }
            }
            _isBusy.value = false
        }
    }

    fun collectMultiMonthContributionPayment(
        member: Member,
        requests: List<MonthPaymentRequest>,
        method: PaymentMethod,
        onReceiptCreated: (ReceiptPreviewBundle) -> Unit,
        onPendingSubmitted: () -> Unit = {}
    ) {
        val cid = _selectedCommitteeId.value ?: return
        val session = (_sessionState.value as? UiState.Success)?.data
        val collectorName = session?.displayName ?: "কমিটি অ্যাডমিন"
        viewModelScope.launch {
            _isBusy.value = true
            if (session != null && session.isCollector) {
                committeeRepo.submitCollectionForApproval(
                    committeeId = cid,
                    member = member,
                    requests = requests,
                    paymentMethod = method,
                    collectorName = collectorName,
                    collectorEmail = session.email
                ).onSuccess {
                    _feedbackMessage.value = "একাধিক মাসের চাঁদা সাবমিট হয়েছে — মেইন কমিটি ইউজারের অনুমোদনের অপেক্ষায়"
                    onPendingSubmitted()
                }.onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "চাঁদা সাবমিট ব্যর্থ হয়েছে"
                }
            } else {
                committeeRepo.recordMultiMonthContributionPayment(cid, member, requests, method, collectorName)
                    .onSuccess { outcome ->
                        val allMemberContribs = ((contributionsState.value as? UiState.Success)?.data ?: emptyList())
                            .filter { it.memberId == member.id }
                        val bundle = ReceiptSlipHelper.buildFromContributions(
                            primary = outcome.summaryContribution,
                            slipItems = outcome.items,
                            allMemberContribs = allMemberContribs,
                            member = member,
                            paidNowOverrides = outcome.paidNowByMonth
                        )
                        _feedbackMessage.value = "পেমেন্ট সফল! রশিদ নং: ${outcome.summaryContribution.receiptNumber}"
                        onReceiptCreated(bundle)
                    }
                    .onFailure { _feedbackMessage.value = it.localizedMessage ?: "পেমেন্ট সংরক্ষণ ব্যর্থ হয়েছে" }
            }
            _isBusy.value = false
        }
    }

    fun reviewCollectionSubmission(
        submission: ContributionCollectionSubmission,
        approve: Boolean,
        rejectionReason: String? = null
    ) {
        val cid = _selectedCommitteeId.value ?: return
        val reviewerName = (_sessionState.value as? UiState.Success)?.data?.displayName ?: "কমিটি অ্যাডমিন"
        viewModelScope.launch {
            _isBusy.value = true
            committeeRepo.reviewCollectionSubmission(
                committeeId = cid,
                submission = submission,
                approve = approve,
                reviewerName = reviewerName,
                rejectionReason = rejectionReason
            ).onSuccess { receiptNo ->
                _feedbackMessage.value = if (approve) {
                    "চাঁদা আদায় অনুমোদিত হয়েছে! রশিদ: $receiptNo"
                } else {
                    "কালেকশন রিকোয়েস্ট বাতিল করা হয়েছে"
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "অনুমোদন প্রক্রিয়া সম্পন্ন হয়নি"
            }
            _isBusy.value = false
        }
    }

    fun addTransaction(
        type: TransactionType,
        category: String,
        title: String,
        amountBdt: Long,
        channel: PaymentChannel,
        dateStr: String,
        donorOrPayee: String,
        receiptNo: String,
        notes: String?
    ) {
        val cid = _selectedCommitteeId.value ?: return
        val recorder = (_sessionState.value as? UiState.Success)?.data?.displayName ?: "কমিটি অ্যাডমিন"
        runAction("${type.bnLabel} এন্ট্রি সংরক্ষিত হয়েছে") {
            committeeRepo.addTransaction(cid, type, category, title, amountBdt, channel, dateStr, donorOrPayee, receiptNo, recorder, notes)
        }
    }

    fun deleteTransaction(tx: CommitteeTransaction) {
        val cid = _selectedCommitteeId.value ?: return
        runAction("লেনদেন মুছে ফেলা হয়েছে ও হিসাব সমন্বয় করা হয়েছে") {
            committeeRepo.deleteTransaction(cid, tx)
        }
    }

    fun publishNotice(title: String, body: String, type: NoticeType, pinned: Boolean) {
        val cid = _selectedCommitteeId.value ?: return
        val author = (_sessionState.value as? UiState.Success)?.data?.displayName ?: "কমিটি অ্যাডমিন"
        runAction("নোটিশ প্রকাশিত হয়েছে") {
            committeeRepo.publishNotice(cid, title, body, type, pinned, author)
        }
    }

    fun inviteMemberByEmail(
        email: String,
        fullName: String,
        memberId: String?,
        inviteRole: CommitteeInviteRole,
        canViewPoor: Boolean
    ) {
        val cid = _selectedCommitteeId.value ?: return
        val cName = activeCommittee.value?.name ?: "কমিটি"
        val cleanEmail = email.trim().lowercase()
        val members = (membersState.value as? UiState.Success)?.data ?: emptyList()
        val contacts = contactsMap.value
        val resolvedMemberId = memberId?.takeIf { it.isNotBlank() }
            ?: members.firstOrNull { m ->
                m.linkedEmail.equals(cleanEmail, ignoreCase = true) ||
                    contacts[m.id]?.email.equals(cleanEmail, ignoreCase = true)
            }?.id
            ?: members.filter { it.fullName.trim().equals(fullName.trim(), ignoreCase = true) }
                .takeIf { it.size == 1 }?.firstOrNull()?.id

        runAction("${inviteRole.bnLabel} হিসেবে অ্যাক্সেস যুক্ত হয়েছে: $cleanEmail") {
            committeeRepo.inviteCommitteeMemberByEmail(
                committeeId = cid,
                committeeName = cName,
                email = cleanEmail,
                fullName = fullName,
                memberId = resolvedMemberId,
                inviteRole = inviteRole,
                canViewPoorContacts = canViewPoor
            )
        }
    }

    fun removeInvitedUser(email: String) {
        runAction("ব্যবহারকারীর অ্যাক্সেস বাতিল করা হয়েছে: $email") {
            committeeRepo.removeRoleAssignment(email)
        }
    }

    fun updateCommitteeProfile(
        name: String,
        type: CommitteeType,
        district: String,
        upazila: String,
        unionName: String,
        fullAddress: String,
        chairmanName: String,
        secretaryName: String,
        mobile: String,
        email: String,
        chairmanPhotoData: String? = null,
        secretaryPhotoData: String? = null
    ) {
        val cid = _selectedCommitteeId.value ?: return
        runAction("কমিটির প্রোফাইল হালনাগাদ হয়েছে") {
            committeeRepo.updateCommitteeProfile(
                cid, name, type, district, upazila, unionName, fullAddress,
                chairmanName, secretaryName, mobile, email, chairmanPhotoData, secretaryPhotoData
            )
        }
    }

    // --- Super Admin Actions ---
    fun superCreateOrUpdateCommittee(
        committeeId: String?,
        name: String,
        type: CommitteeType,
        district: String,
        upazila: String,
        unionName: String,
        fullAddress: String,
        chairmanName: String,
        secretaryName: String,
        mobile: String,
        adminEmail: String,
        status: AccountStatus,
        pkg: SubscriptionPackage?
    ) {
        runAction(if (committeeId == null) "নতুন কমিটি তৈরি হয়েছে" else "কমিটি তথ্য হালনাগাদ হয়েছে") {
            superRepo.createOrUpdateCommittee(
                committeeId, name, type, district, upazila, unionName, fullAddress,
                chairmanName, secretaryName, mobile, adminEmail, status, pkg
            ).map { }
        }
    }

    fun superUpdateCommitteeStatus(committeeId: String, status: AccountStatus) {
        runAction("অ্যাকাউন্ট অবস্থা পরিবর্তন: ${status.bnLabel}") {
            superRepo.updateCommitteeStatus(committeeId, status)
        }
    }

    fun superSavePackage(
        packageId: String?,
        name: String,
        cycle: BillingCycle,
        priceBdt: Long,
        durationDays: Long,
        maxMembers: Long,
        description: String,
        active: Boolean
    ) {
        runAction("সাবস্ক্রিপশন প্যাকেজ সংরক্ষিত হয়েছে") {
            superRepo.saveSubscriptionPackage(packageId, name, cycle, priceBdt, durationDays, maxMembers, description, active)
        }
    }

    fun superRecordPayment(
        committee: Committee,
        pkg: SubscriptionPackage,
        amountBdt: Long,
        reference: String,
        method: String,
        notes: String?
    ) {
        runAction("সাবস্ক্রিপশন পেমেন্ট সংরক্ষিত ও অ্যাকাউন্ট আনলক হয়েছে") {
            superRepo.recordSubscriptionPaymentAndExtend(committee, pkg, amountBdt, reference, method, notes)
        }
    }

    fun superLockExpiredAccounts() {
        val list = (allCommitteesState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            superRepo.lockExpiredCommittees(list)
                .onSuccess { count ->
                    _feedbackMessage.value = if (count > 0) "$count টি মেয়াদোত্তীর্ণ কমিটি রিড-অনলি মোডে নেওয়া হয়েছে" else "কোনো নতুন মেয়াদোত্তীর্ণ কমিটি পাওয়া যায়নি"
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "অপারেশন ব্যর্থ হয়েছে" }
            _isBusy.value = false
        }
    }

    fun superCreateAnnouncement(title: String, message: String, priority: AnnouncementPriority) {
        runAction("গ্লোবাল ঘোষণা প্রকাশিত হয়েছে") {
            superRepo.createAnnouncement(title, message, priority)
        }
    }

    fun superToggleAnnouncement(id: String, active: Boolean) {
        runAction("ঘোষণার অবস্থা পরিবর্তন হয়েছে") {
            superRepo.toggleAnnouncement(id, active)
        }
    }

    fun superCreateAd(
        title: String,
        subtitle: String,
        sponsor: String,
        cta: String,
        target: String,
        images: List<String> = emptyList()
    ) {
        runAction("বিজ্ঞাপন ব্যানার যুক্ত হয়েছে") {
            superRepo.createAd(title, subtitle, sponsor, cta, target, images)
        }
    }

    fun superToggleAd(id: String, active: Boolean) {
        runAction("বিজ্ঞাপনের অবস্থা পরিবর্তন হয়েছে") {
            superRepo.toggleAd(id, active)
        }
    }

    fun superDeleteAd(id: String) {
        runAction("বিজ্ঞাপন ব্যানার মুছে ফেলা হয়েছে") {
            superRepo.deleteAd(id)
        }
    }

    fun submitSubscriptionRenewalRequest(
        packageId: String,
        packageName: String,
        billingCycle: BillingCycle,
        amountBdt: Long,
        paymentMethod: String,
        senderAccountOrMobile: String,
        transactionRef: String,
        recipientAccountSummary: String,
        notes: String?
    ) {
        val committee = activeCommittee.value ?: return
        val submitterName = (_sessionState.value as? UiState.Success)?.data?.displayName ?: "কমিটি ব্যবহারকারী"
        runAction("পেমেন্ট রিকোয়েস্ট জমা হয়েছে! সুপার অ্যাডমিন যাচাই করে মেয়াদ বাড়িয়ে দেবেন।") {
            committeeRepo.submitSubscriptionRenewalRequest(
                committee = committee,
                packageId = packageId,
                packageName = packageName,
                billingCycle = billingCycle,
                amountBdt = amountBdt,
                paymentMethod = paymentMethod,
                senderAccountOrMobile = senderAccountOrMobile,
                transactionRef = transactionRef,
                recipientAccountSummary = recipientAccountSummary,
                submittedByName = submitterName,
                notes = notes
            )
        }
    }

    fun superReviewSubscriptionRequest(
        request: SubscriptionRequest,
        approve: Boolean,
        rejectionReason: String? = null
    ) {
        val committees = (allCommitteesState.value as? UiState.Success)?.data ?: emptyList()
        val committee = committees.firstOrNull { it.id == request.committeeId }
        val pkg = allPackages.value.firstOrNull { it.id == request.packageId }
        val msg = if (approve) {
            "পেমেন্ট অনুমোদিত হয়েছে ও কমিটির সাবস্ক্রিপশন মেয়াদ বাড়ানো হয়েছে"
        } else {
            "পেমেন্ট রিকোয়েস্ট বাতিল করা হয়েছে"
        }
        runAction(msg) {
            superRepo.reviewSubscriptionRequest(request, approve, committee, pkg, rejectionReason)
        }
    }

    fun superSavePlatformSettings(settings: PlatformSettings) {
        runAction("প্ল্যাটফর্ম ও পেমেন্ট সেটিংস সংরক্ষিত হয়েছে") {
            superRepo.savePlatformSettings(settings)
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            block()
                .onSuccess { _feedbackMessage.value = successMessage }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "অপারেশন সম্পন্ন করা যায়নি"
                }
            _isBusy.value = false
        }
    }
}
