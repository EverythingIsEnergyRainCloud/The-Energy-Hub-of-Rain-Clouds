const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function serverTimestamp() {
  // Using Date in admin context or testEnv serverTimestamp via rules-unit-testing
  return new Date();
}

test("Unauthenticated user: cannot read workflows or digests", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("workflows").get());
  await assertFails(unauthDb.collection("content_digests").get());
  await assertFails(unauthDb.collection("qa_items").get());
  await assertFails(unauthDb.collection("forum_posts").get());
  await assertFails(unauthDb.collection("polls").get());
});

test("Workflows: owner can create, query, and update; cross-user and ghost fields rejected", async () => {
  const aliceCtx = testEnv.authenticatedContext(ALICE_UID);
  const aliceDb = aliceCtx.firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("workflows").doc("wf_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      name: "Long Video Overload Stack",
      description: "Extracts themes, trends, and voiceover script",
      automationTrigger: "MANUAL",
      nodes: [{ nodeId: "n1", serviceType: "VIDEO_INGESTION", label: "Video Ingest" }],
      edges: [],
      runCount: 0,
      lastOutputPreview: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read rejected
  await assertFails(bobDb.collection("workflows").doc("wf_1").get());

  // Unfiltered list rejected ("rules are not filters")
  await assertFails(aliceDb.collection("workflows").get());

  // Filtered owner list succeeds
  await assertSucceeds(
    aliceDb.collection("workflows").where("userId", "==", ALICE_UID).get()
  );

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("workflows").doc("wf_1").update({
      name: "Updated",
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("ContentDigests: private isolated to owner, community visible with matching filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("content_digests").doc("dig_priv").set({
      userId: ALICE_UID,
      authorName: "Alice",
      sourceTitle: "Private Keynote Recording",
      durationLabel: "45m 10s",
      executiveSummary: "Concise private summary.",
      themes: ["AI Agents"],
      talkingPoints: ["Point 1"],
      emergingTrends: ["Visual Orchestration"],
      trendMomentumScore: 88,
      voiceoverScript: "Welcome back...",
      visibility: "private",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("content_digests").doc("dig_pub").set({
      userId: ALICE_UID,
      authorName: "Alice",
      sourceTitle: "Public Creator Breakdown",
      durationLabel: "32m 00s",
      executiveSummary: "Public community summary.",
      themes: ["Creator Economy"],
      talkingPoints: ["Off-screen recording"],
      emergingTrends: ["Async Voiceovers"],
      trendMomentumScore: 92,
      voiceoverScript: "Here are the top 3 insights...",
      visibility: "community",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private digest
  await assertFails(bobDb.collection("content_digests").doc("dig_priv").get());

  // Bob CAN read Alice's community digest and query visibility == 'community'
  await assertSucceeds(bobDb.collection("content_digests").doc("dig_pub").get());
  await assertSucceeds(
    bobDb.collection("content_digests").where("visibility", "==", "community").get()
  );

  // Unfiltered query on content_digests fails
  await assertFails(bobDb.collection("content_digests").get());
});

test("Community Q&A, Forum Posts, and Atomic Polls: enforce parent existence and terminal locks", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("content_digests").doc("dig_1").set({
      userId: ALICE_UID,
      authorName: "Alice",
      sourceTitle: "AI Trends 2026",
      durationLabel: "50m",
      executiveSummary: "Summary",
      themes: ["Trends"],
      talkingPoints: ["Insights"],
      emergingTrends: ["Stacked LLMs"],
      trendMomentumScore: 90,
      voiceoverScript: "Script",
      visibility: "community",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Orphan Q&A rejected when digest does not exist
  await assertFails(
    bobDb.collection("qa_items").doc("qa_orphan").set({
      digestId: "missing_digest",
      digestTitle: "Missing",
      askerId: BOB_UID,
      askerName: "Bob",
      creatorId: ALICE_UID,
      question: "Does this exist?",
      answer: "",
      answeredBy: "",
      status: "open",
      upvoteCount: 0,
      visibility: "community",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid Q&A creation and terminal answer lock
  await assertSucceeds(
    bobDb.collection("qa_items").doc("qa_1").set({
      digestId: "dig_1",
      digestTitle: "AI Trends 2026",
      askerId: BOB_UID,
      askerName: "Bob",
      creatorId: ALICE_UID,
      question: "Which model handles voiceover pacing best?",
      answer: "",
      answeredBy: "",
      status: "open",
      upvoteCount: 0,
      visibility: "community",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Creator answers Q&A -> transitions to terminal 'answered'
  await assertSucceeds(
    aliceDb.collection("qa_items").doc("qa_1").update({
      answer: "Gemini 3.8 Flash with conversational pacing works great!",
      answeredBy: "Alice",
      status: "answered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Subsequent mutation after terminal 'answered' state is rejected!
  await assertFails(
    bobDb.collection("qa_items").doc("qa_1").update({
      upvoteCount: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Poll creation + atomic batch vote
  await assertSucceeds(
    aliceDb.collection("polls").doc("poll_1").set({
      digestId: "dig_1",
      digestTitle: "AI Trends 2026",
      creatorId: ALICE_UID,
      creatorName: "Alice",
      question: "Which deep-dive topic should I cover next?",
      options: ["Visual Node Stacking", "Off-Screen Voiceovers"],
      count0: 0,
      count1: 0,
      count2: 0,
      count3: 0,
      totalVotes: 0,
      isClosed: false,
      visibility: "community",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-atomic vote update WITHOUT creating /polls/poll_1/votes/bob_456 fails!
  await assertFails(
    bobDb.collection("polls").doc("poll_1").update({
      count0: 1,
      totalVotes: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Atomic batch vote succeeds!
  const batch = bobDb.batch();
  batch.set(bobDb.collection("polls").doc("poll_1").collection("votes").doc(BOB_UID), {
    pollId: "poll_1",
    userId: BOB_UID,
    optionIndex: 0,
    createdAt: new Date(Date.now() - 400),
  });
  batch.update(bobDb.collection("polls").doc("poll_1"), {
    count0: 1,
    totalVotes: 1,
    updatedAt: new Date(Date.now() - 400),
  });
  await assertSucceeds(batch.commit());

  // Double vote by Bob is rejected!
  const dupBatch = bobDb.batch();
  dupBatch.set(bobDb.collection("polls").doc("poll_1").collection("votes").doc(BOB_UID), {
    pollId: "poll_1",
    userId: BOB_UID,
    optionIndex: 1,
    createdAt: new Date(Date.now() - 200),
  });
  dupBatch.update(bobDb.collection("polls").doc("poll_1"), {
    count1: 1,
    totalVotes: 2,
    updatedAt: new Date(Date.now() - 200),
  });
  await assertFails(dupBatch.commit());
});
