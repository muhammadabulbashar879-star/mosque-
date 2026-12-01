package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BangladeshRegions
import com.example.data.BillingLedgerKeys
import com.example.data.Committee
import com.example.data.CommitteeInviteRole
import com.example.data.ContributionStatus
import com.example.data.CurrencyFmt
import com.example.data.DhakaTime
import com.example.data.LocalAppLanguage
import com.example.data.Member
import com.example.data.MemberCategory
import com.example.data.MemberContact
import com.example.data.MemberStatus
import com.example.data.MonthPaymentRequest
import com.example.data.MonthlyContribution
import com.example.data.NoticeType
import com.example.data.PaymentChannel
import com.example.data.PaymentMethod
import com.example.data.ReceiptPreviewBundle
import com.example.data.TransactionType
import com.example.ui.theme.MadinahGold
import com.example.ui.theme.SemanticError
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticWarning
import com.example.util.ImageUtils
import com.example.viewmodel.MemberOutstandingSummary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditMemberDialog(
    existingMember: Member?,
    existingContact: MemberContact?,
    existingPreviousDueBdt: Long = 0L,
    alreadyPaidPreviousDueBdt: Long = 0L,
    existingPastDueContribs: List<MonthlyContribution> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val context = LocalContext.current
    val isEn = LocalAppLanguage.current.isEn
    val currentMonth = remember { DhakaTime.currentMonthKey() }
    val currentYear = remember { DhakaTime.currentYear() }

    val existingPastMap = remember(existingPastDueContribs) {
        existingPastDueContribs.associateBy { it.monthKey }
    }
    val initialPastDueKeys = remember(existingPastDueContribs) {
        existingPastDueContribs.map { it.monthKey }.toSet()
    }
    val initialTotalDue = remember(existingPreviousDueBdt, existingPastDueContribs) {
        val pastSum = existingPastDueContribs.sumOf { it.dueAmountBdt }
        if (pastSum > 0L) pastSum else existingPreviousDueBdt
    }
    val effectiveAlreadyPaid = remember(alreadyPaidPreviousDueBdt, existingPastDueContribs) {
        if (existingPastDueContribs.isNotEmpty()) existingPastDueContribs.sumOf { it.paidAmountBdt }
        else alreadyPaidPreviousDueBdt
    }

    var fullName by remember { mutableStateOf(existingMember?.fullName ?: "") }
    var fatherName by remember { mutableStateOf(existingMember?.fatherName ?: "") }
    var category by remember { mutableStateOf(existingMember?.categoryEnum ?: MemberCategory.GENERAL) }
    var monthlyFee by remember { mutableStateOf((existingMember?.monthlyContribution ?: 200L).toString()) }
    var selectedDueMonthKeys by remember { mutableStateOf(initialPastDueKeys) }
    var selectedDueYear by remember {
        mutableStateOf(
            if (currentMonth.endsWith("-01")) currentYear - 1 else currentYear
        )
    }
    var previousDue by remember { mutableStateOf(if (initialTotalDue > 0L) initialTotalDue.toString() else "") }
    var joiningDate by remember { mutableStateOf(existingMember?.joiningDateStr ?: DhakaTime.todayDateStr()) }
    var status by remember { mutableStateOf(existingMember?.statusEnum ?: MemberStatus.ACTIVE) }
    var approvedSupport by remember { mutableStateOf(existingMember?.approvedForSupport ?: false) }
    var photoData by remember { mutableStateOf(existingMember?.photoData) }
    var mobile by remember { mutableStateOf(existingContact?.mobile ?: "") }
    val preservedWhatsapp = existingContact?.whatsapp ?: ""
    val preservedEmail = existingContact?.email ?: existingMember?.linkedEmail ?: ""
    val preservedAddress = existingContact?.address ?: ""
    val preservedNotes = existingContact?.notes?.takeIf { it.isNotBlank() }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val dueYearOptions = remember(currentMonth) {
        listOf(currentYear - 1, currentYear).filter { yr ->
            DhakaTime.monthsOfYear(yr).any { it < currentMonth }
        }
    }
    val pastMonthsForSelectedYear = remember(selectedDueYear, currentMonth) {
        DhakaTime.monthsOfYear(selectedDueYear).filter { it < currentMonth }
    }
    val quickPastMonths = remember(currentMonth) {
        DhakaTime.pastMonthKeys(12, currentMonth)
    }

    fun syncDueAmountFromSelectedMonths(keys: Set<String>) {
        val fee = monthlyFee.toLongOrNull() ?: 0L
        if (keys.isEmpty()) {
            previousDue = if (existingPreviousDueBdt > 0L) existingPreviousDueBdt.toString() else ""
        } else {
            val total = keys.sumOf { mKey ->
                existingPastMap[mKey]?.dueAmountBdt ?: fee
            }
            if (total > 0L) previousDue = total.toString()
        }
    }

    val parsedPreviousDue = previousDue.toLongOrNull() ?: 0L
    val previousDueRemaining = (parsedPreviousDue - effectiveAlreadyPaid).coerceAtLeast(0L)

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val encoded = ImageUtils.compressUriToBase64(context, uri)
            if (encoded != null) photoData = encoded
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existingMember == null) {
                    if (isEn) "Add New Member" else "নতুন সদস্য যোগ করুন"
                } else {
                    if (isEn) "Edit Member" else "সদস্যের তথ্য সম্পাদনা"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val bmp = remember(photoData) { ImageUtils.decodeBase64ToImageBitmap(photoData) }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(bmp, contentDescription = "প্রোফাইল ছবি", contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp))
                        } else {
                            Icon(AppIcons.CameraAlt, contentDescription = "ছবি", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text(if (isEn) "Choose Photo" else "ছবি নির্বাচন করুন")
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(if (isEn) "Full Name *" else "পূর্ণ নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                )

                OutlinedTextField(
                    value = fatherName,
                    onValueChange = { fatherName = it },
                    label = { Text(if (isEn) "Father's Name" else "বাবার নাম / পিতার নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_father_name_input")
                )

                Text(if (isEn) "Member Category:" else "সদস্যের ধরন:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemberCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                if (cat == MemberCategory.POOR || cat == MemberCategory.EXTREMELY_POOR) {
                                    monthlyFee = "0"
                                    approvedSupport = true
                                }
                            },
                            label = { Text(cat.bnLabel) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthlyFee,
                        onValueChange = { nextFee ->
                            monthlyFee = nextFee.filter { ch -> ch.isDigit() }
                            if (selectedDueMonthKeys.isNotEmpty()) {
                                val parsedFee = monthlyFee.toLongOrNull() ?: 0L
                                val total = selectedDueMonthKeys.sumOf { existingPastMap[it]?.dueAmountBdt ?: parsedFee }
                                if (total > 0L) previousDue = total.toString()
                            }
                        },
                        label = { Text(if (isEn) "Monthly Fee (৳)" else "মাসিক চাঁদা (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = joiningDate,
                        onValueChange = { joiningDate = it },
                        label = { Text(if (isEn) "Joining (DD-MM-YYYY)" else "যোগদান (DD-MM-YYYY)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Professional Previous / Opening Due Bill Box with Multi-Month Name Selector Above Amount
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (previousDueRemaining > 0L) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.outlineVariant,
                            shape = MaterialTheme.shapes.medium
                        )
                        .background(
                            color = if (previousDueRemaining > 0L) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                            shape = MaterialTheme.shapes.medium
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEn) "Previous Due Bill (Optional)" else "পূর্বের বকেয়া বিল (যদি থাকে)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (previousDueRemaining > 0L) {
                            StatusPill(
                                label = if (isEn) "Due Marked: ${CurrencyFmt.formatBdt(previousDueRemaining)}"
                                else "বকেয়া মার্ক: ${CurrencyFmt.formatBdt(previousDueRemaining)}",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Text(
                        text = if (isEn) {
                            "Select Past Due Months (Multi-Select):"
                        } else {
                            "বকেয়া মাসের নাম নির্বাচন করুন (একসাথে একাধিক মাস):"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(dueYearOptions, key = { it }) { yr ->
                            FilterChip(
                                selected = selectedDueYear == yr,
                                onClick = { selectedDueYear = yr },
                                label = { Text("$yr") }
                            )
                        }
                        items(listOf(2, 3, 4, 5), key = { "last_$it" }) { cnt ->
                            val targetSet = quickPastMonths.takeLast(cnt).toSet()
                            FilterChip(
                                selected = targetSet.isNotEmpty() && selectedDueMonthKeys == targetSet,
                                onClick = {
                                    selectedDueMonthKeys = targetSet
                                    syncDueAmountFromSelectedMonths(targetSet)
                                },
                                label = { Text("গত $cnt মাস") }
                            )
                        }
                        if (selectedDueMonthKeys.isNotEmpty()) {
                            item(key = "clear_due_months") {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        selectedDueMonthKeys = emptySet()
                                        syncDueAmountFromSelectedMonths(emptySet())
                                    },
                                    label = { Text("বাদ দিন") }
                                )
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(pastMonthsForSelectedYear, key = { it }) { mKey ->
                            val isChecked = mKey in selectedDueMonthKeys
                            val mLabel = if (isEn) DhakaTime.monthLabelEn(mKey) else DhakaTime.monthLabelBn(mKey)
                            FilterChip(
                                selected = isChecked,
                                onClick = {
                                    val nextSet = if (isChecked) selectedDueMonthKeys - mKey else selectedDueMonthKeys + mKey
                                    selectedDueMonthKeys = nextSet
                                    syncDueAmountFromSelectedMonths(nextSet)
                                },
                                label = { Text(if (isChecked) "✓ $mLabel" else mLabel) }
                            )
                        }
                    }

                    if (selectedDueMonthKeys.isNotEmpty()) {
                        val pickedLabels = selectedDueMonthKeys.sorted().joinToString(", ") { DhakaTime.monthLabelBn(it) }
                        Text(
                            text = "নির্বাচিত বকেয়া মাস (${selectedDueMonthKeys.size}টি): $pickedLabels",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    OutlinedTextField(
                        value = previousDue,
                        onValueChange = { previousDue = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (isEn) "Previous Due Amount (৳)" else "পূর্বের বকেয়া পরিমাণ (৳)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("member_previous_due_input")
                    )
                    Text(
                        text = if (effectiveAlreadyPaid > 0L) {
                            if (isEn) "Already paid toward past due: ${CurrencyFmt.formatBdt(effectiveAlreadyPaid)}"
                            else "ইতিমধ্যে পরিশোধিত: ${CurrencyFmt.formatBdt(effectiveAlreadyPaid)} • অবশিষ্ট বকেয়া: ${CurrencyFmt.formatBdt(previousDueRemaining)}"
                        } else {
                            if (isEn) "Selected due months will show on member card & dashboard automatically."
                            else "নির্বাচিত বকেয়া মাসগুলো সদস্য তালিকা ও ড্যাশবোর্ডে স্পষ্টভাবে যুক্ত হবে।"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text(if (isEn) "Mobile Number" else "মোবাইল নম্বর") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (category == MemberCategory.POOR || category == MemberCategory.EXTREMELY_POOR) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (isEn) "Show in approved support list" else "অনুমোদিত সহায়তা তালিকায় প্রদর্শন", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = approvedSupport, onCheckedChange = { approvedSupport = it })
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fullName.isBlank()) {
                        errorMsg = if (isEn) "Please enter member name" else "অনুগ্রহ করে সদস্যের নাম লিখুন"
                        return@Button
                    }
                    val cleanPrevDue = (previousDue.toLongOrNull() ?: 0L).coerceAtLeast(effectiveAlreadyPaid)
                    onSave(
                        fullName,
                        fatherName,
                        category,
                        monthlyFee.toLongOrNull() ?: 0L,
                        cleanPrevDue,
                        selectedDueMonthKeys.sorted(),
                        joiningDate,
                        status,
                        approvedSupport,
                        photoData,
                        mobile,
                        preservedWhatsapp,
                        preservedEmail,
                        preservedAddress,
                        preservedNotes
                    )
                },
                modifier = Modifier.testTag("save_member_button")
            ) {
                Text(if (isEn) "Save" else "সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isEn) "Cancel" else "বাতিল") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTransactionDialog(
    initialType: TransactionType,
    onDismiss: () -> Unit,
    onSave: (
        type: TransactionType,
        category: String,
        title: String,
        amount: Long,
        channel: PaymentChannel,
        dateStr: String,
        donorOrPayee: String,
        receiptNo: String,
        notes: String?
    ) -> Unit
) {
    val isEn = LocalAppLanguage.current.isEn
    var type by remember { mutableStateOf(initialType) }
    val presets = if (type == TransactionType.EXPENSE) {
        BangladeshRegions.expenseCategories(isEn)
    } else {
        BangladeshRegions.incomeCategories(isEn)
    }
    var category by remember(type, isEn) { mutableStateOf(presets.first()) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(PaymentChannel.CASH) }
    var dateStr by remember { mutableStateOf(DhakaTime.todayDateStr()) }
    var donorOrPayee by remember { mutableStateOf("") }
    var receiptNo by remember { mutableStateOf("TX-${(1000..9999).random()}") }
    var notes by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEn) "New Income / Expense / Donation" else "নতুন আয় / ব্যয় / দান এন্ট্রি") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.bnLabel) })
                    }
                }
                Text(if (isEn) "Select Category:" else "খাত নির্বাচন করুন:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("বিবরণ / শিরোনাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_title_input")
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text("পরিমাণ (৳) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                )
                Text("পেমেন্ট মাধ্যম:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentChannel.entries.forEach { ch ->
                        FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.bnLabel) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateStr,
                        onValueChange = { dateStr = it },
                        label = { Text("তারিখ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = receiptNo,
                        onValueChange = { receiptNo = it },
                        label = { Text("রশিদ/ভাউচার নং") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = donorOrPayee,
                    onValueChange = { donorOrPayee = it },
                    label = { Text(if (type == TransactionType.EXPENSE) "প্রাপকের নাম" else "দাতার নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("মন্তব্য (ঐচ্ছিক)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toLongOrNull() ?: 0L
                    if (title.isBlank() || amt <= 0L) {
                        err = "বিবরণ এবং সঠিক টাকার পরিমাণ লিখুন"
                        return@Button
                    }
                    onSave(type, category, title, amt, channel, dateStr, donorOrPayee, receiptNo, notes.takeIf { it.isNotBlank() })
                },
                modifier = Modifier.testTag("save_tx_button")
            ) { Text("সংরক্ষণ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectContributionDialog(
    member: Member,
    monthKey: String,
    existing: MonthlyContribution?,
    memberContributions: List<MonthlyContribution> = emptyList(),
    outstandingSummary: MemberOutstandingSummary? = null,
    requiresAdminApproval: Boolean = false,
    onDismiss: () -> Unit,
    onCollect: (selectedMonthKey: String, existingDoc: MonthlyContribution?, amountBdt: Long, method: PaymentMethod) -> Unit,
    onCollectMultiMonth: (requests: List<MonthPaymentRequest>, method: PaymentMethod) -> Unit = { _, _ -> }
) {
    val isEn = LocalAppLanguage.current.isEn
    val currentMonth = remember { DhakaTime.currentMonthKey() }
    val currentYear = remember { DhakaTime.currentYear() }

    val contribByMonth = remember(memberContributions, existing) {
        val map = memberContributions.associateBy { it.monthKey }.toMutableMap()
        if (existing != null) map[existing.monthKey] = existing
        map
    }

    fun remainingFor(mKey: String): Long {
        val doc = contribByMonth[mKey]
        if (doc != null) return doc.outstandingBdt.coerceAtLeast(0L)
        if (mKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) return 0L
        return member.monthlyContribution.coerceAtLeast(0L)
    }

    val dueMonthKeys = remember(contribByMonth, member.monthlyContribution, currentMonth) {
        val keys = linkedSetOf<String>()
        contribByMonth.values
            .filter {
                it.outstandingBdt > 0L &&
                    (it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY || !DhakaTime.isFutureMonth(it.monthKey, currentMonth))
            }
            .sortedBy { it.monthKey }
            .forEach { keys.add(it.monthKey) }
        if (remainingFor(currentMonth) > 0L) {
            keys.add(currentMonth)
        }
        keys.sorted()
    }

    val availableFutureMonths = remember(contribByMonth, member.monthlyContribution, currentMonth) {
        DhakaTime.nextFutureMonthKeys(36, currentMonth).filter { remainingFor(it) > 0L }
    }

    var selectedMonthKeys by remember(monthKey, member.id) {
        mutableStateOf(emptySet<String>())
    }
    var selectedYear by remember(monthKey, member.id) {
        mutableStateOf(DhakaTime.yearFromMonthKey(monthKey) ?: currentYear)
    }

    val payableSelected = remember(selectedMonthKeys, contribByMonth, member.monthlyContribution) {
        selectedMonthKeys.filter { remainingFor(it) > 0L }.sorted()
    }
    val yearOptions = remember(contribByMonth.keys, payableSelected) {
        DhakaTime.yearOptions(contribByMonth.keys + payableSelected, currentMonth)
    }

    val isMultiMonth = payableSelected.size > 1
    val singleMonthKey = payableSelected.firstOrNull()
    val singleExisting = singleMonthKey?.let { contribByMonth[it] }
    val singleDue = when (singleMonthKey) {
        null -> 0L
        BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY -> singleExisting?.dueAmountBdt ?: 0L
        else -> singleExisting?.dueAmountBdt ?: member.monthlyContribution
    }
    val singleAlreadyPaid = singleExisting?.paidAmountBdt ?: 0L
    val singleRemaining = singleMonthKey?.let { remainingFor(it) } ?: 0L

    var payAmount by remember(singleMonthKey, singleRemaining) {
        mutableStateOf(if (singleRemaining > 0L) singleRemaining.toString() else "")
    }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var err by remember { mutableStateOf<String?>(null) }

    val selectedDueKeys = remember(payableSelected, dueMonthKeys) {
        payableSelected.filter { it in dueMonthKeys }
    }
    val unselectedDueKeys = remember(dueMonthKeys, payableSelected) {
        dueMonthKeys.filterNot { it in payableSelected }
    }
    val selectedAdvanceKeys = remember(payableSelected, currentMonth) {
        payableSelected.filter { DhakaTime.isFutureMonth(it, currentMonth) }
    }
    val totalMultiAmount = remember(payableSelected, contribByMonth, member.monthlyContribution) {
        payableSelected.sumOf { remainingFor(it) }
    }

    val isPrevDueFocused = singleMonthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY
    val isPastDueFocused = singleMonthKey != null && DhakaTime.isPastMonth(singleMonthKey, currentMonth)
    val isAdvanceFocused = singleMonthKey != null && DhakaTime.isFutureMonth(singleMonthKey, currentMonth)
    val activeMonthTag = when {
        isPrevDueFocused -> if (isEn) "Opening Due" else "পূর্বের বকেয়া বিল"
        isPastDueFocused -> if (isEn) "Past Due" else "পূর্বের বকেয়া"
        isAdvanceFocused -> if (isEn) "Advance Month" else "অগ্রিম চাঁদা"
        else -> if (isEn) "Current Month" else "চলতি মাস"
    }
    val activeMonthTagColor = when {
        isPrevDueFocused || isPastDueFocused -> SemanticWarning
        isAdvanceFocused -> SemanticInfo
        else -> SemanticSuccess
    }

    val pastDueText = remember(outstandingSummary, contribByMonth, member) {
        if (outstandingSummary != null) {
            val combined = outstandingSummary.pastDueItems + listOfNotNull(outstandingSummary.currentMonthDueItem)
            if (combined.isEmpty()) null
            else combined.joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
        } else {
            val dueList = contribByMonth.values
                .filter { it.outstandingBdt > 0L && (it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY || !DhakaTime.isFutureMonth(it.monthKey, currentMonth)) }
                .sortedBy { it.monthKey }
            if (dueList.isEmpty()) null
            else dueList.joinToString(", ") { "${DhakaTime.monthLabelBn(it.monthKey)} (${CurrencyFmt.formatBdt(it.outstandingBdt)})" }
        }
    }

    val advancePaidText = remember(outstandingSummary, contribByMonth) {
        if (outstandingSummary != null) {
            if (outstandingSummary.advancePaidItems.isEmpty()) null
            else outstandingSummary.advancePaidItems.joinToString(", ") { "${it.first} (${CurrencyFmt.formatBdt(it.second)})" }
        } else {
            val adv = contribByMonth.values
                .filter { DhakaTime.isFutureMonth(it.monthKey, currentMonth) && it.paidAmountBdt > 0L }
                .sortedBy { it.monthKey }
            if (adv.isEmpty()) null
            else adv.joinToString(", ") { "${DhakaTime.monthLabelBn(it.monthKey)} (${CurrencyFmt.formatBdt(it.paidAmountBdt)})" }
        }
    }

    val paidMonthsText = remember(outstandingSummary, contribByMonth) {
        if (outstandingSummary != null) {
            if (outstandingSummary.paidMonthItems.isEmpty()) null
            else outstandingSummary.paidMonthItems.joinToString(", ") { it.first }
        } else {
            val paidList = contribByMonth.values
                .filter { !DhakaTime.isFutureMonth(it.monthKey, currentMonth) && it.paidAmountBdt > 0L }
                .sortedBy { it.monthKey }
            if (paidList.isEmpty()) null
            else paidList.joinToString(", ") { DhakaTime.monthLabelBn(it.monthKey) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    if (isEn) "Collect Fee — ${member.fullName}" else "চাঁদা আদায় — ${member.fullName}",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    "${member.memberCode} • মাসিক নির্ধারিত: ${CurrencyFmt.formatBdt(member.monthlyContribution)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (requiresAdminApproval) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SemanticWarning.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isEn) {
                                "Collector Mode: Submitting fees sends an approval request to the Main Committee Admin's Home Page."
                            } else {
                                "কালেকশনম্যান মোড: সাবমিট করলে এটি মেইন কমিটি ইউজারের হোম পেইজে অনুমোদনের জন্য যাবে। অ্যাডমিন অনুমোদন করলেই রশিদ চূড়ান্ত হবে।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SemanticWarning,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // 1. Complete Month-Wise Snapshot
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            if (isEn) "Member Month-Wise Fee Summary" else "সদস্যের মাসভিত্তিক বকেয়া ও অগ্রিম",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (pastDueText != null) {
                                "কোন কোন মাসে বকেয়া বাকি: $pastDueText"
                            } else {
                                "বকেয়া: কোনো বকেয়া বাকি নেই"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pastDueText != null) SemanticError else SemanticSuccess,
                            fontWeight = if (pastDueText != null) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            text = if (advancePaidText != null) {
                                "অগ্রিম পরিশোধিত মাস: $advancePaidText"
                            } else {
                                "অগ্রিম চাঁদা: নেওয়া হয়নি"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (advancePaidText != null) SemanticInfo else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (advancePaidText != null) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (paidMonthsText != null) {
                            Text(
                                text = "পরিশোধিত মাস: $paidMonthsText",
                                style = MaterialTheme.typography.labelSmall,
                                color = SemanticSuccess
                            )
                        }
                    }
                }

                // 2. Clean Year & Multi-Select Month Picker (Month + Year only, no চলতি/নতুন clutter)
                Text(
                    if (isEn) "Select Months (Tap multiple months together):" else "মাস নির্বাচন করুন (একসাথে একাধিক মাস বেছে নিন):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val prevDoc = contribByMonth[BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY]
                    if (prevDoc != null && prevDoc.outstandingBdt > 0L) {
                        item(key = BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) {
                            val pKey = BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY
                            val isPrevSelected = prevDoc.outstandingBdt > 0L && (pKey in selectedMonthKeys)
                            FilterChip(
                                selected = isPrevSelected,
                                onClick = {
                                    selectedMonthKeys = if (isPrevSelected) selectedMonthKeys - pKey else selectedMonthKeys + pKey
                                    err = null
                                },
                                label = {
                                    Text("${if (isPrevSelected) "✓ " else ""}পূর্বের বকেয়া (${CurrencyFmt.formatBdt(prevDoc.outstandingBdt)})")
                                }
                            )
                        }
                    }
                    items(yearOptions, key = { it }) { yr ->
                        FilterChip(
                            selected = selectedYear == yr,
                            onClick = {
                                selectedYear = yr
                                err = null
                            },
                            label = { Text("$yr") }
                        )
                    }
                }

                val monthsForYear = remember(selectedYear) { DhakaTime.monthsOfYear(selectedYear) }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    monthsForYear.forEach { mKey ->
                        val rem = remainingFor(mKey)
                        val isSelected = rem > 0L && (mKey in selectedMonthKeys)
                        val mLabel = if (isEn) DhakaTime.monthLabelEn(mKey) else DhakaTime.monthLabelBn(mKey)
                        FilterChip(
                            selected = isSelected,
                            enabled = rem > 0L,
                            onClick = {
                                selectedMonthKeys = if (isSelected) selectedMonthKeys - mKey else selectedMonthKeys + mKey
                                err = null
                            },
                            label = {
                                Text(
                                    when {
                                        rem <= 0L -> "$mLabel ✓"
                                        isSelected -> "✓ $mLabel"
                                        else -> mLabel
                                    }
                                )
                            }
                        )
                    }
                }

                // 3. Compact 1-row quick multi-month selection bar
                if (dueMonthKeys.size > 1 || (member.monthlyContribution > 0L && availableFutureMonths.isNotEmpty())) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (dueMonthKeys.size > 1) {
                            val allDuesSelected = dueMonthKeys.all { it in selectedMonthKeys }
                            item(key = "quick_all_dues") {
                                FilterChip(
                                    selected = allDuesSelected,
                                    onClick = {
                                        selectedMonthKeys = if (allDuesSelected) {
                                            selectedMonthKeys - dueMonthKeys.toSet()
                                        } else {
                                            selectedMonthKeys + dueMonthKeys.toSet()
                                        }
                                        err = null
                                    },
                                    label = { Text("সব বকেয়া (${dueMonthKeys.size})") }
                                )
                            }
                        }
                        if (member.monthlyContribution > 0L && availableFutureMonths.isNotEmpty()) {
                            items(listOf(2, 3, 4, 5, 6), key = { "adv_$it" }) { count ->
                                val targetAdv = availableFutureMonths.take(count)
                                val isMatch = selectedAdvanceKeys.size == targetAdv.size &&
                                    targetAdv.isNotEmpty() &&
                                    targetAdv.all { it in selectedMonthKeys }
                                FilterChip(
                                    selected = isMatch,
                                    onClick = {
                                        val keepDues = selectedMonthKeys.filterNot { DhakaTime.isFutureMonth(it, currentMonth) }.toSet()
                                        selectedMonthKeys = keepDues + targetAdv.toSet()
                                        targetAdv.lastOrNull()?.let { lastKey ->
                                            DhakaTime.yearFromMonthKey(lastKey)?.let { selectedYear = it }
                                        }
                                        err = null
                                    },
                                    label = { Text("+$count মাস অগ্রিম") }
                                )
                            }
                        }
                        if (payableSelected.isNotEmpty()) {
                            item(key = "quick_clear_all") {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        selectedMonthKeys = emptySet()
                                        err = null
                                    },
                                    label = { Text("সব বাদ দিন") }
                                )
                            }
                        }
                    }
                }

                if (selectedDueKeys.isNotEmpty() && unselectedDueKeys.isNotEmpty()) {
                    val remainText = unselectedDueKeys.joinToString(", ") {
                        "${DhakaTime.monthLabelBn(it)} (${CurrencyFmt.formatBdt(remainingFor(it))})"
                    }
                    Text(
                        text = "পরিশোধের পর বকেয়া থাকবে: $remainText",
                        style = MaterialTheme.typography.labelSmall,
                        color = SemanticWarning
                    )
                }

                HorizontalDivider()

                // 5. Payment Summary & Input (Multi-Month vs Single Month vs Already Paid)
                if (payableSelected.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isEn) {
                                "Select one or more due, current, or advance months above to collect fees."
                            } else {
                                "আদায়ের জন্য উপর থেকে যেকোনো বকেয়া, চলতি বা অগ্রিম মাস নির্বাচন করুন।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else if (isMultiMonth) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SemanticInfo.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "নির্বাচিত ${payableSelected.size} মাসের তালিকা",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(
                                    label = CurrencyFmt.formatBdt(totalMultiAmount),
                                    color = SemanticSuccess
                                )
                            }
                            payableSelected.forEach { mKey ->
                                val tag = when {
                                    mKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY -> "পূর্বের বকেয়া"
                                    DhakaTime.isPastMonth(mKey, currentMonth) -> "বকেয়া"
                                    DhakaTime.isFutureMonth(mKey, currentMonth) -> "অগ্রিম"
                                    else -> "চলতি"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "• ${DhakaTime.monthLabelBn(mKey)} ($tag)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        CurrencyFmt.formatBdt(remainingFor(mKey)),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "মোট আদায়যোগ্য (${payableSelected.size} মাস):",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    CurrencyFmt.formatBdt(totalMultiAmount),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = SemanticSuccess
                                )
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BKASH, PaymentMethod.NAGAD, PaymentMethod.BANK).forEach { pm ->
                            FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm.bnLabel) })
                        }
                    }
                } else if (singleMonthKey != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEn) DhakaTime.monthLabelEn(singleMonthKey) else DhakaTime.monthLabelBn(singleMonthKey),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(label = activeMonthTag, color = activeMonthTagColor)
                    }

                    Text(
                        "নির্ধারিত চাঁদা: ${CurrencyFmt.formatBdt(singleDue)} | পূর্বে পরিশোধ: ${CurrencyFmt.formatBdt(singleAlreadyPaid)} | বাকি: ${CurrencyFmt.formatBdt(singleRemaining)}",
                        style = MaterialTheme.typography.bodySmall
                    )

                    OutlinedTextField(
                        value = payAmount,
                        onValueChange = { payAmount = it.filter { c -> c.isDigit() } },
                        label = {
                            Text(
                                if (isAdvanceFocused) "অগ্রিম জমা পরিমাণ (৳) [আংশিক বা পূর্ণ]"
                                else "জমা পরিমাণ (৳) [আংশিক বা পূর্ণ]"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("collect_amount_input")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BKASH, PaymentMethod.NAGAD, PaymentMethod.BANK).forEach { pm ->
                            FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm.bnLabel) })
                        }
                    }
                }

                if (err != null) Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                enabled = payableSelected.isNotEmpty() && (!isMultiMonth && singleRemaining > 0L || isMultiMonth && totalMultiAmount > 0L),
                onClick = {
                    if (isMultiMonth) {
                        val requests = payableSelected.map { mKey ->
                            MonthPaymentRequest(
                                monthKey = mKey,
                                existingContribution = contribByMonth[mKey],
                                amountBdt = remainingFor(mKey)
                            )
                        }
                        onCollectMultiMonth(requests, method)
                    } else if (singleMonthKey != null) {
                        val amt = payAmount.toLongOrNull() ?: 0L
                        if (amt <= 0L || amt > singleRemaining) {
                            err = "১ থেকে ${CurrencyFmt.formatBdt(singleRemaining)} এর মধ্যে পরিমাণ দিন"
                            return@Button
                        }
                        onCollect(singleMonthKey, singleExisting, amt, method)
                    }
                },
                modifier = Modifier.testTag("confirm_collect_button")
            ) {
                Text(
                    if (requiresAdminApproval) {
                        when {
                            isMultiMonth -> "${payableSelected.size} মাসের কালেকশন সাবমিট (${CurrencyFmt.formatBdt(totalMultiAmount)})"
                            isAdvanceFocused -> "অগ্রিম কালেকশন সাবমিট করুন"
                            else -> "অনুমোদনের জন্য সাবমিট করুন"
                        }
                    } else {
                        when {
                            isMultiMonth -> "${payableSelected.size} মাসের রশিদ ও আদায় (${CurrencyFmt.formatBdt(totalMultiAmount)})"
                            isAdvanceFocused -> "অগ্রিম রশিদ ও আদায়"
                            else -> "রশিদ তৈরি ও আদায়"
                        }
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@Composable
fun ReceiptPreviewDialog(
    committee: Committee,
    bundle: ReceiptPreviewBundle,
    onDismiss: () -> Unit,
    onDownloadPdf: () -> Unit,
    onPrint: () -> Unit,
    onShareEmail: () -> Unit
) {
    val contribution = bundle.primary
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MadinahBrandLogo(size = 38.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(committee.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text("চাঁদা আদায়ের ডিজিটাল পে-স্লিপ", style = MaterialTheme.typography.labelSmall, color = MadinahGold)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .border(1.dp, MadinahGold.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReceiptRow("রশিদ নম্বর", contribution.receiptNumber.ifBlank { "N/A" })
                ReceiptRow("সদস্যের নাম", contribution.memberName)
                ReceiptRow("সদস্য আইডি", contribution.memberCode)
                ReceiptRow("তারিখ", contribution.paymentDateStr.ifBlank { DhakaTime.todayDateStr() })
                ReceiptRow("পেমেন্ট মাধ্যম", contribution.methodEnum.bnLabel)
                ReceiptRow("আদায়কারী", contribution.collectorName.ifBlank { committee.secretaryName })

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    "পরিশোধিত মাসের বিবরণ (${bundle.lines.size} টি):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                bundle.lines.forEach { line ->
                    val tagColor = when (line.typeTagBn) {
                        "অগ্রিম" -> SemanticInfo
                        "পূর্বের বকেয়া", "বকেয়া" -> SemanticWarning
                        else -> SemanticSuccess
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "• ${line.monthLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            StatusPill(line.typeTagBn, tagColor)
                        }
                        Text(
                            CurrencyFmt.formatBdt(line.paidAmountBdt),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SemanticSuccess.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "এই পে-স্লিপে সর্বমোট পরিশোধ:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = SemanticSuccess
                            )
                            Text(
                                CurrencyFmt.formatBdt(bundle.totalPaidNowBdt),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SemanticSuccess
                            )
                        }
                        if (bundle.pastDuePaidBdt > 0L) {
                            Text(
                                "বকেয়া পরিশোধ (${CurrencyFmt.formatBdt(bundle.pastDuePaidBdt)}): ${bundle.pastDuePaidDetails}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = SemanticWarning
                            )
                        }
                        if (bundle.currentMonthPaidBdt > 0L) {
                            Text(
                                "চলতি মাস (${CurrencyFmt.formatBdt(bundle.currentMonthPaidBdt)}): ${bundle.currentMonthPaidDetails}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = SemanticSuccess
                            )
                        }
                        if (bundle.advancePaidNowBdt > 0L) {
                            Text(
                                "অগ্রিম পরিশোধ (${CurrencyFmt.formatBdt(bundle.advancePaidNowBdt)}): ${bundle.advancePaidNowDetails}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = SemanticInfo
                            )
                        }
                        Text(
                            "নির্ধারিত: ${CurrencyFmt.formatBdt(bundle.totalDueBdt)} • এই মাসগুলোর বাকি: ${CurrencyFmt.formatBdt(bundle.totalRemainingBdt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            "সদস্যের সামগ্রিক হিসাব (বকেয়া ও অগ্রিমসহ)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        ReceiptRow("এ পর্যন্ত সর্বমোট পরিশোধ", CurrencyFmt.formatBdt(bundle.memberTotalPaidBdt))
                        if (bundle.memberTotalAdvanceBdt > 0L) {
                            ReceiptRow("মোট অগ্রিম জমা", CurrencyFmt.formatBdt(bundle.memberTotalAdvanceBdt))
                            if (bundle.memberAdvanceDetails.isNotBlank()) {
                                Text(
                                    "অগ্রিম মাস: ${bundle.memberAdvanceDetails}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SemanticInfo
                                )
                            }
                        }
                        ReceiptRow(
                            "মোট অবশিষ্ট বকেয়া",
                            if (bundle.memberTotalOutstandingBdt > 0L) {
                                CurrencyFmt.formatBdt(bundle.memberTotalOutstandingBdt)
                            } else "৳0 (বকেয়া নেই)"
                        )
                        if (bundle.memberDueDetails.isNotBlank()) {
                            Text(
                                "বকেয়া মাস: ${bundle.memberDueDetails}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SemanticError
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onDownloadPdf, modifier = Modifier.weight(1f)) {
                        Icon(AppIcons.PictureAsPdf, contentDescription = "PDF", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onPrint, modifier = Modifier.weight(1f)) {
                        Icon(AppIcons.Print, contentDescription = "প্রিন্ট", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("প্রিন্ট", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onShareEmail, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Email, contentDescription = "ইমেইল", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ইমেইল", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("সম্পন্ন") }
        }
    )
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddNoticeDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, body: String, type: NoticeType, pinned: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(NoticeType.GENERAL) }
    var pinned by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন নোটিশ প্রকাশ করুন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NoticeType.entries.forEach { nt ->
                        FilterChip(selected = type == nt, onClick = { type = nt }, label = { Text(nt.bnLabel) })
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("নোটিশের শিরোনাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("বিস্তারিত বিবরণ *") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ড্যাশবোর্ডে পিন করে রাখুন", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank() && body.isNotBlank()) onSave(title, body, type, pinned) }
            ) { Text("প্রকাশ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InviteMemberDialog(
    members: List<Member> = emptyList(),
    contactsMap: Map<String, MemberContact> = emptyMap(),
    onDismiss: () -> Unit,
    onInvite: (
        email: String,
        fullName: String,
        memberId: String?,
        inviteRole: CommitteeInviteRole,
        canViewPoor: Boolean
    ) -> Unit
) {
    val isEn = LocalAppLanguage.current.isEn
    var email by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var selectedMemberId by remember { mutableStateOf<String?>(null) }
    var selectedRole by remember { mutableStateOf(CommitteeInviteRole.MEMBER) }
    var canViewPoor by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    val isCollectorSelected = selectedRole == CommitteeInviteRole.COLLECTOR
    val effectiveCanViewPoor = canViewPoor || isCollectorSelected

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEn) "Invite User & Assign Role" else "ইউজার আমন্ত্রণ ও পদবি নির্বাচন"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (isEn) "Select Role / Position *:" else "পদবি / ভূমিকা নির্বাচন করুন *:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CommitteeInviteRole.entries.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = {
                                selectedRole = role
                                if (role == CommitteeInviteRole.COLLECTOR) {
                                    canViewPoor = true
                                }
                                err = null
                            },
                            label = { Text(role.bnLabel) },
                            modifier = Modifier.testTag("invite_role_${role.name.lowercase()}")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isCollectorSelected) SemanticInfo.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isCollectorSelected) {
                            "কালেকশনম্যান: সব সদস্যের বকেয়া-অগ্রিম, লেজার ও আয়-ব্যয় দেখতে এবং চাঁদা আদায়সহ সব কাজ করতে পারবেন। তবে চাঁদা আদায় সাবমিট করলে মেইন কমিটি ইউজারের হোম পেইজে অনুমোদন নিতে হবে।"
                        } else {
                            "${selectedRole.bnLabel}: কমিটির ড্যাশবোর্ড, আয়-ব্যয়, নোটিশ, কমিটি লিস্ট ও সদস্য তালিকা দেখতে পারবেন। তবে অন্য কোনো সদস্যের বকেয়া বা অগ্রিম বিস্তারিত দেখতে পারবেন না।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCollectorSelected) SemanticInfo else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (members.isNotEmpty()) {
                    Text(
                        "সদস্য তালিকার সাথে লিংক করুন (ঐচ্ছিক — নিজস্ব চাঁদা দেখতে পারবে):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item(key = "unlink_member") {
                            FilterChip(
                                selected = selectedMemberId == null,
                                onClick = { selectedMemberId = null },
                                label = { Text("লিংক ছাড়া") }
                            )
                        }
                        items(members, key = { it.id }) { m ->
                            val isSel = selectedMemberId == m.id
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedMemberId = m.id
                                    if (fullName.isBlank() || members.any { it.fullName == fullName }) {
                                        fullName = m.fullName
                                    }
                                    val knownEmail = m.linkedEmail.takeIf { !it.isNullOrBlank() }
                                        ?: contactsMap[m.id]?.email?.takeIf { it.isNotBlank() }
                                    if (!knownEmail.isNullOrBlank() && email.isBlank()) {
                                        email = knownEmail
                                    }
                                    err = null
                                },
                                label = { Text("${m.fullName} (${m.memberCode})") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; err = null },
                    label = { Text("ইউজারের নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; err = null },
                    label = { Text("Google ইমেইল *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_email_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isCollectorSelected) "দরিদ্র সদস্যদের তথ্য অনুমতি (কালেকশনম্যানের জন্য স্বয়ংক্রিয়)"
                        else "দরিদ্র সদস্যদের গোপন যোগাযোগ দেখার অনুমতি",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = effectiveCanViewPoor,
                        enabled = !isCollectorSelected,
                        onCheckedChange = { canViewPoor = it }
                    )
                }

                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanEmail = email.trim()
                    val cleanName = fullName.trim()
                    if (cleanName.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                        err = "অনুগ্রহ করে সঠিক নাম ও বৈধ Google ইমেইল লিখুন"
                        return@Button
                    }
                    onInvite(cleanEmail, cleanName, selectedMemberId, selectedRole, effectiveCanViewPoor)
                },
                modifier = Modifier.testTag("confirm_invite_button")
            ) {
                Text("আমন্ত্রণ পাঠান")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

