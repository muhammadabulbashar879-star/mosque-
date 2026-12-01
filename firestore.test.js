const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SUPER_ADMIN_UID = "super_admin_uid";
const SUPER_ADMIN_EMAIL = "muhammadabulbashar879@gmail.com";
const ADMIN_A_UID = "admin_a_uid";
const ADMIN_A_EMAIL = "admin.a@mosque.bd";
const ADMIN_B_UID = "admin_b_uid";
const ADMIN_B_EMAIL = "admin.b@mosque.bd";
const MEMBER_A_UID = "member_a_uid";
const MEMBER_A_EMAIL = "member.a@mosque.bd";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function validCommitteePayload(ownerUid, adminEmail, status = "TRIAL", billingCycle = "TRIAL") {
  const ts = pastDate(10000);
  return {
    committeeCode: "COM-1001",
    name: "বায়তুল মামুর জামে মসজিদ",
    committeeType: "MOSQUE",
    district: "ঢাকা",
    upazila: "সাভার",
    unionName: "আশুলিয়া",
    fullAddress: "আশুলিয়া বাজার, সাভার, ঢাকা",
    chairmanName: "হাজী আব্দুর রহমান",
    secretaryName: "মাওলানা ইব্রাহিম",
    mobile: "01711000000",
    email: adminEmail,
    ownerUid,
    adminEmail,
    accountStatus: status,
    packageName: "ফ্রি ট্রায়াল",
    billingCycle,
    subscriptionFeeBdt: 0,
    outstandingSubscriptionBdt: 0,
    subscriptionExpiryMs: Date.now() + 14 * 86400000,
    gracePeriodDays: 7,
    memberCount: 0,
    registeredDateStr: "23-11-2026",
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write committees or packages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("committees").get());
  await assertFails(unauthDb.collection("subscription_packages").get());
  await assertFails(
    unauthDb.collection("committees").doc("com_1").set(validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL))
  );
});

test("Super Admin can manage packages, announcements, ads, and committees; non-super cannot", async () => {
  const superDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofedSuperDb = testEnv.authenticatedContext("spoof_uid", {
    email: SUPER_ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();

  const ts = pastDate(5000);
  const pkgPayload = {
    name: "মাসিক স্ট্যান্ডার্ড",
    billingCycle: "MONTHLY",
    priceBdt: 500,
    durationDays: 30,
    maxMembers: 500,
    description: "মসজিদ ও কবরস্থানের পূর্ণাঙ্গ প্যাকেজ",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };

  const superDb2 = testEnv.authenticatedContext("super_admin_uid_2", {
    email: "mehedi2580@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(superDb.collection("subscription_packages").doc("pkg_monthly").set(pkgPayload));
  await assertSucceeds(superDb2.collection("subscription_packages").doc("pkg_yearly").set(pkgPayload));
  await assertFails(spoofedSuperDb.collection("subscription_packages").doc("pkg_spoof").set(pkgPayload));
  await assertFails(adminADb.collection("subscription_packages").doc("pkg_hack").set(pkgPayload));

  const settingsPayload = {
    maintenanceMode: false,
    maintenanceMessage: "",
    defaultGracePeriodDays: 7,
    defaultTrialDays: 14,
    brandTitle: "মসজিদ কেয়ার (Masjid Care)",
    supportPhone: "01700000000",
    supportEmail: "mehedi2580@gmail.com",
    referralDescription: "বন্ধু কমিটিকে যুক্ত করুন",
    termsText: "আপডেটেড শর্তাবলী",
    privacyPolicyText: "আপডেটেড গোপনীয়তা নীতি",
    paymentTermsText: "আপডেটেড পরিশোধের শর্ত",
    faqsText: "প্রশ্ন ও উত্তর",
    aboutUsText: "মসজিদ কেয়ার পরিচিতি",
    updatedAt: ts,
  };
  await assertSucceeds(superDb2.collection("platform_settings").doc("global").set(settingsPayload));
  await assertFails(adminADb.collection("platform_settings").doc("global").update({ termsText: "hacked", updatedAt: ts }));
});

test("Tenant isolation: Committee Admin A cannot read or write Committee B", async () => {
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();
  const adminBDb = testEnv.authenticatedContext(ADMIN_B_UID, {
    email: ADMIN_B_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").set(validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL))
  );
  await assertSucceeds(
    adminBDb.collection("committees").doc("com_b").set(validCommitteePayload(ADMIN_B_UID, ADMIN_B_EMAIL))
  );

  // Admin A cannot self-promote to ACTIVE status
  await assertFails(
    adminADb.collection("committees").doc("com_a").update({
      accountStatus: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );

  // Admin A cannot read or write Committee B
  await assertFails(adminADb.collection("committees").doc("com_b").get());
  await assertFails(adminADb.collection("committees").doc("com_b").collection("members").get());
  await assertFails(
    adminADb.collection("committees").doc("com_b").collection("members").doc("mem_1").set({
      committeeId: "com_b",
      memberCode: "MEM-1001",
      fullName: "Intruder",
      category: "GENERAL",
      monthlyContribution: 200,
      joiningDateStr: "23-11-2026",
      status: "ACTIVE",
      approvedForSupport: false,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Filtered query by ownerUid succeeds; unfiltered list fails for non-super admin
  await assertSucceeds(adminADb.collection("committees").where("ownerUid", "==", ADMIN_A_UID).get());
  await assertFails(adminADb.collection("committees").get());
});

test("Poor & Extremely Poor contact PII isolation and Member read-only financial enforcement", async () => {
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();
  const memberADb = testEnv.authenticatedContext(MEMBER_A_UID, {
    email: MEMBER_A_EMAIL,
    email_verified: true,
  }).firestore();

  const ts = pastDate(8000);
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").set(validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL))
  );

  // Admin A invites Member A
  await assertSucceeds(
    adminADb.collection("role_assignments").doc(MEMBER_A_EMAIL).set({
      email: MEMBER_A_EMAIL,
      role: "MEMBER",
      committeeId: "com_a",
      committeeName: "বায়তুল মামুর জামে মসজিদ",
      fullName: "আব্দুল করিম",
      canViewPoorContacts: false,
      assignedByUid: ADMIN_A_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Member cannot self-escalate to COMMITTEE_ADMIN
  await assertFails(
    memberADb.collection("role_assignments").doc(MEMBER_A_EMAIL).update({
      role: "COMMITTEE_ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Admin A creates a GENERAL member and a POOR member + contacts
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_gen").set({
      committeeId: "com_a",
      memberCode: "MEM-1001",
      fullName: "আব্দুল করিম",
      category: "GENERAL",
      monthlyContribution: 200,
      joiningDateStr: "01-01-2026",
      status: "ACTIVE",
      approvedForSupport: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("member_contacts").doc("mem_gen").set({
      committeeId: "com_a",
      memberId: "mem_gen",
      category: "GENERAL",
      mobile: "01700000001",
      whatsapp: "01700000001",
      email: MEMBER_A_EMAIL,
      address: "ঢাকা",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_poor").set({
      committeeId: "com_a",
      memberCode: "MEM-1002",
      fullName: "রহিমা বেগম",
      category: "EXTREMELY_POOR",
      monthlyContribution: 0,
      joiningDateStr: "01-02-2026",
      status: "ACTIVE",
      approvedForSupport: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("member_contacts").doc("mem_poor").set({
      committeeId: "com_a",
      memberId: "mem_poor",
      category: "EXTREMELY_POOR",
      mobile: "01800000002",
      whatsapp: "",
      email: "",
      address: "গোপন ঠিকানা",
      updatedAt: ts,
    })
  );

  // General member CAN view members directory (including approved poor list) & non-poor contacts
  await assertSucceeds(memberADb.collection("committees").doc("com_a").collection("members").get());
  await assertSucceeds(
    memberADb.collection("committees").doc("com_a").collection("member_contacts")
      .where("category", "in", ["GENERAL", "DONOR", "LIFETIME"]).get()
  );

  // General member CANNOT read poor member's private contact PII or run unfiltered contact list
  await assertFails(
    memberADb.collection("committees").doc("com_a").collection("member_contacts").doc("mem_poor").get()
  );
  await assertFails(
    memberADb.collection("committees").doc("com_a").collection("member_contacts").get()
  );

  // General member CANNOT write financial transactions or contributions
  await assertFails(
    memberADb.collection("committees").doc("com_a").collection("transactions").doc("tx_1").set({
      committeeId: "com_a",
      type: "INCOME",
      category: "দান",
      title: "Fake Income",
      amountBdt: 500,
      paymentChannel: "CASH",
      transactionDateStr: "23-11-2026",
      monthKey: "2026-11",
      donorOrPayeeName: "Tester",
      receiptNumber: "RCP-1",
      recordedByName: "Member",
      recordedByUid: MEMBER_A_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Expired subscription puts committee in read-only mode (reads allowed, writes blocked)", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("committees").doc("com_exp")
      .set(validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL, "EXPIRED", "MONTHLY"));
    await ctx.firestore().collection("committees").doc("com_exp").collection("members").doc("m1").set({
      committeeId: "com_exp",
      memberCode: "MEM-1001",
      fullName: "পুরানো সদস্য",
      category: "GENERAL",
      monthlyContribution: 200,
      joiningDateStr: "01-01-2025",
      status: "ACTIVE",
      approvedForSupport: false,
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
  });

  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();

  // Historical data remains readable when expired
  await assertSucceeds(adminADb.collection("committees").doc("com_exp").collection("members").get());

  // Writes are blocked while expired
  await assertFails(
    adminADb.collection("committees").doc("com_exp").collection("notices").doc("n1").set({
      committeeId: "com_exp",
      title: "Blocked Notice",
      body: "Expired account cannot write",
      noticeType: "GENERAL",
      publishDateStr: "23-11-2026",
      pinned: false,
      authorName: "Admin",
      authorUid: ADMIN_A_UID,
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

test("Super Admin can configure receiving accounts and committee users can submit pending renewal requests", async () => {
  const superDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();
  const adminBDb = testEnv.authenticatedContext(ADMIN_B_UID, {
    email: ADMIN_B_EMAIL,
    email_verified: true,
  }).firestore();

  const ts = pastDate(5000);
  // Super Admin sets bKash & Bank receiving account details
  await assertSucceeds(
    superDb.collection("platform_settings").doc("global").set({
      maintenanceMode: false,
      maintenanceMessage: "",
      defaultGracePeriodDays: 7,
      defaultTrialDays: 14,
      brandTitle: "মসজিদ কেয়ার",
      supportPhone: "01700000000",
      bkashNumber: "01712345678",
      bkashAccountType: "পার্সোনাল",
      nagadNumber: "01812345678",
      bankName: "ইসলামী ব্যাংক বাংলাদেশ",
      bankBranch: "মতিঝিল শাখা",
      bankAccountTitle: "Masjid Care SaaS",
      bankAccountNumber: "2050123456789",
      bankRoutingNumber: "125274351",
      paymentInstructions: "বিকাশ বা ব্যাংকে টাকা পাঠিয়ে TrxID জমা দিন",
      updatedAt: ts,
    })
  );

  // Regular user can read platform_settings but cannot modify receiving account
  await assertSucceeds(adminADb.collection("platform_settings").doc("global").get());
  await assertFails(
    adminADb.collection("platform_settings").doc("global").update({
      bkashNumber: "01999999999",
      updatedAt: pastDate(1000),
    })
  );

  // Create Committee A (EXPIRED) & Committee B
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").set(validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL))
  );
  await assertSucceeds(
    superDb.collection("committees").doc("com_a").update({
      accountStatus: "EXPIRED",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    adminBDb.collection("committees").doc("com_b").set(validCommitteePayload(ADMIN_B_UID, ADMIN_B_EMAIL))
  );

  const reqPayload = {
    committeeId: "com_a",
    committeeCode: "COM-1001",
    committeeName: "বায়তুল মামুর জামে মসজিদ",
    packageId: "pkg_monthly",
    packageName: "মাসিক স্ট্যান্ডার্ড",
    billingCycle: "MONTHLY",
    amountBdt: 500,
    paymentMethod: "BKASH",
    senderAccountOrMobile: "01755556666",
    transactionRef: "TRX99887766",
    recipientAccountSummary: "bKash: 01712345678 (পার্সোনাল)",
    notes: "মাসিক নবায়ন",
    submittedByUid: ADMIN_A_UID,
    submittedByEmail: ADMIN_A_EMAIL,
    submittedByName: "কমিটি অ্যাডমিন",
    approvalStatus: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  };

  // Even when committee is EXPIRED, its user can submit a PENDING renewal request
  await assertSucceeds(adminADb.collection("subscription_requests").doc("req_1").set(reqPayload));

  // Cannot forge APPROVED directly on create
  await assertFails(
    adminADb.collection("subscription_requests").doc("req_fake").set({
      ...reqPayload,
      approvalStatus: "APPROVED",
    })
  );

  // Committee A user can read own committee requests, Committee B cannot
  await assertSucceeds(
    adminADb.collection("subscription_requests").where("committeeId", "==", "com_a").get()
  );
  await assertFails(adminBDb.collection("subscription_requests").doc("req_1").get());

  // Committee A user cannot self-approve; only Super Admin can approve
  await assertFails(
    adminADb.collection("subscription_requests").doc("req_1").update({
      approvalStatus: "APPROVED",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    superDb.collection("subscription_requests").doc("req_1").update({
      approvalStatus: "APPROVED",
      updatedAt: pastDate(500),
    })
  );
});

test("Super Admin can publish image-backed ads and users can update own profile phone & photo", async () => {
  const superDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();

  const ts = pastDate(5000);
  await assertSucceeds(
    superDb.collection("global_ads").doc("ad_banner_1").set({
      title: "হজ ও উমরাহ প্যাকেজ",
      subtitle: "বিশ্বস্ত সার্ভিস",
      sponsorName: "আল-মদিনা ট্রাভেলস",
      ctaLabel: "কল করুন",
      targetPhoneOrUrl: "01711000000",
      imageData: "ZmFrZV9iYXNlNjRfaW1hZ2VfYnl0ZXM=",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(adminADb.collection("global_ads").get());
  await assertFails(
    adminADb.collection("global_ads").doc("ad_banner_2").set({
      title: "Fake Ad",
      subtitle: "",
      sponsorName: "Hacker",
      ctaLabel: "Go",
      targetPhoneOrUrl: "",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(superDb.collection("global_ads").doc("ad_banner_1").delete());

  await assertSucceeds(
    adminADb.collection("user_profiles").doc(ADMIN_A_UID).set({
      uid: ADMIN_A_UID,
      email: ADMIN_A_EMAIL,
      displayName: "MD Mehedi Hasan",
      phone: "01727444069",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("user_profiles").doc(ADMIN_A_UID).update({
      displayName: "Mehedi Hasan",
      phone: "01812345678",
      photoUrl: "ZmFrZV9wcm9maWxlX3Bob3Rv",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    adminADb.collection("user_profiles").doc(ADMIN_B_UID).get()
  );
});

test("Self-account deletion lets members remove their own membership/profile while keeping financials and blocking abuse", async () => {
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();
  const memberADb = testEnv.authenticatedContext(MEMBER_A_UID, {
    email: MEMBER_A_EMAIL,
    email_verified: true,
  }).firestore();
  const adminBDb = testEnv.authenticatedContext(ADMIN_B_UID, {
    email: ADMIN_B_EMAIL,
    email_verified: true,
  }).firestore();

  const ts = pastDate(8000);
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").set({
      ...validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL),
      memberCount: 2,
    })
  );

  // Member A has a linked role assignment pointing to memberId "mem_poor_self" (POOR contact)
  await assertSucceeds(
    adminADb.collection("role_assignments").doc(MEMBER_A_EMAIL).set({
      email: MEMBER_A_EMAIL,
      role: "MEMBER",
      committeeId: "com_a",
      committeeName: "বায়তুল মামুর জামে মসজিদ",
      memberId: "mem_poor_self",
      fullName: "নিজ অ্যাকাউন্ট সদস্য",
      canViewPoorContacts: false,
      assignedByUid: ADMIN_A_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    memberADb.collection("user_profiles").doc(MEMBER_A_UID).set({
      uid: MEMBER_A_UID,
      email: MEMBER_A_EMAIL,
      displayName: "নিজ অ্যাকাউন্ট সদস্য",
      phone: "01711223344",
      lastCommitteeId: "com_a",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin A creates Member A (POOR category) + another member + financial records
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_poor_self").set({
      committeeId: "com_a",
      memberCode: "MEM-1001",
      fullName: "নিজ অ্যাকাউন্ট সদস্য",
      category: "POOR",
      monthlyContribution: 100,
      joiningDateStr: "01-01-2026",
      status: "ACTIVE",
      approvedForSupport: true,
      linkedEmail: MEMBER_A_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("member_contacts").doc("mem_poor_self").set({
      committeeId: "com_a",
      memberId: "mem_poor_self",
      category: "POOR",
      mobile: "01711223344",
      whatsapp: "",
      email: MEMBER_A_EMAIL,
      address: "ঢাকা",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_other").set({
      committeeId: "com_a",
      memberCode: "MEM-1002",
      fullName: "অন্য সদস্য",
      category: "GENERAL",
      monthlyContribution: 200,
      joiningDateStr: "01-01-2026",
      status: "ACTIVE",
      approvedForSupport: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("transactions").doc("tx_keep").set({
      committeeId: "com_a",
      type: "INCOME",
      category: "মাসিক চাঁদা",
      title: "নিজ অ্যাকাউন্ট সদস্য — নভেম্বর 2026",
      amountBdt: 100,
      paymentChannel: "CASH",
      transactionDateStr: "25-11-2026",
      monthKey: "2026-11",
      donorOrPayeeName: "নিজ অ্যাকাউন্ট সদস্য",
      receiptNumber: "RCP-101",
      recordedByName: "অ্যাডমিন",
      recordedByUid: ADMIN_A_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("contributions").doc("c_keep").set({
      committeeId: "com_a",
      memberId: "mem_poor_self",
      memberCode: "MEM-1001",
      memberName: "নিজ অ্যাকাউন্ট সদস্য",
      monthKey: "2026-11",
      monthLabel: "নভেম্বর 2026",
      dueAmountBdt: 100,
      paidAmountBdt: 100,
      status: "PAID",
      receiptNumber: "RCP-101",
      paymentDateStr: "25-11-2026",
      paymentMethod: "CASH",
      collectorName: "অ্যাডমিন",
      collectorUid: ADMIN_A_UID,
      memberEmail: MEMBER_A_EMAIL,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Negative checks BEFORE delete:
  // Member A CANNOT delete another member, CANNOT delete financial records, CANNOT inflate memberCount or alter accountStatus
  await assertFails(
    memberADb.collection("committees").doc("com_a").collection("members").doc("mem_other").delete()
  );
  await assertFails(
    memberADb.collection("committees").doc("com_a").collection("transactions").doc("tx_keep").delete()
  );
  await assertFails(
    memberADb.collection("committees").doc("com_a").collection("contributions").doc("c_keep").delete()
  );
  await assertFails(
    memberADb.collection("committees").doc("com_a").update({
      memberCount: 99,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    memberADb.collection("committees").doc("com_a").update({
      memberCount: -1,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    memberADb.collection("committees").doc("com_a").update({
      memberCount: 1,
      accountStatus: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(adminBDb.collection("user_profiles").doc(MEMBER_A_UID).delete());
  await assertFails(adminBDb.collection("role_assignments").doc(MEMBER_A_EMAIL).delete());

  // Positive checks: Member A deletes own contact (even when category is POOR), own member doc, decrements memberCount,
  // then deletes own role_assignment & own user_profile
  await assertSucceeds(
    memberADb.collection("committees").doc("com_a").collection("member_contacts").doc("mem_poor_self").get()
  );
  await assertSucceeds(
    memberADb.collection("committees").doc("com_a").collection("member_contacts").doc("mem_poor_self").delete()
  );
  await assertSucceeds(
    memberADb.collection("committees").doc("com_a").collection("members").doc("mem_poor_self").delete()
  );
  await assertSucceeds(
    memberADb.collection("committees").doc("com_a").update({
      memberCount: 1,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(memberADb.collection("role_assignments").doc(MEMBER_A_EMAIL).delete());
  await assertSucceeds(memberADb.collection("user_profiles").doc(MEMBER_A_UID).delete());

  // Financial history stays completely intact and readable by Admin A
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("transactions").doc("tx_keep").get()
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("contributions").doc("c_keep").get()
  );
});

test("Committee Admin can delete own committee registration on account delete while preserving subscription payments", async () => {
  const superDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: SUPER_ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();
  const adminBDb = testEnv.authenticatedContext(ADMIN_B_UID, {
    email: ADMIN_B_EMAIL,
    email_verified: true,
  }).firestore();

  const ts = pastDate(8000);
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").set(validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL))
  );
  await assertSucceeds(
    adminADb.collection("user_profiles").doc(ADMIN_A_UID).set({
      uid: ADMIN_A_UID,
      email: ADMIN_A_EMAIL,
      displayName: "Admin A",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    superDb.collection("subscription_payments").doc("pay_a1").set({
      committeeId: "com_a",
      committeeName: "বায়তুল মামুর জামে মসজিদ",
      packageId: "pkg_monthly",
      packageName: "মাসিক",
      billingCycle: "MONTHLY",
      amountBdt: 500,
      paymentReference: "TRX-DEL-1",
      paymentMethod: "BKASH",
      paymentDateStr: "25-11-2026",
      expiryDateStr: "25-12-2026",
      recordedByUid: SUPER_ADMIN_UID,
      createdAt: ts,
    })
  );

  // Admin B cannot delete Admin A's committee; Admin A cannot delete subscription_payments
  await assertFails(adminBDb.collection("committees").doc("com_a").delete());
  await assertFails(adminADb.collection("subscription_payments").doc("pay_a1").delete());

  // Admin A deletes own committee & own profile while Super Admin still retains subscription_payments
  await assertSucceeds(adminADb.collection("committees").doc("com_a").delete());
  await assertSucceeds(adminADb.collection("user_profiles").doc(ADMIN_A_UID).delete());
  await assertSucceeds(superDb.collection("subscription_payments").doc("pay_a1").get());
});

test("Member fatherName and committee_officials validation and access control", async () => {
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();
  const adminBDb = testEnv.authenticatedContext(ADMIN_B_UID, {
    email: ADMIN_B_EMAIL,
    email_verified: true,
  }).firestore();
  const memberADb = testEnv.authenticatedContext(MEMBER_A_UID, {
    email: MEMBER_A_EMAIL,
    email_verified: true,
  }).firestore();

  const ts = pastDate(8000);
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").set(validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL))
  );
  await assertSucceeds(
    adminADb.collection("role_assignments").doc(MEMBER_A_EMAIL).set({
      email: MEMBER_A_EMAIL,
      role: "MEMBER",
      committeeId: "com_a",
      committeeName: "বায়তুল মামুর জামে মসজিদ",
      fullName: "আব্দুল করিম",
      canViewPoorContacts: false,
      assignedByUid: ADMIN_A_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin can create and update a member with fatherName
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_father").set({
      committeeId: "com_a",
      memberCode: "MEM-1002",
      fullName: "মোঃ রফিকুল ইসলাম",
      fatherName: "মরহুম আব্দুল হামিদ",
      category: "GENERAL",
      monthlyContribution: 200,
      joiningDateStr: "01-12-2026",
      status: "ACTIVE",
      approvedForSupport: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_father").update({
      fatherName: "হাজী আব্দুল হামিদ",
      updatedAt: pastDate(1000),
    })
  );
  // Oversized fatherName (> 120 chars) rejected
  await assertFails(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_father").update({
      fatherName: "অ".repeat(121),
      updatedAt: pastDate(500),
    })
  );

  // Admin creates, updates, and deletes committee_officials; member can list/get but not write
  const officialPayload = {
    committeeId: "com_a",
    fullName: "হাজী আব্দুর রহমান",
    designation: "সভাপতি",
    mobile: "01711000000",
    linkedMemberId: "mem_father",
    displayOrder: 1,
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("committee_officials").doc("off_1").set(officialPayload)
  );
  await assertSucceeds(
    memberADb.collection("committees").doc("com_a").collection("committee_officials").get()
  );
  await assertFails(
    memberADb.collection("committees").doc("com_a").collection("committee_officials").doc("off_2").set(officialPayload)
  );
  await assertFails(
    adminBDb.collection("committees").doc("com_a").collection("committee_officials").get()
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("committee_officials").doc("off_1").update({
      designation: "সহ-সভাপতি",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("committee_officials").doc("off_1").delete()
  );
});

test("Invite roles (Secretary/Imam/Collector): non-collectors cannot read others' contributions; collectors require admin approval", async () => {
  const adminADb = testEnv.authenticatedContext(ADMIN_A_UID, {
    email: ADMIN_A_EMAIL,
    email_verified: true,
  }).firestore();
  const secEmail = "secretary.a@mosque.bd";
  const secUid = "sec_a_uid";
  const secDb = testEnv.authenticatedContext(secUid, {
    email: secEmail,
    email_verified: true,
  }).firestore();
  const collectorEmail = "collector.a@mosque.bd";
  const collectorUid = "collector_a_uid";
  const collectorDb = testEnv.authenticatedContext(collectorUid, {
    email: collectorEmail,
    email_verified: true,
  }).firestore();

  const ts = pastDate(8000);
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").set({
      ...validCommitteePayload(ADMIN_A_UID, ADMIN_A_EMAIL),
      memberCount: 2,
    })
  );

  // Admin invites Secretary (linked to mem_sec) and Collector
  await assertSucceeds(
    adminADb.collection("role_assignments").doc(secEmail).set({
      email: secEmail,
      role: "MEMBER",
      inviteRole: "SECRETARY",
      committeeId: "com_a",
      committeeName: "বায়তুল মামুর জামে মসজিদ",
      memberId: "mem_sec",
      fullName: "মাওলানা সেক্রেটারি",
      canViewPoorContacts: false,
      assignedByUid: ADMIN_A_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("role_assignments").doc(collectorEmail).set({
      email: collectorEmail,
      role: "MEMBER",
      inviteRole: "COLLECTOR",
      committeeId: "com_a",
      committeeName: "বায়তুল মামুর জামে মসজিদ",
      fullName: "কালেকশন ম্যান",
      canViewPoorContacts: true,
      assignedByUid: ADMIN_A_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create two members + POOR contact + two contribution records
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_sec").set({
      committeeId: "com_a",
      memberCode: "MEM-1001",
      fullName: "মাওলানা সেক্রেটারি",
      category: "GENERAL",
      monthlyContribution: 300,
      joiningDateStr: "01-01-2026",
      status: "ACTIVE",
      approvedForSupport: false,
      linkedEmail: secEmail,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("members").doc("mem_other").set({
      committeeId: "com_a",
      memberCode: "MEM-1002",
      fullName: "অন্য সদস্য",
      category: "POOR",
      monthlyContribution: 200,
      joiningDateStr: "01-01-2026",
      status: "ACTIVE",
      approvedForSupport: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("member_contacts").doc("mem_other").set({
      committeeId: "com_a",
      memberId: "mem_other",
      category: "POOR",
      mobile: "01799000011",
      whatsapp: "",
      email: "",
      address: "গোপন ঠিকানা",
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("contributions").doc("mem_sec_2026-11").set({
      committeeId: "com_a",
      memberId: "mem_sec",
      memberCode: "MEM-1001",
      memberName: "মাওলানা সেক্রেটারি",
      monthKey: "2026-11",
      monthLabel: "নভেম্বর 2026",
      dueAmountBdt: 300,
      paidAmountBdt: 0,
      status: "UNPAID",
      receiptNumber: "",
      paymentDateStr: "",
      paymentMethod: "NONE",
      collectorName: "অ্যাডমিন",
      collectorUid: ADMIN_A_UID,
      memberEmail: secEmail,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("contributions").doc("mem_other_2026-11").set({
      committeeId: "com_a",
      memberId: "mem_other",
      memberCode: "MEM-1002",
      memberName: "অন্য সদস্য",
      monthKey: "2026-11",
      monthLabel: "নভেম্বর 2026",
      dueAmountBdt: 200,
      paidAmountBdt: 0,
      status: "UNPAID",
      receiptNumber: "",
      paymentDateStr: "",
      paymentMethod: "NONE",
      collectorName: "অ্যাডমিন",
      collectorUid: ADMIN_A_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Secretary CANNOT list all contributions or read another member's contribution or collection_submissions
  await assertFails(secDb.collection("committees").doc("com_a").collection("contributions").get());
  await assertFails(
    secDb.collection("committees").doc("com_a").collection("contributions").doc("mem_other_2026-11").get()
  );
  await assertFails(
    secDb.collection("committees").doc("com_a").collection("collection_submissions").get()
  );
  // Secretary CAN read own contributions and general committee info (members, transactions)
  await assertSucceeds(
    secDb.collection("committees").doc("com_a").collection("contributions").where("memberEmail", "==", secEmail).get()
  );
  await assertSucceeds(
    secDb.collection("committees").doc("com_a").collection("contributions").where("memberId", "==", "mem_sec").get()
  );
  await assertSucceeds(secDb.collection("committees").doc("com_a").collection("members").get());
  await assertSucceeds(secDb.collection("committees").doc("com_a").collection("transactions").get());

  // Collector CAN read all contributions & poor contacts, add a new member + unpaid due, and add a transaction/notice
  await assertSucceeds(collectorDb.collection("committees").doc("com_a").collection("contributions").get());
  await assertSucceeds(collectorDb.collection("committees").doc("com_a").collection("member_contacts").get());
  await assertSucceeds(
    collectorDb.collection("committees").doc("com_a").collection("members").doc("mem_new").set({
      committeeId: "com_a",
      memberCode: "MEM-1003",
      fullName: "নতুন সদস্য",
      category: "GENERAL",
      monthlyContribution: 250,
      joiningDateStr: "01-12-2026",
      status: "ACTIVE",
      approvedForSupport: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    collectorDb.collection("committees").doc("com_a").update({
      memberCount: 3,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    collectorDb.collection("committees").doc("com_a").collection("contributions").doc("mem_new_2026-12").set({
      committeeId: "com_a",
      memberId: "mem_new",
      memberCode: "MEM-1003",
      memberName: "নতুন সদস্য",
      monthKey: "2026-12",
      monthLabel: "ডিসেম্বর 2026",
      dueAmountBdt: 250,
      paidAmountBdt: 0,
      status: "UNPAID",
      receiptNumber: "",
      paymentDateStr: "",
      paymentMethod: "NONE",
      collectorName: "কালেকশন ম্যান",
      collectorUid: collectorUid,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Collector CANNOT directly record PAID fees in contributions
  await assertFails(
    collectorDb.collection("committees").doc("com_a").collection("contributions").doc("mem_other_2026-11").update({
      paidAmountBdt: 200,
      status: "PAID",
      receiptNumber: "RCP-BYPASS",
      paymentDateStr: "01-12-2026",
      paymentMethod: "CASH",
      collectorName: "কালেকশন ম্যান",
      collectorUid: collectorUid,
      updatedAt: pastDate(500),
    })
  );

  // Collector submits a PENDING fee collection approval request
  const subPayload = {
    committeeId: "com_a",
    memberId: "mem_other",
    memberCode: "MEM-1002",
    memberName: "অন্য সদস্য",
    encodedMonthAmounts: "2026-11:200|2026-12:200",
    monthDetailsSummary: "নভেম্বর 2026 (৳200), ডিসেম্বর 2026 (৳200)",
    monthCount: 2,
    totalAmountBdt: 400,
    paymentMethod: "CASH",
    collectionDateStr: "01-12-2026",
    collectorName: "কালেকশন ম্যান",
    collectorEmail: collectorEmail,
    collectorUid: collectorUid,
    approvalStatus: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(
    collectorDb.collection("committees").doc("com_a").collection("collection_submissions").doc("sub_1").set(subPayload)
  );
  // Collector cannot submit pre-APPROVED or self-approve
  await assertFails(
    collectorDb.collection("committees").doc("com_a").collection("collection_submissions").doc("sub_fake").set({
      ...subPayload,
      approvalStatus: "APPROVED",
    })
  );
  await assertFails(
    collectorDb.collection("committees").doc("com_a").collection("collection_submissions").doc("sub_1").update({
      approvalStatus: "APPROVED",
      reviewedByName: "কালেকশন ম্যান",
      reviewedByUid: collectorUid,
      receiptNumber: "RCP-100",
      updatedAt: pastDate(500),
    })
  );

  // Admin approves PENDING submission; re-approving already APPROVED submission fails
  await assertSucceeds(
    adminADb.collection("committees").doc("com_a").collection("collection_submissions").doc("sub_1").update({
      approvalStatus: "APPROVED",
      reviewedByName: "কমিটি অ্যাডমিন",
      reviewedByUid: ADMIN_A_UID,
      receiptNumber: "RCP-01122026-1234",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    adminADb.collection("committees").doc("com_a").collection("collection_submissions").doc("sub_1").update({
      approvalStatus: "REJECTED",
      rejectionReason: "Duplicate",
      updatedAt: pastDate(300),
    })
  );
});





