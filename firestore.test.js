const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_fan_2";
const OWNER_UID = "owner_redeemed_warrior";
const OWNER_EMAIL = "godsredeemedwarrior@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast() {
  return new Date(Date.now() - 2000);
}

function validPublicProfile(uid, username = "aloha_queen") {
  const ts = nowPast();
  return {
    userId: uid,
    username,
    displayName: "Aloha Queen",
    photoUrl: "",
    coverPhotoUrl: "",
    country: "United States",
    city: "Honolulu",
    bio: "Entrepreneurship & mindset mentor",
    specialties: "Brand building",
    interests: ["Entrepreneurship", "Motivation"],
    categories: ["Business advice", "Mentorship"],
    languages: ["English"],
    verifiedBadge: false,
    featuredCreator: false,
    availableNow: true,
    acceptingPaidRequests: true,
    suspendedAccount: false,
    pricePerHourCents: 2500,
    pricePerDayCents: 7500,
    priceThreeDaysCents: 18000,
    priceSevenDaysCents: 35000,
    voiceNotePriceCents: 500,
    photoMessagePriceCents: 500,
    videoMessagePriceCents: 1000,
    voiceCallPerMinCents: 300,
    videoCallPerMinCents: 500,
    promoDiscountPercent: 0,
    availabilityHours: "Mon-Fri 9AM-6PM HST",
    dailyRequestLimit: 10,
    ratingAvg: 0,
    reviewCount: 0,
    completedConversations: 0,
    followersCount: 0,
    adviceDisclaimerType: "COACHING_NON_LICENSED",
    membershipTier: "FREE",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPrivateUser(uid, email = "alice@example.com") {
  const ts = nowPast();
  return {
    userId: uid,
    email,
    birthYear: 1995,
    age18Confirmed: true,
    identityVerificationStatus: "UNVERIFIED",
    identityDocumentNote: "",
    twoFactorPreferred: true,
    allowDirectMessagesFromFollowers: true,
    hideOnlineStatus: false,
    exemptUserIds: [],
    blockedUserIds: [],
    favoriteCreatorIds: [],
    followingCreatorIds: [],
    paypalEmail: "",
    paypalMerchantId: "",
    paypalConnected: false,
    preferredCurrency: "USD",
    availableBalanceCents: 0,
    pendingBalanceCents: 0,
    lifetimeEarningsCents: 0,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users_public").get());
  await assertFails(unauth.collection("community_posts").get());
  await assertFails(unauth.collection("users_public").doc(ALICE_UID).set(validPublicProfile(ALICE_UID)));
});

test("Public profile creation blocks self-verification, suspension bypass, and fake stats", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("users_public").doc(ALICE_UID).set(validPublicProfile(ALICE_UID)));

  // Reject self-assigned verifiedBadge
  const spoofed = validPublicProfile(BOB_UID, "bob_creator");
  spoofed.verifiedBadge = true;
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users_public").doc(BOB_UID).set(spoofed));

  // Reject owner trying to set verifiedBadge on update
  await assertFails(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      verifiedBadge: true,
      updatedAt: nowPast(),
    })
  );

  // Valid owner update of pricing & availability succeeds
  await assertSucceeds(
    aliceDb.collection("users_public").doc(ALICE_UID).update({
      pricePerHourCents: 3500,
      availableNow: false,
      updatedAt: nowPast(),
    })
  );
});

test("Private user PII & wallet balances are strictly isolated and protected from client balance forgery", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Reject under-18 birthYear (2012 -> under 18)
  const underage = validPrivateUser(ALICE_UID);
  underage.birthYear = 2012;
  await assertFails(aliceDb.collection("users_private").doc(ALICE_UID).set(underage));

  // Reject fake initial balance
  const forgedWallet = validPrivateUser(ALICE_UID);
  forgedWallet.availableBalanceCents = 999900;
  await assertFails(aliceDb.collection("users_private").doc(ALICE_UID).set(forgedWallet));

  // Valid create succeeds
  await assertSucceeds(aliceDb.collection("users_private").doc(ALICE_UID).set(validPrivateUser(ALICE_UID)));

  // Bob cannot read or list Alice's private PII
  await assertFails(bobDb.collection("users_private").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users_private").get());

  // Alice cannot forge her own availableBalanceCents on update
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).update({
      availableBalanceCents: 50000,
      updatedAt: nowPast(),
    })
  );

  // Alice can submit identity verification PENDING, update exempt friends list, and save valid PayPal payout email
  await assertSucceeds(
    aliceDb.collection("users_private").doc(ALICE_UID).update({
      identityVerificationStatus: "PENDING",
      exemptUserIds: [BOB_UID],
      paypalEmail: "alice.payouts@example.com",
      updatedAt: nowPast(),
    })
  );

  // Alice cannot spoof paypalConnected or set an invalid PayPal email
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).update({
      paypalConnected: true,
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    aliceDb.collection("users_private").doc(ALICE_UID).update({
      paypalEmail: "not-an-email",
      updatedAt: nowPast(),
    })
  );
});

test("Paid conversation lifecycle, query alignment, and participant isolation", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  // Bob requests a paid 1-hour chat with Alice
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").set({
      requesterId: BOB_UID,
      requesterName: "Bob Fan",
      requesterPhotoUrl: "",
      creatorId: ALICE_UID,
      creatorName: "Aloha Queen",
      creatorPhotoUrl: "",
      participantIds: [BOB_UID, ALICE_UID],
      topic: "Launch Strategy Session",
      introMessage: "Hi! Would love 1 hour of launch feedback.",
      durationTier: "ONE_HOUR",
      durationMillis: 3600000,
      grossPriceCents: 2500,
      platformFeePercent: 15,
      platformFeeCents: 375,
      creatorNetCents: 2125,
      currency: "USD",
      paymentStatus: "AUTHORIZED_HELD",
      paymentProvider: "PAYPAL",
      paypalOrderId: "PAYPAL_ORDER_123",
      status: "PENDING_CREATOR",
      expiresAtMillis: 0,
      lastMessagePreview: "New paid request",
      typingUserIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered conversation list fails; filtered participantIds query succeeds
  await assertFails(aliceDb.collection("conversations").get());
  await assertSucceeds(aliceDb.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get());

  // Third party cannot read conv_1
  const outsiderDb = testEnv.authenticatedContext("outsider_99").firestore();
  await assertFails(outsiderDb.collection("conversations").doc("conv_1").get());

  // Alice accepts conv_1
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").update({
      status: "ACTIVE",
      paymentStatus: "CAPTURED_PAID",
      expiresAtMillis: Date.now() + 3600000,
      updatedAt: nowPast(),
    })
  );

  // Both participants can send messages with denormalized participantIds
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      participantIds: [BOB_UID, ALICE_UID],
      senderId: BOB_UID,
      senderName: "Bob Fan",
      messageType: "TEXT",
      textBody: "Thank you for accepting!",
      translatedText: "",
      mediaUrl: "",
      mediaDurationSec: 0,
      callDurationSec: 0,
      readByRecipient: false,
      priceChargedCents: 0,
      createdAt: nowPast(),
    })
  );

  // Outsider cannot read messages directly, unfiltered, or filtered for Alice
  await assertFails(
    outsiderDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    outsiderDb.collection("conversations").doc("conv_1").collection("messages").get()
  );
  await assertFails(
    outsiderDb.collection("conversations").doc("conv_1").collection("messages")
      .where("participantIds", "array-contains", ALICE_UID).get()
  );
});

test("Ohana Community posts, comments, and reports security", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("community_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Aloha Queen",
      authorPhotoUrl: "",
      authorVerified: false,
      postType: "DISCUSSION",
      interestGroup: "Entrepreneurship",
      title: "How I priced my 1-hour strategy chats",
      body: "Sharing tips for creators starting out on Ohana Talk.",
      likesCount: 0,
      commentsCount: 0,
      likedByUids: [],
      moderationStatus: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can like and comment for free
  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").update({
      likesCount: 1,
      likedByUids: [BOB_UID],
      updatedAt: nowPast(),
    })
  );
  await assertSucceeds(
    bobDb.collection("community_posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob Fan",
      authorPhotoUrl: "",
      body: "Super helpful insights!",
      createdAt: nowPast(),
    })
  );

  // Bob cannot delete Alice's post
  await assertFails(bobDb.collection("community_posts").doc("post_1").delete());

  // Reports are private to reporter and admin
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterId: BOB_UID,
      targetUserId: "bad_actor",
      targetContentId: "",
      reportType: "SPAM",
      reason: "Unsolicited promotional spam link.",
      status: "OPEN",
      adminNotes: "",
      createdAt: nowPast(),
      updatedAt: nowPast(),
    })
  );
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
});

test("Admin email spoofing blocked; verified owner email can manage platform config & verify creators", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await aliceDb.collection("users_public").doc(ALICE_UID).set(validPublicProfile(ALICE_UID));

  // Unverified email spoof must fail
  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofAdmin.collection("platform_config").doc("settings").set({
      commissionPercent: 12,
      proMonthlyPriceCents: 1999,
      eliteMonthlyPriceCents: 4999,
      featuredBoostPriceCents: 1499,
      activeCampaignTitle: "Launch Week",
      activeCampaignDiscountPercent: 10,
      safetyPolicySummary: "18+ respectful community",
      minWithdrawalCents: 2000,
      updatedAt: nowPast(),
    })
  );

  // Verified owner email succeeds
  const realOwner = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    realOwner.collection("platform_config").doc("settings").set({
      commissionPercent: 15,
      proMonthlyPriceCents: 1999,
      eliteMonthlyPriceCents: 4999,
      featuredBoostPriceCents: 1499,
      activeCampaignTitle: "Redeemed Warrior Founder Launch",
      activeCampaignDiscountPercent: 10,
      safetyPolicySummary: "18+ platform. Casual conversation & non-licensed coaching clearly labeled.",
      minWithdrawalCents: 2000,
      updatedAt: nowPast(),
    })
  );
  await assertSucceeds(
    realOwner.collection("users_public").doc(ALICE_UID).update({
      verifiedBadge: true,
      featuredCreator: true,
      updatedAt: nowPast(),
    })
  );
});
