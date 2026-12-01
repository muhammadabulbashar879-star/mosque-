package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val bnLabel: String) {
    SUPER_ADMIN("সুপার অ্যাডমিন"),
    COMMITTEE_ADMIN("কমিটি অ্যাডমিন"),
    MEMBER("সাধারণ সদস্য")
}

enum class CommitteeInviteRole(val bnLabel: String) {
    SECRETARY("সেক্রেটারি"),
    IMAM("ইমাম"),
    MUAZZIN("মুয়াজ্জিন"),
    MEMBER("সদস্য"),
    COLLECTOR("কালেকশনম্যান")
}

enum class CommitteeType(val bnLabel: String) {
    MOSQUE("মসজিদ"),
    CEMETERY("কবরস্থান"),
    BOTH("মসজিদ ও কবরস্থান")
}

enum class AccountStatus(val bnLabel: String) {
    TRIAL("ট্রায়াল"),
    ACTIVE("সক্রিয়"),
    INACTIVE("নিষ্ক্রিয়"),
    GRACE("গ্রেস পিরিয়ড"),
    EXPIRED("মেয়াদোত্তীর্ণ"),
    SUSPENDED("স্থগিত")
}

enum class BillingCycle(val bnLabel: String) {
    TRIAL("ট্রায়াল"),
    MONTHLY("মাসিক"),
    ANNUAL("বার্ষিক")
}

enum class MemberCategory(val bnLabel: String) {
    GENERAL("সাধারণ"),
    POOR("দরিদ্র"),
    EXTREMELY_POOR("অতি দরিদ্র"),
    DONOR("দাতা"),
    LIFETIME("আজীবন সদস্য")
}

enum class MemberStatus(val bnLabel: String) {
    ACTIVE("সক্রিয়"),
    INACTIVE("নিষ্ক্রিয়")
}

enum class TransactionType(val bnLabel: String) {
    INCOME("আয়"),
    EXPENSE("ব্যয়"),
    DONATION("দান / সদকা")
}

enum class PaymentChannel(val bnLabel: String) {
    CASH("নগদ"),
    BANK("ব্যাংক"),
    BKASH("বিকাশ"),
    NAGAD("নগদ (মোবাইল)")
}

enum class ContributionStatus(val bnLabel: String) {
    PAID("পরিশোধিত"),
    PARTIAL("আংশিক"),
    UNPAID("বকেয়া")
}

enum class PaymentMethod(val bnLabel: String) {
    CASH("নগদ"),
    BKASH("বিকাশ"),
    NAGAD("নগদ (মোবাইল)"),
    BANK("ব্যাংক"),
    NONE("নেই")
}

enum class NoticeType(val bnLabel: String) {
    GENERAL("সাধারণ"),
    URGENT("জরুরি"),
    JANAZA("জানাজা / কবরস্থান"),
    MEETING("সভা")
}

enum class AnnouncementPriority(val bnLabel: String) {
    INFO("তথ্য"),
    IMPORTANT("গুরুত্বপূর্ণ"),
    URGENT("জরুরি")
}

enum class RequestApprovalStatus(val bnLabel: String) {
    PENDING("অপেক্ষমাণ"),
    APPROVED("অনুমোদিত"),
    REJECTED("প্রত্যাখ্যাত")
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, fallback: T): T {
    return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
}

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val defaultGracePeriodDays: Long = 7L,
    val defaultTrialDays: Long = 14L,
    val brandTitle: String = "মসজিদ কেয়ার (Masjid Care)",
    val supportPhone: String = "01700000000",
    val supportEmail: String = "mehedi2580@gmail.com",
    val referralDescription: String = "",
    val termsText: String = "",
    val privacyPolicyText: String = "",
    val paymentTermsText: String = "",
    val faqsText: String = "",
    val aboutUsText: String = "",
    val bkashNumber: String = "",
    val bkashAccountType: String = "পার্সোনাল",
    val nagadNumber: String = "",
    val bankName: String = "",
    val bankBranch: String = "",
    val bankAccountTitle: String = "",
    val bankAccountNumber: String = "",
    val bankRoutingNumber: String = "",
    val paymentInstructions: String = "বিকাশ বা ব্যাংক অ্যাকাউন্টে টাকা পাঠানোর পর প্রেরকের নম্বর ও TrxID / রেফারেন্স জমা দিন।",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasBkash: Boolean get() = bkashNumber.isNotBlank()
    val hasNagad: Boolean get() = nagadNumber.isNotBlank()
    val hasBank: Boolean get() = bankAccountNumber.isNotBlank() || bankName.isNotBlank()
    val hasReceivingAccount: Boolean get() = hasBkash || hasNagad || hasBank
}

@Keep
@IgnoreExtraProperties
data class SubscriptionPackage(
    @DocumentId val id: String = "",
    val name: String = "",
    val billingCycle: String = BillingCycle.MONTHLY.name,
    val priceBdt: Long = 0L,
    val durationDays: Long = 30L,
    val maxMembers: Long = 500L,
    val description: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val cycleEnum: BillingCycle get() = safeEnum(billingCycle, BillingCycle.MONTHLY)
}

@Keep
@IgnoreExtraProperties
data class GlobalAnnouncement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = AnnouncementPriority.INFO.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityEnum: AnnouncementPriority get() = safeEnum(priority, AnnouncementPriority.INFO)
}

@Keep
@IgnoreExtraProperties
data class GlobalAd(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val sponsorName: String = "",
    val ctaLabel: String = "বিস্তারিত",
    val targetPhoneOrUrl: String = "",
    val imageData: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCommitteeId: String? = null,
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoleAssignment(
    @DocumentId val id: String = "",
    val email: String = "",
    val role: String = UserRole.MEMBER.name,
    val inviteRole: String = CommitteeInviteRole.MEMBER.name,
    val committeeId: String = "",
    val committeeName: String = "",
    val memberId: String? = null,
    val fullName: String = "",
    val canViewPoorContacts: Boolean = false,
    val assignedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: UserRole get() = safeEnum(role, UserRole.MEMBER)
    val inviteRoleEnum: CommitteeInviteRole get() = safeEnum(inviteRole, CommitteeInviteRole.MEMBER)
}

@Keep
@IgnoreExtraProperties
data class Committee(
    @DocumentId val id: String = "",
    val committeeCode: String = "",
    val name: String = "",
    val committeeType: String = CommitteeType.MOSQUE.name,
    val district: String = "",
    val upazila: String = "",
    val unionName: String = "",
    val fullAddress: String = "",
    val chairmanName: String = "",
    val secretaryName: String = "",
    val chairmanPhotoData: String? = null,
    val secretaryPhotoData: String? = null,
    val mobile: String = "",
    val email: String = "",
    val ownerUid: String = "",
    val adminEmail: String = "",
    val accountStatus: String = AccountStatus.TRIAL.name,
    val packageId: String? = null,
    val packageName: String = "ফ্রি ট্রায়াল",
    val billingCycle: String = BillingCycle.TRIAL.name,
    val subscriptionFeeBdt: Long = 0L,
    val outstandingSubscriptionBdt: Long = 0L,
    val subscriptionExpiryMs: Long = 0L,
    val gracePeriodDays: Long = 7L,
    val memberCount: Long = 0L,
    val registeredDateStr: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: CommitteeType get() = safeEnum(committeeType, CommitteeType.MOSQUE)
    val statusEnum: AccountStatus get() = safeEnum(accountStatus, AccountStatus.TRIAL)
    val cycleEnum: BillingCycle get() = safeEnum(billingCycle, BillingCycle.TRIAL)
    val isWritable: Boolean
        get() = statusEnum == AccountStatus.ACTIVE || statusEnum == AccountStatus.TRIAL || statusEnum == AccountStatus.GRACE
}

@Keep
@IgnoreExtraProperties
data class SubscriptionPayment(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val committeeName: String = "",
    val packageId: String = "",
    val packageName: String = "",
    val billingCycle: String = "MONTHLY",
    val amountBdt: Long = 0L,
    val paymentReference: String = "",
    val paymentMethod: String = "বিকাশ",
    val paymentDateStr: String = "",
    val expiryDateStr: String = "",
    val notes: String? = null,
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRequest(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val committeeCode: String = "",
    val committeeName: String = "",
    val packageId: String = "",
    val packageName: String = "",
    val billingCycle: String = BillingCycle.MONTHLY.name,
    val amountBdt: Long = 0L,
    val paymentMethod: String = "BKASH",
    val senderAccountOrMobile: String = "",
    val transactionRef: String = "",
    val recipientAccountSummary: String = "",
    val notes: String? = null,
    val submittedByUid: String = "",
    val submittedByEmail: String = "",
    val submittedByName: String = "",
    val approvalStatus: String = RequestApprovalStatus.PENDING.name,
    val rejectionReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val approvalEnum: RequestApprovalStatus
        get() = safeEnum(approvalStatus, RequestApprovalStatus.PENDING)
    val cycleEnum: BillingCycle
        get() = safeEnum(billingCycle, BillingCycle.MONTHLY)
    val methodLabelBn: String
        get() = when (paymentMethod) {
            "BKASH" -> "বিকাশ"
            "NAGAD" -> "নগদ"
            "BANK" -> "ব্যাংক"
            else -> paymentMethod
        }
}

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val memberCode: String = "",
    val fullName: String = "",
    val fatherName: String = "",
    val category: String = MemberCategory.GENERAL.name,
    val monthlyContribution: Long = 0L,
    val joiningDateStr: String = "",
    val status: String = MemberStatus.ACTIVE.name,
    val approvedForSupport: Boolean = false,
    val photoData: String? = null,
    val linkedEmail: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: MemberCategory get() = safeEnum(category, MemberCategory.GENERAL)
    val statusEnum: MemberStatus get() = safeEnum(status, MemberStatus.ACTIVE)
}

@Keep
@IgnoreExtraProperties
data class CommitteeOfficial(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val fullName: String = "",
    val designation: String = "",
    val mobile: String = "",
    val linkedMemberId: String? = null,
    val displayOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberContact(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val memberId: String = "",
    val category: String = MemberCategory.GENERAL.name,
    val mobile: String = "",
    val whatsapp: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommitteeTransaction(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val type: String = TransactionType.INCOME.name,
    val category: String = "",
    val title: String = "",
    val amountBdt: Long = 0L,
    val paymentChannel: String = PaymentChannel.CASH.name,
    val transactionDateStr: String = "",
    val monthKey: String = "",
    val donorOrPayeeName: String = "",
    val receiptNumber: String = "",
    val recordedByName: String = "",
    val recordedByUid: String = "",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: TransactionType get() = safeEnum(type, TransactionType.INCOME)
    val channelEnum: PaymentChannel get() = safeEnum(paymentChannel, PaymentChannel.CASH)
}

@Keep
@IgnoreExtraProperties
data class MonthlyContribution(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val memberId: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val monthKey: String = "",
    val monthLabel: String = "",
    val dueAmountBdt: Long = 0L,
    val paidAmountBdt: Long = 0L,
    val status: String = ContributionStatus.UNPAID.name,
    val receiptNumber: String = "",
    val paymentDateStr: String = "",
    val paymentMethod: String = PaymentMethod.NONE.name,
    val collectorName: String = "",
    val collectorUid: String = "",
    val memberEmail: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ContributionStatus get() = safeEnum(status, ContributionStatus.UNPAID)
    val methodEnum: PaymentMethod get() = safeEnum(paymentMethod, PaymentMethod.NONE)
    val outstandingBdt: Long get() = (dueAmountBdt - paidAmountBdt).coerceAtLeast(0L)
}

@Keep
@IgnoreExtraProperties
data class CommitteeNotice(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val title: String = "",
    val body: String = "",
    val noticeType: String = NoticeType.GENERAL.name,
    val publishDateStr: String = "",
    val pinned: Boolean = false,
    val authorName: String = "",
    val authorUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: NoticeType get() = safeEnum(noticeType, NoticeType.GENERAL)
}

@Keep
@IgnoreExtraProperties
data class ContributionCollectionSubmission(
    @DocumentId val id: String = "",
    val committeeId: String = "",
    val memberId: String = "",
    val memberCode: String = "",
    val memberName: String = "",
    val memberEmail: String? = null,
    val encodedMonthAmounts: String = "",
    val monthDetailsSummary: String = "",
    val monthCount: Long = 1L,
    val totalAmountBdt: Long = 0L,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val collectionDateStr: String = "",
    val collectorName: String = "",
    val collectorEmail: String = "",
    val collectorUid: String = "",
    val notes: String? = null,
    val approvalStatus: String = RequestApprovalStatus.PENDING.name,
    val reviewedByName: String? = null,
    val reviewedByUid: String? = null,
    val receiptNumber: String? = null,
    val rejectionReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val approvalEnum: RequestApprovalStatus
        get() = safeEnum(approvalStatus, RequestApprovalStatus.PENDING)
    val methodEnum: PaymentMethod
        get() = safeEnum(paymentMethod, PaymentMethod.CASH)
}

object CollectionSubmissionCodec {
    fun encodeMonthAmounts(entries: List<Pair<String, Long>>): String {
        return entries
            .filter { (mKey, amt) -> mKey.length == 7 && amt > 0L }
            .sortedBy { it.first }
            .joinToString("|") { (mKey, amt) -> "$mKey:$amt" }
    }

    fun decodeMonthAmounts(encoded: String): List<Pair<String, Long>> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split("|")
            .mapNotNull { token ->
                val parts = token.split(":")
                if (parts.size != 2) return@mapNotNull null
                val monthKey = parts[0].trim()
                val amt = parts[1].trim().toLongOrNull() ?: 0L
                if (monthKey.length == 7 && amt > 0L) monthKey to amt else null
            }
    }
}

object BillingLedgerKeys {
    const val PREVIOUS_DUE_MONTH_KEY = "0000-00"
    const val PREVIOUS_DUE_MONTH_LABEL_BN = "পূর্বের বকেয়া বিল"
}

data class CommitteeFinancialSummary(
    val totalMembers: Int = 0,
    val activeMembers: Int = 0,
    val totalIncome: Long = 0L,
    val totalExpenses: Long = 0L,
    val totalDonations: Long = 0L,
    val totalCollectedContributions: Long = 0L,
    val totalAdvanceContributions: Long = 0L,
    val totalOutstandingContributions: Long = 0L,
    val cashBalance: Long = 0L,
    val bankBalance: Long = 0L,
    val currentMonthIncome: Long = 0L,
    val currentMonthExpenses: Long = 0L
) {
    val netBalance: Long get() = totalIncome - totalExpenses
    val projectedTotalWithDues: Long get() = netBalance + totalOutstandingContributions
}

data class SuperAdminStats(
    val totalCommittees: Int = 0,
    val activeCommittees: Int = 0,
    val inactiveCommittees: Int = 0,
    val expiredCommittees: Int = 0,
    val trialCommittees: Int = 0,
    val mosqueCommittees: Int = 0,
    val cemeteryCommittees: Int = 0,
    val totalRegisteredMembers: Long = 0L,
    val monthlyRevenueBdt: Long = 0L,
    val annualRevenueBdt: Long = 0L,
    val totalSubscriptionIncomeBdt: Long = 0L,
    val outstandingSubscriptionsBdt: Long = 0L
)
