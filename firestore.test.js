const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const CHARLIE_UID = "charlie_uid_003";
const ADMIN_UID = "admin_uid_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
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

// ------------------------------------------------------------------
// 1. Unauthenticated access must be denied everywhere
// ------------------------------------------------------------------
test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("groups").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("invite_codes").doc("CHATMI91").get());
  await assertFails(unauthDb.collection("reports").get());
  await assertFails(unauthDb.collection("platform_config").doc("settings").get());
});

// ------------------------------------------------------------------
// 2. Private User Profile (PII Isolation, Anti-Escalation, Shadow Update)
// ------------------------------------------------------------------
test("Users can create and update their own profile, but cannot escalate role or read another user's PII", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@example.com",
      countryCode: "+91",
      phoneNumber: "9876543210",
      about: "Community organizer",
      role: "MEMBER",
      accountStatus: "ACTIVE",
      language: "en",
      themeMode: "SYSTEM",
      readReceiptsEnabled: true,
      showPhoneToMembers: false,
      blockedUserIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      about: "Updated bio",
      language: "hi",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "SUPER_ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      about: "Future",
      updatedAt: futureDate(),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

// ------------------------------------------------------------------
// 3. Bootstrapped Admin & Email Spoofing Protection
// ------------------------------------------------------------------
test("Admin check enforces email_verified == true and blocks email spoofing", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext(BOB_UID, {
    email: "BIJNOR10@gmail.com",
    email_verified: false,
  }).firestore();

  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "BIJNOR10@gmail.com",
    email_verified: true,
  }).firestore();

  const now = pastDate(3000);
  const configPayload = {
    maxFileSizeMb: 50,
    maxGroupMembers: 20000,
    notificationBatchWindowSec: 30,
    allowPublicGroupCreation: false,
    updatedBy: BOB_UID,
    updatedAt: now,
  };

  await assertFails(spoofedAdminDb.collection("platform_config").doc("settings").set(configPayload));
  await assertSucceeds(
    realAdminDb.collection("platform_config").doc("settings").set({
      ...configPayload,
      updatedBy: ADMIN_UID,
    })
  );
});

// ------------------------------------------------------------------
// 4. Invite-Only Groups, Direct Invites, Invite Codes, Messages, Chunks & Receipts
// ------------------------------------------------------------------
test("Private invite-only groups hide from uninvited users and allow invited/code joiners + media chunks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID, { email: "charlie@example.com", email_verified: true }).firestore();
  const now = pastDate(5000);
  const groupId = "grp_private_01";
  const inviteCode = "CHATMI91";

  // Atomic batch: create private group + owner member + membership + invite code record
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("groups").doc(groupId), {
    name: "Private Team Group",
    description: "Invite-only announcements and PDFs",
    rulesText: "Confidential group.",
    category: "Community",
    ownerId: ALICE_UID,
    ownerName: "Alice Sharma",
    inviteCode,
    inviteEnabled: true,
    approvalRequired: false,
    postingMode: "ALL_MEMBERS",
    allowReplies: true,
    allowDownloads: true,
    memberCount: 1,
    maxMembers: 20000,
    messageCount: 0,
    announcementCount: 0,
    documentCount: 0,
    mediaCount: 0,
    discoverable: false,
    status: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("groups").doc(groupId).collection("members").doc(ALICE_UID), {
    groupId,
    userId: ALICE_UID,
    displayName: "Alice Sharma",
    phoneMasked: "+91 ••••••3210",
    role: "OWNER",
    status: "ACTIVE",
    muted: false,
    joinedAt: now,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("users").doc(ALICE_UID).collection("memberships").doc(groupId), {
    groupId,
    userId: ALICE_UID,
    groupName: "Private Team Group",
    groupDescription: "Invite-only announcements and PDFs",
    role: "OWNER",
    muted: false,
    urgentOnly: false,
    memberCount: 1,
    unreadCount: 0,
    joinedAt: now,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("invite_codes").doc(inviteCode), {
    code: inviteCode,
    groupId,
    groupName: "Private Team Group",
    groupDescription: "Invite-only announcements and PDFs",
    ownerId: ALICE_UID,
    enabled: true,
    approvalRequired: false,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Uninvited Bob & Charlie CANNOT list groups, CANNOT read group, CANNOT list invite codes, CANNOT self-join without invite/code
  await assertFails(bobDb.collection("groups").get());
  await assertFails(bobDb.collection("groups").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("groups").doc(groupId).get());
  await assertFails(bobDb.collection("invite_codes").get());
  await assertFails(
    bobDb.collection("groups").doc(groupId).collection("messages").where("groupId", "==", groupId).get()
  );
  await assertFails(
    bobDb.collection("groups").doc(groupId).collection("members").doc(BOB_UID).set({
      groupId,
      userId: BOB_UID,
      displayName: "Bob Verma",
      role: "MEMBER",
      status: "ACTIVE",
      muted: false,
      joinedAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Alice invites Bob directly via /users/{BOB_UID}/invitations/{groupId}
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("invitations").doc(groupId).set({
      groupId,
      userId: BOB_UID,
      groupName: "Private Team Group",
      groupDescription: "Invite-only announcements and PDFs",
      category: "Community",
      invitedByUserId: ALICE_UID,
      invitedByName: "Alice Sharma",
      memberCount: 1,
      status: "PENDING",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );

  // Bob can see his own invitation and accept it; Charlie still cannot see Bob's invitation or the group!
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("invitations").get());
  await assertFails(charlieDb.collection("users").doc(BOB_UID).collection("invitations").get());
  await assertFails(charlieDb.collection("groups").doc(groupId).get());

  // Bob accepts invitation atomically (member + membership + group memberCount + delete invitation)
  const bobAcceptBatch = bobDb.batch();
  bobAcceptBatch.set(bobDb.collection("groups").doc(groupId).collection("members").doc(BOB_UID), {
    groupId,
    userId: BOB_UID,
    displayName: "Bob Verma",
    role: "MEMBER",
    status: "ACTIVE",
    muted: false,
    joinedAt: pastDate(1800),
    updatedAt: pastDate(1800),
  });
  bobAcceptBatch.set(bobDb.collection("users").doc(BOB_UID).collection("memberships").doc(groupId), {
    groupId,
    userId: BOB_UID,
    groupName: "Private Team Group",
    groupDescription: "Invite-only announcements and PDFs",
    role: "MEMBER",
    muted: false,
    urgentOnly: false,
    memberCount: 2,
    unreadCount: 0,
    joinedAt: pastDate(1800),
    updatedAt: pastDate(1800),
  });
  bobAcceptBatch.update(bobDb.collection("groups").doc(groupId), {
    memberCount: 2,
    updatedAt: pastDate(1800),
  });
  bobAcceptBatch.delete(bobDb.collection("users").doc(BOB_UID).collection("invitations").doc(groupId));
  await assertSucceeds(bobAcceptBatch.commit());

  // Charlie joins using exact invite code lookup
  await assertSucceeds(charlieDb.collection("invite_codes").doc(inviteCode).get());
  const charlieJoinBatch = charlieDb.batch();
  charlieJoinBatch.set(charlieDb.collection("groups").doc(groupId).collection("members").doc(CHARLIE_UID), {
    groupId,
    userId: CHARLIE_UID,
    displayName: "Charlie Singh",
    inviteCodeUsed: inviteCode,
    role: "MEMBER",
    status: "ACTIVE",
    muted: false,
    joinedAt: pastDate(1600),
    updatedAt: pastDate(1600),
  });
  charlieJoinBatch.set(charlieDb.collection("users").doc(CHARLIE_UID).collection("memberships").doc(groupId), {
    groupId,
    userId: CHARLIE_UID,
    groupName: "Private Team Group",
    groupDescription: "Invite-only announcements and PDFs",
    role: "MEMBER",
    muted: false,
    urgentOnly: false,
    memberCount: 3,
    unreadCount: 0,
    joinedAt: pastDate(1600),
    updatedAt: pastDate(1600),
  });
  charlieJoinBatch.update(charlieDb.collection("groups").doc(groupId), {
    memberCount: 3,
    updatedAt: pastDate(1600),
  });
  await assertSucceeds(charlieJoinBatch.commit());

  // Alice uploads a PDF chunk BEFORE committing the DOCUMENT message
  const msgId = "msg_pdf_001";
  await assertSucceeds(
    aliceDb.collection("groups").doc(groupId).collection("messages").doc(msgId).collection("chunks").doc("0").set({
      groupId,
      messageId: msgId,
      senderId: ALICE_UID,
      chunkIndex: 0,
      dataBase64: "JVBERi0xLjQK",
      createdAt: pastDate(1500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("groups").doc(groupId).collection("messages").doc(msgId).set({
      groupId,
      senderId: ALICE_UID,
      senderName: "Alice Sharma",
      senderRole: "OWNER",
      contentType: "DOCUMENT",
      text: "Important circular PDF",
      formattedStyle: "NORMAL",
      attachmentName: "circular.pdf",
      attachmentMimeType: "application/pdf",
      attachmentSizeBytes: 12000,
      chunkCount: 1,
      pinned: false,
      urgent: false,
      deliveredCount: 1,
      readCount: 1,
      downloadCount: 0,
      watchedCount: 0,
      completedWatchCount: 0,
      listenedCount: 0,
      completedListenCount: 0,
      totalMembersSnapshot: 3,
      deleted: false,
      createdAt: pastDate(1400),
      updatedAt: pastDate(1400),
    })
  );

  // Member Bob can read the message and download its PDF chunk!
  await assertSucceeds(
    bobDb.collection("groups").doc(groupId).collection("messages").where("groupId", "==", groupId).get()
  );
  await assertSucceeds(
    bobDb.collection("groups").doc(groupId).collection("messages").doc(msgId).collection("chunks").doc("0").get()
  );

  // Bob records VIEWED receipt and increments readCount
  await assertSucceeds(
    bobDb.collection("groups").doc(groupId).collection("messages").doc(msgId).collection("receipts").doc(BOB_UID).set({
      groupId,
      messageId: msgId,
      userId: BOB_UID,
      userName: "Bob Verma",
      status: "VIEWED",
      deliveredAt: pastDate(1100),
      readAt: pastDate(1000),
      openedAt: pastDate(1000),
      downloaded: false,
      progressPercent: 100,
      completed: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("groups").doc(groupId).collection("messages").doc(msgId).update({
      readCount: 2,
      updatedAt: pastDate(900),
    })
  );
});

// ------------------------------------------------------------------
// 5. Reports & Moderation Rules
// ------------------------------------------------------------------
test("Users can submit reports and view only their own; only admins resolve reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "bijnor10@gmail.com", email_verified: true }).firestore();
  const now = pastDate(3000);

  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_01").set({
      reporterId: ALICE_UID,
      reporterName: "Alice Sharma",
      groupId: "grp_private_01",
      groupName: "Private Team Group",
      messageId: "msg_pdf_001",
      reportedUserId: BOB_UID,
      reportedUserName: "Bob Verma",
      reason: "SPAM",
      details: "Repeated promotional links",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("reports").doc("rep_01").get());
  await assertSucceeds(aliceDb.collection("reports").where("reporterId", "==", ALICE_UID).get());
  await assertSucceeds(adminDb.collection("reports").get());
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_01").update({
      status: "RESOLVED",
      resolutionNote: "Removed spam message and warned user.",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    adminDb.collection("reports").doc("rep_01").update({
      status: "DISMISSED",
      updatedAt: pastDate(500),
    })
  );
});

// ------------------------------------------------------------------
// 6. App Update Release Publishing & Broadcast Notifications
// ------------------------------------------------------------------
test("Only admin can publish app updates with valid HTTPS link and broadcast APP_UPDATE alerts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "BIJNOR10@gmail.com", email_verified: true }).firestore();
  const now = pastDate(2000);

  // Non-admin cannot publish app update config
  await assertFails(
    aliceDb.collection("platform_config").doc("settings").set({
      maxFileSizeMb: 50,
      maxGroupMembers: 20000,
      notificationBatchWindowSec: 30,
      allowPublicGroupCreation: false,
      latestVersionCode: 2,
      latestVersionName: "1.1",
      updateTitle: "Fake Update",
      updateNotes: "Unauthorized",
      updateUrl: "https://example.com/chatmi",
      forceUpdate: false,
      updatePublishedAt: now,
      updatedBy: ALICE_UID,
      updatedAt: now,
    })
  );

  // Admin cannot publish unsafe non-HTTPS URL (blocks javascript: / http:)
  await assertFails(
    adminDb.collection("platform_config").doc("settings").set({
      maxFileSizeMb: 50,
      maxGroupMembers: 20000,
      notificationBatchWindowSec: 30,
      allowPublicGroupCreation: false,
      latestVersionCode: 2,
      latestVersionName: "1.1",
      updateTitle: "Chatmi v1.1",
      updateNotes: "Bug fixes",
      updateUrl: "javascript:alert(1)",
      forceUpdate: false,
      updatePublishedAt: now,
      updatedBy: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Admin CAN publish valid HTTPS update release
  await assertSucceeds(
    adminDb.collection("platform_config").doc("settings").set({
      maxFileSizeMb: 50,
      maxGroupMembers: 20000,
      notificationBatchWindowSec: 30,
      allowPublicGroupCreation: false,
      latestVersionCode: 2,
      latestVersionName: "1.1",
      updateTitle: "Chatmi v1.1 Available",
      updateNotes: "PDF viewer, video player & custom wallpapers added.",
      updateUrl: "https://play.google.com/store/apps/details?id=com.aistudio.chatmi.rxktmq",
      forceUpdate: false,
      updatePublishedAt: now,
      updatedBy: ADMIN_UID,
      updatedAt: now,
    })
  );

  // Installed user can read latest release info
  await assertSucceeds(aliceDb.collection("platform_config").doc("settings").get());

  // Admin can broadcast APP_UPDATE notification to installed user's inbox
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("notifications").doc("upd_v2").set({
      userId: ALICE_UID,
      groupId: "",
      groupName: "Chatmi App Update",
      type: "APP_UPDATE",
      title: "Chatmi v1.1 Available",
      body: "PDF viewer, video player & custom wallpapers added.",
      read: false,
      urgent: true,
      referenceId: "v2",
      createdAt: now,
      updatedAt: now,
    })
  );
});

// ------------------------------------------------------------------
// 7. Profile Photo Upload (Data URI) & Member Contact Number Sync
// ------------------------------------------------------------------
test("Members can upload profile photo data URI and publish contact number in public directory", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = pastDate(3000);
  const sampleAvatarDataUri = "data:image/jpeg;base64," + "A".repeat(4096);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      email: "alice@example.com",
      countryCode: "+91",
      phoneNumber: "9876543210",
      about: "Organizer",
      photoUrl: sampleAvatarDataUri,
      role: "MEMBER",
      accountStatus: "ACTIVE",
      language: "en",
      themeMode: "SYSTEM",
      readReceiptsEnabled: true,
      showPhoneToMembers: true,
      blockedUserIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      about: "Organizer",
      photoUrl: sampleAvatarDataUri,
      phoneMasked: "+91 9876543210",
      role: "MEMBER",
      accountStatus: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Another signed-in member can read Alice's public profile with photo and contact number
  await assertSucceeds(bobDb.collection("public_profiles").where("accountStatus", "==", "ACTIVE").get());
  // Bob cannot modify Alice's photo or contact number
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      phoneMasked: "+91 0000000000",
      updatedAt: pastDate(1000),
    })
  );
});

// ------------------------------------------------------------------
// 8. Total Software Downloads (/app_installs) & Auto-Update Flag
// ------------------------------------------------------------------
test("Users record their own software install/update downloads; only admins list total downloads and enable autoUpdate", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "BIJNOR10@gmail.com", email_verified: true }).firestore();
  const now = pastDate(3000);

  // Alice records her initial app installation (downloadCount must start at 1)
  await assertSucceeds(
    aliceDb.collection("app_installs").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      appVersionCode: 1,
      appVersionName: "1.0",
      deviceModel: "Google Pixel 8",
      downloadCount: 1,
      installedAt: now,
      updatedAt: now,
    })
  );

  // Alice can increment downloadCount by +1 when downloading an update
  await assertSucceeds(
    aliceDb.collection("app_installs").doc(ALICE_UID).update({
      appVersionCode: 2,
      appVersionName: "1.1",
      downloadCount: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Alice CANNOT arbitrarily inflate downloadCount by +50
  await assertFails(
    aliceDb.collection("app_installs").doc(ALICE_UID).update({
      downloadCount: 52,
      updatedAt: pastDate(500),
    })
  );

  // Bob CANNOT read Alice's install record or list all software downloads
  await assertFails(bobDb.collection("app_installs").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("app_installs").get());

  // Admin CAN list all software downloads and publish autoUpdateEnabled: true
  await assertSucceeds(adminDb.collection("app_installs").get());
  await assertSucceeds(
    adminDb.collection("platform_config").doc("settings").set({
      maxFileSizeMb: 50,
      maxGroupMembers: 20000,
      notificationBatchWindowSec: 30,
      allowPublicGroupCreation: false,
      latestVersionCode: 3,
      latestVersionName: "1.2",
      updateTitle: "Chatmi v1.2 Auto Update",
      updateNotes: "Faster chat and QR scanner.",
      updateUrl: "https://play.google.com/store/apps/details?id=com.aistudio.chatmi.rxktmq",
      forceUpdate: false,
      autoUpdateEnabled: true,
      updatePublishedAt: pastDate(500),
      updatedBy: ADMIN_UID,
      updatedAt: pastDate(500),
    })
  );
});



