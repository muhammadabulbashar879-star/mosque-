package com.example.data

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

class SuperAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireSuperUser(): Pair<String, String> {
        val user = auth.currentUser ?: throw IllegalStateException("অপ্রমাণিত সেশন")
        return user.uid to (user.email ?: "").lowercase()
    }

    fun observeAllCommittees(): Flow<List<Committee>> = flow {
        requireSuperUser()
        emitAll(
            db.collection("committees")
                .snapshots()
                .map { it.toObjects(Committee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeAllPackages(): Flow<List<SubscriptionPackage>> = flow {
        requireSuperUser()
        emitAll(
            db.collection("subscription_packages")
                .snapshots()
                .map { it.toObjects(SubscriptionPackage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeSubscriptionPayments(): Flow<List<SubscriptionPayment>> = flow {
        requireSuperUser()
        emitAll(
            db.collection("subscription_payments")
                .snapshots()
                .map { it.toObjects(SubscriptionPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeAllSubscriptionRequests(): Flow<List<SubscriptionRequest>> = flow {
        requireSuperUser()
        emitAll(
            db.collection("subscription_requests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<SubscriptionRequest> {
                                when (it.approvalEnum) {
                                    RequestApprovalStatus.PENDING -> 0
                                    RequestApprovalStatus.APPROVED -> 1
                                    RequestApprovalStatus.REJECTED -> 2
                                }
                            }.thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
        )
    }

    fun observeAllAnnouncements(): Flow<List<GlobalAnnouncement>> = flow {
        requireSuperUser()
        emitAll(
            db.collection("global_announcements")
                .snapshots()
                .map { it.toObjects(GlobalAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeAllAds(): Flow<List<GlobalAd>> = flow {
        requireSuperUser()
        emitAll(
            db.collection("global_ads")
                .snapshots()
                .map { it.toObjects(GlobalAd::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeAdminLogs(): Flow<List<AdminLog>> = flow {
        requireSuperUser()
        emitAll(
            db.collection("admin_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        )
    }

    private suspend fun writeLog(action: String, targetCommitteeId: String?, details: String) {
        val (uid, email) = requireSuperUser()
        val payload = mapOf(
            "actorUid" to uid,
            "actorEmail" to email,
            "action" to action,
            "targetCommitteeId" to targetCommitteeId,
            "details" to details,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("admin_logs").document().set(payload).await()
    }

    suspend fun ensureDefaultPackagesExist(): Result<Unit> {
        return try {
            requireSuperUser()
            val existing = db.collection("subscription_packages").limit(1).get().await()
            if (existing.isEmpty) {
                val defaults = listOf(
                    mapOf(
                        "name" to "মাসিক স্ট্যান্ডার্ড",
                        "billingCycle" to BillingCycle.MONTHLY.name,
                        "priceBdt" to 500L,
                        "durationDays" to 30L,
                        "maxMembers" to 500L,
                        "description" to "৫০০ সদস্য পর্যন্ত মসজিদ ও গোরস্থান ব্যবস্থাপনা",
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    mapOf(
                        "name" to "বার্ষিক প্রিমিয়াম",
                        "billingCycle" to BillingCycle.ANNUAL.name,
                        "priceBdt" to 5000L,
                        "durationDays" to 365L,
                        "maxMembers" to 5000L,
                        "description" to "২ মাস ফ্রি সহ আনলিমিটেড রিপোর্ট ও রশিদ",
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                defaults.forEach { payload ->
                    db.collection("subscription_packages").document().set(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "subscription_packages")
            Result.failure(e)
        }
    }

    suspend fun createOrUpdateCommittee(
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
        accountStatus: AccountStatus,
        packageItem: SubscriptionPackage?
    ): Result<String> {
        val emailLower = adminEmail.trim().lowercase()
        var docPath = "committees"
        return try {
            val (uid, _) = requireSuperUser()
            val docRef = if (committeeId.isNullOrBlank()) {
                db.collection("committees").document()
            } else {
                db.collection("committees").document(committeeId)
            }
            docPath = docRef.path
            val durationDays = packageItem?.durationDays ?: 14L
            val expiryMs = System.currentTimeMillis() + durationDays * 24L * 3600L * 1000L

            if (committeeId.isNullOrBlank()) {
                val code = "COM-${(1000..9999).random()}"
                val payload = mapOf(
                    "committeeCode" to code,
                    "name" to name.trim(),
                    "committeeType" to type.name,
                    "district" to district.trim(),
                    "upazila" to upazila.trim(),
                    "unionName" to unionName.trim(),
                    "fullAddress" to fullAddress.trim(),
                    "chairmanName" to chairmanName.trim(),
                    "secretaryName" to secretaryName.trim(),
                    "mobile" to mobile.trim(),
                    "email" to emailLower,
                    "ownerUid" to uid,
                    "adminEmail" to emailLower,
                    "accountStatus" to accountStatus.name,
                    "packageId" to packageItem?.id,
                    "packageName" to (packageItem?.name ?: "ফ্রি ট্রায়াল"),
                    "billingCycle" to (packageItem?.billingCycle ?: BillingCycle.TRIAL.name),
                    "subscriptionFeeBdt" to (packageItem?.priceBdt ?: 0L),
                    "outstandingSubscriptionBdt" to (packageItem?.priceBdt ?: 0L),
                    "subscriptionExpiryMs" to expiryMs,
                    "gracePeriodDays" to 7L,
                    "memberCount" to 0L,
                    "registeredDateStr" to DhakaTime.todayDateStr(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                writeLog("CREATE_COMMITTEE", docRef.id, "নতুন কমিটি তৈরি: $name ($code)")
            } else {
                val updates = mapOf(
                    "name" to name.trim(),
                    "committeeType" to type.name,
                    "district" to district.trim(),
                    "upazila" to upazila.trim(),
                    "unionName" to unionName.trim(),
                    "fullAddress" to fullAddress.trim(),
                    "chairmanName" to chairmanName.trim(),
                    "secretaryName" to secretaryName.trim(),
                    "mobile" to mobile.trim(),
                    "email" to emailLower,
                    "adminEmail" to emailLower,
                    "accountStatus" to accountStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
                writeLog("UPDATE_COMMITTEE", docRef.id, "কমিটি তথ্য হালনাগাদ: $name")
            }

            if (emailLower.contains("@")) {
                assignCommitteeAdminEmail(docRef.id, name.trim(), emailLower, secretaryName.ifBlank { chairmanName })
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun assignCommitteeAdminEmail(
        committeeId: String,
        committeeName: String,
        email: String,
        fullName: String
    ): Result<Unit> {
        val emailLower = email.trim().lowercase()
        val path = "role_assignments/$emailLower"
        return try {
            val (uid, _) = requireSuperUser()
            val payload = mapOf(
                "email" to emailLower,
                "role" to UserRole.COMMITTEE_ADMIN.name,
                "committeeId" to committeeId,
                "committeeName" to committeeName,
                "fullName" to fullName.ifBlank { "কমিটি অ্যাডমিন" },
                "canViewPoorContacts" to true,
                "assignedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("role_assignments").document(emailLower).set(payload).await()
            db.collection("committees").document(committeeId).update(
                mapOf("adminEmail" to emailLower, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            writeLog("ASSIGN_ADMIN", committeeId, "অ্যাডমিন নির্ধারণ: $emailLower")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommitteeStatus(committeeId: String, status: AccountStatus): Result<Unit> {
        val path = "committees/$committeeId"
        return try {
            requireSuperUser()
            db.collection("committees").document(committeeId).update(
                mapOf("accountStatus" to status.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            writeLog("STATUS_${status.name}", committeeId, "কমিটির অবস্থা পরিবর্তন: ${status.bnLabel}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveSubscriptionPackage(
        packageId: String?,
        name: String,
        cycle: BillingCycle,
        priceBdt: Long,
        durationDays: Long,
        maxMembers: Long,
        description: String,
        active: Boolean
    ): Result<Unit> {
        var path = "subscription_packages"
        return try {
            requireSuperUser()
            val ref = if (packageId.isNullOrBlank()) {
                db.collection("subscription_packages").document()
            } else {
                db.collection("subscription_packages").document(packageId)
            }
            path = ref.path
            if (packageId.isNullOrBlank()) {
                ref.set(
                    mapOf(
                        "name" to name.trim(),
                        "billingCycle" to cycle.name,
                        "priceBdt" to priceBdt,
                        "durationDays" to durationDays,
                        "maxMembers" to maxMembers,
                        "description" to description.trim(),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeLog("CREATE_PACKAGE", null, "নতুন প্যাকেজ: $name (৳$priceBdt)")
            } else {
                ref.update(
                    mapOf(
                        "name" to name.trim(),
                        "billingCycle" to cycle.name,
                        "priceBdt" to priceBdt,
                        "durationDays" to durationDays,
                        "maxMembers" to maxMembers,
                        "description" to description.trim(),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeLog("UPDATE_PACKAGE", null, "প্যাকেজ হালনাগাদ: $name (৳$priceBdt)")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSubscriptionPaymentAndExtend(
        committee: Committee,
        pkg: SubscriptionPackage,
        amountBdt: Long,
        paymentReference: String,
        paymentMethod: String,
        notes: String?
    ): Result<Unit> {
        val path = "subscription_payments"
        return try {
            val (uid, _) = requireSuperUser()
            val baseMs = maxOf(System.currentTimeMillis(), committee.subscriptionExpiryMs)
            val newExpiryMs = baseMs + pkg.durationDays * 24L * 3600L * 1000L
            val expiryDateStr = DhakaTime.formatMillis(newExpiryMs)
            val paymentDateStr = DhakaTime.todayDateStr()

            val payRef = db.collection("subscription_payments").document()
            val payPayload = mapOf(
                "committeeId" to committee.id,
                "committeeName" to committee.name,
                "packageId" to pkg.id,
                "packageName" to pkg.name,
                "billingCycle" to if (pkg.billingCycle == "ANNUAL") "ANNUAL" else "MONTHLY",
                "amountBdt" to amountBdt,
                "paymentReference" to paymentReference.trim(),
                "paymentMethod" to paymentMethod.trim(),
                "paymentDateStr" to paymentDateStr,
                "expiryDateStr" to expiryDateStr,
                "notes" to notes?.trim()?.takeIf { it.isNotEmpty() },
                "recordedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            payRef.set(payPayload).await()

            db.collection("committees").document(committee.id).update(
                mapOf(
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "packageId" to pkg.id,
                    "packageName" to pkg.name,
                    "billingCycle" to pkg.billingCycle,
                    "subscriptionFeeBdt" to pkg.priceBdt,
                    "outstandingSubscriptionBdt" to 0L,
                    "subscriptionExpiryMs" to newExpiryMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeLog("SUBSCRIPTION_PAYMENT", committee.id, "${committee.name}: ৳$amountBdt পেমেন্ট ($paymentReference), মেয়াদ $expiryDateStr")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun lockExpiredCommittees(committees: List<Committee>): Result<Int> {
        return try {
            requireSuperUser()
            val now = System.currentTimeMillis()
            var count = 0
            committees.forEach { c ->
                val graceEnd = c.subscriptionExpiryMs + c.gracePeriodDays * 24L * 3600L * 1000L
                if (c.accountStatus in listOf("ACTIVE", "TRIAL", "GRACE") && c.subscriptionExpiryMs in 1 until now) {
                    val nextStatus = if (now <= graceEnd) AccountStatus.GRACE else AccountStatus.EXPIRED
                    if (nextStatus.name != c.accountStatus) {
                        db.collection("committees").document(c.id).update(
                            mapOf("accountStatus" to nextStatus.name, "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                        count++
                    }
                }
            }
            if (count > 0) writeLog("LOCK_EXPIRED", null, "$count টি মেয়াদোত্তীর্ণ কমিটি রিড-অনলি মোডে নেওয়া হয়েছে")
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "committees")
            Result.failure(e)
        }
    }

    suspend fun createAnnouncement(title: String, message: String, priority: AnnouncementPriority): Result<Unit> {
        return try {
            requireSuperUser()
            db.collection("global_announcements").document().set(
                mapOf(
                    "title" to title.trim(),
                    "message" to message.trim(),
                    "priority" to priority.name,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeLog("GLOBAL_ANNOUNCEMENT", null, "নতুন গ্লোবাল ঘোষণা: $title")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "global_announcements")
            Result.failure(e)
        }
    }

    suspend fun toggleAnnouncement(id: String, active: Boolean): Result<Unit> {
        return try {
            requireSuperUser()
            db.collection("global_announcements").document(id).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "global_announcements/$id")
            Result.failure(e)
        }
    }

    suspend fun createAd(
        title: String,
        subtitle: String,
        sponsorName: String,
        ctaLabel: String,
        target: String,
        images: List<String> = emptyList()
    ): Result<Unit> {
        return try {
            requireSuperUser()
            val safeTitle = title.ifBlank { "বিজ্ঞাপন ব্যানার" }.trim().take(140)
            val safeSponsor = sponsorName.ifBlank { "মসজিদ কেয়ার" }.trim().take(100)
            val safeCta = ctaLabel.ifBlank { "বিস্তারিত" }.trim().take(40)
            if (images.isEmpty()) {
                db.collection("global_ads").document().set(
                    mapOf(
                        "title" to safeTitle,
                        "subtitle" to subtitle.trim().take(300),
                        "sponsorName" to safeSponsor,
                        "ctaLabel" to safeCta,
                        "targetPhoneOrUrl" to target.trim().take(300),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                images.forEachIndexed { idx, encodedImg ->
                    val slideTitle = if (images.size > 1) "$safeTitle (${idx + 1})" else safeTitle
                    db.collection("global_ads").document().set(
                        mapOf(
                            "title" to slideTitle.take(140),
                            "subtitle" to subtitle.trim().take(300),
                            "sponsorName" to safeSponsor,
                            "ctaLabel" to safeCta,
                            "targetPhoneOrUrl" to target.trim().take(300),
                            "imageData" to encodedImg,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            writeLog("GLOBAL_AD", null, "নতুন বিজ্ঞাপন ব্যানার: $safeTitle (${images.size.coerceAtLeast(1)}টি স্লাইড)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "global_ads")
            Result.failure(e)
        }
    }

    suspend fun toggleAd(id: String, active: Boolean): Result<Unit> {
        return try {
            requireSuperUser()
            db.collection("global_ads").document(id).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "global_ads/$id")
            Result.failure(e)
        }
    }

    suspend fun deleteAd(id: String): Result<Unit> {
        return try {
            requireSuperUser()
            db.collection("global_ads").document(id).delete().await()
            writeLog("DELETE_AD", null, "বিজ্ঞাপন ব্যানার মুছে ফেলা হয়েছে: $id")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "global_ads/$id")
            Result.failure(e)
        }
    }

    suspend fun reviewSubscriptionRequest(
        request: SubscriptionRequest,
        approve: Boolean,
        committee: Committee?,
        pkg: SubscriptionPackage?,
        rejectionReason: String? = null
    ): Result<Unit> {
        val reqPath = "subscription_requests/${request.id}"
        return try {
            val (uid, _) = requireSuperUser()
            val reqRef = db.collection("subscription_requests").document(request.id)
            if (approve) {
                val targetCommittee = committee ?: db.collection("committees")
                    .document(request.committeeId)
                    .get()
                    .await()
                    .toObject(Committee::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return Result.failure(IllegalStateException("কমিটি পাওয়া যায়নি"))

                val durationDays = pkg?.durationDays ?: if (request.billingCycle == "ANNUAL") 365L else 30L
                val baseMs = maxOf(System.currentTimeMillis(), targetCommittee.subscriptionExpiryMs)
                val newExpiryMs = baseMs + durationDays * 24L * 3600L * 1000L
                val expiryDateStr = DhakaTime.formatMillis(newExpiryMs)
                val paymentDateStr = DhakaTime.todayDateStr()

                val payRef = db.collection("subscription_payments").document()
                val payPayload = mapOf(
                    "committeeId" to targetCommittee.id,
                    "committeeName" to targetCommittee.name,
                    "packageId" to request.packageId,
                    "packageName" to request.packageName,
                    "billingCycle" to if (request.billingCycle == "ANNUAL") "ANNUAL" else "MONTHLY",
                    "amountBdt" to request.amountBdt,
                    "paymentReference" to request.transactionRef.ifBlank { "REQ-${request.id.take(6)}" },
                    "paymentMethod" to request.methodLabelBn,
                    "paymentDateStr" to paymentDateStr,
                    "expiryDateStr" to expiryDateStr,
                    "notes" to "ইউজার সেলফ-পেমেন্ট অনুমোদিত (প্রেরক: ${request.senderAccountOrMobile})",
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                payRef.set(payPayload).await()

                db.collection("committees").document(targetCommittee.id).update(
                    mapOf(
                        "accountStatus" to AccountStatus.ACTIVE.name,
                        "packageId" to request.packageId,
                        "packageName" to request.packageName,
                        "billingCycle" to if (request.billingCycle == "ANNUAL") "ANNUAL" else "MONTHLY",
                        "subscriptionFeeBdt" to request.amountBdt,
                        "outstandingSubscriptionBdt" to 0L,
                        "subscriptionExpiryMs" to newExpiryMs,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                reqRef.update(
                    mapOf(
                        "approvalStatus" to RequestApprovalStatus.APPROVED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                writeLog(
                    "APPROVE_SUBSCRIPTION_REQUEST",
                    targetCommittee.id,
                    "${targetCommittee.name}: ৳${request.amountBdt} (${request.methodLabelBn}, Ref: ${request.transactionRef}) অনুমোদিত, মেয়াদ $expiryDateStr"
                )
            } else {
                val reason = rejectionReason?.trim()?.ifBlank { "পেমেন্ট তথ্য যাচাইয়ে অমিল পাওয়া গেছে" }
                    ?: "পেমেন্ট তথ্য যাচাইয়ে অমিল পাওয়া গেছে"
                reqRef.update(
                    mapOf(
                        "approvalStatus" to RequestApprovalStatus.REJECTED.name,
                        "rejectionReason" to reason.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeLog(
                    "REJECT_SUBSCRIPTION_REQUEST",
                    request.committeeId,
                    "${request.committeeName}: ৳${request.amountBdt} রিকোয়েস্ট বাতিল ($reason)"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqPath)
            Result.failure(e)
        }
    }

    suspend fun savePlatformSettings(settings: PlatformSettings): Result<Unit> {
        return try {
            requireSuperUser()
            db.collection("platform_settings").document("global").set(
                mapOf(
                    "maintenanceMode" to settings.maintenanceMode,
                    "maintenanceMessage" to settings.maintenanceMessage.trim(),
                    "defaultGracePeriodDays" to settings.defaultGracePeriodDays,
                    "defaultTrialDays" to settings.defaultTrialDays,
                    "brandTitle" to settings.brandTitle.trim().take(120),
                    "supportPhone" to settings.supportPhone.trim().take(30),
                    "supportEmail" to settings.supportEmail.trim().take(160),
                    "referralDescription" to settings.referralDescription.trim().take(1000),
                    "termsText" to settings.termsText.trim().take(3000),
                    "privacyPolicyText" to settings.privacyPolicyText.trim().take(3000),
                    "paymentTermsText" to settings.paymentTermsText.trim().take(2000),
                    "faqsText" to settings.faqsText.trim().take(3000),
                    "aboutUsText" to settings.aboutUsText.trim().take(2000),
                    "bkashNumber" to settings.bkashNumber.trim().take(30),
                    "bkashAccountType" to settings.bkashAccountType.ifBlank { "পার্সোনাল" }.trim().take(40),
                    "nagadNumber" to settings.nagadNumber.trim().take(30),
                    "bankName" to settings.bankName.trim().take(120),
                    "bankBranch" to settings.bankBranch.trim().take(120),
                    "bankAccountTitle" to settings.bankAccountTitle.trim().take(140),
                    "bankAccountNumber" to settings.bankAccountNumber.trim().take(60),
                    "bankRoutingNumber" to settings.bankRoutingNumber.trim().take(40),
                    "paymentInstructions" to settings.paymentInstructions.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeLog("UPDATE_SETTINGS", null, "সিস্টেম ও পেমেন্ট অ্যাকাউন্ট সেটিংস হালনাগাদ")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "platform_settings/global")
            Result.failure(e)
        }
    }
}
