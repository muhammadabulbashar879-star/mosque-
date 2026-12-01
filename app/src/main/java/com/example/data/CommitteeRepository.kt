package com.example.data

import com.example.util.ImportedMemberRow
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class MonthPaymentRequest(
    val monthKey: String,
    val existingContribution: MonthlyContribution?,
    val amountBdt: Long
)

class CommitteeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google সাইন-ইন প্রয়োজন।")
    }

    fun observeCommittee(committeeId: String): Flow<Committee?> = flow {
        requireUserId()
        if (committeeId.isBlank()) {
            emit(null)
            return@flow
        }
        emitAll(
            db.collection("committees").document(committeeId)
                .snapshots()
                .map { it.toObject(Committee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeMembers(committeeId: String): Flow<List<Member>> = flow {
        requireUserId()
        emitAll(
            db.collection("committees").document(committeeId).collection("members")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.memberCode }
                }
        )
    }

    fun observeMemberContacts(committeeId: String, canViewPoorContacts: Boolean): Flow<Map<String, MemberContact>> = flow {
        requireUserId()
        val base = db.collection("committees").document(committeeId).collection("member_contacts")
        val query = if (canViewPoorContacts) {
            base
        } else {
            base.whereIn("category", listOf("GENERAL", "DONOR", "LIFETIME"))
        }
        emitAll(
            query.snapshots().map { snap ->
                snap.toObjects(MemberContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associateBy { it.memberId }
            }
        )
    }

    fun observeTransactions(committeeId: String): Flow<List<CommitteeTransaction>> = flow {
        requireUserId()
        emitAll(
            db.collection("committees").document(committeeId).collection("transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommitteeTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    fun observeContributions(
        committeeId: String,
        canViewAll: Boolean,
        memberId: String? = null,
        emailLower: String = ""
    ): Flow<List<MonthlyContribution>> = flow {
        requireUserId()
        val col = db.collection("committees").document(committeeId).collection("contributions")
        val query = when {
            canViewAll -> col
            !memberId.isNullOrBlank() -> col.whereEqualTo("memberId", memberId)
            emailLower.isNotBlank() -> col.whereEqualTo("memberEmail", emailLower.trim().lowercase())
            else -> {
                emit(emptyList())
                return@flow
            }
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(MonthlyContribution::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.monthKey }
                }
        )
    }

    fun observeCollectionSubmissions(committeeId: String): Flow<List<ContributionCollectionSubmission>> = flow {
        requireUserId()
        if (committeeId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("committees").document(committeeId).collection("collection_submissions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContributionCollectionSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<ContributionCollectionSubmission> {
                                if (it.approvalEnum == RequestApprovalStatus.PENDING) 0 else 1
                            }.thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
        )
    }

    fun observeNotices(committeeId: String): Flow<List<CommitteeNotice>> = flow {
        requireUserId()
        emitAll(
            db.collection("committees").document(committeeId).collection("notices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommitteeNotice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<CommitteeNotice> { it.pinned }.thenByDescending { it.createdAt?.seconds ?: 0L })
                }
        )
    }

    fun observeCommitteeRoleAssignments(committeeId: String): Flow<List<RoleAssignment>> = flow {
        requireUserId()
        emitAll(
            db.collection("role_assignments")
                .whereEqualTo("committeeId", committeeId)
                .snapshots()
                .map { it.toObjects(RoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeCommitteeOfficials(committeeId: String): Flow<List<CommitteeOfficial>> = flow {
        requireUserId()
        emitAll(
            db.collection("committees").document(committeeId).collection("committee_officials")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommitteeOfficial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<CommitteeOfficial> { it.displayOrder }.thenBy { it.createdAt?.seconds ?: 0L })
                }
        )
    }

    fun observeSubscriptionRequests(committeeId: String): Flow<List<SubscriptionRequest>> = flow {
        requireUserId()
        if (committeeId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("subscription_requests")
                .whereEqualTo("committeeId", committeeId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    suspend fun submitSubscriptionRenewalRequest(
        committee: Committee,
        packageId: String,
        packageName: String,
        billingCycle: BillingCycle,
        amountBdt: Long,
        paymentMethod: String,
        senderAccountOrMobile: String,
        transactionRef: String,
        recipientAccountSummary: String,
        submittedByName: String,
        notes: String?
    ): Result<Unit> {
        val docRef = db.collection("subscription_requests").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val emailLower = (auth.currentUser?.email ?: "").trim().lowercase()
            val safeCycle = if (billingCycle == BillingCycle.ANNUAL) "ANNUAL" else "MONTHLY"
            val payload = mapOf(
                "committeeId" to committee.id,
                "committeeCode" to committee.committeeCode.ifBlank { "COM" },
                "committeeName" to committee.name.ifBlank { "কমিটি" },
                "packageId" to packageId,
                "packageName" to packageName.trim(),
                "billingCycle" to safeCycle,
                "amountBdt" to amountBdt.coerceAtLeast(1L),
                "paymentMethod" to paymentMethod.trim(),
                "senderAccountOrMobile" to senderAccountOrMobile.trim(),
                "transactionRef" to transactionRef.trim(),
                "recipientAccountSummary" to recipientAccountSummary.trim().take(240),
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(400),
                "submittedByUid" to uid,
                "submittedByEmail" to emailLower,
                "submittedByName" to submittedByName.ifBlank { "কমিটি ব্যবহারকারী" }.trim().take(120),
                "approvalStatus" to RequestApprovalStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommitteeProfile(
        committeeId: String,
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
    ): Result<Unit> {
        val path = "committees/$committeeId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "name" to name.trim(),
                "committeeType" to type.name,
                "district" to district.trim(),
                "upazila" to upazila.trim(),
                "unionName" to unionName.trim(),
                "fullAddress" to fullAddress.trim(),
                "chairmanName" to chairmanName.trim(),
                "secretaryName" to secretaryName.trim(),
                "mobile" to mobile.trim(),
                "email" to email.trim().lowercase(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!chairmanPhotoData.isNullOrBlank()) {
                updates["chairmanPhotoData"] = chairmanPhotoData
            }
            if (!secretaryPhotoData.isNullOrBlank()) {
                updates["secretaryPhotoData"] = secretaryPhotoData
            }
            db.collection("committees").document(committeeId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMember(
        committeeId: String,
        existingMember: Member?,
        fullName: String,
        fatherName: String = "",
        category: MemberCategory,
        monthlyContribution: Long,
        previousDueBdt: Long,
        previousDueMonthKeys: List<String> = emptyList(),
        existingPrevDue: MonthlyContribution?,
        existingPastDueDocs: List<MonthlyContribution> = emptyList(),
        collectorName: String,
        joiningDateStr: String,
        status: MemberStatus,
        approvedForSupport: Boolean,
        photoData: String?,
        mobile: String,
        whatsapp: String,
        email: String,
        address: String,
        notes: String?,
        currentTotalCount: Int
    ): Result<String> {
        val emailLower = email.trim().lowercase()
        var path = "committees/$committeeId/members"
        return try {
            val uid = requireUserId()
            val membersCol = db.collection("committees").document(committeeId).collection("members")
            val contactsCol = db.collection("committees").document(committeeId).collection("member_contacts")
            val contribsCol = db.collection("committees").document(committeeId).collection("contributions")
            val memberRef = if (existingMember == null) membersCol.document() else membersCol.document(existingMember.id)
            path = memberRef.path

            val memberCode = existingMember?.memberCode ?: "MEM-${1001 + currentTotalCount}"
            val cleanName = fullName.trim().take(120)
            val cleanFatherName = fatherName.trim().take(120)
            val batch = db.batch()

            if (existingMember == null) {
                val payload = mapOf(
                    "committeeId" to committeeId,
                    "memberCode" to memberCode,
                    "fullName" to cleanName,
                    "fatherName" to cleanFatherName.takeIf { it.isNotEmpty() },
                    "category" to category.name,
                    "monthlyContribution" to monthlyContribution.coerceAtLeast(0L),
                    "joiningDateStr" to joiningDateStr.ifBlank { DhakaTime.todayDateStr() },
                    "status" to status.name,
                    "approvedForSupport" to approvedForSupport,
                    "photoData" to photoData?.takeIf { it.isNotBlank() },
                    "linkedEmail" to emailLower.takeIf { it.isNotBlank() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(memberRef, payload)
                batch.update(
                    db.collection("committees").document(committeeId),
                    mapOf(
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to cleanName,
                    "fatherName" to cleanFatherName,
                    "category" to category.name,
                    "monthlyContribution" to monthlyContribution.coerceAtLeast(0L),
                    "joiningDateStr" to joiningDateStr.ifBlank { existingMember.joiningDateStr },
                    "status" to status.name,
                    "approvedForSupport" to approvedForSupport,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoData.isNullOrBlank()) updates["photoData"] = photoData
                if (emailLower.isNotBlank()) updates["linkedEmail"] = emailLower
                batch.update(memberRef, updates)
            }

            val contactRef = contactsCol.document(memberRef.id)
            val contactPayload = mapOf(
                "committeeId" to committeeId,
                "memberId" to memberRef.id,
                "category" to category.name,
                "mobile" to mobile.trim(),
                "whatsapp" to whatsapp.trim(),
                "email" to emailLower,
                "address" to address.trim(),
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() },
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(contactRef, contactPayload)

            val prevDocId = "${memberRef.id}_${BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY}"
            val prevRef = contribsCol.document(prevDocId)
            val requestedPrevDue = previousDueBdt.coerceIn(0L, 1_000_000L)
            val cleanMonthKeys = previousDueMonthKeys
                .filter { it.length == 7 && it != BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY }
                .distinct()
                .sorted()

            existingPastDueDocs
                .filter { it.monthKey !in cleanMonthKeys && it.paidAmountBdt == 0L && it.dueAmountBdt > 0L }
                .forEach { removedDoc ->
                    batch.update(
                        contribsCol.document(removedDoc.id),
                        mapOf(
                            "dueAmountBdt" to 0L,
                            "status" to ContributionStatus.PAID.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

            if (cleanMonthKeys.isNotEmpty() && requestedPrevDue > 0L) {
                val existingByMonth = existingPastDueDocs.associateBy { it.monthKey }
                val baseFee = monthlyContribution.coerceAtLeast(0L)
                val useExactMonthly = baseFee > 0L && requestedPrevDue == cleanMonthKeys.size * baseFee
                val evenShare = requestedPrevDue / cleanMonthKeys.size
                val remainder = requestedPrevDue % cleanMonthKeys.size

                cleanMonthKeys.forEachIndexed { idx, mKey ->
                    val perMonthDue = when {
                        useExactMonthly -> baseFee
                        idx == cleanMonthKeys.lastIndex -> evenShare + remainder
                        else -> evenShare
                    }
                    val oldDoc = existingByMonth[mKey]
                    val docId = oldDoc?.id?.takeIf { it.isNotBlank() } ?: "${memberRef.id}_$mKey"
                    val docRef = contribsCol.document(docId)
                    val prevPaid = oldDoc?.paidAmountBdt ?: 0L
                    val safeDue = perMonthDue.coerceAtLeast(prevPaid)
                    val nextStatus = when {
                        safeDue == 0L || prevPaid >= safeDue -> ContributionStatus.PAID
                        prevPaid > 0L -> ContributionStatus.PARTIAL
                        else -> ContributionStatus.UNPAID
                    }
                    if (oldDoc == null) {
                        val mPayload = mapOf(
                            "committeeId" to committeeId,
                            "memberId" to memberRef.id,
                            "memberCode" to memberCode,
                            "memberName" to cleanName,
                            "monthKey" to mKey,
                            "monthLabel" to DhakaTime.monthLabelBn(mKey),
                            "dueAmountBdt" to safeDue,
                            "paidAmountBdt" to 0L,
                            "status" to nextStatus.name,
                            "receiptNumber" to "",
                            "paymentDateStr" to "",
                            "paymentMethod" to PaymentMethod.NONE.name,
                            "collectorName" to collectorName.ifBlank { "কমিটি অ্যাডমিন" },
                            "collectorUid" to uid,
                            "memberEmail" to emailLower.takeIf { it.isNotBlank() },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                        batch.set(docRef, mPayload)
                    } else {
                        val mUpdates = mutableMapOf<String, Any>(
                            "memberName" to cleanName,
                            "dueAmountBdt" to safeDue,
                            "status" to nextStatus.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (emailLower.isNotBlank()) mUpdates["memberEmail"] = emailLower
                        batch.update(docRef, mUpdates)
                    }
                }

                // Clear unpaid lump-sum opening balance doc to avoid double-counting once split into named months
                if (existingPrevDue != null && existingPrevDue.paidAmountBdt == 0L && existingPrevDue.dueAmountBdt > 0L) {
                    batch.update(
                        prevRef,
                        mapOf(
                            "dueAmountBdt" to 0L,
                            "status" to ContributionStatus.PAID.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else if (existingPrevDue == null && requestedPrevDue > 0L) {
                val prevPayload = mapOf(
                    "committeeId" to committeeId,
                    "memberId" to memberRef.id,
                    "memberCode" to memberCode,
                    "memberName" to cleanName,
                    "monthKey" to BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY,
                    "monthLabel" to BillingLedgerKeys.PREVIOUS_DUE_MONTH_LABEL_BN,
                    "dueAmountBdt" to requestedPrevDue,
                    "paidAmountBdt" to 0L,
                    "status" to ContributionStatus.UNPAID.name,
                    "receiptNumber" to "",
                    "paymentDateStr" to "",
                    "paymentMethod" to PaymentMethod.NONE.name,
                    "collectorName" to collectorName.ifBlank { "কমিটি অ্যাডমিন" },
                    "collectorUid" to uid,
                    "memberEmail" to emailLower.takeIf { it.isNotBlank() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(prevRef, prevPayload)
            } else if (existingPrevDue != null) {
                val safeDue = requestedPrevDue.coerceAtLeast(existingPrevDue.paidAmountBdt)
                val nextStatus = when {
                    safeDue == 0L -> ContributionStatus.PAID
                    existingPrevDue.paidAmountBdt >= safeDue -> ContributionStatus.PAID
                    existingPrevDue.paidAmountBdt > 0L -> ContributionStatus.PARTIAL
                    else -> ContributionStatus.UNPAID
                }
                val prevUpdates = mutableMapOf<String, Any>(
                    "memberName" to cleanName,
                    "dueAmountBdt" to safeDue,
                    "status" to nextStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (emailLower.isNotBlank()) prevUpdates["memberEmail"] = emailLower
                batch.update(prevRef, prevUpdates)
            }

            batch.commit().await()
            Result.success(memberRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMemberStatus(committeeId: String, memberId: String, nextStatus: MemberStatus): Result<Unit> {
        val path = "committees/$committeeId/members/$memberId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf("status" to nextStatus.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun importMembersBatch(
        committeeId: String,
        rows: List<ImportedMemberRow>,
        startingCount: Int
    ): Result<Int> {
        return try {
            requireUserId()
            var imported = 0
            rows.forEachIndexed { idx, row ->
                val memberRef = db.collection("committees").document(committeeId).collection("members").document()
                val category = safeEnum(row.category, MemberCategory.GENERAL)
                val code = "MEM-${1001 + startingCount + idx}"
                memberRef.set(
                    mapOf(
                        "committeeId" to committeeId,
                        "memberCode" to code,
                        "fullName" to row.fullName.take(120),
                        "category" to category.name,
                        "monthlyContribution" to row.monthlyContribution.coerceAtLeast(0L),
                        "joiningDateStr" to DhakaTime.todayDateStr(),
                        "status" to MemberStatus.ACTIVE.name,
                        "approvedForSupport" to (category == MemberCategory.POOR || category == MemberCategory.EXTREMELY_POOR),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                db.collection("committees").document(committeeId).collection("member_contacts").document(memberRef.id).set(
                    mapOf(
                        "committeeId" to committeeId,
                        "memberId" to memberRef.id,
                        "category" to category.name,
                        "mobile" to row.mobile.take(30),
                        "whatsapp" to row.mobile.take(30),
                        "email" to "",
                        "address" to row.address.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                imported++
            }
            if (imported > 0) {
                db.collection("committees").document(committeeId).update(
                    mapOf(
                        "memberCount" to FieldValue.increment(imported.toLong()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(imported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "committees/$committeeId/members")
            Result.failure(e)
        }
    }

    suspend fun generateMonthlyDues(
        committeeId: String,
        monthKey: String,
        members: List<Member>,
        existingContributions: List<MonthlyContribution>,
        collectorName: String
    ): Result<Int> {
        val path = "committees/$committeeId/contributions"
        return try {
            val uid = requireUserId()
            val monthLabel = DhakaTime.monthLabelBn(monthKey)
            val existingKeys = existingContributions.map { "${it.memberId}_${it.monthKey}" }.toSet()
            var createdCount = 0
            members.filter { it.status == MemberStatus.ACTIVE.name && it.monthlyContribution > 0L }.forEach { member ->
                val docId = "${member.id}_$monthKey"
                if (!existingKeys.contains(docId)) {
                    val payload = mapOf(
                        "committeeId" to committeeId,
                        "memberId" to member.id,
                        "memberCode" to member.memberCode,
                        "memberName" to member.fullName,
                        "monthKey" to monthKey,
                        "monthLabel" to monthLabel,
                        "dueAmountBdt" to member.monthlyContribution,
                        "paidAmountBdt" to 0L,
                        "status" to ContributionStatus.UNPAID.name,
                        "receiptNumber" to "",
                        "paymentDateStr" to "",
                        "paymentMethod" to PaymentMethod.NONE.name,
                        "collectorName" to collectorName.ifBlank { "কমিটি অ্যাডমিন" },
                        "collectorUid" to uid,
                        "memberEmail" to member.linkedEmail?.takeIf { it.isNotBlank() },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    db.collection("committees").document(committeeId)
                        .collection("contributions").document(docId)
                        .set(payload)
                        .await()
                    createdCount++
                }
            }
            Result.success(createdCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordContributionPayment(
        committeeId: String,
        member: Member,
        monthKey: String,
        existingContribution: MonthlyContribution?,
        additionalPaidBdt: Long,
        paymentMethod: PaymentMethod,
        collectorName: String
    ): Result<MonthlyContribution> {
        val docId = existingContribution?.id?.takeIf { it.isNotBlank() } ?: "${member.id}_$monthKey"
        val path = "committees/$committeeId/contributions/$docId"
        return try {
            val uid = requireUserId()
            val due = existingContribution?.dueAmountBdt ?: member.monthlyContribution
            val prevPaid = existingContribution?.paidAmountBdt ?: 0L
            val actualAdded = additionalPaidBdt.coerceIn(0L, (due - prevPaid).coerceAtLeast(0L))
            val newPaid = (prevPaid + actualAdded).coerceIn(0L, due)
            val status = when {
                newPaid >= due -> ContributionStatus.PAID
                newPaid > 0L -> ContributionStatus.PARTIAL
                else -> ContributionStatus.UNPAID
            }
            val receiptNo = existingContribution?.receiptNumber?.takeIf { it.isNotBlank() }
                ?: "RCP-${monthKey.replace("-", "")}-${(1000..9999).random()}"
            val payDate = DhakaTime.todayDateStr()
            val monthLabel = DhakaTime.monthLabelBn(monthKey)

            val docRef = db.collection("committees").document(committeeId)
                .collection("contributions").document(docId)
            val batch = db.batch()

            if (existingContribution == null) {
                val payload = mapOf(
                    "committeeId" to committeeId,
                    "memberId" to member.id,
                    "memberCode" to member.memberCode,
                    "memberName" to member.fullName,
                    "monthKey" to monthKey,
                    "monthLabel" to monthLabel,
                    "dueAmountBdt" to due,
                    "paidAmountBdt" to newPaid,
                    "status" to status.name,
                    "receiptNumber" to receiptNo,
                    "paymentDateStr" to payDate,
                    "paymentMethod" to paymentMethod.name,
                    "collectorName" to collectorName.ifBlank { "কমিটি অ্যাডমিন" },
                    "collectorUid" to uid,
                    "memberEmail" to member.linkedEmail?.takeIf { it.isNotBlank() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(docRef, payload)
            } else {
                batch.update(
                    docRef,
                    mapOf(
                        "paidAmountBdt" to newPaid,
                        "status" to status.name,
                        "receiptNumber" to receiptNo,
                        "paymentDateStr" to payDate,
                        "paymentMethod" to paymentMethod.name,
                        "collectorName" to collectorName.ifBlank { "কমিটি অ্যাডমিন" },
                        "collectorUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (actualAdded > 0L) {
                val channel = when (paymentMethod) {
                    PaymentMethod.BKASH -> PaymentChannel.BKASH
                    PaymentMethod.NAGAD -> PaymentChannel.NAGAD
                    PaymentMethod.BANK -> PaymentChannel.BANK
                    else -> PaymentChannel.CASH
                }
                val currentMonth = DhakaTime.currentMonthKey()
                val isPrevDue = monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY || DhakaTime.isPastMonth(monthKey, currentMonth)
                val isAdvance = DhakaTime.isFutureMonth(monthKey, currentMonth)
                val txCategory = when {
                    isPrevDue -> "বকেয়া চাঁদা আদায়"
                    isAdvance -> "অগ্রিম চাঁদা"
                    else -> "মাসিক চাঁদা"
                }
                val txRef = db.collection("committees").document(committeeId).collection("transactions").document()
                val txPayload = mapOf(
                    "committeeId" to committeeId,
                    "type" to TransactionType.INCOME.name,
                    "category" to txCategory,
                    "title" to "${member.fullName} — $monthLabel",
                    "amountBdt" to actualAdded,
                    "paymentChannel" to channel.name,
                    "transactionDateStr" to payDate,
                    "monthKey" to DhakaTime.parseMonthKey(payDate),
                    "donorOrPayeeName" to member.fullName,
                    "receiptNumber" to receiptNo,
                    "recordedByName" to collectorName.ifBlank { "কমিটি অ্যাডমিন" },
                    "recordedByUid" to uid,
                    "notes" to "সদস্য কোড: ${member.memberCode}",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(txRef, txPayload)
            }

            batch.commit().await()

            Result.success(
                MonthlyContribution(
                    id = docId,
                    committeeId = committeeId,
                    memberId = member.id,
                    memberCode = member.memberCode,
                    memberName = member.fullName,
                    monthKey = monthKey,
                    monthLabel = monthLabel,
                    dueAmountBdt = due,
                    paidAmountBdt = newPaid,
                    status = status.name,
                    receiptNumber = receiptNo,
                    paymentDateStr = payDate,
                    paymentMethod = paymentMethod.name,
                    collectorName = collectorName,
                    collectorUid = uid,
                    memberEmail = member.linkedEmail
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMultiMonthContributionPayment(
        committeeId: String,
        member: Member,
        requests: List<MonthPaymentRequest>,
        paymentMethod: PaymentMethod,
        collectorName: String
    ): Result<MultiMonthPaymentOutcome> {
        val sortedReqs = requests.sortedBy { it.monthKey }.filter { it.amountBdt > 0L }
        if (sortedReqs.isEmpty()) {
            return Result.failure(IllegalArgumentException("কমপক্ষে একটি বৈধ মাস নির্বাচন করুন"))
        }
        if (sortedReqs.size == 1) {
            val single = sortedReqs.first()
            return recordContributionPayment(
                committeeId = committeeId,
                member = member,
                monthKey = single.monthKey,
                existingContribution = single.existingContribution,
                additionalPaidBdt = single.amountBdt,
                paymentMethod = paymentMethod,
                collectorName = collectorName
            ).map { singleContrib ->
                val prevPaid = single.existingContribution?.paidAmountBdt ?: 0L
                val paidNow = (singleContrib.paidAmountBdt - prevPaid).coerceAtLeast(0L)
                MultiMonthPaymentOutcome(
                    summaryContribution = singleContrib,
                    items = listOf(singleContrib),
                    paidNowByMonth = mapOf(singleContrib.monthKey to paidNow)
                )
            }
        }
        val path = "committees/$committeeId/contributions"
        return try {
            val uid = requireUserId()
            val payDate = DhakaTime.todayDateStr()
            val currentMonth = DhakaTime.currentMonthKey()
            val channel = when (paymentMethod) {
                PaymentMethod.BKASH -> PaymentChannel.BKASH
                PaymentMethod.NAGAD -> PaymentChannel.NAGAD
                PaymentMethod.BANK -> PaymentChannel.BANK
                else -> PaymentChannel.CASH
            }
            val batch = db.batch()
            val batchRoot = "RCP-${payDate.replace("-", "")}-${(1000..9999).random()}"
            val effectiveCollector = collectorName.ifBlank { "কমিটি অ্যাডমিন" }
            val paidMonthLabels = mutableListOf<String>()
            val recordedItems = mutableListOf<MonthlyContribution>()
            val paidNowByMonth = linkedMapOf<String, Long>()
            var totalDueSum = 0L
            var totalAddedNowSum = 0L

            sortedReqs.forEachIndexed { idx, req ->
                val existing = req.existingContribution
                val docId = existing?.id?.takeIf { it.isNotBlank() } ?: "${member.id}_${req.monthKey}"
                val due = existing?.dueAmountBdt ?: if (req.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) 0L else member.monthlyContribution
                val prevPaid = existing?.paidAmountBdt ?: 0L
                val actualAdded = req.amountBdt.coerceIn(0L, (due - prevPaid).coerceAtLeast(0L))
                if (actualAdded <= 0L) return@forEachIndexed
                val newPaid = (prevPaid + actualAdded).coerceIn(0L, due)
                val status = when {
                    newPaid >= due -> ContributionStatus.PAID
                    newPaid > 0L -> ContributionStatus.PARTIAL
                    else -> ContributionStatus.UNPAID
                }
                val receiptNo = "$batchRoot-${idx + 1}"
                val monthLabel = DhakaTime.monthLabelBn(req.monthKey)
                paidMonthLabels.add(monthLabel)
                paidNowByMonth[req.monthKey] = actualAdded
                totalDueSum += due
                totalAddedNowSum += actualAdded

                val docRef = db.collection("committees").document(committeeId)
                    .collection("contributions").document(docId)
                if (existing == null) {
                    val payload = mapOf(
                        "committeeId" to committeeId,
                        "memberId" to member.id,
                        "memberCode" to member.memberCode,
                        "memberName" to member.fullName,
                        "monthKey" to req.monthKey,
                        "monthLabel" to monthLabel,
                        "dueAmountBdt" to due,
                        "paidAmountBdt" to newPaid,
                        "status" to status.name,
                        "receiptNumber" to receiptNo,
                        "paymentDateStr" to payDate,
                        "paymentMethod" to paymentMethod.name,
                        "collectorName" to effectiveCollector,
                        "collectorUid" to uid,
                        "memberEmail" to member.linkedEmail?.takeIf { it.isNotBlank() },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(docRef, payload)
                } else {
                    batch.update(
                        docRef,
                        mapOf(
                            "paidAmountBdt" to newPaid,
                            "status" to status.name,
                            "receiptNumber" to receiptNo,
                            "paymentDateStr" to payDate,
                            "paymentMethod" to paymentMethod.name,
                            "collectorName" to effectiveCollector,
                            "collectorUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                recordedItems.add(
                    MonthlyContribution(
                        id = docId,
                        committeeId = committeeId,
                        memberId = member.id,
                        memberCode = member.memberCode,
                        memberName = member.fullName,
                        monthKey = req.monthKey,
                        monthLabel = monthLabel,
                        dueAmountBdt = due,
                        paidAmountBdt = newPaid,
                        status = status.name,
                        receiptNumber = receiptNo,
                        paymentDateStr = payDate,
                        paymentMethod = paymentMethod.name,
                        collectorName = effectiveCollector,
                        collectorUid = uid,
                        memberEmail = member.linkedEmail
                    )
                )

                val isPrevDue = req.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY ||
                    DhakaTime.isPastMonth(req.monthKey, currentMonth)
                val isAdvance = DhakaTime.isFutureMonth(req.monthKey, currentMonth)
                val txCategory = when {
                    isPrevDue -> "বকেয়া চাঁদা আদায়"
                    isAdvance -> "অগ্রিম চাঁদা"
                    else -> "মাসিক চাঁদা"
                }
                val txRef = db.collection("committees").document(committeeId).collection("transactions").document()
                val txPayload = mapOf(
                    "committeeId" to committeeId,
                    "type" to TransactionType.INCOME.name,
                    "category" to txCategory,
                    "title" to "${member.fullName} — $monthLabel",
                    "amountBdt" to actualAdded,
                    "paymentChannel" to channel.name,
                    "transactionDateStr" to payDate,
                    "monthKey" to DhakaTime.parseMonthKey(payDate),
                    "donorOrPayeeName" to member.fullName,
                    "receiptNumber" to receiptNo,
                    "recordedByName" to effectiveCollector,
                    "recordedByUid" to uid,
                    "notes" to "সদস্য কোড: ${member.memberCode} (${sortedReqs.size} মাস একত্রে)",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(txRef, txPayload)
            }

            if (recordedItems.isEmpty()) {
                return Result.failure(IllegalArgumentException("নির্বাচিত মাসগুলো ইতিমধ্যে পরিশোধিত"))
            }

            batch.commit().await()

            val summaryContribution = MonthlyContribution(
                id = "${member.id}_multi",
                committeeId = committeeId,
                memberId = member.id,
                memberCode = member.memberCode,
                memberName = member.fullName,
                monthKey = recordedItems.first().monthKey,
                monthLabel = paidMonthLabels.joinToString(", "),
                dueAmountBdt = totalDueSum,
                paidAmountBdt = totalAddedNowSum,
                status = if (recordedItems.all { it.statusEnum == ContributionStatus.PAID }) {
                    ContributionStatus.PAID.name
                } else {
                    ContributionStatus.PARTIAL.name
                },
                receiptNumber = if (recordedItems.size > 1) "$batchRoot (${recordedItems.size} মাস)" else recordedItems.first().receiptNumber,
                paymentDateStr = payDate,
                paymentMethod = paymentMethod.name,
                collectorName = effectiveCollector,
                collectorUid = uid,
                memberEmail = member.linkedEmail
            )

            Result.success(
                MultiMonthPaymentOutcome(
                    summaryContribution = summaryContribution,
                    items = recordedItems,
                    paidNowByMonth = paidNowByMonth
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        committeeId: String,
        type: TransactionType,
        category: String,
        title: String,
        amountBdt: Long,
        channel: PaymentChannel,
        transactionDateStr: String,
        donorOrPayeeName: String,
        receiptNumber: String,
        recordedByName: String,
        notes: String?
    ): Result<Unit> {
        val path = "committees/$committeeId/transactions"
        return try {
            val uid = requireUserId()
            val dateStr = transactionDateStr.ifBlank { DhakaTime.todayDateStr() }
            val monthKey = DhakaTime.parseMonthKey(dateStr)
            val ref = db.collection("committees").document(committeeId).collection("transactions").document()
            val payload = mapOf(
                "committeeId" to committeeId,
                "type" to type.name,
                "category" to category.trim(),
                "title" to title.trim(),
                "amountBdt" to amountBdt,
                "paymentChannel" to channel.name,
                "transactionDateStr" to dateStr,
                "monthKey" to monthKey,
                "donorOrPayeeName" to donorOrPayeeName.trim(),
                "receiptNumber" to receiptNumber.ifBlank { "TX-${(10000..99999).random()}" },
                "recordedByName" to recordedByName.ifBlank { "কমিটি অ্যাডমিন" },
                "recordedByUid" to uid,
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(committeeId: String, tx: CommitteeTransaction): Result<Unit> {
        val path = "committees/$committeeId/transactions/${tx.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.document(path))

            if (tx.receiptNumber.isNotBlank() &&
                (tx.category == "মাসিক চাঁদা" || tx.category == "বকেয়া চাঁদা আদায়" || tx.category == "অগ্রিম চাঁদা")
            ) {
                val matchingSnap = db.collection("committees").document(committeeId)
                    .collection("contributions")
                    .whereEqualTo("receiptNumber", tx.receiptNumber)
                    .get()
                    .await()
                val firstDoc = matchingSnap.documents.firstOrNull()
                if (firstDoc != null) {
                    val contrib = firstDoc.toObject(MonthlyContribution::class.java)
                    if (contrib != null) {
                        val revertedPaid = (contrib.paidAmountBdt - tx.amountBdt).coerceAtLeast(0L)
                        val revertedStatus = when {
                            revertedPaid >= contrib.dueAmountBdt && contrib.dueAmountBdt > 0L -> ContributionStatus.PAID
                            revertedPaid > 0L -> ContributionStatus.PARTIAL
                            else -> ContributionStatus.UNPAID
                        }
                        batch.update(
                            firstDoc.reference,
                            mapOf(
                                "paidAmountBdt" to revertedPaid,
                                "status" to revertedStatus.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun publishNotice(
        committeeId: String,
        title: String,
        body: String,
        noticeType: NoticeType,
        pinned: Boolean,
        authorName: String
    ): Result<Unit> {
        val path = "committees/$committeeId/notices"
        return try {
            val uid = requireUserId()
            db.collection("committees").document(committeeId).collection("notices").document().set(
                mapOf(
                    "committeeId" to committeeId,
                    "title" to title.trim(),
                    "body" to body.trim(),
                    "noticeType" to noticeType.name,
                    "publishDateStr" to DhakaTime.todayDateStr(),
                    "pinned" to pinned,
                    "authorName" to authorName.ifBlank { "কমিটি অ্যাডমিন" },
                    "authorUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitCollectionForApproval(
        committeeId: String,
        member: Member,
        requests: List<MonthPaymentRequest>,
        paymentMethod: PaymentMethod,
        collectorName: String,
        collectorEmail: String,
        notes: String? = null
    ): Result<Unit> {
        val sortedReqs = requests.sortedBy { it.monthKey }.filter { it.amountBdt > 0L }
        if (sortedReqs.isEmpty()) {
            return Result.failure(IllegalArgumentException("কমপক্ষে একটি বৈধ মাস ও পরিমাণ নির্বাচন করুন"))
        }
        val docRef = db.collection("committees").document(committeeId)
            .collection("collection_submissions").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val encoded = CollectionSubmissionCodec.encodeMonthAmounts(
                sortedReqs.map { it.monthKey to it.amountBdt }
            )
            if (encoded.length < 3) {
                return Result.failure(IllegalArgumentException("অবৈধ মাসের তথ্য"))
            }
            val currentMonth = DhakaTime.currentMonthKey()
            val summaryText = sortedReqs.joinToString(", ") { req ->
                val tag = when {
                    req.monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY -> "পূর্বের বকেয়া"
                    DhakaTime.isPastMonth(req.monthKey, currentMonth) -> "বকেয়া"
                    DhakaTime.isFutureMonth(req.monthKey, currentMonth) -> "অগ্রিম"
                    else -> "চলতি"
                }
                "${DhakaTime.monthLabelBn(req.monthKey)} [$tag] (${CurrencyFmt.formatBdt(req.amountBdt)})"
            }.take(2000)
            val totalAmt = sortedReqs.sumOf { it.amountBdt }.coerceIn(1L, 50_000_000L)
            val payload = mapOf(
                "committeeId" to committeeId,
                "memberId" to member.id,
                "memberCode" to member.memberCode.ifBlank { "MEM" }.take(40),
                "memberName" to member.fullName.ifBlank { "সদস্য" }.take(120),
                "memberEmail" to member.linkedEmail?.trim()?.lowercase()?.takeIf { it.isNotBlank() }?.take(160),
                "encodedMonthAmounts" to encoded.take(2000),
                "monthDetailsSummary" to summaryText,
                "monthCount" to sortedReqs.size.toLong().coerceIn(1L, 60L),
                "totalAmountBdt" to totalAmt,
                "paymentMethod" to paymentMethod.name,
                "collectionDateStr" to DhakaTime.todayDateStr(),
                "collectorName" to collectorName.ifBlank { "কালেকশনম্যান" }.trim().take(120),
                "collectorEmail" to collectorEmail.trim().lowercase().take(160),
                "collectorUid" to uid,
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "approvalStatus" to RequestApprovalStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewCollectionSubmission(
        committeeId: String,
        submission: ContributionCollectionSubmission,
        approve: Boolean,
        reviewerName: String,
        rejectionReason: String? = null
    ): Result<String> {
        val subRef = db.collection("committees").document(committeeId)
            .collection("collection_submissions").document(submission.id)
        val path = subRef.path
        return try {
            val uid = requireUserId()
            val cleanReviewer = reviewerName.ifBlank { "কমিটি অ্যাডমিন" }.trim().take(120)
            if (!approve) {
                subRef.update(
                    mapOf(
                        "approvalStatus" to RequestApprovalStatus.REJECTED.name,
                        "reviewedByName" to cleanReviewer,
                        "reviewedByUid" to uid,
                        "rejectionReason" to (rejectionReason?.trim()?.takeIf { it.isNotEmpty() }?.take(300) ?: "কমিটি অ্যাডমিন কর্তৃক বাতিল"),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success("")
            }

            val parsedEntries = CollectionSubmissionCodec.decodeMonthAmounts(submission.encodedMonthAmounts)
                .sortedBy { it.first }
            if (parsedEntries.isEmpty()) {
                return Result.failure(IllegalArgumentException("রিকোয়েস্টে কোনো বৈধ মাসের তথ্য পাওয়া যায়নি"))
            }

            val memberSnap = db.collection("committees").document(committeeId)
                .collection("members").document(submission.memberId).get().await()
            val member = memberSnap.toObject(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val existingSnap = db.collection("committees").document(committeeId)
                .collection("contributions")
                .whereEqualTo("memberId", submission.memberId)
                .get()
                .await()
            val existingByMonth = existingSnap.toObjects(
                MonthlyContribution::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).associateBy { it.monthKey }

            val payDate = submission.collectionDateStr.ifBlank { DhakaTime.todayDateStr() }
            val currentMonth = DhakaTime.currentMonthKey()
            val paymentMethod = submission.methodEnum
            val channel = when (paymentMethod) {
                PaymentMethod.BKASH -> PaymentChannel.BKASH
                PaymentMethod.NAGAD -> PaymentChannel.NAGAD
                PaymentMethod.BANK -> PaymentChannel.BANK
                else -> PaymentChannel.CASH
            }
            val effectiveCollectorLabel = submission.collectorName.ifBlank { "কালেকশনম্যান" }.take(120)
            val batchRoot = "RCP-${payDate.replace("-", "")}-${(1000..9999).random()}"
            val batch = db.batch()
            val createdReceipts = mutableListOf<String>()

            parsedEntries.forEachIndexed { idx, (monthKey, requestedAmt) ->
                val existing = existingByMonth[monthKey]
                val docId = existing?.id?.takeIf { it.isNotBlank() } ?: "${submission.memberId}_$monthKey"
                val baseMonthly = member?.monthlyContribution ?: requestedAmt
                val due = existing?.dueAmountBdt ?: if (monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY) {
                    requestedAmt
                } else {
                    maxOf(baseMonthly, requestedAmt)
                }
                val prevPaid = existing?.paidAmountBdt ?: 0L
                val actualAdded = requestedAmt.coerceIn(0L, (due - prevPaid).coerceAtLeast(0L))
                if (actualAdded <= 0L) return@forEachIndexed

                val newPaid = (prevPaid + actualAdded).coerceIn(0L, due)
                val status = when {
                    newPaid >= due -> ContributionStatus.PAID
                    newPaid > 0L -> ContributionStatus.PARTIAL
                    else -> ContributionStatus.UNPAID
                }
                val receiptNo = if (parsedEntries.size == 1) {
                    existing?.receiptNumber?.takeIf { it.isNotBlank() }
                        ?: "RCP-${monthKey.replace("-", "")}-${(1000..9999).random()}"
                } else {
                    "$batchRoot-${idx + 1}"
                }
                createdReceipts.add(receiptNo)
                val monthLabel = DhakaTime.monthLabelBn(monthKey)
                val docRef = db.collection("committees").document(committeeId)
                    .collection("contributions").document(docId)
                val effectiveEmail = submission.memberEmail?.takeIf { it.isNotBlank() }
                    ?: member?.linkedEmail?.takeIf { it.isNotBlank() }

                if (existing == null) {
                    val payload = mapOf(
                        "committeeId" to committeeId,
                        "memberId" to submission.memberId,
                        "memberCode" to submission.memberCode,
                        "memberName" to submission.memberName,
                        "monthKey" to monthKey,
                        "monthLabel" to monthLabel,
                        "dueAmountBdt" to due,
                        "paidAmountBdt" to newPaid,
                        "status" to status.name,
                        "receiptNumber" to receiptNo,
                        "paymentDateStr" to payDate,
                        "paymentMethod" to paymentMethod.name,
                        "collectorName" to effectiveCollectorLabel,
                        "collectorUid" to uid,
                        "memberEmail" to effectiveEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                    batch.set(docRef, payload)
                } else {
                    batch.update(
                        docRef,
                        mapOf(
                            "paidAmountBdt" to newPaid,
                            "status" to status.name,
                            "receiptNumber" to receiptNo,
                            "paymentDateStr" to payDate,
                            "paymentMethod" to paymentMethod.name,
                            "collectorName" to effectiveCollectorLabel,
                            "collectorUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val isPrevDue = monthKey == BillingLedgerKeys.PREVIOUS_DUE_MONTH_KEY ||
                    DhakaTime.isPastMonth(monthKey, currentMonth)
                val isAdvance = DhakaTime.isFutureMonth(monthKey, currentMonth)
                val txCategory = when {
                    isPrevDue -> "বকেয়া চাঁদা আদায়"
                    isAdvance -> "অগ্রিম চাঁদা"
                    else -> "মাসিক চাঁদা"
                }
                val txRef = db.collection("committees").document(committeeId).collection("transactions").document()
                val txPayload = mapOf(
                    "committeeId" to committeeId,
                    "type" to TransactionType.INCOME.name,
                    "category" to txCategory,
                    "title" to "${submission.memberName} — $monthLabel",
                    "amountBdt" to actualAdded,
                    "paymentChannel" to channel.name,
                    "transactionDateStr" to payDate,
                    "monthKey" to DhakaTime.parseMonthKey(payDate),
                    "donorOrPayeeName" to submission.memberName,
                    "receiptNumber" to receiptNo,
                    "recordedByName" to "$effectiveCollectorLabel (অনুমোদিত: $cleanReviewer)".take(120),
                    "recordedByUid" to uid,
                    "notes" to "সদস্য কোড: ${submission.memberCode} • কালেকশন অনুমোদিত",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(txRef, txPayload)
            }

            if (createdReceipts.isEmpty()) {
                return Result.failure(IllegalArgumentException("নির্বাচিত মাসগুলো ইতিমধ্যে পরিশোধিত হয়েছে"))
            }

            val finalReceiptSummary = if (createdReceipts.size > 1) {
                "$batchRoot (${createdReceipts.size} মাস)"
            } else {
                createdReceipts.first()
            }

            batch.update(
                subRef,
                mapOf(
                    "approvalStatus" to RequestApprovalStatus.APPROVED.name,
                    "reviewedByName" to cleanReviewer,
                    "reviewedByUid" to uid,
                    "receiptNumber" to finalReceiptSummary.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(finalReceiptSummary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteCommitteeMemberByEmail(
        committeeId: String,
        committeeName: String,
        email: String,
        fullName: String,
        memberId: String?,
        inviteRole: CommitteeInviteRole,
        canViewPoorContacts: Boolean
    ): Result<Unit> {
        val emailLower = email.trim().lowercase()
        val path = "role_assignments/$emailLower"
        return try {
            val uid = requireUserId()
            val effectiveCanViewPoor = canViewPoorContacts || inviteRole == CommitteeInviteRole.COLLECTOR
            val payload = mapOf(
                "email" to emailLower,
                "role" to UserRole.MEMBER.name,
                "inviteRole" to inviteRole.name,
                "committeeId" to committeeId,
                "committeeName" to committeeName,
                "memberId" to memberId?.takeIf { it.isNotBlank() },
                "fullName" to fullName.trim().take(120),
                "canViewPoorContacts" to effectiveCanViewPoor,
                "assignedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("role_assignments").document(emailLower).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeRoleAssignment(email: String): Result<Unit> {
        val emailLower = email.trim().lowercase()
        val path = "role_assignments/$emailLower"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCommitteeOfficial(
        committeeId: String,
        existing: CommitteeOfficial?,
        fullName: String,
        designation: String,
        mobile: String,
        linkedMemberId: String?,
        displayOrder: Long
    ): Result<Unit> {
        val col = db.collection("committees").document(committeeId).collection("committee_officials")
        val docRef = if (existing == null) col.document() else col.document(existing.id)
        val path = docRef.path
        return try {
            requireUserId()
            val safeOrder = displayOrder.coerceIn(0L, 10_000L)
            if (existing == null) {
                val payload = mapOf(
                    "committeeId" to committeeId,
                    "fullName" to fullName.trim().take(120),
                    "designation" to designation.trim().take(100),
                    "mobile" to mobile.trim().take(30),
                    "linkedMemberId" to linkedMemberId?.takeIf { it.isNotBlank() }?.take(128),
                    "displayOrder" to safeOrder,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to fullName.trim().take(120),
                    "designation" to designation.trim().take(100),
                    "mobile" to mobile.trim().take(30),
                    "displayOrder" to safeOrder,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!linkedMemberId.isNullOrBlank()) {
                    updates["linkedMemberId"] = linkedMemberId.take(128)
                }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existing == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCommitteeOfficial(committeeId: String, officialId: String): Result<Unit> {
        val path = "committees/$committeeId/committee_officials/$officialId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
