package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import com.example.ui.components.AppIcons
import com.example.ui.components.UserProfileScreen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.deleteFirebaseAuthUserAndClearSession
import com.example.auth.reauthenticateWithGoogleIfNeeded
import com.example.util.ImageUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AccountStatus
import com.example.data.AdminLog
import com.example.data.Committee
import com.example.data.CommitteeType
import com.example.data.CurrencyFmt
import com.example.data.DhakaTime
import com.example.data.GlobalAd
import com.example.data.GlobalAnnouncement
import com.example.data.PlatformSettings
import com.example.data.RequestApprovalStatus
import com.example.data.ResolvedSession
import com.example.data.SubscriptionPackage
import com.example.data.SubscriptionPayment
import com.example.data.SubscriptionRequest
import com.example.data.SuperAdminStats
import com.example.data.UiState
import com.example.ui.components.CommitteeStatusDonutChart
import com.example.ui.components.MadinahBrandLogo
import com.example.ui.components.RejectSubscriptionRequestDialog
import com.example.ui.components.StatMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.IslamicGreenDeep
import com.example.ui.theme.MadinahGold
import com.example.ui.theme.SemanticError
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticWarning
import com.example.viewmodel.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminScreen(
    viewModel: AppViewModel,
    session: ResolvedSession,
    isDark: Boolean,
    onSignOut: () -> Unit
) {
    val stats by viewModel.superAdminStats.collectAsStateWithLifecycle()
    val committeesState by viewModel.allCommitteesState.collectAsStateWithLifecycle()
    val packages by viewModel.allPackages.collectAsStateWithLifecycle()
    val payments by viewModel.subscriptionPayments.collectAsStateWithLifecycle()
    val subscriptionRequests by viewModel.allSubscriptionRequests.collectAsStateWithLifecycle()
    val announcements by viewModel.adminAnnouncements.collectAsStateWithLifecycle()
    val ads by viewModel.adminAds.collectAsStateWithLifecycle()
    val logs by viewModel.adminLogs.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        if (!feedback.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedback!!)
            viewModel.clearFeedback()
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showProfileScreen by rememberSaveable { mutableStateOf(false) }
    val navItems = listOf(
        "ওভারভিউ" to AppIcons.Dashboard,
        "কমিটি" to AppIcons.Business,
        "সাবস্ক্রিপশন" to AppIcons.CardMembership,
        "নিয়ন্ত্রণ" to AppIcons.Tune
    )

    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    if (showProfileScreen) {
        UserProfileScreen(
            session = session,
            committee = null,
            platformSettings = settings,
            subscriptionRequests = subscriptionRequests,
            notificationsEnabled = notificationsEnabled,
            onClose = { showProfileScreen = false },
            onSetLanguage = viewModel::setLanguage,
            onToggleNotifications = viewModel::setNotificationsEnabled,
            onUpdateProfile = viewModel::updateUserProfile,
            onOpenSubscription = {
                showProfileScreen = false
                selectedTab = 2
            },
            onSignOut = onSignOut,
            onMessage = viewModel::showFeedback,
            onSavePlatformSettings = viewModel::superSavePlatformSettings,
            isBusy = isBusy,
            snackbarHostState = snackbarHostState,
            onDeleteAccount = {
                viewModel.deleteOwnAccount(
                    reauthenticate = { reauthenticateWithGoogleIfNeeded(context, credentialManager) },
                    finalizeAuthDelete = { deleteFirebaseAuthUserAndClearSession(credentialManager) }
                )
            }
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    Box(
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showProfileScreen = true }
                    ) {
                        MadinahBrandLogo(size = 38.dp)
                    }
                },
                title = {
                    Column(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showProfileScreen = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("সুপার অ্যাডমিন প্যানেল", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = AppIcons.ChevronRight,
                                contentDescription = "প্রোফাইল খুলুন",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            "লগইন: ${session.email}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showProfileScreen = true },
                        modifier = Modifier.testTag("super_admin_profile_button")
                    ) {
                        Icon(Icons.Default.Person, contentDescription = "প্রোফাইল ও মেনু")
                    }
                    IconButton(onClick = { viewModel.toggleDarkMode(isDark) }) {
                        Icon(if (isDark) AppIcons.LightMode else AppIcons.DarkMode, contentDescription = "থিম")
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(AppIcons.Logout, contentDescription = "লগআউট")
                    }
                }
            )
        },
        bottomBar = {
            BoxWithConstraints {
                if (maxWidth < 640.dp) {
                    NavigationBar {
                        navItems.forEachIndexed { idx, (label, icon) ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            val isWide = maxWidth >= 640.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    NavigationRail {
                        navItems.forEachIndexed { idx, (label, icon) ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> SuperAdminOverviewTab(
                            currentEmail = session.email,
                            stats = stats,
                            payments = payments,
                            pendingRequestsCount = subscriptionRequests.count { it.approvalEnum == RequestApprovalStatus.PENDING },
                            onOpenSubscriptionsTab = { selectedTab = 2 }
                        )
                        1 -> SuperAdminCommitteesTab(
                            committeesState = committeesState,
                            packages = packages,
                            onCreateOrUpdate = viewModel::superCreateOrUpdateCommittee,
                            onChangeStatus = viewModel::superUpdateCommitteeStatus,
                            onInspectCommittee = viewModel::openCommitteeAsSuperAdmin,
                            onRecordPayment = viewModel::superRecordPayment
                        )
                        2 -> SuperAdminSubscriptionsTab(
                            committees = (committeesState as? UiState.Success)?.data ?: emptyList(),
                            packages = packages,
                            payments = payments,
                            requests = subscriptionRequests,
                            settings = settings,
                            stats = stats,
                            onSavePackage = viewModel::superSavePackage,
                            onRecordPayment = viewModel::superRecordPayment,
                            onReviewRequest = viewModel::superReviewSubscriptionRequest,
                            onOpenAccountSetup = { selectedTab = 3 },
                            onLockExpired = viewModel::superLockExpiredAccounts
                        )
                        3 -> SuperAdminControlsTab(
                            currentEmail = session.email,
                            settings = settings,
                            announcements = announcements,
                            ads = ads,
                            logs = logs,
                            onSaveSettings = viewModel::superSavePlatformSettings,
                            onCreateAnnouncement = viewModel::superCreateAnnouncement,
                            onToggleAnnouncement = viewModel::superToggleAnnouncement,
                            onCreateAd = viewModel::superCreateAd,
                            onToggleAd = viewModel::superToggleAd,
                            onDeleteAd = viewModel::superDeleteAd
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SuperAdminOverviewTab(
    currentEmail: String,
    stats: SuperAdminStats,
    payments: List<SubscriptionPayment>,
    pendingRequestsCount: Int,
    onOpenSubscriptionsTab: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SuperAdminAccessCard(currentEmail = currentEmail)
        }
        if (pendingRequestsCount > 0) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = SemanticWarning.copy(alpha = 0.14f))) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "$pendingRequestsCount টি নতুন নবায়ন পেমেন্ট রিকোয়েস্ট অপেক্ষমাণ",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = SemanticWarning
                            )
                            Text("বিকাশ/ব্যাংক TrxID যাচাই করে অনুমোদন দিন", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = onOpenSubscriptionsTab) { Text("দেখুন") }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("মোট কমিটি", "${stats.totalCommittees}", AppIcons.Apartment, IslamicGreenDeep, modifier = Modifier.weight(1f))
                StatMetricCard("মোট নিবন্ধিত সদস্য", "${stats.totalRegisteredMembers}", AppIcons.Groups, MadinahGold, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("সক্রিয় কমিটি", "${stats.activeCommittees}", Icons.Default.CheckCircle, SemanticSuccess, modifier = Modifier.weight(1f))
                StatMetricCard("নিষ্ক্রিয়/স্থগিত", "${stats.inactiveCommittees}", AppIcons.PauseCircle, SemanticError, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("মসজিদ কমিটি", "${stats.mosqueCommittees}", AppIcons.Mosque, IslamicGreenDeep, modifier = Modifier.weight(1f))
                StatMetricCard("কবরস্থান কমিটি", "${stats.cemeteryCommittees}", AppIcons.Apartment, SemanticInfo, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("ট্রায়াল কমিটি", "${stats.trialCommittees}", AppIcons.HourglassEmpty, SemanticInfo, modifier = Modifier.weight(1f))
                StatMetricCard("মেয়াদোত্তীর্ণ", "${stats.expiredCommittees}", Icons.Default.Warning, SemanticWarning, modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatMetricCard("মাসিক সাবস্ক্রিপশন আয়", CurrencyFmt.formatBdt(stats.monthlyRevenueBdt), AppIcons.Payments, SemanticSuccess, modifier = Modifier.weight(1f))
                StatMetricCard("বার্ষিক সাবস্ক্রিপশন আয়", CurrencyFmt.formatBdt(stats.annualRevenueBdt), AppIcons.Payments, MadinahGold, modifier = Modifier.weight(1f))
            }
        }
        item {
            StatMetricCard(
                title = "বকেয়া সাবস্ক্রিপশন (শুধু প্ল্যাটফর্ম ফি)",
                value = CurrencyFmt.formatBdt(stats.outstandingSubscriptionsBdt),
                subtitle = "মোট সাবস্ক্রিপশন আয়: ${CurrencyFmt.formatBdt(stats.totalSubscriptionIncomeBdt)} (কমিটি দান/চাঁদা অন্তর্ভুক্ত নয়)",
                icon = AppIcons.PendingActions,
                accentColor = SemanticWarning,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            CommitteeStatusDonutChart(
                active = stats.activeCommittees,
                trial = stats.trialCommittees,
                expired = stats.expiredCommittees,
                inactive = stats.inactiveCommittees
            )
        }
        item {
            Text("সাম্প্রতিক সাবস্ক্রিপশন পেমেন্ট", style = MaterialTheme.typography.titleMedium)
        }
        items(payments.take(5), key = { it.id }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(p.committeeName, style = MaterialTheme.typography.titleSmall)
                        Text("${p.packageName} • ${p.paymentDateStr} • রেফ: ${p.paymentReference}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(CurrencyFmt.formatBdt(p.amountBdt), fontWeight = FontWeight.Bold, color = SemanticSuccess)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuperAdminCommitteesTab(
    committeesState: UiState<List<Committee>>,
    packages: List<SubscriptionPackage>,
    onCreateOrUpdate: (String?, String, CommitteeType, String, String, String, String, String, String, String, String, AccountStatus, SubscriptionPackage?) -> Unit,
    onChangeStatus: (String, AccountStatus) -> Unit,
    onInspectCommittee: (String) -> Unit,
    onRecordPayment: (Committee, SubscriptionPackage, Long, String, String, String?) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf<AccountStatus?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var editingCommittee by remember { mutableStateOf<Committee?>(null) }
    var paymentTarget by remember { mutableStateOf<Committee?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("super_add_committee_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "নতুন কমিটি")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("কমিটির নাম, কোড বা জেলা খুঁজুন...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = filterStatus == null, onClick = { filterStatus = null }, label = { Text("সকল") })
                AccountStatus.entries.forEach { st ->
                    FilterChip(selected = filterStatus == st, onClick = { filterStatus = st }, label = { Text(st.bnLabel) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            when (committeesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is UiState.Error -> Text(committeesState.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    val list = committeesState.data.filter { c ->
                        val qMatch = search.isBlank() || c.name.contains(search, true) || c.committeeCode.contains(search, true) || c.district.contains(search, true)
                        val sMatch = filterStatus == null || c.statusEnum == filterStatus
                        qMatch && sMatch
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 80.dp)
                    ) {
                        items(list, key = { it.id }) { c ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${c.name} (${c.committeeCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${c.typeEnum.bnLabel} • ${c.district} • সদস্য: ${c.memberCount}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        StatusPill(c.statusEnum.bnLabel, if (c.isWritable) SemanticSuccess else SemanticError)
                                    }
                                    Text("অ্যাডমিন: ${c.adminEmail} | মেয়াদ: ${DhakaTime.formatMillis(c.subscriptionExpiryMs)}", style = MaterialTheme.typography.labelSmall)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(onClick = { onInspectCommittee(c.id) }) {
                                            Icon(AppIcons.OpenInNew, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("ড্যাশবোর্ড")
                                        }
                                        OutlinedButton(onClick = { editingCommittee = c }) {
                                            Icon(Icons.Default.Edit, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("সম্পাদনা")
                                        }
                                        OutlinedButton(onClick = { paymentTarget = c }) {
                                            Text("পেমেন্ট / নবায়ন")
                                        }
                                        if (c.statusEnum == AccountStatus.SUSPENDED || c.statusEnum == AccountStatus.INACTIVE) {
                                            TextButton(onClick = { onChangeStatus(c.id, AccountStatus.ACTIVE) }) { Text("সক্রিয় করুন") }
                                        } else {
                                            TextButton(onClick = { onChangeStatus(c.id, AccountStatus.SUSPENDED) }) { Text("স্থগিত করুন", color = SemanticError) }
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

    if (showCreate || editingCommittee != null) {
        CreateEditCommitteeDialog(
            existing = editingCommittee,
            packages = packages,
            onDismiss = { showCreate = false; editingCommittee = null },
            onSave = { id, n, t, dist, upz, uni, addr, ch, sec, mob, mail, st, pkg ->
                onCreateOrUpdate(id, n, t, dist, upz, uni, addr, ch, sec, mob, mail, st, pkg)
                showCreate = false
                editingCommittee = null
            }
        )
    }

    paymentTarget?.let { target ->
        RecordSubscriptionPaymentDialog(
            committee = target,
            packages = packages,
            onDismiss = { paymentTarget = null },
            onRecord = { pkg, amt, ref, method, notes ->
                onRecordPayment(target, pkg, amt, ref, method, notes)
                paymentTarget = null
            }
        )
    }
}

@Composable
private fun SuperAdminSubscriptionsTab(
    committees: List<Committee>,
    packages: List<SubscriptionPackage>,
    payments: List<SubscriptionPayment>,
    requests: List<SubscriptionRequest>,
    settings: PlatformSettings,
    stats: SuperAdminStats,
    onSavePackage: (String?, String, com.example.data.BillingCycle, Long, Long, Long, String, Boolean) -> Unit,
    onRecordPayment: (Committee, SubscriptionPackage, Long, String, String, String?) -> Unit,
    onReviewRequest: (SubscriptionRequest, Boolean, String?) -> Unit,
    onOpenAccountSetup: () -> Unit,
    onLockExpired: () -> Unit
) {
    var showPkgEditor by remember { mutableStateOf(false) }
    var editingPkg by remember { mutableStateOf<SubscriptionPackage?>(null) }
    var payCommittee by remember { mutableStateOf<Committee?>(null) }
    var rejectingReq by remember { mutableStateOf<SubscriptionRequest?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("সাবস্ক্রিপশন রাজস্ব সারসংক্ষেপ", style = MaterialTheme.typography.titleMedium)
                    Text("মোট প্ল্যাটফর্ম আয়: ${CurrencyFmt.formatBdt(stats.totalSubscriptionIncomeBdt)} (মাসিক: ${CurrencyFmt.formatBdt(stats.monthlyRevenueBdt)}, বার্ষিক: ${CurrencyFmt.formatBdt(stats.annualRevenueBdt)})")
                    Text("বকেয়া সাবস্ক্রিপশন: ${CurrencyFmt.formatBdt(stats.outstandingSubscriptionsBdt)}", color = SemanticWarning)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onLockExpired, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("মেয়াদোত্তীর্ণ লক")
                        }
                        Button(onClick = onOpenAccountSetup, modifier = Modifier.weight(1f)) {
                            Text("পেমেন্ট অ্যাকাউন্ট সেটআপ")
                        }
                    }
                    if (settings.hasReceivingAccount) {
                        Text(
                            text = buildString {
                                append("সক্রিয় গ্রহণ অ্যাকাউন্ট: ")
                                if (settings.hasBkash) append("বিকাশ ${settings.bkashNumber} ")
                                if (settings.hasBank) append("• ব্যাংক ${settings.bankName} (${settings.bankAccountNumber})")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            "বিকাশ বা ব্যাংক অ্যাকাউন্ট এখনো সেট করা হয়নি! ইউজার পেমেন্ট নেওয়ার জন্য অ্যাকাউন্ট সেটআপ করুন।",
                            style = MaterialTheme.typography.labelSmall,
                            color = SemanticError
                        )
                    }
                }
            }
        }

        item {
            val pendingCount = requests.count { it.approvalEnum == RequestApprovalStatus.PENDING }
            Text(
                "ইউজারের নবায়ন পেমেন্ট রিকোয়েস্ট (${requests.size} | অপেক্ষমাণ: $pendingCount)",
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (requests.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        "এখনো কোনো ইউজার নবায়ন পেমেন্ট রিকোয়েস্ট জমা দেয়নি।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(requests, key = { "req_${it.id}" }) { req ->
                val statusColor = when (req.approvalEnum) {
                    RequestApprovalStatus.APPROVED -> SemanticSuccess
                    RequestApprovalStatus.REJECTED -> SemanticError
                    RequestApprovalStatus.PENDING -> SemanticWarning
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${req.committeeName} (${req.committeeCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${req.packageName} • ${CurrencyFmt.formatBdt(req.amountBdt)} (${req.methodLabelBn})", style = MaterialTheme.typography.bodySmall)
                            }
                            StatusPill(req.approvalEnum.bnLabel, statusColor)
                        }
                        Text("প্রেরকের নম্বর/হিসাব: ${req.senderAccountOrMobile} | TrxID/রেফ: ${req.transactionRef}", style = MaterialTheme.typography.bodySmall)
                        Text("প্রেরক: ${req.submittedByName} (${req.submittedByEmail})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (req.recipientAccountSummary.isNotBlank()) {
                            Text("প্রাপক: ${req.recipientAccountSummary}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (!req.notes.isNullOrBlank()) {
                            Text("নোট: ${req.notes}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (req.approvalEnum == RequestApprovalStatus.PENDING) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { onReviewRequest(req, true, null) },
                                    modifier = Modifier.weight(1f).testTag("approve_req_${req.id}")
                                ) {
                                    Text("অনুমোদন ও মেয়াদ বাড়ান")
                                }
                                OutlinedButton(
                                    onClick = { rejectingReq = req },
                                    modifier = Modifier.weight(0.6f).testTag("reject_req_${req.id}")
                                ) {
                                    Text("বাতিল", color = SemanticError)
                                }
                            }
                        } else if (req.approvalEnum == RequestApprovalStatus.REJECTED && !req.rejectionReason.isNullOrBlank()) {
                            Text("বাতিলের কারণ: ${req.rejectionReason}", style = MaterialTheme.typography.labelSmall, color = SemanticError)
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("সাবস্ক্রিপশন প্যাকেজসমূহ", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { showPkgEditor = true }) { Text("নতুন প্যাকেজ") }
            }
        }

        items(packages, key = { it.id }) { pkg ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${pkg.name} (${pkg.cycleEnum.bnLabel})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("মূল্য: ${CurrencyFmt.formatBdt(pkg.priceBdt)} • মেয়াদ: ${pkg.durationDays} দিন • সর্বোচ্চ সদস্য: ${pkg.maxMembers}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { editingPkg = pkg }) {
                        Icon(Icons.Default.Edit, contentDescription = "সম্পাদনা")
                    }
                }
            }
        }

        item { Text("কমিটি-ভিত্তিক নবায়ন ও বকেয়া", style = MaterialTheme.typography.titleMedium) }
        items(committees, key = { "sub_${it.id}" }) { c ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleSmall)
                        Text("${c.packageName} • মেয়াদ: ${DhakaTime.formatMillis(c.subscriptionExpiryMs)} • ${c.statusEnum.bnLabel}", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = { payCommittee = c }) { Text("পেমেন্ট") }
                }
            }
        }

        item { Text("পেমেন্ট হিস্ট্রি (${payments.size})", style = MaterialTheme.typography.titleMedium) }
        items(payments, key = { "pay_${it.id}" }) { p ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${p.committeeName} — ${p.packageName}", style = MaterialTheme.typography.titleSmall)
                        Text("তারিখ: ${p.paymentDateStr} • নতুন মেয়াদ: ${p.expiryDateStr} • ${p.paymentMethod} (${p.paymentReference})", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(CurrencyFmt.formatBdt(p.amountBdt), fontWeight = FontWeight.Bold, color = SemanticSuccess)
                }
            }
        }
    }

    if (showPkgEditor || editingPkg != null) {
        PackageEditorDialog(
            existing = editingPkg,
            onDismiss = { showPkgEditor = false; editingPkg = null },
            onSave = { id, n, cy, pr, d, m, desc, act ->
                onSavePackage(id, n, cy, pr, d, m, desc, act)
                showPkgEditor = false
                editingPkg = null
            }
        )
    }

    payCommittee?.let { target ->
        RecordSubscriptionPaymentDialog(
            committee = target,
            packages = packages,
            onDismiss = { payCommittee = null },
            onRecord = { pkg, amt, ref, method, notes ->
                onRecordPayment(target, pkg, amt, ref, method, notes)
                payCommittee = null
            }
        )
    }

    rejectingReq?.let { targetReq ->
        RejectSubscriptionRequestDialog(
            request = targetReq,
            onDismiss = { rejectingReq = null },
            onConfirmReject = { reason ->
                onReviewRequest(targetReq, false, reason)
                rejectingReq = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuperAdminControlsTab(
    currentEmail: String,
    settings: PlatformSettings,
    announcements: List<GlobalAnnouncement>,
    ads: List<GlobalAd>,
    logs: List<AdminLog>,
    onSaveSettings: (PlatformSettings) -> Unit,
    onCreateAnnouncement: (String, String, com.example.data.AnnouncementPriority) -> Unit,
    onToggleAnnouncement: (String, Boolean) -> Unit,
    onCreateAd: (String, String, String, String, String, List<String>) -> Unit,
    onToggleAd: (String, Boolean) -> Unit,
    onDeleteAd: (String) -> Unit
) {
    var maint by remember(settings) { mutableStateOf(settings.maintenanceMode) }
    var maintMsg by remember(settings) { mutableStateOf(settings.maintenanceMessage) }
    var graceDays by remember(settings) { mutableStateOf(settings.defaultGracePeriodDays.toString()) }
    var trialDays by remember(settings) { mutableStateOf(settings.defaultTrialDays.toString()) }
    var phone by remember(settings) { mutableStateOf(settings.supportPhone) }
    var supportEmail by remember(settings) { mutableStateOf(settings.supportEmail.ifBlank { com.example.data.SessionRepository.SUPER_ADMIN_EMAIL }) }
    var bkashNo by remember(settings) { mutableStateOf(settings.bkashNumber) }
    var bkashType by remember(settings) { mutableStateOf(settings.bkashAccountType.ifBlank { "পার্সোনাল" }) }
    var nagadNo by remember(settings) { mutableStateOf(settings.nagadNumber) }
    var bankName by remember(settings) { mutableStateOf(settings.bankName) }
    var bankBranch by remember(settings) { mutableStateOf(settings.bankBranch) }
    var bankAccTitle by remember(settings) { mutableStateOf(settings.bankAccountTitle) }
    var bankAccNo by remember(settings) { mutableStateOf(settings.bankAccountNumber) }
    var bankRouting by remember(settings) { mutableStateOf(settings.bankRoutingNumber) }
    var payInstr by remember(settings) { mutableStateOf(settings.paymentInstructions) }
    var showAddAnn by remember { mutableStateOf(false) }
    var showAddAd by remember { mutableStateOf(false) }

    fun buildUpdatedSettings(): PlatformSettings = settings.copy(
        maintenanceMode = maint,
        maintenanceMessage = maintMsg,
        defaultGracePeriodDays = graceDays.toLongOrNull() ?: 7L,
        defaultTrialDays = trialDays.toLongOrNull() ?: 14L,
        supportPhone = phone,
        supportEmail = supportEmail,
        bkashNumber = bkashNo,
        bkashAccountType = bkashType,
        nagadNumber = nagadNo,
        bankName = bankName,
        bankBranch = bankBranch,
        bankAccountTitle = bankAccTitle,
        bankAccountNumber = bankAccNo,
        bankRoutingNumber = bankRouting,
        paymentInstructions = payInstr
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.AccountBalance, contentDescription = null, tint = IslamicGreenDeep)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("পেমেন্ট গ্রহণ অ্যাকাউন্ট সেটআপ (বিকাশ / ব্যাংক)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "ইউজাররা সাবস্ক্রিপশন নবায়নের সময় এই বিকাশ, নগদ বা ব্যাংক অ্যাকাউন্টে টাকা পাঠাবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = bkashNo,
                        onValueChange = { bkashNo = it },
                        label = { Text("বিকাশ নম্বর (যেমন: 017XXXXXXXX)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_bkash_number_input")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("পার্সোনাল", "মার্চেন্ট", "এজেন্ট").forEach { typeOpt ->
                            FilterChip(
                                selected = bkashType == typeOpt,
                                onClick = { bkashType = typeOpt },
                                label = { Text("বিকাশ $typeOpt") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = nagadNo,
                        onValueChange = { nagadNo = it },
                        label = { Text("নগদ নম্বর (ঐচ্ছিক)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("ব্যাংকের নাম (যেমন: ইসলামী ব্যাংক বাংলাদেশ)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_bank_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bankBranch,
                            onValueChange = { bankBranch = it },
                            label = { Text("শাখা (Branch)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bankRouting,
                            onValueChange = { bankRouting = it },
                            label = { Text("রাউটিং নং") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = bankAccTitle,
                        onValueChange = { bankAccTitle = it },
                        label = { Text("ব্যাংক অ্যাকাউন্টের নাম (Account Title)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bankAccNo,
                        onValueChange = { bankAccNo = it },
                        label = { Text("ব্যাংক হিসাব নম্বর (Account Number)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_bank_account_input")
                    )
                    OutlinedTextField(
                        value = payInstr,
                        onValueChange = { payInstr = it },
                        label = { Text("ইউজারের জন্য পেমেন্ট নির্দেশনা") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onSaveSettings(buildUpdatedSettings()) },
                        modifier = Modifier.fillMaxWidth().testTag("save_admin_payment_accounts_button")
                    ) {
                        Text("পেমেন্ট অ্যাকাউন্ট সংরক্ষণ করুন")
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Settings, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("প্ল্যাটফর্ম সেটিংস ও রক্ষণাবেক্ষণ", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("সিস্টেম মেইনটেন্যান্স মোড")
                        Switch(checked = maint, onCheckedChange = { maint = it })
                    }
                    OutlinedTextField(value = maintMsg, onValueChange = { maintMsg = it }, label = { Text("মেইনটেন্যান্স বার্তা") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = graceDays, onValueChange = { graceDays = it.filter { c -> c.isDigit() } }, label = { Text("গ্রেস পিরিয়ড (দিন)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = trialDays, onValueChange = { trialDays = it.filter { c -> c.isDigit() } }, label = { Text("ট্রায়াল দিন") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("সাপোর্ট মোবাইল") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = supportEmail, onValueChange = { supportEmail = it }, label = { Text("সাপোর্ট ইমেইল") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { onSaveSettings(buildUpdatedSettings()) }) { Text("সেটিংস সংরক্ষণ") }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("গ্লোবাল ঘোষণা (${announcements.size})", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { showAddAnn = true }) { Text("নতুন ঘোষণা") }
            }
        }
        items(announcements, key = { it.id }) { a ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(a.title, style = MaterialTheme.typography.titleSmall)
                        Text(a.message, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = a.active, onCheckedChange = { onToggleAnnouncement(a.id, it) })
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("বিজ্ঞাপন ব্যানার (${ads.size})", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { showAddAd = true }) { Text("নতুন বিজ্ঞাপন") }
            }
        }
        items(ads, key = { it.id }) { ad ->
            val thumb = remember(ad.imageData) { ImageUtils.decodeBase64ToImageBitmap(ad.imageData) }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb,
                            contentDescription = ad.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 64.dp, height = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${ad.title} (${ad.sponsorName})", style = MaterialTheme.typography.titleSmall)
                        Text(ad.subtitle.ifBlank { ad.targetPhoneOrUrl }, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Switch(checked = ad.active, onCheckedChange = { onToggleAd(ad.id, it) })
                    IconButton(onClick = { onDeleteAd(ad.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = SemanticError)
                    }
                }
            }
        }

        item {
            SuperAdminAccessCard(currentEmail = currentEmail)
        }
        item { Text("অ্যাডমিন অ্যাক্টিভিটি লগ ও ব্যাকআপ মনিটরিং", style = MaterialTheme.typography.titleMedium) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                Text(
                    "ক্লাউড Firestore রিয়েল-টাইম সিঙ্ক সক্রিয়। প্রতিটি কাজের সময় যে সুপার অ্যাডমিন জিমেইল দিয়ে লগইন করা থাকে, নিচের লগে সেই জিমেইল দেখা যায়।",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        items(logs.take(15), key = { it.id }) { log ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("${log.action} • ${log.actorEmail}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (showAddAnn) {
        CreateAnnouncementDialog(
            onDismiss = { showAddAnn = false },
            onSave = { t, m, p -> onCreateAnnouncement(t, m, p); showAddAnn = false }
        )
    }
    if (showAddAd) {
        CreateAdDialog(
            onDismiss = { showAddAd = false },
            onSave = { t, s, sp, c, tg, imgs -> onCreateAd(t, s, sp, c, tg, imgs); showAddAd = false }
        )
    }
}

@Composable
private fun SuperAdminAccessCard(currentEmail: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)),
        modifier = Modifier.testTag("super_admin_access_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "অনুমোদিত সুপার অ্যাডমিন নিয়ন্ত্রণ",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                StatusPill("সক্রিয় (২ জন)", SemanticSuccess)
            }
            com.example.data.SessionRepository.SUPER_ADMIN_EMAIL_LIST.forEach { adminEmail ->
                val isPrimaryController = adminEmail == com.example.data.SessionRepository.SUPER_ADMIN_EMAIL
                val roleLabel = if (isPrimaryController) "মূল নিয়ন্ত্রক • সব কিছু পরিচালনা" else "আপডেট ও সুপার অ্যাডমিন"
                val isCurrent = adminEmail.equals(currentEmail, ignoreCase = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            adminEmail,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isCurrent) {
                        StatusPill("বর্তমান লগইন", IslamicGreenDeep)
                    }
                }
            }
        }
    }
}
