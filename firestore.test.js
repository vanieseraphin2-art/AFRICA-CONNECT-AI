const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users are denied across private and social collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("public_profiles").get());
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("live_rooms").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("follows").where("followerId", "==", ALICE_UID).get());
});

test("Public profiles & follows: create, self-follow blocked, counter +/-1 allowed, arbitrary edit denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Amina Diallo",
      headline: "Tech Lead",
      country: "Dakar",
      sector: "TECH",
      bio: "Passionnée d'IA",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      updatedAt: past,
    })
  );

  // Reject self-follow
  await assertFails(
    aliceDb.collection("follows").doc(`${ALICE_UID}_${ALICE_UID}`).set({
      followerId: ALICE_UID,
      targetId: ALICE_UID,
      createdAt: past,
    })
  );

  // Bob follows Alice
  await assertSucceeds(
    bobDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerId: BOB_UID,
      targetId: ALICE_UID,
      createdAt: past,
    })
  );

  // Bob increments Alice's followersCount by +1
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      followersCount: 1,
    })
  );

  // Bob cannot hijack Alice's displayName or jump followersCount by +100
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({ displayName: "Fake" })
  );
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({ followersCount: 100 })
  );

  // Discovery query on public_profiles must succeed for signed-in users
  await assertSucceeds(
    bobDb.collection("public_profiles").orderBy("updatedAt", "desc").limit(60).get()
  );

  // Queries aligned with rules succeed
  await assertSucceeds(
    bobDb.collection("follows").where("followerId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("follows").where("targetId", "==", ALICE_UID).get()
  );

  // Bob unfollows Alice
  await assertSucceeds(
    bobDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).delete()
  );
});

test("Publications: create, query PUBLIC, like +/-1, comment, report, cross-user delete blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Amina Diallo",
      authorHeadline: "Tech Lead",
      content: "Lancement de notre nouveau programme IA à Dakar !",
      category: "TECH",
      tags: ["IA", "Afrique"],
      likesCount: 0,
      commentsCount: 0,
      visibility: "PUBLIC",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered PUBLIC query succeeds; unfiltered list fails
  await assertSucceeds(
    bobDb.collection("posts").where("visibility", "==", "PUBLIC").orderBy("createdAt", "desc").get()
  );
  await assertFails(bobDb.collection("posts").get());

  // Bob likes post_1 and saves marker
  await assertSucceeds(bobDb.collection("posts").doc("post_1").update({ likesCount: 1 }));
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_1").set({
      userId: BOB_UID,
      postId: "post_1",
      createdAt: past,
    })
  );

  // Bob comments on post_1
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Kofi Mensah",
      text: "Félicitations !",
      createdAt: past,
    })
  );
  await assertSucceeds(bobDb.collection("posts").doc("post_1").update({ commentsCount: 1 }));

  // Bob cannot delete Alice's post
  await assertFails(bobDb.collection("posts").doc("post_1").delete());

  // Bob can submit write-only moderation report, cannot read reports
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterId: BOB_UID,
      targetType: "POST",
      targetId: "post_1",
      reason: "Test de signalement UGC",
      createdAt: past,
    })
  );
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
});

test("Live rooms: create, public query, chat message, reaction +1, host end", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("live_rooms").doc("live_1").set({
      hostId: ALICE_UID,
      hostName: "Amina Diallo",
      title: "Pitch & Financement en Afrique",
      topic: "Session Q&A en direct pour startups francophones.",
      category: "BUSINESS",
      status: "LIVE",
      visibility: "PUBLIC",
      viewersCount: 1,
      reactionsCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("live_rooms").where("visibility", "==", "PUBLIC").orderBy("createdAt", "desc").get()
  );

  // Bob joins, sends chat message, sends reaction
  await assertSucceeds(bobDb.collection("live_rooms").doc("live_1").update({ viewersCount: 2 }));
  await assertSucceeds(bobDb.collection("live_rooms").doc("live_1").update({ reactionsCount: 1 }));
  await assertSucceeds(
    bobDb.collection("live_rooms").doc("live_1").collection("messages").doc("m_1").set({
      roomId: "live_1",
      senderId: BOB_UID,
      senderName: "Kofi Mensah",
      text: "Bonjour tout le monde depuis Abidjan !",
      kind: "CHAT",
      createdAt: past,
    })
  );

  // Host updates camera status and publishes a live preview frame
  await assertSucceeds(
    aliceDb.collection("live_rooms").doc("live_1").update({
      cameraEnabled: true,
      cameraFacing: "FRONT",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("live_rooms").doc("live_1").collection("stream").doc("frame").set({
      roomId: "live_1",
      hostId: ALICE_UID,
      frameData: "AAAA",
      cameraFacing: "FRONT",
      active: true,
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  // Signed-in viewer can read frame, cannot overwrite frame
  await assertSucceeds(
    bobDb.collection("live_rooms").doc("live_1").collection("stream").doc("frame").get()
  );
  await assertFails(
    bobDb.collection("live_rooms").doc("live_1").collection("stream").doc("frame").set({
      roomId: "live_1",
      hostId: BOB_UID,
      frameData: "BBBB",
      cameraFacing: "BACK",
      active: true,
      updatedAt: new Date(Date.now() - 1100),
    })
  );
  // Oversized frame is denied
  await assertFails(
    aliceDb.collection("live_rooms").doc("live_1").collection("stream").doc("frame").set({
      roomId: "live_1",
      hostId: ALICE_UID,
      frameData: "A".repeat(28001),
      cameraFacing: "FRONT",
      active: true,
      updatedAt: new Date(Date.now() - 1100),
    })
  );

  // Non-host cannot end live
  await assertFails(
    bobDb.collection("live_rooms").doc("live_1").update({ status: "ENDED", updatedAt: new Date(Date.now() - 1000) })
  );

  // Host can end live
  await assertSucceeds(
    aliceDb.collection("live_rooms").doc("live_1").update({ status: "ENDED", cameraEnabled: false, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Monetization & gifts: welcome wallet, no self-minting, atomic gift debit, unbacked gift denied, payout requests", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Reject creating wallet with inflated coins
  await assertFails(
    aliceDb.collection("wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      coinsBalance: 9999,
      spentCoins: 0,
      monetizationEnabled: true,
      tier: "FREE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid welcome wallet (100 coins)
  await assertSucceeds(
    aliceDb.collection("wallets").doc(ALICE_UID).set({
      userId: ALICE_UID,
      coinsBalance: 100,
      spentCoins: 0,
      monetizationEnabled: true,
      supportGoal: "Soutenir mes lives IA",
      tier: "FREE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob cannot read Alice's private wallet
  await assertFails(bobDb.collection("wallets").doc(ALICE_UID).get());

  // Alice cannot mint coins or self-upgrade tier
  await assertFails(
    aliceDb.collection("wallets").doc(ALICE_UID).update({
      coinsBalance: 500,
      spentCoins: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("wallets").doc(ALICE_UID).update({
      tier: "PRO",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unbacked gift without debiting wallet is denied
  await assertFails(
    aliceDb.collection("gifts").doc("gift_free").set({
      senderId: ALICE_UID,
      senderName: "Amina Diallo",
      recipientId: BOB_UID,
      recipientName: "Kofi Mensah",
      giftType: "AFRICAN_COFFEE",
      giftLabel: "Café Africain",
      giftEmoji: "☕",
      amount: 25,
      contextType: "POST",
      contextId: "post_1",
      createdAt: past,
    })
  );

  // Atomic batch debiting wallet + creating gift succeeds
  const batch = aliceDb.batch();
  batch.update(aliceDb.collection("wallets").doc(ALICE_UID), {
    coinsBalance: 75,
    spentCoins: 25,
    updatedAt: new Date(Date.now() - 1000),
  });
  batch.set(aliceDb.collection("gifts").doc("gift_valid"), {
    senderId: ALICE_UID,
    senderName: "Amina Diallo",
    recipientId: BOB_UID,
    recipientName: "Kofi Mensah",
    giftType: "AFRICAN_COFFEE",
    giftLabel: "Café Africain",
    giftEmoji: "☕",
    amount: 25,
    contextType: "POST",
    contextId: "post_1",
    createdAt: past,
  });
  await assertSucceeds(batch.commit());

  // Both sender and recipient can list their own gifts
  await assertSucceeds(aliceDb.collection("gifts").where("senderId", "==", ALICE_UID).get());
  await assertSucceeds(bobDb.collection("gifts").where("recipientId", "==", BOB_UID).get());

  // Payout request under 500 denied, >= 500 allowed
  await assertFails(
    bobDb.collection("payout_requests").doc("pay_low").set({
      userId: BOB_UID,
      amountCoins: 100,
      payoutMethod: "MOBILE_MONEY",
      contactHandle: "+221770000000",
      status: "PENDING_REVIEW",
      createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("payout_requests").doc("pay_ok").set({
      userId: BOB_UID,
      amountCoins: 500,
      payoutMethod: "MOBILE_MONEY",
      contactHandle: "+221770000000",
      status: "PENDING_REVIEW",
      createdAt: past,
    })
  );
});

