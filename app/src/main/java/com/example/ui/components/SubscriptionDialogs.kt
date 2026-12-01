package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.BillingCycle
import com.example.data.Committee
import com.example.data.CurrencyFmt
import com.example.data.DhakaTime
import com.example.data.PlatformSettings
import com.example.data.RequestApprovalStatus
import com.example.data.SubscriptionPackage
import com.example.data.SubscriptionRequest
import com.example.ui.theme.IslamicGreenDeep
import com.example.ui.theme.MadinahGold
import com.example.ui.theme.SemanticError
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticWarning

@Composable
fun SubscriptionExpiryAlertDialog(
    committee: Committee,
    daysLeft: Long,
    hasPendingRequest: Boolean,
    onDismissOk: () -> Unit,
    onRenewNow: () -> Unit
) {
    val isUrgentOrExpired = daysLeft <= 0L ||
        committee.statusEnum == AccountStatus.EXPIRED ||
        committee.statusEnum == AccountStatus.GRACE
    val accentColor = if (isUrgentOrExpired) SemanticError else SemanticWarning

    val titleText = when {
        daysLeft == 0L -> "আজই সাবস্ক্রিপশনের মেয়াদ শেষ!"
        daysLeft < 0L || committee.statusEnum == AccountStatus.EXPIRED -> "সাবস্ক্রিপশনের মেয়াদ শেষ হয়েছে!"
        else -> "সাবস্ক্রিপশন নবায়নের সতর্কবার্তা"
    }

    val messageText = when {
        daysLeft == 3L ->
            "আপনাকে সাবসক্রাইপশনের মেয়াদ আর তিনদিন বাকি আছে, রি-নিউ করে নিন।"
        daysLeft in 1L..2L ->
            "আপনাকে সাবসক্রাইপশনের মেয়াদ আর $daysLeft দিন বাকি আছে, রি-নিউ করে নিন।"
        daysLeft == 0L ->
            "আজ আপনার সাবসক্রাইপশনের মেয়াদ শেষ হয়েছে! আপনি এখনো সাবস্ক্রিপশন রি-নিউ না করে থাকলে এখনই রি-নিউ করে নিন।"
        else ->
            "আপনার সাবসক্রাইপশনের মেয়াদ শেষ হয়ে গেছে। পুনরায় সকল সুবিধা সচল রাখতে এখনই সাবস্ক্রিপশন রি-নিউ করে নিন।"
    }

    AlertDialog(
        onDismissRequest = onDismissOk,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isUrgentOrExpired) Icons.Default.Warning else AppIcons.NotificationsActive,
                    contentDescription = "সাবস্ক্রিপশন সতর্কবার্তা",
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        title = {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = messageText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = accentColor.copy(alpha = 0.08f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "কমিটি: ${committee.name}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "বর্তমান প্যাকেজ: ${committee.packageName}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "মেয়াদ শেষের তারিখ: ${DhakaTime.formatMillis(committee.subscriptionExpiryMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (hasPendingRequest) {
                    Text(
                        text = "বিঃদ্রঃ আপনার একটি নবায়ন পেমেন্ট রিকোয়েস্ট বর্তমানে অ্যাডমিন যাচাইয়ের অপেক্ষায় রয়েছে।",
                        style = MaterialTheme.typography.labelSmall,
                        color = SemanticInfo
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onRenewNow,
                modifier = Modifier.testTag("expiry_alert_renew_button")
            ) {
                Text("এখনই রি-নিউ করুন")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismissOk,
                modifier = Modifier.testTag("expiry_alert_ok_button")
            ) {
                Text("ওকে")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserSubscriptionRenewalDialog(
    committee: Committee,
    packages: List<SubscriptionPackage>,
    platformSettings: PlatformSettings,
    onDismiss: () -> Unit,
    onSubmitRequest: (
        packageId: String,
        packageName: String,
        billingCycle: BillingCycle,
        amountBdt: Long,
        paymentMethod: String,
        senderAccountOrMobile: String,
        transactionRef: String,
        recipientAccountSummary: String,
        notes: String?
    ) -> Unit
) {
    val effectivePackages = remember(packages) {
        if (packages.isNotEmpty()) packages
        else listOf(
            SubscriptionPackage(
                id = "default_monthly",
                name = "মাসিক স্ট্যান্ডার্ড",
                billingCycle = BillingCycle.MONTHLY.name,
                priceBdt = 500L,
                durationDays = 30L,
                maxMembers = 500L
            ),
            SubscriptionPackage(
                id = "default_annual",
                name = "বার্ষিক প্রিমিয়াম",
                billingCycle = BillingCycle.ANNUAL.name,
                priceBdt = 5000L,
                durationDays = 365L,
                maxMembers = 5000L
            )
        )
    }

    var selectedPkg by remember(effectivePackages) {
        mutableStateOf(
            effectivePackages.firstOrNull { it.id == committee.packageId } ?: effectivePackages.first()
        )
    }
    var paymentMethod by remember(platformSettings) {
        mutableStateOf(
            when {
                platformSettings.hasBkash -> "BKASH"
                platformSettings.hasBank -> "BANK"
                platformSettings.hasNagad -> "NAGAD"
                else -> "BKASH"
            }
        )
    }
    var amountStr by remember(selectedPkg) { mutableStateOf(selectedPkg.priceBdt.toString()) }
    var senderAccount by remember { mutableStateOf("") }
    var trxRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errMsg by remember { mutableStateOf<String?>(null) }
    var copiedLabel by remember { mutableStateOf<String?>(null) }

    val clipboard = LocalClipboardManager.current

    fun recipientSummaryForMethod(method: String): String {
        return when (method) {
            "BKASH" -> if (platformSettings.hasBkash) {
                "বিকাশ: ${platformSettings.bkashNumber} (${platformSettings.bkashAccountType.ifBlank { "পার্সোনাল" }})"
            } else {
                "বিকাশ (সাপোর্ট: ${platformSettings.supportPhone})"
            }
            "NAGAD" -> if (platformSettings.hasNagad) {
                "নগদ: ${platformSettings.nagadNumber}"
            } else {
                "নগদ (সাপোর্ট: ${platformSettings.supportPhone})"
            }
            else -> if (platformSettings.hasBank) {
                "${platformSettings.bankName} - ${platformSettings.bankAccountNumber}"
            } else {
                "ব্যাংক (সাপোর্ট: ${platformSettings.supportPhone})"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.CardMembership, contentDescription = null, tint = IslamicGreenDeep)
                Spacer(modifier = Modifier.width(8.dp))
                Text("সাবস্ক্রিপশন নবায়ন / পেমেন্ট", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("১. প্যাকেজ নির্বাচন করুন:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    effectivePackages.forEach { pkg ->
                        FilterChip(
                            selected = selectedPkg.id == pkg.id,
                            onClick = {
                                selectedPkg = pkg
                                amountStr = pkg.priceBdt.toString()
                            },
                            label = {
                                Text("${pkg.name} • ${CurrencyFmt.formatBdt(pkg.priceBdt)} (${pkg.durationDays} দিন)")
                            }
                        )
                    }
                }

                HorizontalDivider()

                Text("২. অ্যাডমিনের পেমেন্ট অ্যাকাউন্টসমূহ:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MadinahGold.copy(alpha = 0.4f), MaterialTheme.shapes.small)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (platformSettings.hasBkash) {
                            CopyableAccountRow(
                                label = "বিকাশ (${platformSettings.bkashAccountType.ifBlank { "পার্সোনাল" }})",
                                value = platformSettings.bkashNumber,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(platformSettings.bkashNumber))
                                    copiedLabel = "বিকাশ নম্বর কপি হয়েছে"
                                }
                            )
                        }
                        if (platformSettings.hasNagad) {
                            CopyableAccountRow(
                                label = "নগদ",
                                value = platformSettings.nagadNumber,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(platformSettings.nagadNumber))
                                    copiedLabel = "নগদ নম্বর কপি হয়েছে"
                                }
                            )
                        }
                        if (platformSettings.hasBank) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "ব্যাংক: ${platformSettings.bankName} ${if (platformSettings.bankBranch.isNotBlank()) "(${platformSettings.bankBranch})" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (platformSettings.bankAccountTitle.isNotBlank()) {
                                    Text("অ্যাকাউন্ট নাম: ${platformSettings.bankAccountTitle}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (platformSettings.bankAccountNumber.isNotBlank()) {
                                    CopyableAccountRow(
                                        label = "হিসাব নং",
                                        value = platformSettings.bankAccountNumber,
                                        onCopy = {
                                            clipboard.setText(AnnotatedString(platformSettings.bankAccountNumber))
                                            copiedLabel = "ব্যাংক হিসাব নং কপি হয়েছে"
                                        }
                                    )
                                }
                                if (platformSettings.bankRoutingNumber.isNotBlank()) {
                                    Text("রাউটিং নং: ${platformSettings.bankRoutingNumber}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (!platformSettings.hasReceivingAccount) {
                            Text(
                                text = "অ্যাডমিন এখনো বিকাশ/ব্যাংক নম্বর সেট করেননি। সহায়তার জন্য সাপোর্ট নম্বরে যোগাযোগ করুন: ${platformSettings.supportPhone}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SemanticWarning
                            )
                        }
                        if (platformSettings.paymentInstructions.isNotBlank()) {
                            Text(
                                text = platformSettings.paymentInstructions,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (copiedLabel != null) {
                            Text(copiedLabel!!, style = MaterialTheme.typography.labelSmall, color = SemanticSuccess, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider()

                Text("৩. আপনার পেমেন্টের তথ্য জমা দিন:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BKASH" to "বিকাশ", "BANK" to "ব্যাংক", "NAGAD" to "নগদ").forEach { (code, label) ->
                        FilterChip(
                            selected = paymentMethod == code,
                            onClick = { paymentMethod = code },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it.filter { c -> c.isDigit() } },
                    label = { Text("প্রদত্ত টাকার পরিমাণ (৳) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("renew_amount_input")
                )

                OutlinedTextField(
                    value = senderAccount,
                    onValueChange = { senderAccount = it },
                    label = {
                        Text(
                            if (paymentMethod == "BANK") "আপনার ব্যাংক হিসাব নম্বর / প্রেরকের নাম *"
                            else "যে নম্বর থেকে টাকা পাঠিয়েছেন *"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("renew_sender_input")
                )

                OutlinedTextField(
                    value = trxRef,
                    onValueChange = { trxRef = it },
                    label = {
                        Text(
                            if (paymentMethod == "BANK") "ব্যাংক রেফারেন্স / স্লিপ নং *"
                            else "ট্রানজেকশন আইডি (TrxID) *"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("renew_trx_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("মন্তব্য (ঐচ্ছিক)") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (errMsg != null) {
                    Text(errMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toLongOrNull() ?: 0L
                    if (amt <= 0L) {
                        errMsg = "সঠিক টাকার পরিমাণ লিখুন"
                        return@Button
                    }
                    if (senderAccount.trim().length < 3) {
                        errMsg = "প্রেরকের মোবাইল বা ব্যাংক হিসাব নম্বর লিখুন"
                        return@Button
                    }
                    if (trxRef.trim().length < 2) {
                        errMsg = "সঠিক TrxID বা ব্যাংক রেফারেন্স লিখুন"
                        return@Button
                    }
                    onSubmitRequest(
                        selectedPkg.id,
                        selectedPkg.name,
                        selectedPkg.cycleEnum,
                        amt,
                        paymentMethod,
                        senderAccount.trim(),
                        trxRef.trim(),
                        recipientSummaryForMethod(paymentMethod),
                        notes.takeIf { it.isNotBlank() }
                    )
                },
                modifier = Modifier.testTag("submit_renewal_request_button")
            ) {
                Text("পেমেন্ট জমা দিন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
private fun CopyableAccountRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onCopy) {
            Text("কপি")
        }
    }
}

@Composable
fun UserSubscriptionSectionCard(
    committee: Committee,
    platformSettings: PlatformSettings,
    requests: List<SubscriptionRequest>,
    onOpenRenewDialog: () -> Unit
) {
    val daysLeft = remember(committee.subscriptionExpiryMs) {
        DhakaTime.daysUntilExpiry(committee.subscriptionExpiryMs)
    }
    val statusColor = when {
        daysLeft <= 0L || committee.statusEnum == AccountStatus.EXPIRED -> SemanticError
        daysLeft <= 3L || committee.statusEnum == AccountStatus.GRACE -> SemanticWarning
        else -> SemanticSuccess
    }
    val remainingText = when {
        committee.subscriptionExpiryMs <= 0L -> "মেয়াদ নির্ধারিত নয়"
        daysLeft > 0L -> "আরও $daysLeft দিন বাকি"
        daysLeft == 0L -> "আজই মেয়াদ শেষ!"
        else -> "${-daysLeft} দিন আগে মেয়াদ শেষ হয়েছে"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(AppIcons.CardMembership, contentDescription = null, tint = IslamicGreenDeep)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("আমার সাবস্ক্রিপশন ও রি-নিউ", style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(label = committee.statusEnum.bnLabel, color = statusColor)
            }

            Text("বর্তমান প্যাকেজ: ${committee.packageName} (${committee.cycleEnum.bnLabel})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("মেয়াদ: ${DhakaTime.formatMillis(committee.subscriptionExpiryMs)}", style = MaterialTheme.typography.bodySmall)
                StatusPill(label = remainingText, color = statusColor)
            }

            if (platformSettings.hasReceivingAccount) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("পেমেন্ট পাঠানোর ঠিকানা (অ্যাডমিন):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        if (platformSettings.hasBkash) {
                            Text("• বিকাশ (${platformSettings.bkashAccountType.ifBlank { "পার্সোনাল" }}): ${platformSettings.bkashNumber}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (platformSettings.hasNagad) {
                            Text("• নগদ: ${platformSettings.nagadNumber}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (platformSettings.hasBank) {
                            Text("• ব্যাংক: ${platformSettings.bankName} — হিসাব: ${platformSettings.bankAccountNumber}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Button(
                onClick = onOpenRenewDialog,
                modifier = Modifier.fillMaxWidth().testTag("open_subscription_renew_button")
            ) {
                Icon(AppIcons.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("বিকাশ / ব্যাংকে রি-নিউ পেমেন্ট করুন")
            }

            if (requests.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                Text("জমাকৃত পেমেন্ট রিকোয়েস্ট (${requests.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                requests.take(4).forEach { req ->
                    val reqColor = when (req.approvalEnum) {
                        RequestApprovalStatus.APPROVED -> SemanticSuccess
                        RequestApprovalStatus.REJECTED -> SemanticError
                        RequestApprovalStatus.PENDING -> SemanticWarning
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${req.packageName} • ${CurrencyFmt.formatBdt(req.amountBdt)} (${req.methodLabelBn})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "TrxID/রেফ: ${req.transactionRef} • প্রেরক: ${req.senderAccountOrMobile}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (req.approvalEnum == RequestApprovalStatus.REJECTED && !req.rejectionReason.isNullOrBlank()) {
                                    Text("কারণ: ${req.rejectionReason}", style = MaterialTheme.typography.labelSmall, color = SemanticError)
                                }
                            }
                            StatusPill(label = req.approvalEnum.bnLabel, color = reqColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RejectSubscriptionRequestDialog(
    request: SubscriptionRequest,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("পেমেন্ট রিকোয়েস্ট বাতিল") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${request.committeeName} (${CurrencyFmt.formatBdt(request.amountBdt)}, Ref: ${request.transactionRef})")
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("বাতিলের কারণ লিখুন *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmReject(reason) }) {
                Text("বাতিল নিশ্চিত করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("ফিরে যান") }
        }
    )
}
