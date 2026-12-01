package com.example.data

data class ReceiptSlipLine(
    val monthKey: String,
    val monthLabel: String,
    val typeTagBn: String,
    val dueAmountBdt: Long,
    val paidAmountBdt: Long,
    val cumulativePaidBdt: Long,
    val outstandingBdt: Long,
    val receiptNumber: String,
    val paymentDateStr: String,
    val paymentMethod: PaymentMethod
)

data class ReceiptPreviewBundle(
    val primary: MonthlyContribution,
    val lines: List<ReceiptSlipLine>,
    val totalDueBdt: Long,
    val totalPaidNowBdt: Long,
    val totalCumulativePaidBdt: Long,
    val totalRemainingBdt: Long,
    val memberTotalPaidBdt: Long,
    val memberTotalAdvanceBdt: Long,
    val memberTotalOutstandingBdt: Long,
    val memberAdvanceDetails: String,
    val memberDueDetails: String,
    val pastDuePaidBdt: Long = 0L,
    val pastDuePaidDetails: String = "",
    val currentMonthPaidBdt: Long = 0L,
    val currentMonthPaidDetails: String = "",
    val advancePaidNowBdt: Long = 0L,
    val advancePaidNowDetails: String = ""
)

data class MultiMonthPaymentOutcome(
    val summaryContribution: MonthlyContribution,
    val items: List<MonthlyContribution>,
    val paidNowByMonth: Map<String, Long>
)

data class MemberLedgerEntry(
    val id: String,
    val monthKey: String,
    val monthLabel: String,
    val typeTagBn: String,
    val dueAmountBdt: Long,
    val paidAmountBdt: Long,
    val outstandingBdt: Long,
    val status: ContributionStatus,
    val isAdvance: Boolean,
    val isCurrentOrPastDue: Boolean,
    val receiptNumber: String,
    val paymentDateStr: String,
    val paymentMethod: PaymentMethod,
    val collectorName: String,
    val contribution: MonthlyContribution?
)

data class CategorySubtotal(
    val category: String,
    val totalBdt: Long,
    val count: Int
)

data class ChannelSubtotal(
    val channel: PaymentChannel,
    val totalBdt: Long,
    val count: Int
)

data class MemberMonthlyReceiptLine(
    val monthKey: String,
    val monthLabel: String,
    val typeTagBn: String,
    val dueAmountBdt: Long,
    val paidAmountBdt: Long,
    val outstandingBdt: Long,
    val receiptNumber: String,
    val paymentDateStr: String,
    val paymentMethod: PaymentMethod,
    val collectorName: String
)

data class MemberMonthlyReceiptPage(
    val serialNumber: Int,
    val memberId: String,
    val memberCode: String,
    val memberName: String,
    val memberCategoryBn: String,
    val monthlyFeeBdt: Long,
    val lines: List<MemberMonthlyReceiptLine>,
    val pastDuePaidBdt: Long,
    val currentMonthPaidBdt: Long,
    val advancePaidBdt: Long,
    val totalPaidBdt: Long,
    val memberTotalOutstandingBdt: Long,
    val memberRemainingDueDetails: String,
    val receiptNumbersSummary: String,
    val paymentDatesSummary: String,
    val paymentMethodsSummary: String,
    val collectorSummary: String,
    val pastDuePaidMonthNames: String = "",
    val currentMonthPaidMonthNames: String = "",
    val advancePaidMonthNames: String = ""
)

data class MonthlyCashflowReport(
    val monthKey: String,
    val monthLabel: String,
    val isIncome: Boolean,
    val totalAmountBdt: Long,
    val transactions: List<CommitteeTransaction>,
    val categoryBreakdown: List<CategorySubtotal>,
    val channelBreakdown: List<ChannelSubtotal>,
    val memberReceipts: List<MemberMonthlyReceiptPage> = emptyList(),
    val otherIncomeTransactions: List<CommitteeTransaction> = emptyList()
)

object ReceiptSlipHelper {

    fun monthTypeTagBn(
        monthKey: String,
        currentMonth: String = DhakaTime.currentMonthKey()
    ): String {
        return when {
            monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY -> "পূর্বের বকেয়া"
            DhakaTime.isPastMonth(monthKey, currentMonth) -> "বকেয়া"
            DhakaTime.isFutureMonth(monthKey, currentMonth) -> "অগ্রিম"
            else -> "চলতি মাস"
        }
    }

    fun extractBatchRoot(receiptNumber: String): String? {
        val clean = receiptNumber.trim()
        if (clean.isBlank()) return null
        val match = Regex("^(RCP-\\d{6,8}-\\d+)-\\d+$").find(clean)
        return match?.groupValues?.getOrNull(1)
    }

    fun findRelatedContributions(
        clicked: MonthlyContribution,
        allMemberContribs: List<MonthlyContribution>
    ): List<MonthlyContribution> {
        val scoped = allMemberContribs.filter {
            it.memberId == clicked.memberId && it.paidAmountBdt > 0L
        }
        val batchRoot = extractBatchRoot(clicked.receiptNumber)
        val byBatch = if (batchRoot != null) {
            scoped.filter { it.receiptNumber.startsWith("$batchRoot-") }
        } else {
            emptyList()
        }

        val matched = when {
            byBatch.size > 1 -> byBatch
            clicked.paymentDateStr.isNotBlank() -> {
                val sameDate = scoped.filter { it.paymentDateStr == clicked.paymentDateStr }
                if (sameDate.isNotEmpty()) sameDate else listOf(clicked)
            }
            else -> listOf(clicked)
        }

        val combined = (matched + clicked)
            .filter { it.paidAmountBdt > 0L || it.monthKey == clicked.monthKey }
            .distinctBy { it.monthKey }
            .sortedBy { it.monthKey }

        return if (combined.isEmpty()) listOf(clicked) else combined
    }

    fun buildFromContributions(
        primary: MonthlyContribution,
        slipItems: List<MonthlyContribution>,
        allMemberContribs: List<MonthlyContribution>,
        member: Member? = null,
        paidNowOverrides: Map<String, Long> = emptyMap(),
        currentMonth: String = DhakaTime.currentMonthKey()
    ): ReceiptPreviewBundle {
        val effectiveSlip = (if (slipItems.isEmpty()) listOf(primary) else slipItems)
            .distinctBy { it.monthKey }
            .sortedBy { it.monthKey }

        val mergedMemberContribs = (allMemberContribs.filter { it.memberId == primary.memberId } + effectiveSlip)
            .associateBy { it.monthKey }
            .values
            .sortedBy { it.monthKey }

        val lines = effectiveSlip.map { c ->
            val paidNow = paidNowOverrides[c.monthKey] ?: c.paidAmountBdt
            ReceiptSlipLine(
                monthKey = c.monthKey,
                monthLabel = c.monthLabel.ifBlank { DhakaTime.monthLabelBn(c.monthKey) },
                typeTagBn = monthTypeTagBn(c.monthKey, currentMonth),
                dueAmountBdt = c.dueAmountBdt,
                paidAmountBdt = paidNow,
                cumulativePaidBdt = c.paidAmountBdt,
                outstandingBdt = c.outstandingBdt,
                receiptNumber = c.receiptNumber,
                paymentDateStr = c.paymentDateStr,
                paymentMethod = c.methodEnum
            )
        }

        val hasCurDoc = mergedMemberContribs.any { it.monthKey == currentMonth }
        val ungeneratedCurDue = if (!hasCurDoc && member != null &&
            member.statusEnum == MemberStatus.ACTIVE &&
            member.monthlyContribution > 0L
        ) {
            member.monthlyContribution
        } else {
            0L
        }

        val memberAdvanceContribs = mergedMemberContribs.filter {
            DhakaTime.isFutureMonth(it.monthKey, currentMonth) && it.paidAmountBdt > 0L
        }
        val memberDueContribs = mergedMemberContribs.filter {
            (it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY ||
                !DhakaTime.isFutureMonth(it.monthKey, currentMonth)) &&
                it.outstandingBdt > 0L
        }

        val memberTotalPaid = mergedMemberContribs.sumOf { it.paidAmountBdt }
        val memberTotalAdvance = memberAdvanceContribs.sumOf { it.paidAmountBdt }
        val memberTotalOutstanding = mergedMemberContribs.sumOf { it.outstandingBdt } + ungeneratedCurDue

        val advText = memberAdvanceContribs.joinToString(", ") {
            "${it.monthLabel.ifBlank { DhakaTime.monthLabelBn(it.monthKey) }} (${CurrencyFmt.formatBdt(it.paidAmountBdt)})"
        }
        val dueItems = memberDueContribs.map {
            "${it.monthLabel.ifBlank { DhakaTime.monthLabelBn(it.monthKey) }} (${CurrencyFmt.formatBdt(it.outstandingBdt)})"
        } + if (ungeneratedCurDue > 0L) {
            listOf("${DhakaTime.monthLabelBn(currentMonth)} (${CurrencyFmt.formatBdt(ungeneratedCurDue)})")
        } else {
            emptyList()
        }

        val pastDueSlipLines = lines.filter {
            it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY ||
                DhakaTime.isPastMonth(it.monthKey, currentMonth)
        }
        val currentSlipLines = lines.filter { it.monthKey == currentMonth }
        val advanceSlipLines = lines.filter { DhakaTime.isFutureMonth(it.monthKey, currentMonth) }

        return ReceiptPreviewBundle(
            primary = primary,
            lines = lines,
            totalDueBdt = lines.sumOf { it.dueAmountBdt },
            totalPaidNowBdt = lines.sumOf { it.paidAmountBdt },
            totalCumulativePaidBdt = lines.sumOf { it.cumulativePaidBdt },
            totalRemainingBdt = lines.sumOf { it.outstandingBdt },
            memberTotalPaidBdt = memberTotalPaid,
            memberTotalAdvanceBdt = memberTotalAdvance,
            memberTotalOutstandingBdt = memberTotalOutstanding,
            memberAdvanceDetails = advText,
            memberDueDetails = dueItems.joinToString(", "),
            pastDuePaidBdt = pastDueSlipLines.sumOf { it.paidAmountBdt },
            pastDuePaidDetails = pastDueSlipLines.joinToString(", ") {
                "${it.monthLabel} (${CurrencyFmt.formatBdt(it.paidAmountBdt)})"
            },
            currentMonthPaidBdt = currentSlipLines.sumOf { it.paidAmountBdt },
            currentMonthPaidDetails = currentSlipLines.joinToString(", ") {
                "${it.monthLabel} (${CurrencyFmt.formatBdt(it.paidAmountBdt)})"
            },
            advancePaidNowBdt = advanceSlipLines.sumOf { it.paidAmountBdt },
            advancePaidNowDetails = advanceSlipLines.joinToString(", ") {
                "${it.monthLabel} (${CurrencyFmt.formatBdt(it.paidAmountBdt)})"
            }
        )
    }

    fun buildMemberLedgerEntries(
        member: Member,
        memberContribs: List<MonthlyContribution>,
        currentMonth: String = DhakaTime.currentMonthKey()
    ): List<MemberLedgerEntry> {
        val sorted = memberContribs
            .filter { it.memberId == member.id }
            .sortedBy { it.monthKey }
            .toMutableList()

        val hasCurDoc = sorted.any { it.monthKey == currentMonth }
        if (!hasCurDoc && member.statusEnum == MemberStatus.ACTIVE && member.monthlyContribution > 0L) {
            sorted.add(
                MonthlyContribution(
                    id = "${member.id}_${currentMonth}_pending",
                    committeeId = member.committeeId,
                    memberId = member.id,
                    memberCode = member.memberCode,
                    memberName = member.fullName,
                    monthKey = currentMonth,
                    monthLabel = DhakaTime.monthLabelBn(currentMonth),
                    dueAmountBdt = member.monthlyContribution,
                    paidAmountBdt = 0L,
                    status = ContributionStatus.UNPAID.name
                )
            )
            sorted.sortBy { it.monthKey }
        }

        return sorted.map { c ->
            val isAdv = DhakaTime.isFutureMonth(c.monthKey, currentMonth)
            val isDuePeriod = c.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY ||
                !DhakaTime.isFutureMonth(c.monthKey, currentMonth)
            val isSynthesized = c.id.endsWith("_pending")
            MemberLedgerEntry(
                id = c.id.ifBlank { "${c.memberId}_${c.monthKey}" },
                monthKey = c.monthKey,
                monthLabel = c.monthLabel.ifBlank { DhakaTime.monthLabelBn(c.monthKey) },
                typeTagBn = monthTypeTagBn(c.monthKey, currentMonth),
                dueAmountBdt = c.dueAmountBdt,
                paidAmountBdt = c.paidAmountBdt,
                outstandingBdt = c.outstandingBdt,
                status = c.statusEnum,
                isAdvance = isAdv,
                isCurrentOrPastDue = isDuePeriod,
                receiptNumber = c.receiptNumber,
                paymentDateStr = c.paymentDateStr,
                paymentMethod = c.methodEnum,
                collectorName = c.collectorName,
                contribution = if (isSynthesized) null else c
            )
        }
    }

    fun matchesMemberSearch(
        member: Member,
        contact: MemberContact?,
        query: String,
        canViewPoorPii: Boolean
    ): Boolean {
        val q = query.trim()
        if (q.isBlank()) return true
        if (member.fullName.contains(q, ignoreCase = true)) return true
        if (member.fatherName.contains(q, ignoreCase = true)) return true
        if (member.memberCode.contains(q, ignoreCase = true)) return true
        val isPoorProtected = (member.categoryEnum == MemberCategory.POOR ||
            member.categoryEnum == MemberCategory.EXTREMELY_POOR) && !canViewPoorPii
        if (isPoorProtected || contact == null) return false

        if (contact.mobile.contains(q, ignoreCase = true)) return true
        if (contact.whatsapp.contains(q, ignoreCase = true)) return true

        val qDigits = q.filter { it.isDigit() }
        if (qDigits.length >= 2) {
            val mobileDigits = contact.mobile.filter { it.isDigit() }
            val waDigits = contact.whatsapp.filter { it.isDigit() }
            if (mobileDigits.contains(qDigits) || waDigits.contains(qDigits)) return true
        }
        return false
    }

    fun buildMonthlyCashflowReport(
        transactions: List<CommitteeTransaction>,
        isIncome: Boolean,
        monthKey: String = DhakaTime.currentMonthKey(),
        members: List<Member> = emptyList(),
        contributions: List<MonthlyContribution> = emptyList()
    ): MonthlyCashflowReport {
        val filtered = transactions.filter { tx ->
            val txMonth = if (tx.transactionDateStr.isNotBlank()) {
                DhakaTime.parseMonthKey(tx.transactionDateStr)
            } else {
                tx.monthKey
            }
            txMonth == monthKey && if (isIncome) {
                tx.typeEnum == TransactionType.INCOME || tx.typeEnum == TransactionType.DONATION
            } else {
                tx.typeEnum == TransactionType.EXPENSE
            }
        }.sortedWith(
            compareByDescending<CommitteeTransaction> { it.createdAt?.toDate()?.time ?: 0L }
                .thenByDescending { it.transactionDateStr }
        )

        val categories = filtered
            .groupBy { it.category.ifBlank { if (isIncome) "অন্যান্য আয়" else "অন্যান্য ব্যয়" } }
            .map { (cat, list) ->
                CategorySubtotal(
                    category = cat,
                    totalBdt = list.sumOf { it.amountBdt },
                    count = list.size
                )
            }
            .sortedByDescending { it.totalBdt }

        val channels = filtered
            .groupBy { it.channelEnum }
            .map { (ch, list) ->
                ChannelSubtotal(
                    channel = ch,
                    totalBdt = list.sumOf { it.amountBdt },
                    count = list.size
                )
            }
            .sortedByDescending { it.totalBdt }

        val (memberReceipts, otherIncomeTxs) = if (isIncome) {
            buildMemberMonthlyReceiptPagesAndOtherIncome(
                monthKey = monthKey,
                currentMonthIncomeTxs = filtered,
                members = members,
                contributions = contributions
            )
        } else {
            emptyList<MemberMonthlyReceiptPage>() to emptyList()
        }

        return MonthlyCashflowReport(
            monthKey = monthKey,
            monthLabel = DhakaTime.monthLabelBn(monthKey),
            isIncome = isIncome,
            totalAmountBdt = filtered.sumOf { it.amountBdt },
            transactions = filtered,
            categoryBreakdown = categories,
            channelBreakdown = channels,
            memberReceipts = memberReceipts,
            otherIncomeTransactions = otherIncomeTxs
        )
    }

    private fun isFeeContributionTransaction(tx: CommitteeTransaction): Boolean {
        if (tx.typeEnum == TransactionType.DONATION) return false
        val cat = tx.category.trim()
        val notes = tx.notes.orEmpty()
        return cat == "মাসিক চাঁদা" ||
            cat == "বকেয়া চাঁদা আদায়" ||
            cat == "অগ্রিম চাঁদা" ||
            notes.contains("সদস্য কোড:") ||
            tx.receiptNumber.startsWith("RCP-", ignoreCase = true)
    }

    private fun inferMonthKeyFromLabel(label: String, fallbackMonthKey: String): String {
        if (label.contains(BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN)) {
            return BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY
        }
        val normalizedLabel = label
            .replace("জানুয়ারি", "জানুয়ারি")
            .replace("ফেব্রুয়ারি", "ফেব্রুয়ারি")
        val bnMonths = listOf(
            "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
            "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
        )
        val enMonths = listOf(
            "january", "february", "march", "april", "may", "june",
            "july", "august", "september", "october", "november", "december"
        )
        val yearMatch = Regex("(20\\d{2})").find(normalizedLabel)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val monthIdx = bnMonths.indexOfFirst { normalizedLabel.contains(it) }.let { idx ->
            if (idx >= 0) idx else enMonths.indexOfFirst { normalizedLabel.contains(it, ignoreCase = true) }
        }
        if (yearMatch != null && monthIdx >= 0) {
            return "%04d-%02d".format(yearMatch, monthIdx + 1)
        }
        return fallbackMonthKey
    }

    private fun buildMemberMonthlyReceiptPagesAndOtherIncome(
        monthKey: String,
        currentMonthIncomeTxs: List<CommitteeTransaction>,
        members: List<Member>,
        contributions: List<MonthlyContribution>
    ): Pair<List<MemberMonthlyReceiptPage>, List<CommitteeTransaction>> {
        val txReceiptNos = currentMonthIncomeTxs
            .mapNotNull { it.receiptNumber.trim().takeIf { r -> r.isNotBlank() } }
            .toSet()

        val paidFromContribs = contributions.filter { c ->
            c.paidAmountBdt > 0L && (
                (c.paymentDateStr.isNotBlank() && DhakaTime.parseMonthKey(c.paymentDateStr) == monthKey) ||
                    (c.receiptNumber.isNotBlank() && txReceiptNos.contains(c.receiptNumber.trim()))
                )
        }

        val coveredReceipts = paidFromContribs
            .mapNotNull { it.receiptNumber.trim().takeIf { r -> r.isNotBlank() } }
            .toMutableSet()
        val coveredMemberMonths = paidFromContribs
            .filter { it.memberId.isNotBlank() }
            .map { "${it.memberId}_${it.monthKey}" }
            .toMutableSet()
        val memberById = members.associateBy { it.id }
        val memberByCode = members.associateBy { it.memberCode.trim().uppercase() }
        val memberByName = members.associateBy { it.fullName.trim().lowercase() }

        val supplementalFromTx = mutableListOf<MonthlyContribution>()
        val otherIncomeTxs = mutableListOf<CommitteeTransaction>()

        currentMonthIncomeTxs.forEach { tx ->
            val rec = tx.receiptNumber.trim()
            if (rec.isNotBlank() && coveredReceipts.contains(rec)) {
                return@forEach
            }
            if (!isFeeContributionTransaction(tx)) {
                otherIncomeTxs.add(tx)
                return@forEach
            }
            val codeFromNotes = Regex("সদস্য কোড:\\s*([A-Za-z0-9-]+)")
                .find(tx.notes.orEmpty())
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                ?.uppercase()
            val matchedMember = codeFromNotes?.let { memberByCode[it] }
                ?: tx.donorOrPayeeName.trim().lowercase().takeIf { it.isNotBlank() }?.let { memberByName[it] }

            if (matchedMember == null && tx.donorOrPayeeName.isBlank()) {
                otherIncomeTxs.add(tx)
                return@forEach
            }

            val monthPart = tx.title.substringAfter("—", tx.title)
                .replace("চাঁদা", "")
                .trim()
                .ifBlank { DhakaTime.monthLabelBn(monthKey) }
            val inferredKey = inferMonthKeyFromLabel(monthPart, monthKey)
            val mId = matchedMember?.id ?: "tx_${tx.donorOrPayeeName.trim()}"
            if (matchedMember != null && coveredMemberMonths.contains("${matchedMember.id}_$inferredKey")) {
                return@forEach
            }
            val mCode = matchedMember?.memberCode ?: (codeFromNotes ?: "—")
            val mName = matchedMember?.fullName ?: tx.donorOrPayeeName.ifBlank { tx.title }
            val method = when (tx.channelEnum) {
                PaymentChannel.BKASH -> PaymentMethod.BKASH
                PaymentChannel.NAGAD -> PaymentMethod.NAGAD
                PaymentChannel.BANK -> PaymentMethod.BANK
                else -> PaymentMethod.CASH
            }
            if (rec.isNotBlank()) coveredReceipts.add(rec)
            if (matchedMember != null) coveredMemberMonths.add("${matchedMember.id}_$inferredKey")
            supplementalFromTx.add(
                MonthlyContribution(
                    id = "tx_${tx.id}",
                    committeeId = tx.committeeId,
                    memberId = mId,
                    memberCode = mCode,
                    memberName = mName,
                    monthKey = inferredKey,
                    monthLabel = if (inferredKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) {
                        BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN
                    } else {
                        DhakaTime.monthLabelBn(inferredKey)
                    },
                    dueAmountBdt = matchedMember?.monthlyContribution?.takeIf { it > 0L } ?: tx.amountBdt,
                    paidAmountBdt = tx.amountBdt,
                    status = ContributionStatus.PAID.name,
                    receiptNumber = rec,
                    paymentDateStr = tx.transactionDateStr,
                    paymentMethod = method.name,
                    collectorName = tx.recordedByName
                )
            )
        }

        val paidInMonth = paidFromContribs + supplementalFromTx
        if (paidInMonth.isEmpty()) return emptyList<MemberMonthlyReceiptPage>() to otherIncomeTxs

        val allContribsByMember = contributions.groupBy { it.memberId }
        val grouped = paidInMonth.groupBy { c ->
            c.memberId.ifBlank { c.memberCode.ifBlank { c.memberName } }
        }

        val sortedGroups = grouped.entries.sortedWith(
            compareBy<Map.Entry<String, List<MonthlyContribution>>> { entry ->
                val sample = entry.value.first()
                memberById[entry.key]?.memberCode ?: sample.memberCode
            }.thenBy { entry ->
                val sample = entry.value.first()
                memberById[entry.key]?.fullName ?: sample.memberName
            }
        )

        val pages = sortedGroups.mapIndexed { idx, (memberKey, rawLines) ->
            val member = memberById[memberKey]
            val sample = rawLines.first()
            val sortedLines = rawLines
                .distinctBy { "${it.monthKey}_${it.receiptNumber}" }
                .sortedBy { it.monthKey }
                .map { c ->
                    MemberMonthlyReceiptLine(
                        monthKey = c.monthKey,
                        monthLabel = c.monthLabel.ifBlank { DhakaTime.monthLabelBn(c.monthKey) },
                        typeTagBn = monthTypeTagBn(c.monthKey, monthKey),
                        dueAmountBdt = c.dueAmountBdt,
                        paidAmountBdt = c.paidAmountBdt,
                        outstandingBdt = c.outstandingBdt,
                        receiptNumber = c.receiptNumber,
                        paymentDateStr = c.paymentDateStr,
                        paymentMethod = c.methodEnum,
                        collectorName = c.collectorName
                    )
                }

            val pastDueLines = sortedLines.filter {
                it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY ||
                    DhakaTime.isPastMonth(it.monthKey, monthKey)
            }
            val currentLines = sortedLines.filter { it.monthKey == monthKey }
            val advanceLines = sortedLines.filter { DhakaTime.isFutureMonth(it.monthKey, monthKey) }

            val pastDuePaid = pastDueLines.sumOf { it.paidAmountBdt }
            val currentPaid = currentLines.sumOf { it.paidAmountBdt }
            val advancePaid = advanceLines.sumOf { it.paidAmountBdt }
            val totalPaid = sortedLines.sumOf { it.paidAmountBdt }

            val pastDueMonthNames = pastDueLines.joinToString(", ") {
                "${it.monthLabel} (${CurrencyFmt.formatBdt(it.paidAmountBdt)})"
            }
            val currentMonthNames = currentLines.joinToString(", ") {
                "${it.monthLabel} (${CurrencyFmt.formatBdt(it.paidAmountBdt)})"
            }
            val advanceMonthNames = advanceLines.joinToString(", ") {
                "${it.monthLabel} (${CurrencyFmt.formatBdt(it.paidAmountBdt)})"
            }

            val allMemberContribs = allContribsByMember[memberKey].orEmpty()
            val hasCurDoc = allMemberContribs.any { it.monthKey == monthKey } ||
                sortedLines.any { it.monthKey == monthKey }
            val ungeneratedCurDue = if (!hasCurDoc &&
                member != null &&
                member.statusEnum == MemberStatus.ACTIVE &&
                member.monthlyContribution > 0L
            ) {
                member.monthlyContribution
            } else {
                0L
            }
            val dueContribs = allMemberContribs.filter {
                (it.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY ||
                    !DhakaTime.isFutureMonth(it.monthKey, monthKey)) &&
                    it.outstandingBdt > 0L
            }.sortedBy { it.monthKey }
            val totalOutstanding = allMemberContribs.sumOf { it.outstandingBdt } + ungeneratedCurDue
            val dueDetailsList = dueContribs.map {
                "${it.monthLabel.ifBlank { DhakaTime.monthLabelBn(it.monthKey) }} (${CurrencyFmt.formatBdt(it.outstandingBdt)})"
            } + if (ungeneratedCurDue > 0L) {
                listOf("${DhakaTime.monthLabelBn(monthKey)} (${CurrencyFmt.formatBdt(ungeneratedCurDue)})")
            } else {
                emptyList()
            }

            val receiptsSummary = sortedLines
                .map { it.receiptNumber.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
                .ifBlank { "N/A" }
            val datesSummary = sortedLines
                .map { it.paymentDateStr.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
                .ifBlank { DhakaTime.todayDateStr() }
            val methodsSummary = sortedLines
                .map { it.paymentMethod.bnLabel }
                .filter { it.isNotBlank() && it != PaymentMethod.NONE.bnLabel }
                .distinct()
                .joinToString(", ")
                .ifBlank { PaymentMethod.CASH.bnLabel }
            val collectorSummary = sortedLines
                .map { it.collectorName.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(", ")
                .ifBlank { "কমিটি অ্যাডমিন" }

            MemberMonthlyReceiptPage(
                serialNumber = idx + 1,
                memberId = member?.id ?: sample.memberId,
                memberCode = member?.memberCode ?: sample.memberCode,
                memberName = member?.fullName ?: sample.memberName,
                memberCategoryBn = member?.categoryEnum?.bnLabel ?: MemberCategory.GENERAL.bnLabel,
                monthlyFeeBdt = member?.monthlyContribution ?: sample.dueAmountBdt,
                lines = sortedLines,
                pastDuePaidBdt = pastDuePaid,
                currentMonthPaidBdt = currentPaid,
                advancePaidBdt = advancePaid,
                totalPaidBdt = totalPaid,
                memberTotalOutstandingBdt = totalOutstanding,
                memberRemainingDueDetails = dueDetailsList.joinToString(", "),
                receiptNumbersSummary = receiptsSummary,
                paymentDatesSummary = datesSummary,
                paymentMethodsSummary = methodsSummary,
                collectorSummary = collectorSummary,
                pastDuePaidMonthNames = pastDueMonthNames,
                currentMonthPaidMonthNames = currentMonthNames,
                advancePaidMonthNames = advanceMonthNames
            )
        }
        return pages to otherIncomeTxs
    }
}
