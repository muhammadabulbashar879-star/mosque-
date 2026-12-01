package com.example.data

import android.content.Context
import com.example.R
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

data class ResolvedSession(
    val uid: String,
    val email: String,
    val displayName: String,
    val phone: String = "",
    val photoUrl: String? = null,
    val isSuperAdmin: Boolean,
    val role: UserRole,
    val inviteRole: CommitteeInviteRole = CommitteeInviteRole.MEMBER,
    val assignedCommitteeId: String?,
    val canViewPoorContacts: Boolean,
    val memberId: String?
) {
    val isMainCommitteeAdmin: Boolean
        get() = isSuperAdmin || role == UserRole.COMMITTEE_ADMIN

    val isCollector: Boolean
        get() = !isMainCommitteeAdmin && inviteRole == CommitteeInviteRole.COLLECTOR

    val canViewAllDueAdvance: Boolean
        get() = isMainCommitteeAdmin || isCollector

    val canManageCommittee: Boolean
        get() = isMainCommitteeAdmin || isCollector

    val displayRoleBn: String
        get() = when {
            isSuperAdmin -> UserRole.SUPER_ADMIN.bnLabel
            role == UserRole.COMMITTEE_ADMIN -> UserRole.COMMITTEE_ADMIN.bnLabel
            else -> inviteRole.bnLabel
        }
}

class SessionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    )

    companion object {
        const val SUPER_ADMIN_EMAIL = "mehedi2580@gmail.com"
        const val UPDATE_ADMIN_EMAIL = "muhammadabulbashar879@gmail.com"
        val SUPER_ADMIN_EMAIL_LIST = listOf(
            SUPER_ADMIN_EMAIL,
            UPDATE_ADMIN_EMAIL
        )
        val SUPER_ADMIN_EMAILS = SUPER_ADMIN_EMAIL_LIST.toSet()
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")
    }

    suspend fun syncProfileAndResolveSession(): Result<ResolvedSession> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("অপ্রমাণিত সেশন"))
        val uid = user.uid
        val emailLower = (user.email ?: "").trim().lowercase()
        val authDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: emailLower.substringBefore("@").ifBlank { "ব্যবহারকারী" }
        val isSuper = emailLower in SUPER_ADMIN_EMAILS && user.isEmailVerified

        return try {
            val profileRef = db.collection("user_profiles").document(uid)
            val existingProfile = profileRef.get().await()
            var effectiveDisplayName = authDisplayName
            var effectivePhone = user.phoneNumber ?: ""
            var effectivePhotoUrl = user.photoUrl?.toString()

            if (!existingProfile.exists()) {
                val createPayload = mapOf(
                    "uid" to uid,
                    "email" to emailLower,
                    "displayName" to authDisplayName,
                    "phone" to effectivePhone,
                    "photoUrl" to effectivePhotoUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                profileRef.set(createPayload).await()
            } else {
                val savedName = existingProfile.getString("displayName")?.takeIf { it.isNotBlank() }
                val savedPhone = existingProfile.getString("phone")
                val savedPhoto = existingProfile.getString("photoUrl")
                if (savedName != null) effectiveDisplayName = savedName
                if (savedPhone != null) effectivePhone = savedPhone
                if (!savedPhoto.isNullOrBlank()) effectivePhotoUrl = savedPhoto

                profileRef.update(
                    mapOf(
                        "email" to emailLower,
                        "displayName" to effectiveDisplayName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            var role = if (isSuper) UserRole.SUPER_ADMIN else UserRole.MEMBER
            var inviteRole = CommitteeInviteRole.MEMBER
            var assignedCommitteeId: String? = null
            var canViewPoor = isSuper
            var memberId: String? = null

            if (emailLower.isNotBlank()) {
                val roleSnap = try {
                    db.collection("role_assignments").document(emailLower).get().await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, "role_assignments/$emailLower")
                    null
                }
                if (roleSnap != null && roleSnap.exists()) {
                    val assignment = roleSnap.toObject(RoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (assignment != null) {
                        if (!isSuper) {
                            role = assignment.roleEnum
                            inviteRole = assignment.inviteRoleEnum
                            canViewPoor = assignment.canViewPoorContacts ||
                                role == UserRole.COMMITTEE_ADMIN ||
                                inviteRole == CommitteeInviteRole.COLLECTOR
                        }
                        assignedCommitteeId = assignment.committeeId.takeIf { it.isNotBlank() }
                        memberId = assignment.memberId
                    }
                }
            }

            if (assignedCommitteeId == null && !isSuper) {
                val owned = db.collection("committees")
                    .whereEqualTo("ownerUid", uid)
                    .limit(1)
                    .get()
                    .await()
                if (!owned.isEmpty) {
                    assignedCommitteeId = owned.documents.first().id
                    role = UserRole.COMMITTEE_ADMIN
                    canViewPoor = true
                } else if (emailLower.isNotBlank()) {
                    val byAdminEmail = db.collection("committees")
                        .whereEqualTo("adminEmail", emailLower)
                        .limit(1)
                        .get()
                        .await()
                    if (!byAdminEmail.isEmpty) {
                        assignedCommitteeId = byAdminEmail.documents.first().id
                        role = UserRole.COMMITTEE_ADMIN
                        canViewPoor = true
                    }
                }
            }

            Result.success(
                ResolvedSession(
                    uid = uid,
                    email = emailLower,
                    displayName = effectiveDisplayName,
                    phone = effectivePhone,
                    photoUrl = effectivePhotoUrl,
                    isSuperAdmin = isSuper,
                    role = role,
                    inviteRole = inviteRole,
                    assignedCommitteeId = assignedCommitteeId,
                    canViewPoorContacts = canViewPoor,
                    memberId = memberId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "user_profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(displayName: String, phone: String, photoUrl: String?): Result<Unit> {
        val uid = requireUserId()
        return try {
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().take(120),
                "phone" to phone.trim().take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                updates["photoUrl"] = photoUrl.take(200000)
            }
            db.collection("user_profiles").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "user_profiles/$uid")
            Result.failure(e)
        }
    }

    fun observePlatformSettings(): Flow<PlatformSettings> = flow {
        requireUserId()
        emitAll(
            db.collection("platform_settings").document("global")
                .snapshots()
                .map { snap ->
                    snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformSettings()
                }
        )
    }

    fun observeGlobalAnnouncements(): Flow<List<GlobalAnnouncement>> = flow {
        requireUserId()
        emitAll(
            db.collection("global_announcements")
                .snapshots()
                .map { snap ->
                    snap.toObjects(GlobalAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active }
                }
        )
    }

    fun observeGlobalAds(): Flow<List<GlobalAd>> = flow {
        requireUserId()
        emitAll(
            db.collection("global_ads")
                .snapshots()
                .map { snap ->
                    snap.toObjects(GlobalAd::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active }
                }
        )
    }

    fun observeActiveSubscriptionPackages(): Flow<List<SubscriptionPackage>> = flow {
        requireUserId()
        emitAll(
            db.collection("subscription_packages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SubscriptionPackage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active && it.cycleEnum != BillingCycle.TRIAL }
                        .sortedBy { it.priceBdt }
                }
        )
    }

    suspend fun registerNewTrialCommittee(
        name: String,
        committeeType: CommitteeType,
        district: String,
        upazila: String,
        unionName: String,
        fullAddress: String,
        chairmanName: String,
        secretaryName: String,
        mobile: String
    ): Result<String> {
        var docPath = "committees"
        return try {
            val uid = requireUserId()
            val email = (auth.currentUser?.email ?: "").trim().lowercase()
            val docRef = db.collection("committees").document()
            docPath = docRef.path
            val code = "COM-${(1000..9999).random()}"
            val expiryMs = System.currentTimeMillis() + 14L * 24L * 3600L * 1000L
            val payload = mapOf(
                "committeeCode" to code,
                "name" to name.trim(),
                "committeeType" to committeeType.name,
                "district" to district.trim(),
                "upazila" to upazila.trim(),
                "unionName" to unionName.trim(),
                "fullAddress" to fullAddress.trim(),
                "chairmanName" to chairmanName.trim(),
                "secretaryName" to secretaryName.trim(),
                "mobile" to mobile.trim(),
                "email" to email,
                "ownerUid" to uid,
                "adminEmail" to email,
                "accountStatus" to AccountStatus.TRIAL.name,
                "packageName" to "ফ্রি ট্রায়াল (১৪ দিন)",
                "billingCycle" to BillingCycle.TRIAL.name,
                "subscriptionFeeBdt" to 0L,
                "outstandingSubscriptionBdt" to 0L,
                "subscriptionExpiryMs" to expiryMs,
                "gracePeriodDays" to 7L,
                "memberCount" to 0L,
                "registeredDateStr" to DhakaTime.todayDateStr(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCurrentAccountPreservingFinancials(): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("ব্যবহারকারী সাইন-ইন অবস্থায় নেই"))
        val uid = user.uid
        val emailLower = (user.email ?: "").trim().lowercase()
        val isSuper = emailLower in SUPER_ADMIN_EMAILS && user.isEmailVerified
        var currentPath = "user_profiles/$uid"

        return try {
            var assignedCommitteeId: String? = null
            var assignedMemberId: String? = null
            var hasRoleDoc = false

            if (emailLower.isNotBlank()) {
                currentPath = "role_assignments/$emailLower"
                val roleSnap = try {
                    db.collection("role_assignments").document(emailLower).get().await()
                } catch (_: Exception) {
                    null
                }
                if (roleSnap != null && roleSnap.exists()) {
                    hasRoleDoc = true
                    assignedCommitteeId = roleSnap.getString("committeeId")?.takeIf { it.isNotBlank() }
                    assignedMemberId = roleSnap.getString("memberId")?.takeIf { it.isNotBlank() }
                }
            }

            // Collect owned committees for non-super-admins so removing their account removes their committee from Super Admin's list,
            // while preserving subscription_payments & historical financial subcollections.
            val ownedCommitteeIds = linkedSetOf<String>()
            if (!isSuper) {
                currentPath = "committees"
                val byOwner = db.collection("committees")
                    .whereEqualTo("ownerUid", uid)
                    .get()
                    .await()
                byOwner.documents.forEach { ownedCommitteeIds.add(it.id) }

                if (emailLower.isNotBlank()) {
                    val byAdminEmail = db.collection("committees")
                        .whereEqualTo("adminEmail", emailLower)
                        .get()
                        .await()
                    byAdminEmail.documents.forEach { ownedCommitteeIds.add(it.id) }
                }
            }

            // If user is a member (or non-owner) of a committee, remove them from the committee's members & member_contacts
            // while keeping ALL financial transactions and paid contributions intact.
            val memberCommitteeId = assignedCommitteeId?.takeIf { it !in ownedCommitteeIds }
            if (!memberCommitteeId.isNullOrBlank()) {
                val memberIdsToDelete = linkedSetOf<String>()
                if (!assignedMemberId.isNullOrBlank()) {
                    memberIdsToDelete.add(assignedMemberId)
                }
                if (emailLower.isNotBlank()) {
                    currentPath = "committees/$memberCommitteeId/members"
                    val linkedMembers = try {
                        db.collection("committees")
                            .document(memberCommitteeId)
                            .collection("members")
                            .whereEqualTo("linkedEmail", emailLower)
                            .get()
                            .await()
                    } catch (_: Exception) {
                        null
                    }
                    linkedMembers?.documents?.forEach { memberIdsToDelete.add(it.id) }
                }

                var deletedMemberDocs = 0L
                memberIdsToDelete.forEach { mId ->
                    val contactRef = db.collection("committees")
                        .document(memberCommitteeId)
                        .collection("member_contacts")
                        .document(mId)
                    currentPath = contactRef.path
                    try {
                        if (contactRef.get().await().exists()) {
                            contactRef.delete().await()
                        }
                    } catch (_: Exception) {
                        // Contact doc may already be absent
                    }

                    val memberRef = db.collection("committees")
                        .document(memberCommitteeId)
                        .collection("members")
                        .document(mId)
                    currentPath = memberRef.path
                    try {
                        if (memberRef.get().await().exists()) {
                            memberRef.delete().await()
                            deletedMemberDocs++
                        }
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.DELETE, currentPath)
                        throw e
                    }
                }

                if (deletedMemberDocs > 0L) {
                    val committeeRef = db.collection("committees").document(memberCommitteeId)
                    currentPath = committeeRef.path
                    val committeeSnap = committeeRef.get().await()
                    if (committeeSnap.exists()) {
                        val curCount = committeeSnap.getLong("memberCount") ?: 0L
                        val nextCount = (curCount - deletedMemberDocs).coerceAtLeast(0L)
                        committeeRef.update(
                            mapOf(
                                "memberCount" to nextCount,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            // Remove owned committee registrations from Super Admin list while leaving subscription_payments & ledger untouched
            ownedCommitteeIds.forEach { cid ->
                val committeeRef = db.collection("committees").document(cid)
                currentPath = committeeRef.path
                if (committeeRef.get().await().exists()) {
                    committeeRef.delete().await()
                }
            }

            // Delete role_assignment after member cleanup (rules check role_assignments during member delete)
            if (hasRoleDoc && emailLower.isNotBlank()) {
                val roleRef = db.collection("role_assignments").document(emailLower)
                currentPath = roleRef.path
                roleRef.delete().await()
            }

            // Delete user_profile
            val profileRef = db.collection("user_profiles").document(uid)
            currentPath = profileRef.path
            if (profileRef.get().await().exists()) {
                profileRef.delete().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, currentPath)
            Result.failure(e)
        }
    }
}
