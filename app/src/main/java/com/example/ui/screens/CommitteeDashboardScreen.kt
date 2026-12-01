package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.AppIcons
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.deleteFirebaseAuthUserAndClearSession
import com.example.auth.reauthenticateWithGoogleIfNeeded
import com.example.data.AccountStatus
import com.example.data.DhakaTime
import com.example.data.LocalAppLanguage
import com.example.data.RequestApprovalStatus
import com.example.data.ResolvedSession
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.components.MadinahBrandLogo
import com.example.ui.components.ReadOnlyExpiredBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.SubscriptionExpiryAlertDialog
import com.example.ui.components.UserProfileScreen
import com.example.ui.components.UserSubscriptionRenewalDialog
import com.example.ui.theme.MadinahGold
import com.example.viewmodel.ActiveWorkspaceMode
import com.example.viewmodel.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommitteeDashboardScreen(
    viewModel: AppViewModel,
    session: ResolvedSession,
    isDark: Boolean,
    onSignOut: () -> Unit
) {
    val committee by viewModel.activeCommittee.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val contactsMap by viewModel.contactsMap.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val contributionsState by viewModel.contributionsState.collectAsStateWithLifecycle()
    val noticesState by viewModel.noticesState.collectAsStateWithLifecycle()
    val summary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val chartPoints by viewModel.monthlyChartSeries.collectAsStateWithLifecycle()
    val outstandingList by viewModel.memberOutstandingList.collectAsStateWithLifecycle()
    val announcements by viewModel.globalAnnouncements.collectAsStateWithLifecycle()
    val ads by viewModel.globalAds.collectAsStateWithLifecycle()
    val selectedMonthKey by viewModel.selectedMonthKey.collectAsStateWithLifecycle()
    val roleAssignments by viewModel.committeeRoleAssignments.collectAsStateWithLifecycle()
    val collectionSubmissions by viewModel.collectionSubmissions.collectAsStateWithLifecycle()
    val committeeOfficials by viewModel.committeeOfficials.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val activePackages by viewModel.activePackages.collectAsStateWithLifecycle()
    val subscriptionRequests by viewModel.committeeSubscriptionRequests.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isEn = LocalAppLanguage.current.isEn

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        if (!feedback.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedback!!)
            viewModel.clearFeedback()
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showProfileScreen by rememberSaveable { mutableStateOf(false) }
    var showRenewDialog by remember { mutableStateOf(false) }
    var dismissedExpiryAlertKey by rememberSaveable { mutableStateOf<String?>(null) }

    val isMainCommitteeAdmin = session.isMainCommitteeAdmin
    val isCollectorRole = session.isCollector
    val canOperateCommittee = session.canManageCommittee
    val canViewAllDueAdvance = session.canViewAllDueAdvance
    val canWrite = canOperateCommittee && (session.isSuperAdmin || committee?.isWritable == true)
    val canWriteAdmin = isMainCommitteeAdmin && (session.isSuperAdmin || committee?.isWritable == true)
    val canViewPoorPii = canViewAllDueAdvance || session.canViewPoorContacts
    val pendingSubmissionCount = remember(collectionSubmissions) {
        collectionSubmissions.count { it.approvalEnum == RequestApprovalStatus.PENDING }
    }

    val navItems = if (isEn) {
        listOf(
            "Dashboard" to AppIcons.Dashboard,
            "Members" to AppIcons.Groups,
            "Fees" to AppIcons.ReceiptLong,
            "Accounts" to AppIcons.AccountBalanceWallet,
            "More" to AppIcons.MoreHoriz
        )
    } else {
        listOf(
            "ড্যাশবোর্ড" to AppIcons.Dashboard,
            "সদস্য" to AppIcons.Groups,
            "চাঁদা" to AppIcons.ReceiptLong,
            "আয়-ব্যয়" to AppIcons.AccountBalanceWallet,
            "আরও" to AppIcons.MoreHoriz
        )
    }

    if (showRenewDialog && committee != null) {
        UserSubscriptionRenewalDialog(
            committee = committee!!,
            packages = activePackages,
            platformSettings = platformSettings,
            onDismiss = { showRenewDialog = false },
            onSubmitRequest = { pkgId, pkgName, cycle, amt, method, sender, trx, recipient, notes ->
                viewModel.submitSubscriptionRenewalRequest(
                    packageId = pkgId,
                    packageName = pkgName,
                    billingCycle = cycle,
                    amountBdt = amt,
                    paymentMethod = method,
                    senderAccountOrMobile = sender,
                    transactionRef = trx,
                    recipientAccountSummary = recipient,
                    notes = notes
                )
                showRenewDialog = false
            }
        )
    }

    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    if (showProfileScreen) {
        UserProfileScreen(
            session = session,
            committee = committee,
            platformSettings = platformSettings,
            subscriptionRequests = subscriptionRequests,
            notificationsEnabled = notificationsEnabled,
            onClose = { showProfileScreen = false },
            onSetLanguage = viewModel::setLanguage,
            onToggleNotifications = viewModel::setNotificationsEnabled,
            onUpdateProfile = viewModel::updateUserProfile,
            onOpenSubscription = { showRenewDialog = true },
            onSignOut = onSignOut,
            onMessage = viewModel::showFeedback,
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    Box(
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showProfileScreen = true }
                            .testTag("open_user_profile_logo")
                    ) {
                        MadinahBrandLogo(size = 38.dp)
                    }
                },
                title = {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showProfileScreen = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("open_user_profile_button")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = committee?.name ?: if (isEn) "Committee Dashboard" else "কমিটি ড্যাশবোর্ড",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = AppIcons.ChevronRight,
                                contentDescription = if (isEn) "Open Profile" else "প্রোফাইল খুলুন",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${session.displayRoleBn} • ${committee?.committeeCode ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (committee != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                StatusPill(label = committee!!.statusEnum.bnLabel, color = MadinahGold)
                            }
                        }
                    }
                },
                actions = {
                    if (session.isSuperAdmin) {
                        TextButton(
                            onClick = { viewModel.switchWorkspaceMode(ActiveWorkspaceMode.SUPER_ADMIN) },
                            modifier = Modifier.testTag("switch_super_admin_button")
                        ) {
                            Icon(AppIcons.AdminPanelSettings, contentDescription = "সুপার অ্যাডমিন")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("সুপার")
                        }
                    }
                    IconButton(onClick = { viewModel.toggleDarkMode(isDark) }) {
                        Icon(
                            imageVector = if (isDark) AppIcons.LightMode else AppIcons.DarkMode,
                            contentDescription = "থিম পরিবর্তন"
                        )
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(AppIcons.Logout, contentDescription = "সাইন আউট")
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
                                icon = {
                                    if (idx == 0 && isMainCommitteeAdmin && pendingSubmissionCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$pendingSubmissionCount") } }) {
                                            Icon(icon, contentDescription = label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = label)
                                    }
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 640.dp
            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    NavigationRail {
                        navItems.forEachIndexed { idx, (label, icon) ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    if (idx == 0 && isMainCommitteeAdmin && pendingSubmissionCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$pendingSubmissionCount") } }) {
                                            Icon(icon, contentDescription = label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = label)
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val activeC = committee
                    if (activeC != null && !activeC.isWritable) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            ReadOnlyExpiredBanner(
                                status = activeC.statusEnum,
                                expiryStr = DhakaTime.formatMillis(activeC.subscriptionExpiryMs)
                            )
                        }
                    }

                    if (activeC == null && membersState is UiState.Loading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        when (selectedTab) {
                            0 -> CommitteeOverviewTab(
                                committee = activeC,
                                members = (membersState as? UiState.Success)?.data ?: emptyList(),
                                committeeOfficials = committeeOfficials,
                                contactsMap = contactsMap,
                                outstandingList = outstandingList,
                                canViewPoorPii = canViewPoorPii,
                                canWrite = canWrite,
                                isMainCommitteeAdmin = isMainCommitteeAdmin,
                                isCollectorRole = isCollectorRole,
                                canViewAllDueAdvance = canViewAllDueAdvance,
                                currentMemberId = session.memberId,
                                currentUserEmail = session.email,
                                currentUserUid = session.uid,
                                collectionSubmissions = collectionSubmissions,
                                onReviewCollectionSubmission = viewModel::reviewCollectionSubmission,
                                summary = summary,
                                chartPoints = chartPoints,
                                announcements = announcements,
                                ads = ads,
                                transactions = (transactionsState as? UiState.Success)?.data ?: emptyList(),
                                notices = (noticesState as? UiState.Success)?.data ?: emptyList(),
                                contributions = (contributionsState as? UiState.Success)?.data ?: emptyList(),
                                onSaveOfficial = viewModel::saveCommitteeOfficial,
                                onDeleteOfficial = viewModel::deleteCommitteeOfficial,
                                onNavigateTab = { selectedTab = it },
                                onMessage = viewModel::showFeedback
                            )
                            1 -> CommitteeMembersTab(
                                committee = activeC,
                                membersState = membersState,
                                contactsMap = contactsMap,
                                allContributions = (contributionsState as? UiState.Success)?.data ?: emptyList(),
                                outstandingList = outstandingList,
                                canWrite = canWrite,
                                canViewPoorPii = canViewPoorPii,
                                canViewAllDueAdvance = canViewAllDueAdvance,
                                currentMemberId = session.memberId,
                                currentUserEmail = session.email,
                                onSaveMember = viewModel::saveMember,
                                onToggleStatus = viewModel::toggleMemberStatus,
                                onImportMembers = viewModel::importMembersFromRows,
                                onMessage = viewModel::showFeedback
                            )
                            2 -> CommitteeContributionsTab(
                                committee = activeC,
                                members = (membersState as? UiState.Success)?.data ?: emptyList(),
                                contactsMap = contactsMap,
                                contributionsState = contributionsState,
                                outstandingList = outstandingList,
                                selectedMonthKey = selectedMonthKey,
                                canWrite = canWrite,
                                canViewPoorPii = canViewPoorPii,
                                canViewAllDueAdvance = canViewAllDueAdvance,
                                isCollectorRole = isCollectorRole,
                                currentMemberId = session.memberId,
                                currentUserEmail = session.email,
                                isGeneralMemberOnly = !canViewAllDueAdvance,
                                collectionSubmissions = collectionSubmissions,
                                onSelectMonth = viewModel::selectMonthKey,
                                onGenerateDues = viewModel::generateMonthlyDuesForMonth,
                                onCollectPayment = viewModel::collectContributionPayment,
                                onCollectMultiMonth = viewModel::collectMultiMonthContributionPayment,
                                onMessage = viewModel::showFeedback
                            )
                            3 -> CommitteeAccountsTab(
                                committee = activeC,
                                summary = summary,
                                transactionsState = transactionsState,
                                outstandingList = outstandingList,
                                canWrite = canWrite,
                                canDeleteTx = canWriteAdmin,
                                canViewAllDueAdvance = canViewAllDueAdvance,
                                onAddTransaction = viewModel::addTransaction,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onMessage = viewModel::showFeedback
                            )
                            4 -> CommitteeMoreTab(
                                committee = activeC,
                                platformSettings = platformSettings,
                                subscriptionRequests = subscriptionRequests,
                                noticesState = noticesState,
                                roleAssignments = roleAssignments,
                                members = (membersState as? UiState.Success)?.data ?: emptyList(),
                                contactsMap = contactsMap,
                                isAdminRole = isMainCommitteeAdmin,
                                canWrite = canWrite,
                                canWriteAdmin = canWriteAdmin,
                                onOpenRenewDialog = { showRenewDialog = true },
                                onPublishNotice = viewModel::publishNotice,
                                onInviteMember = viewModel::inviteMemberByEmail,
                                onRemoveInvitedUser = viewModel::removeInvitedUser,
                                onUpdateCommittee = viewModel::updateCommitteeProfile
                            )
                        }
                    }

                    // Floating Dashboard Notification 3 days before expiry & on/after expiry day
                    if (!session.isSuperAdmin && activeC != null && activeC.subscriptionExpiryMs > 0L) {
                        val daysLeft = remember(activeC.subscriptionExpiryMs) {
                            DhakaTime.daysUntilExpiry(activeC.subscriptionExpiryMs)
                        }
                        val alertKey = "${activeC.id}_${daysLeft}_${activeC.subscriptionExpiryMs}"
                        val needsAlert = daysLeft <= 3L ||
                            activeC.statusEnum == AccountStatus.EXPIRED ||
                            activeC.statusEnum == AccountStatus.GRACE
                        val hasPendingReq = subscriptionRequests.any { it.approvalEnum == RequestApprovalStatus.PENDING }

                        if (notificationsEnabled && needsAlert && dismissedExpiryAlertKey != alertKey && !showRenewDialog) {
                            SubscriptionExpiryAlertDialog(
                                committee = activeC,
                                daysLeft = daysLeft,
                                hasPendingRequest = hasPendingReq,
                                onDismissOk = { dismissedExpiryAlertKey = alertKey },
                                onRenewNow = {
                                    dismissedExpiryAlertKey = alertKey
                                    showRenewDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
