const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_123";
const BOB = "bob_456";
const ADMIN_EMAIL = "nepalivivek251@gmail.com";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = (msAgo = 2000) => new Date(Date.now() - msAgo);
const futureTs = () => new Date(Date.now() + 60000);

function validUserPayload(uid, overrides = {}) {
  const ts = pastTs(5000);
  return {
    userId: uid,
    username: `user_${uid.slice(0, 6)}`,
    displayName: "Ytok Creator",
    ytokId: "YT-123456",
    bio: "Hello from Nepal",
    avatarUrl: "",
    country: "Nepal",
    language: "EN",
    privateAccount: false,
    verified: false,
    monetized: false,
    suspended: false,
    followersCount: 0,
    followingCount: 0,
    likesCount: 0,
    totalViews: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validWalletPayload(uid, overrides = {}) {
  const ts = pastTs(5000);
  return {
    userId: uid,
    currency: "NPR",
    availableNpr: 0,
    pendingNpr: 0,
    totalEarningsNpr: 0,
    videoEarningsNpr: 0,
    giftEarningsNpr: 0,
    rewardEarningsNpr: 0,
    coinBalance: 0,
    totalGiftsSentCoins: 0,
    totalGiftsReceivedCoins: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied across all Ytok collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("posts").where("removed", "==", false).where("visibility", "==", "PUBLIC").get());
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("wallets").doc(ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).set(validUserPayload(ALICE)));
});

test("User profile creation blocks self-verification, self-monetization, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(validUserPayload(ALICE)));
  await assertFails(aliceDb.collection("users").doc(BOB).set(validUserPayload(BOB, { verified: true })));
  await assertFails(aliceDb.collection("users").doc("charlie_1").set(validUserPayload("charlie_1", { monetized: true })));
  await assertFails(aliceDb.collection("users").doc("dave_1").set(validUserPayload("dave_1", { createdAt: futureTs() })));

  // Owner edit works; cannot escalate verified flag
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).update({ bio: "Updated bio", updatedAt: pastTs(1000) }));
  await assertFails(aliceDb.collection("users").doc(ALICE).update({ verified: true, updatedAt: pastTs(1000) }));

  // Discover query aligns with rules
  await assertSucceeds(aliceDb.collection("users").where("suspended", "==", false).get());
});

test("Private PII info is strictly owner or admin only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("private").doc("info").set({
      userId: ALICE,
      email: "alice@example.com",
      phone: "",
      timezone: "Asia/Kathmandu",
      themeMode: "DARK",
      notifyLikes: true,
      notifyComments: true,
      notifyFollowers: true,
      notifyLive: true,
      notifyGifts: true,
      updatedAt: pastTs(1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE).collection("private").doc("info").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("private").doc("info").get());
});

test("Posts enforce ownership, public/filtered list queries, and bounded likes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = pastTs(5000);
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE,
      authorUsername: "alice",
      authorDisplayName: "Alice",
      authorAvatarUrl: "",
      authorVerified: false,
      postType: "VIDEO",
      mediaUri: "",
      mediaUris: [],
      coverColorHex: "#FF1E6E",
      caption: "Hello Kathmandu!",
      hashtags: ["nepal", "ytok"],
      musicId: "",
      musicTitle: "Original Sound",
      musicArtist: "Alice",
      filterName: "Original",
      durationSec: 15,
      country: "Nepal",
      language: "EN",
      visibility: "PUBLIC",
      likesCount: 0,
      dislikesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      viewsCount: 0,
      savesCount: 0,
      removed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered feed query matches Kotlin repo
  await assertSucceeds(
    bobDb.collection("posts").where("removed", "==", false).where("visibility", "==", "PUBLIC").get()
  );
  // Unfiltered list query denied
  await assertFails(bobDb.collection("posts").get());

  // Bob can increment likes by 1, cannot jump by 1000 or hijack caption
  await assertSucceeds(bobDb.collection("posts").doc("post_1").update({ likesCount: 1, dislikesCount: 0, updatedAt: pastTs(500) }));
  await assertFails(bobDb.collection("posts").doc("post_1").update({ likesCount: 1000, dislikesCount: 0, updatedAt: pastTs(500) }));
  await assertFails(bobDb.collection("posts").doc("post_1").update({ caption: "Hacked", updatedAt: pastTs(500) }));
});

test("Wallet prevents cross-user reads and client coin/NPR minting", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  await assertSucceeds(aliceDb.collection("wallets").doc(ALICE).set(validWalletPayload(ALICE)));
  await assertFails(bobDb.collection("wallets").doc(ALICE).get());
  await assertFails(aliceDb.collection("wallets").doc(ALICE).update({ availableNpr: 5000, updatedAt: pastTs(1000) }));
  await assertFails(aliceDb.collection("wallets").doc(ALICE).update({ coinBalance: 9999, updatedAt: pastTs(1000) }));
  await assertSucceeds(aliceDb.collection("wallets").doc(ALICE).update({ currency: "NPR", updatedAt: pastTs(1000) }));
});

test("Withdrawals enforce min NPR 1000 and PENDING_REVIEW status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ts = pastTs(2000);
  const baseW = {
    userId: ALICE,
    username: "alice",
    method: "ESEWA",
    accountLabel: "9800000000",
    currency: "NPR",
    adminNote: "",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertFails(aliceDb.collection("withdrawals").doc("w_low").set({ ...baseW, amountNpr: 500, status: "PENDING_REVIEW" }));
  await assertFails(aliceDb.collection("withdrawals").doc("w_paid").set({ ...baseW, amountNpr: 1500, status: "PAID_CONFIRMED" }));
  await assertSucceeds(aliceDb.collection("withdrawals").doc("w_ok").set({ ...baseW, amountNpr: 1500, status: "PENDING_REVIEW" }));
  // Regular user cannot self-approve payout
  await assertFails(aliceDb.collection("withdrawals").doc("w_ok").update({ status: "PAID_CONFIRMED", updatedAt: pastTs(500) }));
});

test("Admin RBAC requires email_verified=true and blocks spoofed email", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE).set(validUserPayload(ALICE));
  });

  // Spoofed unverified admin email MUST fail
  const spoofDb = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("users").doc(ALICE).update({ verified: true, updatedAt: pastTs(500) }));
  await assertFails(
    spoofDb.collection("admin_settings").doc("platform").set({
      minFollowers: 500,
      minViews: 10000,
      minWithdrawalNpr: 1000,
      revenueRatePer1kViewsNpr: 5,
      coinPriceNprPer100: 150,
      platformNote: "Spoof",
      updatedAt: pastTs(500),
    })
  );

  // Real verified admin MUST succeed
  const adminDb = testEnv.authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(adminDb.collection("users").doc(ALICE).update({ verified: true, updatedAt: pastTs(500) }));
  await assertSucceeds(
    adminDb.collection("admin_settings").doc("platform").set({
      minFollowers: 500,
      minViews: 10000,
      minWithdrawalNpr: 1000,
      revenueRatePer1kViewsNpr: 10,
      coinPriceNprPer100: 150,
      platformNote: "Configured by Ytok Admin",
      updatedAt: pastTs(500),
    })
  );
});

test("Conversations and denormalized messages enforce participant-only access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_9").firestore();
  const convId = `${ALICE}_${BOB}`;
  const ts = pastTs(3000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantUids: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      lastMessage: "Namaste!",
      lastSenderId: ALICE,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      participantUids: [ALICE, BOB],
      senderId: ALICE,
      senderUsername: "alice",
      text: "Namaste!",
      createdAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("conversations").doc(convId).collection("messages").where("participantUids", "array-contains", BOB).get());
  await assertFails(charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").get());
  await assertFails(charlieDb.collection("conversations").doc(convId).collection("messages").where("participantUids", "array-contains", ALICE).get());
  await assertFails(charlieDb.collection("conversations").doc(convId).collection("messages").get());
});

test("LIVE and Monetization require 500 followers & 10000 views unless admin or admin-unlocked", async () => {
  const ts = pastTs(4000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE).set(validUserPayload(ALICE, { followersCount: 120, totalViews: 500 }));
    await db.collection("users").doc(BOB).set(validUserPayload(BOB, { followersCount: 500, totalViews: 10000 }));
  });

  const livePayload = (hostId) => ({
    hostId,
    hostUsername: "creator",
    hostDisplayName: "Creator",
    hostAvatarUrl: "",
    hostVerified: false,
    title: "Ytok LIVE Session",
    category: "Music",
    country: "Nepal",
    status: "LIVE",
    multiGuest: true,
    viewerCount: 1,
    heartsCount: 0,
    giftsTotalCoins: 0,
    accentColorHex: "#FF1E6E",
    createdAt: ts,
    updatedAt: ts,
  });

  const monoPayload = (uid) => ({
    userId: uid,
    username: "creator",
    displayName: "Creator",
    followersAtApply: 500,
    viewsAtApply: 10000,
    guidelinesAccepted: true,
    identityNote: "Citizenship ready",
    paymentMethod: "ESEWA",
    status: "PENDING",
    adminNote: "",
    createdAt: ts,
    updatedAt: ts,
  });

  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Below threshold: BOTH LIVE and Monetization are DENIED
  await assertFails(aliceDb.collection("live_streams").doc("live_alice").set(livePayload(ALICE)));
  await assertFails(aliceDb.collection("monetization_applications").doc("mono_alice").set(monoPayload(ALICE)));

  // Meets 500 followers AND 10,000 views: BOTH ALLOWED
  await assertSucceeds(bobDb.collection("live_streams").doc("live_bob").set(livePayload(BOB)));
  await assertSucceeds(bobDb.collection("monetization_applications").doc("mono_bob").set(monoPayload(BOB)));

  // Admin can unlock Alice manually, end Bob's stream, go LIVE unconditionally, and delete an ad
  await assertSucceeds(adminDb.collection("users").doc(ALICE).update({ monetized: true, updatedAt: pastTs(500) }));
  await assertSucceeds(aliceDb.collection("live_streams").doc("live_alice_ok").set(livePayload(ALICE)));
  await assertSucceeds(adminDb.collection("live_streams").doc("live_bob").update({ status: "ENDED", viewerCount: 0, updatedAt: pastTs(500) }));
  await assertSucceeds(adminDb.collection("live_streams").doc("live_admin").set(livePayload("admin_uid")));

  await assertSucceeds(adminDb.collection("ads").doc("ad_1").set({
    title: "Promo",
    sponsor: "Ytok",
    ctaLabel: "Explore",
    region: "Global",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(adminDb.collection("ads").doc("ad_1").delete());
});

