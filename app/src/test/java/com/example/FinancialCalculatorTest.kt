package com.example

import com.example.data.BillingLedgerKeys
import com.example.data.CollectionSubmissionCodec
import com.example.data.CommitteeInviteRole
import com.example.data.CommitteeTransaction
import com.example.data.ContributionStatus
import com.example.data.DhakaTime
import com.example.data.Member
import com.example.data.MemberCategory
import com.example.data.MemberContact
import com.example.data.MemberStatus
import com.example.data.MonthlyContribution
import com.example.data.PaymentChannel
import com.example.data.ReceiptSlipHelper
import com.example.data.ResolvedSession
import com.example.data.TransactionType
import com.example.data.UserRole
import com.example.viewmodel.FinancialCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialCalculatorTest {

    @Test
    fun parseMonthKey_normalizesAllCommonFormats() {
        assertEquals("2026-11", DhakaTime.parseMonthKey("23-11-2026"))
        assertEquals("2026-09", DhakaTime.parseMonthKey("5/9/2026"))
        assertEquals("2026-11", DhakaTime.parseMonthKey("2026-11-23"))
    }

    @Test
    fun dashboardAccounting_includesOpeningDueAndCurrentMonthWithoutDoubleCounting() {
        val currentMonth = "2026-11"
        val member = Member(
            id = "m1",
            memberCode = "MEM-1001",
            fullName = "রহিম উদ্দিন",
            monthlyContribution = 500L,
            status = MemberStatus.ACTIVE.name
        )
        val openingDue = MonthlyContribution(
            id = "m1_${BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY}",
            memberId = "m1",
            memberCode = "MEM-1001",
            memberName = "রহিম উদ্দিন",
            monthKey = BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY,
            monthLabel = BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN,
            dueAmountBdt = 1500L,
            paidAmountBdt = 0L,
            status = ContributionStatus.UNPAID.name
        )

        // Before current month doc is generated, member owes 1500 opening + 500 current month = 2000
        val beforeGen = FinancialCalculator.computeSummary(
            members = listOf(member),
            txs = emptyList(),
            contribs = listOf(openingDue),
            currentMonth = currentMonth
        )
        assertEquals(2000L, beforeGen.totalOutstandingContributions)
        assertEquals(0L, beforeGen.totalCollectedContributions)

        // After generating current month due doc, outstanding MUST still be 2000 (no double counting!)
        val curMonthDoc = MonthlyContribution(
            id = "m1_$currentMonth",
            memberId = "m1",
            memberCode = "MEM-1001",
            memberName = "রহিম উদ্দিন",
            monthKey = currentMonth,
            monthLabel = "নভেম্বর 2026",
            dueAmountBdt = 500L,
            paidAmountBdt = 0L,
            status = ContributionStatus.UNPAID.name
        )
        val afterGen = FinancialCalculator.computeSummary(
            members = listOf(member),
            txs = emptyList(),
            contribs = listOf(openingDue, curMonthDoc),
            currentMonth = currentMonth
        )
        assertEquals(2000L, afterGen.totalOutstandingContributions)

        // Member outstanding summary matches 1500 previous + 500 current = 2000
        val memberSummary = FinancialCalculator.computeMemberOutstandingList(
            members = listOf(member),
            contribs = listOf(openingDue, curMonthDoc),
            currentMonth = currentMonth
        ).first()
        assertEquals(2000L, memberSummary.totalOutstandingBdt)
        assertEquals(1500L, memberSummary.previousDueOutstandingBdt)
    }

    @Test
    fun dashboardAccounting_incomeExpenseCashBankAndDonationsMatchIdentically() {
        val currentMonth = "2026-11"
        val member = Member(
            id = "m1",
            memberCode = "MEM-1001",
            fullName = "করিম সাহেব",
            monthlyContribution = 500L,
            status = MemberStatus.ACTIVE.name
        )
        val paidOpening = MonthlyContribution(
            id = "m1_${BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY}",
            memberId = "m1",
            monthKey = BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY,
            monthLabel = BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN,
            dueAmountBdt = 1000L,
            paidAmountBdt = 400L,
            status = ContributionStatus.PARTIAL.name
        )
        val paidCur = MonthlyContribution(
            id = "m1_$currentMonth",
            memberId = "m1",
            monthKey = currentMonth,
            monthLabel = "নভেম্বর 2026",
            dueAmountBdt = 500L,
            paidAmountBdt = 500L,
            status = ContributionStatus.PAID.name
        )
        val txs = listOf(
            // Fee collection via cash (400) + bkash (500)
            CommitteeTransaction(
                id = "t1",
                type = TransactionType.INCOME.name,
                category = "বকেয়া চাঁদা আদায়",
                amountBdt = 400L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "23-11-2026",
                monthKey = "2026-11"
            ),
            CommitteeTransaction(
                id = "t2",
                type = TransactionType.INCOME.name,
                category = "মাসিক চাঁদা",
                amountBdt = 500L,
                paymentChannel = PaymentChannel.BKASH.name,
                transactionDateStr = "23-11-2026",
                monthKey = "2026-11"
            ),
            // Donation entered as INCOME with Donation category AND DONATION type
            CommitteeTransaction(
                id = "t3",
                type = TransactionType.INCOME.name,
                category = "দান / সদকা",
                amountBdt = 1200L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "23-11-2026",
                monthKey = "2026-11"
            ),
            CommitteeTransaction(
                id = "t4",
                type = TransactionType.DONATION.name,
                category = "যাকাত / ফিতরা",
                amountBdt = 800L,
                paymentChannel = PaymentChannel.BANK.name,
                transactionDateStr = "23-11-2026",
                monthKey = "2026-11"
            ),
            // Expense via cash (300) and bkash (200)
            CommitteeTransaction(
                id = "t5",
                type = TransactionType.EXPENSE.name,
                category = "বিদ্যুৎ, গ্যাস ও পানি বিল",
                amountBdt = 300L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "23-11-2026",
                monthKey = "2026-11"
            ),
            CommitteeTransaction(
                id = "t6",
                type = TransactionType.EXPENSE.name,
                category = "এসি ও ফ্যান মেরামত",
                amountBdt = 200L,
                paymentChannel = PaymentChannel.BKASH.name,
                transactionDateStr = "23-11-2026",
                monthKey = "2026-11"
            )
        )

        val summary = FinancialCalculator.computeSummary(
            members = listOf(member),
            txs = txs,
            contribs = listOf(paidOpening, paidCur),
            currentMonth = currentMonth
        )

        assertEquals(2900L, summary.totalIncome)
        assertEquals(500L, summary.totalExpenses)
        assertEquals(2400L, summary.netBalance)
        assertEquals(2000L, summary.totalDonations)
        assertEquals(900L, summary.totalCollectedContributions)
        assertEquals(600L, summary.totalOutstandingContributions)
        assertEquals(1300L, summary.cashBalance) // (400 + 1200) - 300
        assertEquals(1100L, summary.bankBalance) // (500 + 800) - 200
        assertEquals(summary.netBalance, summary.cashBalance + summary.bankBalance)
        assertEquals(2900L, summary.currentMonthIncome)
        assertEquals(500L, summary.currentMonthExpenses)
    }

    @Test
    fun calendar_alwaysGeneratesAllTwelveMonthsAndAutoAdvancesYears() {
        val months2026 = DhakaTime.monthsOfYear(2026)
        assertEquals(12, months2026.size)
        assertEquals("2026-01", months2026.first())
        assertEquals("2026-12", months2026.last())
        assertEquals("জানুয়ারি 2026", DhakaTime.monthLabelBn(months2026.first()))
        assertEquals("ডিসেম্বর 2026", DhakaTime.monthLabelBn(months2026.last()))

        val months2027 = DhakaTime.monthsOfYear(2027)
        assertEquals(12, months2027.size)
        assertEquals("জানুয়ারি 2027", DhakaTime.monthLabelBn(months2027.first()))
        assertEquals("ডিসেম্বর 2027", DhakaTime.monthLabelBn(months2027.last()))

        val yearsWhen2027Starts = DhakaTime.yearOptions(currentMonth = "2027-01")
        assertEquals(listOf(2026, 2027, 2028), yearsWhen2027Starts)
    }

    @Test
    fun memberOutstandingSummary_separatesPastDueCurrentDueAndAdvancePaidMonths() {
        val currentMonth = "2026-11"
        val member = Member(
            id = "m2",
            memberCode = "MEM-1002",
            fullName = "সেরাজুল ইসলাম",
            monthlyContribution = 200L,
            status = MemberStatus.ACTIVE.name
        )
        val prevDue = MonthlyContribution(
            id = "m2_${BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY}",
            memberId = "m2",
            monthKey = BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY,
            monthLabel = BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN,
            dueAmountBdt = 400L,
            paidAmountBdt = 0L,
            status = ContributionStatus.UNPAID.name
        )
        val octUnpaid = MonthlyContribution(
            id = "m2_2026-10",
            memberId = "m2",
            monthKey = "2026-10",
            monthLabel = "অক্টোবর 2026",
            dueAmountBdt = 200L,
            paidAmountBdt = 0L,
            status = ContributionStatus.UNPAID.name
        )
        val sepPaid = MonthlyContribution(
            id = "m2_2026-09",
            memberId = "m2",
            monthKey = "2026-09",
            monthLabel = "সেপ্টেম্বর 2026",
            dueAmountBdt = 200L,
            paidAmountBdt = 200L,
            status = ContributionStatus.PAID.name
        )
        val jan2027Advance = MonthlyContribution(
            id = "m2_2027-01",
            memberId = "m2",
            monthKey = "2027-01",
            monthLabel = "জানুয়ারি 2027",
            dueAmountBdt = 200L,
            paidAmountBdt = 200L,
            status = ContributionStatus.PAID.name
        )

        val res = FinancialCalculator.computeMemberOutstandingList(
            members = listOf(member),
            contribs = listOf(prevDue, octUnpaid, sepPaid, jan2027Advance),
            currentMonth = currentMonth
        ).first()

        // Past due items: previous due bill (400) + October 2026 (200)
        assertEquals(2, res.pastDueItems.size)
        assertEquals(BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN to 400L, res.pastDueItems[0])
        assertEquals("অক্টোবর 2026" to 200L, res.pastDueItems[1])
        // Current month due: November 2026 (200)
        assertEquals("নভেম্বর 2026" to 200L, res.currentMonthDueItem)
        // Advance paid items: January 2027 (200)
        assertEquals(listOf("জানুয়ারি 2027" to 200L), res.advancePaidItems)
        // Total outstanding = 400 + 200 + 200 = 800
        assertEquals(800L, res.totalOutstandingBdt)
        // Total paid = 200 (Sep) + 200 (Jan 2027 advance) = 400
        assertEquals(400L, res.totalPaidBdt)

        val summary = FinancialCalculator.computeSummary(
            members = listOf(member),
            txs = listOf(
                CommitteeTransaction(
                    id = "tx_sep",
                    type = TransactionType.INCOME.name,
                    category = "বকেয়া চাঁদা আদায়",
                    amountBdt = 200L,
                    paymentChannel = PaymentChannel.CASH.name,
                    transactionDateStr = "24-11-2026"
                ),
                CommitteeTransaction(
                    id = "tx_adv",
                    type = TransactionType.INCOME.name,
                    category = "অগ্রিম চাঁদা",
                    amountBdt = 200L,
                    paymentChannel = PaymentChannel.BKASH.name,
                    transactionDateStr = "24-11-2026"
                ),
                CommitteeTransaction(
                    id = "tx_exp",
                    type = TransactionType.EXPENSE.name,
                    category = "বিদ্যুৎ, গ্যাস ও পানি বিল",
                    amountBdt = 100L,
                    paymentChannel = PaymentChannel.CASH.name,
                    transactionDateStr = "24-11-2026"
                )
            ),
            contribs = listOf(prevDue, octUnpaid, sepPaid, jan2027Advance),
            currentMonth = currentMonth
        )
        assertEquals(res.totalOutstandingBdt, summary.totalOutstandingContributions)
        assertEquals(200L, summary.totalAdvanceContributions)
        assertEquals(400L, summary.totalCollectedContributions)
        assertEquals(300L, summary.netBalance) // 400 income - 100 expense
        assertEquals(1100L, summary.projectedTotalWithDues) // 300 net + 800 due
    }

    @Test
    fun nextFutureMonthKeys_advancesAcrossYearsSafely() {
        val next5FromNov = DhakaTime.nextFutureMonthKeys(count = 5, fromMonthKey = "2026-11")
        assertEquals(
            listOf("2026-12", "2027-01", "2027-02", "2027-03", "2027-04"),
            next5FromNov
        )

        val next3FromDec = DhakaTime.nextFutureMonthKeys(count = 3, fromMonthKey = "2026-12")
        assertEquals(
            listOf("2027-01", "2027-02", "2027-03"),
            next3FromDec
        )
    }

    @Test
    fun pastMonthKeys_walksBackwardsAcrossYearsSafely() {
        val past4FromFeb = DhakaTime.pastMonthKeys(count = 4, currentMonth = "2026-02")
        assertEquals(
            listOf("2025-10", "2025-11", "2025-12", "2026-01"),
            past4FromFeb
        )
    }

    @Test
    fun combinedPaySlip_includesDueCurrentAndAdvanceTotals() {
        val currentMonth = "2026-11"
        val member = Member(
            id = "m10",
            memberCode = "MEM-1010",
            fullName = "মাহমুদ হাসান",
            monthlyContribution = 200L,
            status = MemberStatus.ACTIVE.name
        )
        val prevDuePaid = MonthlyContribution(
            id = "m10_${BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY}",
            memberId = "m10",
            memberCode = "MEM-1010",
            memberName = "মাহমুদ হাসান",
            monthKey = BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY,
            monthLabel = BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN,
            dueAmountBdt = 400L,
            paidAmountBdt = 400L,
            status = ContributionStatus.PAID.name,
            receiptNumber = "RCP-25112026-4829-1",
            paymentDateStr = "25-11-2026"
        )
        val curPaid = MonthlyContribution(
            id = "m10_2026-11",
            memberId = "m10",
            memberCode = "MEM-1010",
            memberName = "মাহমুদ হাসান",
            monthKey = "2026-11",
            monthLabel = "নভেম্বর 2026",
            dueAmountBdt = 200L,
            paidAmountBdt = 200L,
            status = ContributionStatus.PAID.name,
            receiptNumber = "RCP-25112026-4829-2",
            paymentDateStr = "25-11-2026"
        )
        val advDecPaid = MonthlyContribution(
            id = "m10_2026-12",
            memberId = "m10",
            memberCode = "MEM-1010",
            memberName = "মাহমুদ হাসান",
            monthKey = "2026-12",
            monthLabel = "ডিসেম্বর 2026",
            dueAmountBdt = 200L,
            paidAmountBdt = 200L,
            status = ContributionStatus.PAID.name,
            receiptNumber = "RCP-25112026-4829-3",
            paymentDateStr = "25-11-2026"
        )
        val allContribs = listOf(prevDuePaid, curPaid, advDecPaid)

        val related = ReceiptSlipHelper.findRelatedContributions(curPaid, allContribs)
        assertEquals(3, related.size)

        val bundle = ReceiptSlipHelper.buildFromContributions(
            primary = curPaid,
            slipItems = related,
            allMemberContribs = allContribs,
            member = member,
            currentMonth = currentMonth
        )
        assertEquals(800L, bundle.totalPaidNowBdt)
        assertEquals(800L, bundle.totalDueBdt)
        assertEquals(0L, bundle.totalRemainingBdt)
        assertEquals(800L, bundle.memberTotalPaidBdt)
        assertEquals(200L, bundle.memberTotalAdvanceBdt)
        assertEquals(0L, bundle.memberTotalOutstandingBdt)
        assertEquals("পূর্বের বকেয়া", bundle.lines[0].typeTagBn)
        assertEquals("চলতি মাস", bundle.lines[1].typeTagBn)
        assertEquals("অগ্রিম", bundle.lines[2].typeTagBn)
        assertEquals(400L, bundle.pastDuePaidBdt)
        assertTrue(bundle.pastDuePaidDetails.contains(BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN))
        assertEquals(200L, bundle.currentMonthPaidBdt)
        assertTrue(bundle.currentMonthPaidDetails.contains("নভেম্বর 2026"))
        assertEquals(200L, bundle.advancePaidNowBdt)
        assertTrue(bundle.advancePaidNowDetails.contains("ডিসেম্বর 2026"))
    }

    @Test
    fun memberLedger_synthesizesCurrentMonthDueAndFiltersCleanly() {
        val currentMonth = "2026-11"
        val member = Member(
            id = "m20",
            memberCode = "MEM-2020",
            fullName = "আবুল কালাম",
            monthlyContribution = 300L,
            status = MemberStatus.ACTIVE.name
        )
        val adv = MonthlyContribution(
            id = "m20_2026-12",
            memberId = "m20",
            monthKey = "2026-12",
            monthLabel = "ডিসেম্বর 2026",
            dueAmountBdt = 300L,
            paidAmountBdt = 300L,
            status = ContributionStatus.PAID.name,
            receiptNumber = "RCP-25112026-1111-1",
            paymentDateStr = "25-11-2026"
        )
        val entries = ReceiptSlipHelper.buildMemberLedgerEntries(
            member = member,
            memberContribs = listOf(adv),
            currentMonth = currentMonth
        )
        assertEquals(2, entries.size)
        assertEquals("2026-11", entries[0].monthKey)
        assertEquals(300L, entries[0].outstandingBdt)
        assertEquals("2026-12", entries[1].monthKey)
        assertTrue(entries[1].isAdvance)
        assertEquals(300L, entries[1].paidAmountBdt)
    }

    @Test
    fun memberSearch_matchesNameCodeAndMobileWhileProtectingPoorPii() {
        val regularMember = Member(
            id = "m1",
            memberCode = "MEM-1005",
            fullName = "রফিকুল ইসলাম",
            category = MemberCategory.GENERAL.name
        )
        val regularContact = MemberContact(
            memberId = "m1",
            mobile = "01712345678",
            whatsapp = "01899887766"
        )
        assertTrue(ReceiptSlipHelper.matchesMemberSearch(regularMember, regularContact, "রফিকুল", canViewPoorPii = false))
        assertTrue(ReceiptSlipHelper.matchesMemberSearch(regularMember, regularContact, "1005", canViewPoorPii = false))
        assertTrue(ReceiptSlipHelper.matchesMemberSearch(regularMember, regularContact, "0171234", canViewPoorPii = false))
        assertTrue(ReceiptSlipHelper.matchesMemberSearch(regularMember, regularContact, "887766", canViewPoorPii = false))
        assertFalse(ReceiptSlipHelper.matchesMemberSearch(regularMember, regularContact, "999999", canViewPoorPii = false))

        val poorMember = Member(
            id = "m2",
            memberCode = "MEM-1006",
            fullName = "মিসকিন আলী",
            category = MemberCategory.POOR.name
        )
        val poorContact = MemberContact(memberId = "m2", mobile = "01611223344")
        assertFalse(ReceiptSlipHelper.matchesMemberSearch(poorMember, poorContact, "0161122", canViewPoorPii = false))
        assertTrue(ReceiptSlipHelper.matchesMemberSearch(poorMember, poorContact, "0161122", canViewPoorPii = true))
    }

    @Test
    fun monthlyCashflowReport_filtersCurrentMonthAndMatchesSummaryBreakdowns() {
        val currentMonth = "2026-11"
        val txs = listOf(
            CommitteeTransaction(
                id = "inc1",
                type = TransactionType.INCOME.name,
                category = "মাসিক চাঁদা",
                title = "মাহমুদ চাঁদা",
                amountBdt = 400L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "25-11-2026",
                monthKey = "2026-11"
            ),
            CommitteeTransaction(
                id = "inc2",
                type = TransactionType.DONATION.name,
                category = "দান / সদকা",
                title = "জুম্মার দান বক্স",
                amountBdt = 6200L,
                paymentChannel = PaymentChannel.BKASH.name,
                transactionDateStr = "20-11-2026",
                monthKey = "2026-11"
            ),
            CommitteeTransaction(
                id = "inc_prev",
                type = TransactionType.INCOME.name,
                category = "মাসিক চাঁদা",
                title = "অক্টোবর চাঁদা",
                amountBdt = 999L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "15-10-2026",
                monthKey = "2026-10"
            ),
            CommitteeTransaction(
                id = "exp1",
                type = TransactionType.EXPENSE.name,
                category = "বিদ্যুৎ, গ্যাস ও পানি বিল",
                title = "মসজিদ বিদ্যুৎ বিল",
                amountBdt = 320L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "22-11-2026",
                monthKey = "2026-11"
            ),
            CommitteeTransaction(
                id = "exp2",
                type = TransactionType.EXPENSE.name,
                category = "এসি ও ফ্যান মেরামত",
                title = "মাইক সার্ভিসিং",
                amountBdt = 200L,
                paymentChannel = PaymentChannel.NAGAD.name,
                transactionDateStr = "25-11-2026",
                monthKey = "2026-11"
            )
        )

        val summary = FinancialCalculator.computeSummary(
            members = emptyList(),
            txs = txs,
            contribs = emptyList(),
            currentMonth = currentMonth
        )
        val incomeReport = ReceiptSlipHelper.buildMonthlyCashflowReport(txs, isIncome = true, monthKey = currentMonth)
        val expenseReport = ReceiptSlipHelper.buildMonthlyCashflowReport(txs, isIncome = false, monthKey = currentMonth)

        assertEquals(summary.currentMonthIncome, incomeReport.totalAmountBdt)
        assertEquals(6600L, incomeReport.totalAmountBdt)
        assertEquals(2, incomeReport.transactions.size)
        assertEquals("দান / সদকা", incomeReport.categoryBreakdown.first().category)
        assertEquals(6200L, incomeReport.categoryBreakdown.first().totalBdt)
        assertEquals(2, incomeReport.channelBreakdown.size)

        assertEquals(summary.currentMonthExpenses, expenseReport.totalAmountBdt)
        assertEquals(520L, expenseReport.totalAmountBdt)
        assertEquals(2, expenseReport.transactions.size)
        assertEquals("বিদ্যুৎ, গ্যাস ও পানি বিল", expenseReport.categoryBreakdown.first().category)
        assertEquals(320L, expenseReport.categoryBreakdown.first().totalBdt)
    }

    @Test
    fun monthlyCashflowReport_buildsSerialMemberReceiptPagesWithDueCurrentAndAdvanceDetails() {
        val currentMonth = "2026-11"
        val m1 = Member(
            id = "m1",
            memberCode = "MEM-1001",
            fullName = "মাহমুদ হাসান",
            monthlyContribution = 200L,
            status = MemberStatus.ACTIVE.name
        )
        val m2 = Member(
            id = "m2",
            memberCode = "MEM-1002",
            fullName = "নাইম ইসলাম",
            monthlyContribution = 100L,
            status = MemberStatus.ACTIVE.name
        )
        val contribs = listOf(
            // Member 1: previous due bill (400) + Oct due (200) + Nov current (200) + Dec advance (200) paid in Nov
            MonthlyContribution(
                id = "m1_${BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY}",
                memberId = "m1",
                memberCode = "MEM-1001",
                memberName = "মাহমুদ হাসান",
                monthKey = BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY,
                monthLabel = BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN,
                dueAmountBdt = 400L,
                paidAmountBdt = 400L,
                status = ContributionStatus.PAID.name,
                receiptNumber = "RCP-25112026-1111-1",
                paymentDateStr = "25-11-2026"
            ),
            MonthlyContribution(
                id = "m1_2026-10",
                memberId = "m1",
                memberCode = "MEM-1001",
                memberName = "মাহমুদ হাসান",
                monthKey = "2026-10",
                monthLabel = "অক্টোবর 2026",
                dueAmountBdt = 200L,
                paidAmountBdt = 200L,
                status = ContributionStatus.PAID.name,
                receiptNumber = "RCP-25112026-1111-2",
                paymentDateStr = "25-11-2026"
            ),
            MonthlyContribution(
                id = "m1_2026-11",
                memberId = "m1",
                memberCode = "MEM-1001",
                memberName = "মাহমুদ হাসান",
                monthKey = "2026-11",
                monthLabel = "নভেম্বর 2026",
                dueAmountBdt = 200L,
                paidAmountBdt = 200L,
                status = ContributionStatus.PAID.name,
                receiptNumber = "RCP-25112026-1111-3",
                paymentDateStr = "25-11-2026"
            ),
            MonthlyContribution(
                id = "m1_2026-12",
                memberId = "m1",
                memberCode = "MEM-1001",
                memberName = "মাহমুদ হাসান",
                monthKey = "2026-12",
                monthLabel = "ডিসেম্বর 2026",
                dueAmountBdt = 200L,
                paidAmountBdt = 200L,
                status = ContributionStatus.PAID.name,
                receiptNumber = "RCP-25112026-1111-4",
                paymentDateStr = "25-11-2026"
            ),
            // Member 2: paid Nov (100) and Jan 2027 advance (100) in Nov
            MonthlyContribution(
                id = "m2_2026-11",
                memberId = "m2",
                memberCode = "MEM-1002",
                memberName = "নাইম ইসলাম",
                monthKey = "2026-11",
                monthLabel = "নভেম্বর 2026",
                dueAmountBdt = 100L,
                paidAmountBdt = 100L,
                status = ContributionStatus.PAID.name,
                receiptNumber = "RCP-25112026-2222-1",
                paymentDateStr = "25-11-2026"
            ),
            MonthlyContribution(
                id = "m2_2027-01",
                memberId = "m2",
                memberCode = "MEM-1002",
                memberName = "নাইম ইসলাম",
                monthKey = "2027-01",
                monthLabel = "জানুয়ারি 2027",
                dueAmountBdt = 100L,
                paidAmountBdt = 100L,
                status = ContributionStatus.PAID.name,
                receiptNumber = "RCP-25112026-2222-2",
                paymentDateStr = "25-11-2026"
            ),
            // Member 2 older payment from Oct should NOT appear in Nov receipt pages
            MonthlyContribution(
                id = "m2_2026-10",
                memberId = "m2",
                memberCode = "MEM-1002",
                memberName = "নাইম ইসলাম",
                monthKey = "2026-10",
                monthLabel = "অক্টোবর 2026",
                dueAmountBdt = 100L,
                paidAmountBdt = 100L,
                status = ContributionStatus.PAID.name,
                receiptNumber = "RCP-15102026-0001",
                paymentDateStr = "15-10-2026"
            )
        )

        val incomeReport = ReceiptSlipHelper.buildMonthlyCashflowReport(
            transactions = emptyList(),
            isIncome = true,
            monthKey = currentMonth,
            members = listOf(m2, m1),
            contributions = contribs
        )

        assertEquals(2, incomeReport.memberReceipts.size)
        val first = incomeReport.memberReceipts[0]
        assertEquals(1, first.serialNumber)
        assertEquals("MEM-1001", first.memberCode)
        assertEquals(4, first.lines.size)
        assertEquals(600L, first.pastDuePaidBdt) // 400 prev due + 200 Oct
        assertEquals(200L, first.currentMonthPaidBdt)
        assertEquals(200L, first.advancePaidBdt)
        assertEquals(1000L, first.totalPaidBdt)
        assertTrue(first.pastDuePaidMonthNames.contains("অক্টোবর 2026"))
        assertTrue(first.pastDuePaidMonthNames.contains(BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN))
        assertTrue(first.currentMonthPaidMonthNames.contains("নভেম্বর 2026"))
        assertTrue(first.advancePaidMonthNames.contains("ডিসেম্বর 2026"))

        val second = incomeReport.memberReceipts[1]
        assertEquals(2, second.serialNumber)
        assertEquals("MEM-1002", second.memberCode)
        assertEquals(2, second.lines.size) // Oct excluded because paidDate was 15-10-2026
        assertEquals(0L, second.pastDuePaidBdt)
        assertEquals(100L, second.currentMonthPaidBdt)
        assertEquals(100L, second.advancePaidBdt)
        assertEquals(200L, second.totalPaidBdt)
        assertEquals("", second.pastDuePaidMonthNames)
        assertTrue(second.currentMonthPaidMonthNames.contains("নভেম্বর 2026"))
        assertTrue(second.advancePaidMonthNames.contains("জানুয়ারি 2027"))
    }

    @Test
    fun monthlyCashflowReport_separatesDonationsAndMatchesLegacyFeeTransactions() {
        val currentMonth = "2026-11"
        val m3 = Member(
            id = "m3",
            memberCode = "MEM-1003",
            fullName = "আই",
            monthlyContribution = 200L,
            status = MemberStatus.ACTIVE.name
        )
        val txs = listOf(
            CommitteeTransaction(
                id = "t_due",
                type = TransactionType.INCOME.name,
                category = "বকেয়া চাঁদা আদায়",
                title = "আই — পূর্বের বকেয়া বিল",
                amountBdt = 200L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "25-11-2026",
                donorOrPayeeName = "আই",
                receiptNumber = "RCP-000000-2715-1",
                notes = "সদস্য কোড: MEM-1003 (2 মাস একত্রে)"
            ),
            CommitteeTransaction(
                id = "t_cur",
                type = TransactionType.INCOME.name,
                category = "মাসিক চাঁদা",
                title = "আই — নভেম্বর 2026",
                amountBdt = 200L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "25-11-2026",
                donorOrPayeeName = "আই",
                receiptNumber = "RCP-202611-8715-2",
                notes = "সদস্য কোড: MEM-1003 (2 মাস একত্রে)"
            ),
            CommitteeTransaction(
                id = "t_don",
                type = TransactionType.DONATION.name,
                category = "জুমার কালেকশন",
                title = "দান করেছেন",
                amountBdt = 500L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "24-11-2026",
                donorOrPayeeName = "সাকিল",
                receiptNumber = "TX-1921"
            )
        )

        val report = ReceiptSlipHelper.buildMonthlyCashflowReport(
            transactions = txs,
            isIncome = true,
            monthKey = currentMonth,
            members = listOf(m3),
            contributions = emptyList()
        )

        assertEquals(900L, report.totalAmountBdt)
        assertEquals(1, report.memberReceipts.size)
        val memberPage = report.memberReceipts.first()
        assertEquals("MEM-1003", memberPage.memberCode)
        assertEquals(200L, memberPage.pastDuePaidBdt)
        assertEquals(200L, memberPage.currentMonthPaidBdt)
        assertEquals(400L, memberPage.totalPaidBdt)
        assertEquals(1, report.otherIncomeTransactions.size)
        assertEquals("TX-1921", report.otherIncomeTransactions.first().receiptNumber)
    }

    @Test
    fun memberDeletion_preservesFinancialTotalsWhileDroppingDeletedMemberDues() {
        val currentMonth = "2026-11"
        val activeMember = Member(
            id = "m_active",
            memberCode = "MEM-1001",
            fullName = "সক্রিয় সদস্য",
            monthlyContribution = 300L,
            status = MemberStatus.ACTIVE.name
        )
        // Both members had financial records; "m_deleted" later deleted their account
        val txs = listOf(
            CommitteeTransaction(
                id = "tx_deleted_paid",
                type = TransactionType.INCOME.name,
                category = "মাসিক চাঁদা",
                title = "ডিলিটেড সদস্য — অক্টোবর 2026",
                amountBdt = 500L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "15-10-2026",
                monthKey = "2026-10"
            ),
            CommitteeTransaction(
                id = "tx_active_paid",
                type = TransactionType.INCOME.name,
                category = "মাসিক চাঁদা",
                title = "সক্রিয় সদস্য — নভেম্বর 2026",
                amountBdt = 300L,
                paymentChannel = PaymentChannel.BKASH.name,
                transactionDateStr = "25-11-2026",
                monthKey = "2026-11"
            ),
            CommitteeTransaction(
                id = "tx_exp",
                type = TransactionType.EXPENSE.name,
                category = "বিদ্যুৎ, গ্যাস ও পানি বিল",
                title = "বিদ্যুৎ বিল",
                amountBdt = 200L,
                paymentChannel = PaymentChannel.CASH.name,
                transactionDateStr = "25-11-2026",
                monthKey = "2026-11"
            )
        )
        val contribs = listOf(
            // Deleted member paid 500 in Oct and still had an unpaid 500 record for Nov
            MonthlyContribution(
                id = "m_deleted_2026-10",
                memberId = "m_deleted",
                memberCode = "MEM-1002",
                memberName = "ডিলিটেড সদস্য",
                monthKey = "2026-10",
                monthLabel = "অক্টোবর 2026",
                dueAmountBdt = 500L,
                paidAmountBdt = 500L,
                status = ContributionStatus.PAID.name
            ),
            MonthlyContribution(
                id = "m_deleted_2026-11",
                memberId = "m_deleted",
                memberCode = "MEM-1002",
                memberName = "ডিলিটেড সদস্য",
                monthKey = "2026-11",
                monthLabel = "নভেম্বর 2026",
                dueAmountBdt = 500L,
                paidAmountBdt = 0L,
                status = ContributionStatus.UNPAID.name
            ),
            // Active member paid Nov 300
            MonthlyContribution(
                id = "m_active_2026-11",
                memberId = "m_active",
                memberCode = "MEM-1001",
                memberName = "সক্রিয় সদস্য",
                monthKey = "2026-11",
                monthLabel = "নভেম্বর 2026",
                dueAmountBdt = 300L,
                paidAmountBdt = 300L,
                status = ContributionStatus.PAID.name
            )
        )

        // Only activeMember remains in members list
        val summary = FinancialCalculator.computeSummary(
            members = listOf(activeMember),
            txs = txs,
            contribs = contribs,
            currentMonth = currentMonth
        )

        // All historical money totals remain completely intact
        assertEquals(800L, summary.totalIncome)
        assertEquals(200L, summary.totalExpenses)
        assertEquals(600L, summary.netBalance)
        assertEquals(300L, summary.cashBalance) // 500 - 200
        assertEquals(300L, summary.bankBalance) // 300 bKash
        assertEquals(800L, summary.totalCollectedContributions) // 500 + 300 preserved!
        // Deleted member's unpaid due does NOT inflate active outstanding dues
        assertEquals(0L, summary.totalOutstandingContributions)

        val outstandingList = FinancialCalculator.computeMemberOutstandingList(
            members = listOf(activeMember),
            contribs = contribs,
            currentMonth = currentMonth
        )
        assertEquals(1, outstandingList.size)
        assertEquals("m_active", outstandingList.first().member.id)
    }

    @Test
    fun collectionSubmissionCodec_roundTripsMonthAmountsCleanly() {
        val entries = listOf(
            BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY to 400L,
            "2026-11" to 200L,
            "2026-12" to 200L
        )
        val encoded = CollectionSubmissionCodec.encodeMonthAmounts(entries)
        val decoded = CollectionSubmissionCodec.decodeMonthAmounts(encoded)
        assertEquals(entries, decoded)
        assertTrue(CollectionSubmissionCodec.decodeMonthAmounts("bad_token;2026-11:0;2026-12:-5").isEmpty())
    }

    @Test
    fun invitedUserRoles_enforceDueAdvancePrivacyAndCollectorCapabilities() {
        val base = ResolvedSession(
            uid = "u1",
            email = "user@example.com",
            displayName = "Test",
            isSuperAdmin = false,
            role = UserRole.MEMBER,
            inviteRole = CommitteeInviteRole.MEMBER,
            assignedCommitteeId = "c1",
            canViewPoorContacts = false,
            memberId = "m1"
        )

        listOf(
            CommitteeInviteRole.SECRETARY to "সেক্রেটারি",
            CommitteeInviteRole.IMAM to "ইমাম",
            CommitteeInviteRole.MUAZZIN to "মুয়াজ্জিন",
            CommitteeInviteRole.MEMBER to "সদস্য"
        ).forEach { (inviteRole, expectedBn) ->
            val s = base.copy(inviteRole = inviteRole)
            assertEquals(expectedBn, s.displayRoleBn)
            assertFalse(s.isMainCommitteeAdmin)
            assertFalse(s.isCollector)
            assertFalse(s.canViewAllDueAdvance)
            assertFalse(s.canManageCommittee)
        }

        val collector = base.copy(inviteRole = CommitteeInviteRole.COLLECTOR)
        assertEquals("কালেকশনম্যান", collector.displayRoleBn)
        assertFalse(collector.isMainCommitteeAdmin)
        assertTrue(collector.isCollector)
        assertTrue(collector.canViewAllDueAdvance)
        assertTrue(collector.canManageCommittee)

        val admin = base.copy(role = UserRole.COMMITTEE_ADMIN, inviteRole = CommitteeInviteRole.MEMBER)
        assertTrue(admin.isMainCommitteeAdmin)
        assertFalse(admin.isCollector)
        assertTrue(admin.canViewAllDueAdvance)
        assertTrue(admin.canManageCommittee)
    }
}


