package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.Committee
import com.example.data.DhakaTime
import com.example.data.LocalAppLanguage
import com.example.data.PlatformSettings
import com.example.data.ResolvedSession
import com.example.data.SubscriptionRequest
import com.example.ui.theme.IslamicGreenDeep
import com.example.ui.theme.SemanticError
import com.example.util.ImageUtils

private enum class EditableProfileSection(val titleBn: String, val fieldLabelBn: String) {
    REFERRAL("রেফারেল প্রোগ্রাম", "রেফারেল বিবরণ ও নির্দেশনা"),
    TERMS("শর্তাবলী", "শর্তাবলীর বিবরণ"),
    PRIVACY("গোপনীয়তা নীতি", "গোপনীয়তা নীতির বিবরণ"),
    PAYMENT_TERMS("পরিশোধের শর্ত", "পরিশোধের শর্তাবলী"),
    FAQS("FAQs (সচরাচর জিজ্ঞাসা)", "সচরাচর জিজ্ঞাসা ও উত্তর"),
    ABOUT("আমাদের সম্পর্কে", "আমাদের সম্পর্কে বিবরণ"),
    CONTACT("যোগাযোগ করুন", "সাপোর্ট ও যোগাযোগ তথ্য")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    session: ResolvedSession,
    committee: Committee?,
    platformSettings: PlatformSettings,
    subscriptionRequests: List<SubscriptionRequest> = emptyList(),
    notificationsEnabled: Boolean,
    onClose: () -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onUpdateProfile: (displayName: String, phone: String, photoData: String?) -> Unit,
    onOpenSubscription: () -> Unit,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit,
    onSavePlatformSettings: ((PlatformSettings) -> Unit)? = null,
    isBusy: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onDeleteAccount: (() -> Unit)? = null
) {
    BackHandler(onBack = onClose)

    val appLang = LocalAppLanguage.current
    val isEn = appLang.isEn
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val canAdminEdit = session.isSuperAdmin && onSavePlatformSettings != null

    var showEditDialog by remember { mutableStateOf(false) }
    var showReferralDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var activeInfoDialog by remember { mutableStateOf<Triple<String, String, EditableProfileSection?>?>(null) }
    var editingSection by remember { mutableStateOf<EditableProfileSection?>(null) }

    val defaultReferralBn = "বাংলাদেশের অন্যান্য মসজিদ ও গোরস্থান কমিটিকে মসজিদ কেয়ারে যুক্ত করতে নিচের রেফারেল কোড শেয়ার করুন:"
    val defaultTermsBn = "• প্রতিটি মসজিদ বা গোরস্থান কমিটি নিজ নিজ আলাদা নিরাপদ ডেটাবেস ব্যবহার করে।\n• কমিটির আয়-ব্যয়, চাঁদা ও সদস্যের তথ্য নির্ভুলভাবে সংরক্ষণের দায়িত্ব কমিটি অ্যাডমিনের।\n• মেয়াদ শেষ হলে পূর্বের তথ্য সুরক্ষিত থাকবে, তবে নতুন এন্ট্রির জন্য সাবস্ক্রিপশন নবায়ন করতে হবে।"
    val defaultPrivacyBn = "• মসজিদ কেয়ারে সকল কমিটির তথ্য এনক্রিপ্টেড এবং Firestore Security Rules দ্বারা সুরক্ষিত।\n• দরিদ্র ও অতি দরিদ্র সদস্যদের ব্যক্তিগত যোগাযোগ তথ্য সাধারণ সদস্যদের থেকে গোপন রাখা হয়।\n• কোনো কমিটির ডেটা তৃতীয় পক্ষের সাথে বিনিময় করা হয় না।"
    val defaultPaymentTermsBn = "• মাসিক বা বার্ষিক সাবস্ক্রিপশন ফি অ্যাডমিনের নির্ধারিত বিকাশ, নগদ বা ব্যাংক অ্যাকাউন্টে পাঠানো যাবে।\n• টাকা পাঠানোর পর TrxID / রেফারেন্স জমা দিলে সুপার অ্যাডমিন যাচাই করে স্বয়ংক্রিয়ভাবে মেয়াদ বাড়িয়ে দেবেন।"
    val defaultFaqsBn = "প্রশ্ন: মাসিক আয়-ব্যয় ও চাঁদার রশিদ কি PDF/Excel করা যাবে?\nউত্তর: হ্যাঁ, আয়-ব্যয় ও চাঁদা ট্যাব থেকে যেকোনো সময় PDF রশিদ এবং Excel রিপোর্ট ডাউনলোড করা যাবে।\n\nপ্রশ্ন: সাবস্ক্রিপশন মেয়াদ শেষ হলে কি তথ্য হারিয়ে যাবে?\nউত্তর: না, সব পুরানো হিসাব সম্পূর্ণ সুরক্ষিত থাকবে; শুধু রি-নিউ করলে আবার নতুন এন্ট্রি করা যাবে।"
    val defaultAboutBn = "মসজিদ কেয়ার (Masjid Care) বাংলাদেশের ৬৪ জেলার মসজিদ ও গোরস্থান কমিটির জন্য তৈরি একটি আধুনিক ডিজিটাল ব্যবস্থাপনা প্ল্যাটফর্ম।\n\nমসজিদ ও গোরস্থানের সদস্য, মাসিক চাঁদা, দান-সদকা এবং আয়-ব্যয়ের স্বচ্ছ হিসাব সংরক্ষণে স্মার্ট সমাধান।"

    val effectiveReferralBn = platformSettings.referralDescription.ifBlank { defaultReferralBn }
    val effectiveTermsBn = platformSettings.termsText.ifBlank { defaultTermsBn }
    val effectivePrivacyBn = platformSettings.privacyPolicyText.ifBlank { defaultPrivacyBn }
    val effectivePaymentTermsBn = platformSettings.paymentTermsText.ifBlank { defaultPaymentTermsBn }
    val effectiveFaqsBn = platformSettings.faqsText.ifBlank { defaultFaqsBn }
    val effectiveAboutBn = platformSettings.aboutUsText.ifBlank { defaultAboutBn }
    val effectiveSupportPhone = platformSettings.supportPhone.ifBlank { "01700000000" }
    val effectiveSupportEmail = platformSettings.supportEmail.ifBlank { com.example.data.SessionRepository.SUPER_ADMIN_EMAIL }

    val decodedAvatar = remember(session.photoUrl) {
        if (session.photoUrl != null && !session.photoUrl.startsWith("http")) {
            ImageUtils.decodeBase64ToImageBitmap(session.photoUrl)
        } else null
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(AppIcons.ArrowBack, contentDescription = if (isEn) "Back" else "পিছনে যান")
                    }
                },
                title = {
                    Text(
                        text = if (isEn) "More & Profile" else "প্রোফাইল ও মেনু",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    // En | বাং Language pill switch matching user's screenshot design
                    LanguagePillToggle(
                        appLanguage = appLang,
                        onSetLanguage = onSetLanguage,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("language_pill_toggle")
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Profile Card Section
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (decodedAvatar != null) {
                                Image(
                                    bitmap = decodedAvatar,
                                    contentDescription = session.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = session.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = session.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusPill(
                                label = session.displayRoleBn,
                                color = IslamicGreenDeep
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = session.phone.ifBlank { committee?.mobile?.ifBlank { session.email } ?: session.email },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (session.email.isNotBlank() && session.phone.isNotBlank()) {
                                Text(
                                    text = session.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                modifier = Modifier
                                    .clickable { showEditDialog = true }
                                    .testTag("edit_profile_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (isEn) "Edit Profile" else "তথ্য সম্পাদনা করুন",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = AppIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            }

            if (committee != null) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        UserSubscriptionSectionCard(
                            committee = committee,
                            platformSettings = platformSettings,
                            requests = subscriptionRequests,
                            onOpenRenewDialog = onOpenSubscription
                        )
                    }
                    HorizontalDivider(thickness = 6.dp, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                }
            }

            // Menu Section Label
            item {
                Text(
                    text = if (isEn) "Menu" else "মেনু",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )
                if (canAdminEdit) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = "অ্যাডমিন এডিট মোড: প্রতিটি মেনু আইটেমের পাশের এডিট (✎) বাটনে চাপ দিয়ে সব তথ্য পরিবর্তন ও সংরক্ষণ করতে পারবেন।",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            }

            item {
                ProfileMenuRow(
                    icon = AppIcons.CardMembership,
                    label = if (committee == null && session.isSuperAdmin) {
                        if (isEn) "Subscriptions & Packages" else "সাবস্ক্রিপশন ও প্যাকেজ নিয়ন্ত্রণ"
                    } else {
                        if (isEn) "Subscription & Renewal" else "সাবস্ক্রিপশন ও রি-নিউ"
                    },
                    subtitle = if (committee != null) {
                        val exp = DhakaTime.formatMillis(committee.subscriptionExpiryMs)
                        if (isEn) "${committee.packageName} • Exp: $exp" else "${committee.packageName} • মেয়াদ: $exp"
                    } else if (session.isSuperAdmin) {
                        if (isEn) "Manage committee plans & requests" else "কমিটি সাবস্ক্রিপশন, পেমেন্ট রিকোয়েস্ট ও প্যাকেজ"
                    } else null,
                    onClick = onOpenSubscription,
                    modifier = Modifier.testTag("profile_menu_subscription")
                )
            }

            item {
                ProfileMenuRow(
                    icon = AppIcons.Share,
                    label = if (isEn) "Referral Program" else "রেফারেল প্রোগ্রাম",
                    subtitle = committee?.committeeCode?.let { if (isEn) "Code: $it" else "কোড: $it" },
                    onClick = { showReferralDialog = true },
                    onEditClick = if (canAdminEdit) { { editingSection = EditableProfileSection.REFERRAL } } else null,
                    modifier = Modifier.testTag("profile_menu_referral")
                )
            }

            // Notifications Toggle Row
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleNotifications(!notificationsEnabled) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = if (isEn) "Notifications" else "বিজ্ঞপ্তি",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = onToggleNotifications,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = IslamicGreenDeep
                            ),
                            modifier = Modifier.testTag("profile_notifications_switch")
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
            }

            item {
                ProfileMenuRow(
                    icon = AppIcons.Checklist,
                    label = if (isEn) "Terms & Conditions" else "শর্তাবলী",
                    onClick = {
                        val body = if (isEn && platformSettings.termsText.isBlank()) {
                            "• Each Mosque or Cemetery committee maintains its own isolated tenant workspace in Masjid Care.\n• Committee Admins are responsible for member directory accuracy and financial transparency.\n• Accounts past expiry enter Read-Only mode until renewed."
                        } else {
                            effectiveTermsBn
                        }
                        activeInfoDialog = Triple(
                            if (isEn) "Terms & Conditions" else "শর্তাবলী",
                            body,
                            EditableProfileSection.TERMS
                        )
                    },
                    onEditClick = if (canAdminEdit) { { editingSection = EditableProfileSection.TERMS } } else null
                )
            }

            item {
                ProfileMenuRow(
                    icon = AppIcons.Shield,
                    label = if (isEn) "Privacy Policy" else "গোপনীয়তা নীতি",
                    onClick = {
                        val body = if (isEn && platformSettings.privacyPolicyText.isBlank()) {
                            "• Masjid Care encrypts cloud communication via Firebase Security Rules.\n• Poor and extremely poor beneficiary contact details are strictly restricted to authorized committee admins.\n• We never sell or share committee member data with external parties."
                        } else {
                            effectivePrivacyBn
                        }
                        activeInfoDialog = Triple(
                            if (isEn) "Privacy Policy" else "গোপনীয়তা নীতি",
                            body,
                            EditableProfileSection.PRIVACY
                        )
                    },
                    onEditClick = if (canAdminEdit) { { editingSection = EditableProfileSection.PRIVACY } } else null
                )
            }

            item {
                ProfileMenuRow(
                    icon = AppIcons.Payments,
                    label = if (isEn) "Payment Terms" else "পরিশোধের শর্ত",
                    onClick = {
                        val body = if (isEn && platformSettings.paymentTermsText.isBlank()) {
                            "• Subscription fees can be paid directly to the Admin's configured bKash, Nagad, or Bank account.\n• Submit your TrxID / Bank Reference after transfer. Once verified by Super Admin, validity extends immediately."
                        } else {
                            effectivePaymentTermsBn
                        }
                        activeInfoDialog = Triple(
                            if (isEn) "Payment Terms" else "পরিশোধের শর্ত",
                            body,
                            EditableProfileSection.PAYMENT_TERMS
                        )
                    },
                    onEditClick = if (canAdminEdit) { { editingSection = EditableProfileSection.PAYMENT_TERMS } } else null
                )
            }

            item {
                ProfileMenuRow(
                    icon = AppIcons.HelpOutline,
                    label = if (isEn) "FAQs" else "FAQs (সচরাচর জিজ্ঞাসা)",
                    onClick = {
                        val body = if (isEn && platformSettings.faqsText.isBlank()) {
                            "Q: Can we export monthly accounts to PDF/Excel?\nA: Yes, from the Accounts & Contributions tabs you can export PDF receipts and Excel reports anytime.\n\nQ: What happens when subscription expires?\nA: Historical data stays readable; renewing restores full entry access immediately."
                        } else {
                            effectiveFaqsBn
                        }
                        activeInfoDialog = Triple(
                            if (isEn) "Frequently Asked Questions" else "সচরাচর জিজ্ঞাসা (FAQs)",
                            body,
                            EditableProfileSection.FAQS
                        )
                    },
                    onEditClick = if (canAdminEdit) { { editingSection = EditableProfileSection.FAQS } } else null
                )
            }

            item {
                ProfileMenuRow(
                    icon = Icons.Default.Info,
                    label = if (isEn) "About Us" else "আমাদের সম্পর্কে",
                    onClick = {
                        val body = if (isEn && platformSettings.aboutUsText.isBlank()) {
                            "Masjid Care is a dedicated multi-tenant management SaaS platform for Mosque & Cemetery committees across all 64 districts of Bangladesh.\n\nSmart transparency for members, monthly fees, donations, expenses, and notices."
                        } else {
                            effectiveAboutBn
                        }
                        activeInfoDialog = Triple(
                            if (isEn) "About Masjid Care" else "আমাদের সম্পর্কে",
                            body,
                            EditableProfileSection.ABOUT
                        )
                    },
                    onEditClick = if (canAdminEdit) { { editingSection = EditableProfileSection.ABOUT } } else null
                )
            }

            item {
                ProfileMenuRow(
                    icon = AppIcons.SupportAgent,
                    label = if (isEn) "Contact Support" else "যোগাযোগ করুন",
                    subtitle = "$effectiveSupportPhone • $effectiveSupportEmail",
                    onClick = {
                        activeInfoDialog = Triple(
                            if (isEn) "Contact Support" else "যোগাযোগ করুন",
                            if (isEn) {
                                "Masjid Care Support Helpline:\nPhone: $effectiveSupportPhone\nEmail: $effectiveSupportEmail\n\nFor subscription verification, technical help, or committee onboarding, contact our helpline directly."
                            } else {
                                "মসজিদ কেয়ার সাপোর্ট ও পরিচালনা:\nমোবাইল: $effectiveSupportPhone\nইমেইল: $effectiveSupportEmail\n\nসাবস্ক্রিপশন অনুমোদন বা কারিগরি সহায়তার জন্য সরাসরি যোগাযোগ করুন।"
                            },
                            EditableProfileSection.CONTACT
                        )
                    },
                    onEditClick = if (canAdminEdit) { { editingSection = EditableProfileSection.CONTACT } } else null
                )
            }

            item {
                ProfileMenuRow(
                    icon = AppIcons.Logout,
                    label = if (isEn) "Log Out" else "লগ আউট",
                    tint = SemanticError,
                    showDivider = onDeleteAccount != null,
                    onClick = {
                        onClose()
                        onSignOut()
                    },
                    modifier = Modifier.testTag("profile_menu_logout")
                )
            }

            if (onDeleteAccount != null) {
                item {
                    ProfileMenuRow(
                        icon = AppIcons.DeleteForever,
                        label = if (isEn) "Delete Account" else "একাউন্ট ডিলিট করুন",
                        subtitle = if (isEn) {
                            "Removes account from Admin list; financial records remain"
                        } else {
                            "এডমিনের আইডি থেকে চলে যাবে, শুধু টাকা-পয়সার হিসাব থাকবে"
                        },
                        tint = SemanticError,
                        showDivider = false,
                        onClick = { showDeleteAccountDialog = true },
                        modifier = Modifier.testTag("profile_menu_delete_account")
                    )
                }
            }
        }
    }

    if (showDeleteAccountDialog && onDeleteAccount != null) {
        AlertDialog(
            onDismissRequest = { if (!isBusy) showDeleteAccountDialog = false },
            title = {
                Text(
                    text = if (isEn) "Delete Account Permanently?" else "একাউন্ট স্থায়ীভাবে ডিলিট করুন",
                    color = SemanticError,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isEn) {
                            "Are you sure you want to delete your account?"
                        } else {
                            "আপনি কি নিশ্চিতভাবে আপনার একাউন্ট ডিলিট করতে চান?"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isEn) {
                            "• Your profile and account will be permanently deleted.\n• Your account will be automatically removed from the Admin's list.\n• All previously recorded financial transactions and fee payment records will remain intact."
                        } else {
                            "• আপনার প্রোফাইল ও একাউন্ট স্থায়ীভাবে ডিলিট হয়ে যাবে।\n• এডমিনের আইডি ও তালিকা থেকেও আপনার নাম/অ্যাকাউন্ট অটোমেটিক চলে যাবে।\n• তবে পূর্বে জমা বা পরিশোধকৃত সকল টাকা-পয়সার হিসাব সম্পূর্ণ সংরক্ষিত থাকবে।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SemanticError,
                        contentColor = Color.White
                    ),
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(if (isEn) "Yes, Delete Account" else "হ্যাঁ, ডিলিট করুন")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = { showDeleteAccountDialog = false },
                    modifier = Modifier.testTag("cancel_delete_account_button")
                ) {
                    Text(if (isEn) "Cancel" else "বাতিল")
                }
            }
        )
    }

    if (showEditDialog) {
        EditUserProfileDialog(
            initialName = session.displayName,
            initialPhone = session.phone,
            initialPhoto = session.photoUrl,
            isEn = isEn,
            onDismiss = { showEditDialog = false },
            onSave = { name, phone, photo ->
                onUpdateProfile(name, phone, photo)
                showEditDialog = false
            }
        )
    }

    if (showReferralDialog) {
        val code = committee?.committeeCode ?: "MASJID-BD"
        AlertDialog(
            onDismissRequest = { showReferralDialog = false },
            title = { Text(if (isEn) "Referral Program" else "রেফারেল প্রোগ্রাম") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (isEn && platformSettings.referralDescription.isBlank()) {
                            "Share your committee referral code with other mosque or cemetery committees in Bangladesh:"
                        } else {
                            effectiveReferralBn
                        }
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = code,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(code))
                    onMessage(if (isEn) "Referral code copied: $code" else "রেফারেল কোড কপি হয়েছে: $code")
                    showReferralDialog = false
                }) {
                    Text(if (isEn) "Copy Code" else "কোড কপি করুন")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canAdminEdit) {
                        TextButton(onClick = {
                            showReferralDialog = false
                            editingSection = EditableProfileSection.REFERRAL
                        }) {
                            Text("সম্পাদনা")
                        }
                    }
                    TextButton(onClick = { showReferralDialog = false }) {
                        Text(if (isEn) "Close" else "বন্ধ করুন")
                    }
                }
            }
        )
    }

    activeInfoDialog?.let { (title, body, section) ->
        AlertDialog(
            onDismissRequest = { activeInfoDialog = null },
            title = { Text(title) },
            text = {
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                if (title.contains("Contact") || title.contains("যোগাযোগ")) {
                    Button(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$effectiveSupportPhone")))
                        }
                        activeInfoDialog = null
                    }) {
                        Text(if (isEn) "Call Now" else "কল করুন")
                    }
                }
                TextButton(onClick = { activeInfoDialog = null }) {
                    Text(if (isEn) "OK" else "ঠিক আছে")
                }
            },
            dismissButton = if (canAdminEdit && section != null) {
                {
                    OutlinedButton(onClick = {
                        activeInfoDialog = null
                        editingSection = section
                    }) {
                        Text("সম্পাদনা করুন")
                    }
                }
            } else null
        )
    }

    editingSection?.let { section ->
        if (onSavePlatformSettings != null) {
            EditPlatformMenuContentDialog(
                section = section,
                initialText = when (section) {
                    EditableProfileSection.REFERRAL -> effectiveReferralBn
                    EditableProfileSection.TERMS -> effectiveTermsBn
                    EditableProfileSection.PRIVACY -> effectivePrivacyBn
                    EditableProfileSection.PAYMENT_TERMS -> effectivePaymentTermsBn
                    EditableProfileSection.FAQS -> effectiveFaqsBn
                    EditableProfileSection.ABOUT -> effectiveAboutBn
                    EditableProfileSection.CONTACT -> ""
                },
                initialPhone = effectiveSupportPhone,
                initialEmail = effectiveSupportEmail,
                onDismiss = { editingSection = null },
                onSave = { newText, newPhone, newEmail ->
                    val updated = when (section) {
                        EditableProfileSection.REFERRAL -> platformSettings.copy(referralDescription = newText)
                        EditableProfileSection.TERMS -> platformSettings.copy(termsText = newText)
                        EditableProfileSection.PRIVACY -> platformSettings.copy(privacyPolicyText = newText)
                        EditableProfileSection.PAYMENT_TERMS -> platformSettings.copy(paymentTermsText = newText)
                        EditableProfileSection.FAQS -> platformSettings.copy(faqsText = newText)
                        EditableProfileSection.ABOUT -> platformSettings.copy(aboutUsText = newText)
                        EditableProfileSection.CONTACT -> platformSettings.copy(
                            supportPhone = newPhone,
                            supportEmail = newEmail
                        )
                    }
                    onSavePlatformSettings(updated)
                    editingSection = null
                }
            )
        }
    }
}

@Composable
fun LanguagePillToggle(
    appLanguage: AppLanguage,
    onSetLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = !appLanguage.isEn
    Surface(
        shape = RoundedCornerShape(50),
        color = IslamicGreenDeep,
        modifier = modifier
            .border(1.dp, IslamicGreenDeep, RoundedCornerShape(50))
            .clickable {
                onSetLanguage(if (isBn) AppLanguage.EN else AppLanguage.BN)
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (!isBn) Color.White else Color.Transparent)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "En",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (!isBn) IslamicGreenDeep else Color.White
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isBn) Color.White else Color.Transparent)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "বাং",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isBn) IslamicGreenDeep else Color.White
                )
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    showDivider: Boolean = true,
    onEditClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = tint,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onEditClick != null) {
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "$label সম্পাদনা",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
private fun EditPlatformMenuContentDialog(
    section: EditableProfileSection,
    initialText: String,
    initialPhone: String,
    initialEmail: String,
    onDismiss: () -> Unit,
    onSave: (text: String, phone: String, email: String) -> Unit
) {
    var contentText by remember(section, initialText) { mutableStateOf(initialText) }
    var supportPhone by remember(section, initialPhone) { mutableStateOf(initialPhone) }
    var supportEmail by remember(section, initialEmail) { mutableStateOf(initialEmail) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${section.titleBn} সম্পাদনা") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (section == EditableProfileSection.CONTACT) {
                    OutlinedTextField(
                        value = supportPhone,
                        onValueChange = { supportPhone = it },
                        label = { Text("সাপোর্ট মোবাইল নম্বর") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_support_phone_input")
                    )
                    OutlinedTextField(
                        value = supportEmail,
                        onValueChange = { supportEmail = it },
                        label = { Text("সাপোর্ট ইমেইল") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_support_email_input")
                    )
                } else {
                    OutlinedTextField(
                        value = contentText,
                        onValueChange = { contentText = it },
                        label = { Text(section.fieldLabelBn) },
                        minLines = 5,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth().testTag("edit_menu_content_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(contentText, supportPhone, supportEmail) },
                modifier = Modifier.testTag("save_menu_content_button")
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}

@Composable
private fun EditUserProfileDialog(
    initialName: String,
    initialPhone: String,
    initialPhoto: String?,
    isEn: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var photoData by remember { mutableStateOf(initialPhoto) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val encoded = ImageUtils.compressUriToBase64(context, uri, maxDim = 260)
            if (encoded != null) photoData = encoded
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEn) "Edit Profile" else "তথ্য সম্পাদনা করুন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val bmp = remember(photoData) {
                        if (photoData != null && !photoData!!.startsWith("http")) ImageUtils.decodeBase64ToImageBitmap(photoData) else null
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(AppIcons.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text(if (isEn) "Change Photo" else "ছবি পরিবর্তন করুন")
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isEn) "Full Name *" else "পূর্ণ নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(if (isEn) "Mobile Number" else "মোবাইল নম্বর") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_profile_phone_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, phone, photoData) },
                modifier = Modifier.testTag("save_profile_button")
            ) {
                Text(if (isEn) "Save" else "সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Cancel" else "বাতিল")
            }
        }
    )
}
