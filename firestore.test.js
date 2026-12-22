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
const CHARLIE_UID = "charlie_789";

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

function pastDate(ms = 2000) {
  return new Date(Date.now() - ms);
}

function futureDate(ms = 86400000) {
  return new Date(Date.now() + ms);
}

test("Unauthenticated users cannot list or write protected collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("public_profiles").get());
  await assertFails(unauthDb.collection("chats").get());
  await assertFails(unauthDb.collection("statuses").get());
  await assertFails(unauthDb.collection("usernames").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice",
      email: "alice@example.com",
      displayName: "Alice",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Username reservation: exact lookup works, list fails, duplicate/spoofed owner fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_dev").set({
      uid: ALICE_UID,
      username: "alice_dev",
      email: "alice@imachat.app",
      createdAt: pastDate(),
    })
  );

  // Unauth single-doc get allowed for username->email resolution; list forbidden
  await assertSucceeds(unauthDb.collection("usernames").doc("alice_dev").get());
  await assertFails(unauthDb.collection("usernames").get());
  await assertFails(bobDb.collection("usernames").get());

  // Bob cannot overwrite or delete Alice's username
  await assertFails(
    bobDb.collection("usernames").doc("alice_dev").set({
      uid: BOB_UID,
      username: "alice_dev",
      email: "bob@imachat.app",
      createdAt: pastDate(),
    })
  );
  await assertFails(bobDb.collection("usernames").doc("alice_dev").delete());

  // Standard usernames with letters, digits, underscores, and dots are allowed
  for (const validName of ["alice_123", "bob.user_99", "şiyar_êîû", "müller_straße", "niño_españa", "عمر_محمد"]) {
    await assertSucceeds(
      bobDb.collection("usernames").doc(validName).set({
        uid: BOB_UID,
        username: validName,
        email: "bob@imachat.app",
        createdAt: pastDate(),
      })
    );
  }
  await assertFails(
    bobDb.collection("usernames").doc("ab").set({
      uid: BOB_UID,
      username: "ab",
      email: "bob@imachat.app",
      createdAt: pastDate(),
    })
  );
  await assertFails(
    bobDb.collection("usernames").doc("bad user!").set({
      uid: BOB_UID,
      username: "bad user!",
      email: "bob@imachat.app",
      createdAt: pastDate(),
    })
  );
});

test("PII isolation: users doc is strictly owner-only; public_profiles aligns with filtered query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_dev",
      email: "alice@imachat.app",
      displayName: "Alice",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_dev",
      usernameLower: "alice_dev",
      displayName: "Alice",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private users document
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Bob can read public_profiles with matching query filter, unfiltered fails
  await assertSucceeds(bobDb.collection("public_profiles").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb.collection("public_profiles").where("accountFrozen", "==", false).get()
  );
  await assertFails(bobDb.collection("public_profiles").get());

  // Shadow update with ghost field is rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice 2",
      isVerified: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Follows and follow requests respect owner and target permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Follow request from Alice to Bob
  await assertSucceeds(
    aliceDb.collection("follow_requests").doc(`${ALICE_UID}_${BOB_UID}`).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      fromUsername: "alice_dev",
      toUsername: "bob_dev",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie cannot accept or read the request
  await assertFails(charlieDb.collection("follow_requests").doc(`${ALICE_UID}_${BOB_UID}`).get());
  await assertFails(
    charlieDb.collection("follow_requests").doc(`${ALICE_UID}_${BOB_UID}`).update({
      status: "ACCEPTED",
      updatedAt: pastDate(500),
    })
  );

  // Bob can accept and create follow record
  await assertSucceeds(
    bobDb.collection("follow_requests").doc(`${ALICE_UID}_${BOB_UID}`).update({
      status: "ACCEPTED",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).set({
      followerUid: ALICE_UID,
      targetUid: BOB_UID,
      followerUsername: "alice_dev",
      targetUsername: "bob_dev",
      targetPrivate: true,
      createdAt: pastDate(400),
    })
  );

  // Aligned queries succeed
  await assertSucceeds(bobDb.collection("follows").where("targetUid", "==", BOB_UID).get());
  await assertSucceeds(aliceDb.collection("follow_requests").where("fromUid", "==", ALICE_UID).get());
});

test("Chat rooms and messages enforce memberUids isolation and edit/delete rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Direct chat lookup before creation should return non-existent instead of permission error
  const emptyDmSnap = await assertSucceeds(bobDb.collection("chats").doc(`dm_${ALICE_UID}_${BOB_UID}`).get());
  if (emptyDmSnap.exists) {
    throw new Error("Expected DM doc not to exist yet");
  }

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").set({
      chatType: "DIRECT",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie is not a member
  await assertFails(charlieDb.collection("chats").doc("chat_1").get());
  await assertFails(charlieDb.collection("chats").get());
  await assertSucceeds(
    bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Alice sends message with denormalized memberUids
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      chatId: "chat_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Merhaba Bob! İÖÜĞŞÇ ğşıçüö",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice sends a GIF message
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_gif_1").set({
      chatId: "chat_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "İşte GIF",
      messageType: "GIF",
      mediaUrl: "data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==",
      mediaName: "sample.gif",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can query messages with array-contains and react, but cannot edit Alice's text
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      reactions: { [BOB_UID]: "👍" },
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").update({
      text: "Tampered",
      edited: true,
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").get()
  );
});

test("Group chats enforce onlyAdminsCanMessage and full admin ownership transfer", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("group_1").set({
      chatType: "GROUP",
      createdBy: ALICE_UID,
      groupName: "İmaChat Ekibi",
      groupDescription: "Resmi duyuru ve ekip sohbeti",
      groupPhotoUrl: "",
      onlyAdminsCanMessage: true,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin Bob cannot send messages when onlyAdminsCanMessage is true
  await assertFails(
    bobDb.collection("chats").doc("group_1").collection("messages").doc("msg_bob").set({
      chatId: "group_1",
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Deneme",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin Alice can send a message
  await assertSucceeds(
    aliceDb.collection("chats").doc("group_1").collection("messages").doc("msg_alice").set({
      chatId: "group_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Hoş geldiniz",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin Bob cannot update groupDescription or onlyAdminsCanMessage
  await assertFails(
    bobDb.collection("chats").doc("group_1").update({
      onlyAdminsCanMessage: false,
      updatedAt: pastDate(500),
    })
  );

  // Admin Alice transfers full admin ownership to Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc("group_1").update({
      adminUids: [BOB_UID],
      updatedAt: pastDate(400),
    })
  );

  // After transfer, Alice is no longer admin and cannot change group settings
  await assertFails(
    aliceDb.collection("chats").doc("group_1").update({
      groupDescription: "Yetkisiz değişiklik",
      updatedAt: pastDate(300),
    })
  );

  // Bob is now admin and can update groupDescription & allow everyone to message
  await assertSucceeds(
    bobDb.collection("chats").doc("group_1").update({
      groupDescription: "Herkese açık sohbet",
      onlyAdminsCanMessage: false,
      updatedAt: pastDate(200),
    })
  );

  // Now Alice (as regular member) can send a message
  await assertSucceeds(
    aliceDb.collection("chats").doc("group_1").collection("messages").doc("msg_alice_2").set({
      chatId: "group_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Teşekkürler",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
});

test("Statuses, views, likes, comments, notifications, and reports enforce rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Günaydın İmaChat!",
      fontSizeSp: 24,
      textColorHex: "#FFFFFF",
      backgroundColorHex: "#2878F0",
      textAlign: "CENTER",
      textPosition: "CENTER",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 30,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // Text/image status cannot exceed 30s; video status allows up to 60s
  await assertFails(
    aliceDb.collection("statuses").doc("st_too_long_text").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Too long",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 45,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_video_60").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "VIDEO",
      textContent: "Video",
      mediaUrl: "file://video.mp4",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 60,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("statuses").doc("st_video_65").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "VIDEO",
      textContent: "Too long video",
      mediaUrl: "file://video.mp4",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 65,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // Status with YouTube audio metadata succeeds; oversized musicDurationSec fails
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_music_1").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Müzikli durum",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 15,
      musicVideoId: "dQw4w9WgXcQ",
      musicTitle: "Örnek Şarkı (Official Audio)",
      musicArtist: "Sanatçı",
      musicArtworkUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
      musicDurationSec: 213,
      musicStartSec: 45,
      musicDisplayStyle: "HIDDEN",
      expiresAt: futureDate(),
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("statuses").doc("st_music_bad_style").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Geçersiz görünüm stili",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 15,
      musicVideoId: "dQw4w9WgXcQ",
      musicDisplayStyle: "INVALID_STYLE",
      expiresAt: futureDate(),
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("statuses").doc("st_music_bad").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Hatalı müzik süresi",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 15,
      musicVideoId: "dQw4w9WgXcQ",
      musicDurationSec: 9999,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // Empty subcollection queries with aligned filters succeed
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_1").collection("views").where("authorUid", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_1").collection("comments").where("visibilityPublic", "==", true).get()
  );

  // Bob views, likes, comments, notifies Alice
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_1").collection("views").doc(BOB_UID).set({
      viewerUid: BOB_UID,
      authorUid: ALICE_UID,
      viewerUsername: "bob_dev",
      viewedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_1").collection("likes").doc(BOB_UID).set({
      likerUid: BOB_UID,
      authorUid: ALICE_UID,
      visibilityPublic: true,
      likerUsername: "bob_dev",
      createdAt: pastDate(400),
    })
  );
  await assertSucceeds(
    bobDb.collection("notifications").doc("notif_1").set({
      recipientUid: ALICE_UID,
      actorUid: BOB_UID,
      actorUsername: "bob_dev",
      actorDisplayName: "Bob",
      type: "STATUS_LIKE",
      title: "Durum beğenisi",
      body: "Bob durumunu beğendi",
      targetId: "st_1",
      read: false,
      createdAt: pastDate(300),
    })
  );

  // Only Alice can read/update her notification
  await assertFails(bobDb.collection("notifications").doc("notif_1").get());
  await assertSucceeds(
    aliceDb.collection("notifications").where("recipientUid", "==", ALICE_UID).get()
  );
  await assertSucceeds(aliceDb.collection("notifications").doc("notif_1").update({ read: true }));
});

test("Chat members can star messages personally and share/update live or timed location messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_loc").set({
      chatType: "DIRECT",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_loc").collection("messages").doc("msg_loc_1").set({
      chatId: "chat_loc",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Canlı Konum",
      messageType: "LOCATION",
      locationLat: 41.0082,
      locationLng: 28.9784,
      locationTitle: "Canlı Konum",
      locationAddress: "Fatih, İstanbul",
      locationLive: true,
      locationActive: true,
      locationExpiresAt: futureDate(3600000),
      starredByUids: [],
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can star the message for himself, but cannot spoof live coordinates of Alice's message
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_loc").collection("messages").doc("msg_loc_1").update({
      starredByUids: [BOB_UID],
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("chat_loc").collection("messages").doc("msg_loc_1").update({
      locationLat: 40.0,
      updatedAt: pastDate(400),
    })
  );

  // Non-member Charlie cannot star or read
  await assertFails(
    charlieDb.collection("chats").doc("chat_loc").collection("messages").doc("msg_loc_1").update({
      starredByUids: [CHARLIE_UID],
      updatedAt: pastDate(300),
    })
  );

  // Sender Alice can update live coordinates and stop sharing
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_loc").collection("messages").doc("msg_loc_1").update({
      locationLat: 41.0369,
      locationLng: 28.9850,
      locationAddress: "Beyoğlu, İstanbul",
      locationActive: false,
      updatedAt: pastDate(200),
    })
  );
});

test("Enhanced multi-choice timed polls and private/public profile posts enforce strict rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Chat with multi-choice timed poll
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_poll").set({
      chatType: "GROUP",
      createdBy: ALICE_UID,
      groupName: "Ekip",
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_poll").collection("messages").doc("poll_1").set({
      chatId: "chat_poll",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Hangi gün buluşalım?",
      messageType: "POLL",
      pollQuestion: "Hangi gün buluşalım?",
      pollOptions: ["Cumartesi", "Pazar", "Pazartesi"],
      pollVotes: {},
      pollAllowMultiple: true,
      pollExpiresAt: futureDate(3600000),
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc("chat_poll").collection("messages").doc("poll_1").update({
      pollVotes: { [BOB_UID]: "0,2" },
      updatedAt: pastDate(500),
    })
  );

  // Follow relation: Bob follows Alice, Charlie does NOT follow Alice
  await assertSucceeds(
    bobDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerUid: BOB_UID,
      targetUid: ALICE_UID,
      followerUsername: "bob_dev",
      targetUsername: "alice_dev",
      targetPrivate: true,
      createdAt: now,
    })
  );

  // Alice (private account) creates a multi-photo post
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_priv_1").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      title: "Özel Anılar",
      description: "Sadece takipçilerim görebilir",
      imageUrls: ["data:image/jpeg;base64,AAA", "data:image/jpeg;base64,BBB"],
      visibilityPublic: false,
      audienceUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public post when public
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_pub_1").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      title: "Açık Paylaşım",
      description: "Herkes görebilir",
      imageUrls: ["data:image/jpeg;base64,CCC"],
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Follower Bob can read Alice's private post and aligned query
  await assertSucceeds(bobDb.collection("posts").doc("post_priv_1").get());
  await assertSucceeds(
    bobDb
      .collection("posts")
      .where("authorUid", "==", ALICE_UID)
      .where("audienceUids", "array-contains", BOB_UID)
      .get()
  );

  // Non-follower Charlie CANNOT read Alice's private post or query without audience filter
  await assertFails(charlieDb.collection("posts").doc("post_priv_1").get());
  await assertFails(charlieDb.collection("posts").where("authorUid", "==", ALICE_UID).get());

  // Charlie CAN read Alice's public post with aligned public filter
  await assertSucceeds(charlieDb.collection("posts").doc("post_pub_1").get());
  await assertSucceeds(
    charlieDb
      .collection("posts")
      .where("authorUid", "==", ALICE_UID)
      .where("visibilityPublic", "==", true)
      .get()
  );

  // Non-owner cannot edit or delete Alice's post
  await assertFails(
    bobDb.collection("posts").doc("post_priv_1").update({
      title: "Hacked",
      updatedAt: pastDate(300),
    })
  );
  await assertFails(bobDb.collection("posts").doc("post_priv_1").delete());

  // Owner Alice can edit photos/title/description and delete post
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_priv_1").update({
      title: "Güncellenmiş Başlık",
      description: "Fotoğraf silindi",
      imageUrls: ["data:image/jpeg;base64,AAA"],
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(aliceDb.collection("posts").doc("post_pub_1").delete());
});

test("Channels enforce admin-only posting, suggestion filtering, subscriber anonymity, and reactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Alice creates a suggested channel and an unlisted channel
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_public").set({
      name: "İmaChat Duyurular",
      description: "Resmi güncellemeler",
      ownerUid: ALICE_UID,
      adminUids: [ALICE_UID],
      showInSuggestions: true,
      senderDisplayMode: "CUSTOM",
      customSenderName: "Yayın Ekibi",
      subscribersCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_hidden").set({
      name: "Gizli Önerilmeyen Kanal",
      description: "Önerilerde çıkmaz",
      ownerUid: ALICE_UID,
      adminUids: [ALICE_UID],
      showInSuggestions: false,
      senderDisplayMode: "HIDDEN",
      customSenderName: "",
      subscribersCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Suggestions query returns only showInSuggestions == true; unfiltered query fails for non-admin
  await assertSucceeds(bobDb.collection("channels").where("showInSuggestions", "==", true).get());
  await assertFails(bobDb.collection("channels").get());

  // Bob subscribes privately (stored in owner-only channel_subscriptions)
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("channel_subscriptions").doc("ch_public").set({
      channelId: "ch_public",
      channelName: "İmaChat Duyurular",
      joinedAt: now,
    })
  );
  // Charlie cannot inspect Bob's channel subscriptions!
  await assertFails(
    charlieDb.collection("users").doc(BOB_UID).collection("channel_subscriptions").get()
  );

  // Bob updates subscriber count +1
  await assertSucceeds(
    bobDb.collection("channels").doc("ch_public").update({
      subscribersCount: 2,
      updatedAt: pastDate(500),
    })
  );

  // Non-admin Bob CANNOT post messages to channel
  await assertFails(
    bobDb.collection("channels").doc("ch_public").collection("messages").doc("cm_bob").set({
      channelId: "ch_public",
      senderUid: BOB_UID,
      senderDisplayLabel: "",
      text: "Yetkisiz gönderi",
      reactionCounts: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin Alice posts a message with custom channel alias
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_public").collection("messages").doc("cm_1").set({
      channelId: "ch_public",
      senderUid: ALICE_UID,
      senderDisplayLabel: "Yayın Ekibi",
      text: "Yeni sürüm yayında!",
      reactionCounts: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Subscriber Bob can leave anonymous emoji reaction without seeing anyone else's identity
  await assertSucceeds(
    bobDb
      .collection("channels").doc("ch_public")
      .collection("messages").doc("cm_1")
      .collection("user_reactions").doc(BOB_UID)
      .set({
        userId: BOB_UID,
        emojis: ["❤️", "🔥"],
        updatedAt: pastDate(400),
      })
  );
  await assertSucceeds(
    bobDb.collection("channels").doc("ch_public").collection("messages").doc("cm_1").update({
      reactionCounts: { "❤️": 1, "🔥": 1 },
      updatedAt: pastDate(400),
    })
  );
  // Charlie CANNOT read Bob's channel reaction choices
  await assertFails(
    charlieDb
      .collection("channels").doc("ch_public")
      .collection("messages").doc("cm_1")
      .collection("user_reactions").doc(BOB_UID)
      .get()
  );
});

test("Only @imachat can manage maintenance mode and outside-app system notifications; MESSAGE/GROUP notifications denied", async () => {
  const IMACHAT_UID = "imachat_official_uid";
  const imachatDb = testEnv.authenticatedContext(IMACHAT_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate();

  // Seed public profiles for @imachat and regular user bob
  await assertSucceeds(
    imachatDb.collection("public_profiles").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      usernameLower: "imachat",
      displayName: "İmaChat Resmi",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      uid: BOB_UID,
      username: "bob_dev",
      usernameLower: "bob_dev",
      displayName: "Bob",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user Bob and unauthenticated user CANNOT update maintenance config
  await assertFails(
    bobDb.collection("app_config").doc("maintenance").set({
      enabled: true,
      title: "Bakım",
      message: "Yetkisiz bakım",
      updatedByUid: BOB_UID,
      updatedByUsername: "bob_dev",
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("app_config").doc("maintenance").get()
  );

  // Official @imachat CAN enable/update maintenance mode; non-maintenance doc ids stay denied
  await assertSucceeds(
    imachatDb.collection("app_config").doc("maintenance").set({
      enabled: true,
      title: "Planlı Bakım",
      message: "Sistem şu anda bakımda. Sadece giriş yapılabilir.",
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: now,
    })
  );
  await assertFails(
    imachatDb.collection("app_config").doc("other_cfg").set({
      enabled: true,
      title: "X",
      message: "Y",
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: now,
    })
  );

  // Signed-in Bob CAN read maintenance config, but CANNOT delete or list
  await assertSucceeds(bobDb.collection("app_config").doc("maintenance").get());
  await assertFails(bobDb.collection("app_config").get());
  await assertFails(imachatDb.collection("app_config").doc("maintenance").delete());

  // Regular user Bob CANNOT create outside-app system notifications
  await assertFails(
    bobDb.collection("system_notifications").doc("sys_bob").set({
      title: "Sahte Duyuru",
      body: "Deneme",
      senderUid: BOB_UID,
      senderUsername: "bob_dev",
      createdAt: now,
    })
  );

  // Official @imachat CAN broadcast and delete outside-app system notifications
  await assertSucceeds(
    imachatDb.collection("system_notifications").doc("sys_1").set({
      title: "Yeni Güncelleme",
      body: "İmaChat yenilendi!",
      senderUid: IMACHAT_UID,
      senderUsername: "imachat",
      createdAt: now,
    })
  );

  // Signed-in Bob CAN read/list system notifications, CANNOT update or delete them
  await assertSucceeds(bobDb.collection("system_notifications").get());
  await assertSucceeds(bobDb.collection("system_notifications").doc("sys_1").get());
  await assertFails(bobDb.collection("system_notifications").doc("sys_1").delete());
  await assertFails(unauthDb.collection("system_notifications").get());
  await assertSucceeds(imachatDb.collection("system_notifications").doc("sys_1").delete());

  // Chat MESSAGE / GROUP notifications in notifications collection are DENIED
  await assertFails(
    bobDb.collection("notifications").doc("notif_msg").set({
      recipientUid: IMACHAT_UID,
      actorUid: BOB_UID,
      actorUsername: "bob_dev",
      actorDisplayName: "Bob",
      type: "MESSAGE",
      title: "Yeni Mesaj",
      body: "Merhaba",
      targetId: "chat_1",
      read: false,
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("notifications").doc("notif_grp").set({
      recipientUid: IMACHAT_UID,
      actorUid: BOB_UID,
      actorUsername: "bob_dev",
      actorDisplayName: "Bob",
      type: "GROUP",
      title: "Grup Mesajı",
      body: "Selam",
      targetId: "chat_2",
      read: false,
      createdAt: now,
    })
  );
});

test("Only @imachat can view/manage all reports & requests, apply 1/3/7/30-day access bans, and delete user accounts", async () => {
  const IMACHAT_UID = "imachat_official_uid";
  const imachatDb = testEnv.authenticatedContext(IMACHAT_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Seed public profiles, users, and username index
  await assertSucceeds(
    imachatDb.collection("public_profiles").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      usernameLower: "imachat",
      displayName: "İmaChat Resmi",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      uid: BOB_UID,
      username: "bob_dev",
      usernameLower: "bob_dev",
      displayName: "Bob",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      username: "bob_dev",
      email: "bob@example.com",
      displayName: "Bob",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("usernames").doc("bob_dev").set({
      uid: BOB_UID,
      username: "bob_dev",
      email: "bob@example.com",
      createdAt: now,
    })
  );

  // Alice submits a complaint against Bob; Bob submits a support/feedback request
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_user_1").set({
      reporterUid: ALICE_UID,
      targetId: BOB_UID,
      targetType: "USER",
      reason: "Rahatsız edici davranış",
      details: "Spam gönderiyor",
      status: "OPEN",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("reports").doc("req_feedback_1").set({
      reporterUid: BOB_UID,
      targetId: "app_support",
      targetType: "FEEDBACK",
      reason: "Tema Talebi",
      details: "Yeni tema eklenebilir mi?",
      status: "OPEN",
      createdAt: now,
    })
  );

  // Regular users CANNOT list all reports or read/update/delete other users' reports
  await assertFails(bobDb.collection("reports").get());
  await assertFails(bobDb.collection("reports").doc("rep_user_1").get());
  await assertFails(
    aliceDb.collection("reports").doc("rep_user_1").update({
      status: "RESOLVED",
      resolvedByUid: ALICE_UID,
      resolvedAt: now,
    })
  );
  await assertFails(aliceDb.collection("reports").doc("rep_user_1").delete());

  // Official @imachat CAN list all reports/requests, resolve, and delete them
  await assertSucceeds(imachatDb.collection("reports").get());
  await assertSucceeds(imachatDb.collection("reports").doc("rep_user_1").get());
  await assertSucceeds(imachatDb.collection("reports").doc("req_feedback_1").get());
  await assertSucceeds(
    imachatDb.collection("reports").doc("rep_user_1").update({
      status: "RESOLVED",
      resolutionNote: "İncelendi",
      resolvedByUid: IMACHAT_UID,
      resolvedAt: pastDate(50),
    })
  );

  // Regular users CANNOT create, list, or edit user_moderation records
  await assertFails(
    aliceDb.collection("user_moderation").doc(BOB_UID).set({
      uid: BOB_UID,
      status: "SUSPENDED",
      reason: "Yetkisiz engel",
      durationLabel: "1 Gün",
      suspendedUntil: futureDate(),
      updatedByUid: ALICE_UID,
      updatedByUsername: "alice_dev",
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("user_moderation").get());

  // Official @imachat CAN apply 1, 3, 7, and 30-day (1 Ay) access bans to Bob
  for (const [days, label] of [
    [1, "1 Gün"],
    [3, "3 Gün"],
    [7, "7 Gün"],
    [30, "1 Ay"],
  ]) {
    await assertSucceeds(
      imachatDb.collection("user_moderation").doc(BOB_UID).set({
        uid: BOB_UID,
        status: "SUSPENDED",
        reason: "Topluluk kuralları ihlali",
        durationLabel: label,
        suspendedUntil: new Date(Date.now() + days * 86_400_000),
        updatedByUid: IMACHAT_UID,
        updatedByUsername: "imachat",
        updatedAt: now,
      })
    );
  }

  // Invalid duration label or self-moderation by @imachat are rejected
  await assertFails(
    imachatDb.collection("user_moderation").doc(BOB_UID).set({
      uid: BOB_UID,
      status: "SUSPENDED",
      reason: "Geçersiz süre",
      durationLabel: "99 Gün",
      suspendedUntil: futureDate(),
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: now,
    })
  );
  await assertFails(
    imachatDb.collection("user_moderation").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      status: "SUSPENDED",
      reason: "Self ban",
      durationLabel: "1 Gün",
      suspendedUntil: futureDate(),
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: now,
    })
  );

  // Bob CAN read his own moderation record (to see lock screen), Alice CANNOT read Bob's moderation record
  await assertSucceeds(bobDb.collection("user_moderation").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("user_moderation").doc(BOB_UID).get());

  // Alice CANNOT delete Bob's account/profile/username; @imachat CAN permanently delete Bob's account
  await assertFails(aliceDb.collection("public_profiles").doc(BOB_UID).delete());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
  await assertFails(aliceDb.collection("usernames").doc("bob_dev").delete());

  await assertSucceeds(
    imachatDb.collection("user_moderation").doc(BOB_UID).set({
      uid: BOB_UID,
      status: "DELETED",
      reason: "Hesap @imachat tarafından kalıcı olarak silindi.",
      durationLabel: "Kalıcı Silme",
      suspendedUntil: null,
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: now,
    })
  );
  await assertSucceeds(imachatDb.collection("public_profiles").doc(BOB_UID).delete());
  await assertSucceeds(imachatDb.collection("users").doc(BOB_UID).delete());
  await assertSucceeds(imachatDb.collection("usernames").doc("bob_dev").delete());
  await assertSucceeds(imachatDb.collection("reports").doc("req_feedback_1").delete());
});

test("Status overlays, interactive polls, allowShare toggle, and chat STATUS_SHARE/STATUS_REPLY messages enforce rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Alice creates a followers-only status (audience includes Bob, NOT Charlie) with multi-overlays, poll, and allowShare=true
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_vertical_poll").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Hafta sonu planı",
      fontSizeSp: 24,
      textColorHex: "#FFFFFF",
      backgroundColorHex: "#2878F0",
      textAlign: "CENTER",
      textPosition: "CENTER",
      overlays: [
        {
          id: "txt_1",
          kind: "TEXT",
          text: "Hafta sonu planı",
          fontSizeSp: 24,
          textColorHex: "#FFFFFF",
          bgColorHex: "#000000",
          textAlign: "CENTER",
          x: 0.0,
          y: -0.2,
          scale: 1.0,
        },
        {
          id: "em_1",
          kind: "EMOJI",
          text: "🔥",
          fontSizeSp: 40,
          textColorHex: "#FFFFFF",
          bgColorHex: "TRANSPARENT",
          textAlign: "CENTER",
          x: 0.15,
          y: 0.1,
          scale: 1.2,
        },
      ],
      pollQuestion: "Ne yapalım?",
      pollOptions: ["Kahve", "Sinema", "Yürüyüş"],
      pollVotes: {},
      pollOffsetX: 0.0,
      pollOffsetY: 0.14,
      pollScale: 1.0,
      allowShare: true,
      privacy: "FOLLOWERS",
      visibilityPublic: false,
      audienceUids: [ALICE_UID, BOB_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 15,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // Audience member Bob can vote in the poll (only his own uid key, option '0'..'3')
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_vertical_poll").update({
      [`pollVotes.${BOB_UID}`]: "1",
    })
  );

  // Bob CANNOT spoof Alice's vote or submit an out-of-range option index
  await assertFails(
    bobDb.collection("statuses").doc("st_vertical_poll").update({
      [`pollVotes.${ALICE_UID}`]: "0",
    })
  );
  await assertFails(
    bobDb.collection("statuses").doc("st_vertical_poll").update({
      [`pollVotes.${BOB_UID}`]: "9",
    })
  );

  // Non-audience Charlie CANNOT vote or read followers-only status
  await assertFails(charlieDb.collection("statuses").doc("st_vertical_poll").get());
  await assertFails(
    charlieDb.collection("statuses").doc("st_vertical_poll").update({
      [`pollVotes.${CHARLIE_UID}`]: "0",
    })
  );

  // Non-author Bob CANNOT toggle allowShare; Author Alice CAN toggle allowShare off and on
  await assertFails(
    bobDb.collection("statuses").doc("st_vertical_poll").update({
      allowShare: false,
    })
  );
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_vertical_poll").update({
      allowShare: false,
    })
  );
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_vertical_poll").update({
      allowShare: true,
    })
  );

  // Bob creates DM with Alice and sends STATUS_SHARE and STATUS_REPLY messages with non-playing preview metadata
  await assertSucceeds(
    bobDb.collection("chats").doc(`dm_${ALICE_UID}_${BOB_UID}`).set({
      chatType: "DIRECT",
      createdBy: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc(`dm_${ALICE_UID}_${BOB_UID}`).collection("messages").doc("msg_status_share").set({
      chatId: `dm_${ALICE_UID}_${BOB_UID}`,
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Buna mutlaka bak!",
      messageType: "STATUS_SHARE",
      sharedStatusId: "st_vertical_poll",
      sharedStatusAuthorName: "Alice",
      sharedStatusAuthorUsername: "alice_dev",
      sharedStatusType: "TEXT",
      sharedStatusText: "Hafta sonu planı",
      sharedStatusBgHex: "#2878F0",
      sharedStatusTextColorHex: "#FFFFFF",
      sharedStatusPollQuestion: "Ne yapalım?",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("chats").doc(`dm_${ALICE_UID}_${BOB_UID}`).collection("messages").doc("msg_status_reply").set({
      chatId: `dm_${ALICE_UID}_${BOB_UID}`,
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Sinema harika olur!",
      messageType: "STATUS_REPLY",
      sharedStatusId: "st_vertical_poll",
      sharedStatusAuthorName: "Alice",
      sharedStatusAuthorUsername: "alice_dev",
      sharedStatusType: "TEXT",
      sharedStatusText: "Hafta sonu planı",
      sharedStatusBgHex: "#2878F0",
      sharedStatusTextColorHex: "#FFFFFF",
      sharedStatusPollQuestion: "Ne yapalım?",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Message delivery/read timestamps and status catalog musicAudioUrl validate cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_receipts").set({
      chatType: "DIRECT",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_receipts").collection("messages").doc("msg_r1").set({
      chatId: "chat_receipts",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Teslim ve okundu bilgisi testi",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob marks message delivered & read with per-user timestamp maps
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_receipts").collection("messages").doc("msg_r1").update({
      deliveredToUids: [BOB_UID],
      deliveredAtBy: { [BOB_UID]: pastDate(800) },
      readByUids: [BOB_UID],
      readAtBy: { [BOB_UID]: pastDate(400) },
      updatedAt: pastDate(300),
    })
  );

  // Status with full playable catalog musicAudioUrl & longer catalog track id succeeds
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_catalog_audio").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Müzikli durum testi",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 15,
      musicVideoId: "cat_gece_melodisi_01_lo_fi_ambient_chill_track",
      musicTitle: "Gece Melodisi",
      musicArtist: "İmaChat Sound",
      musicArtworkUrl: "https://example.com/cover.jpg",
      musicAudioUrl: "https://audio-ssl.itunes.apple.com/itunes-assets/AudioPreview115/v4/sample.m4a",
      musicDurationSec: 30,
      musicStartSec: 5,
      musicDisplayStyle: "GLASS_PILL",
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // Music-only status with long signed musicAudioUrl (1500 chars) succeeds
  const longMusicUrl = "https://cdns-preview.dzcdn.net/stream/sample.mp3?" + "sig=".padEnd(1400, "a");
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_music_only_long").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "🎵 Gece Melodisi",
      fontSizeSp: 24,
      textColorHex: "#FFFFFF",
      backgroundColorHex: "#2878F0",
      textAlign: "CENTER",
      textPosition: "CENTER",
      mediaScale: 1.0,
      mediaOffsetX: 0.0,
      mediaOffsetY: 0.0,
      textScale: 1.0,
      textOffsetX: 0.0,
      textOffsetY: 0.0,
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      allowShare: true,
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 10,
      musicVideoId: "dz_987654321",
      musicTitle: "Gece Melodisi",
      musicArtist: "İmaChat Sound",
      musicArtworkUrl: "https://example.com/cover.jpg",
      musicAudioUrl: longMusicUrl,
      musicDurationSec: 30,
      musicStartSec: 0,
      musicDisplayStyle: "GLASS_PILL",
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // Full 43-field stress test (IMAGE + overlays + poll + music + all transforms) succeeds under 1000-expr limit
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_all_fields_stress").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      authorPhotoUrl: "https://example.com/avatar.jpg",
      statusType: "IMAGE",
      textContent: "Tam özellikli müzikli durum testi",
      mediaUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      fontSizeSp: 24,
      textColorHex: "#FFFFFF",
      backgroundColorHex: "#2878F0",
      textAlign: "CENTER",
      textPosition: "CENTER",
      mediaScale: 1.2,
      mediaOffsetX: 0.05,
      mediaOffsetY: -0.05,
      textScale: 1.1,
      textOffsetX: 0.0,
      textOffsetY: -0.2,
      overlays: [{ id: "ov1", kind: "TEXT", text: "Selam", fontSizeSp: 24, textColorHex: "#FFFFFF", bgColorHex: "#000000", textAlign: "CENTER", x: 0.0, y: 0.0, scale: 1.0 }],
      pollQuestion: "Beğendiniz mi?",
      pollOptions: ["Evet", "Süper"],
      pollVotes: {},
      pollOffsetX: 0.0,
      pollOffsetY: 0.14,
      pollScale: 1.0,
      allowShare: true,
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 25,
      musicVideoId: "it_123456789",
      musicTitle: "Gece Melodisi",
      musicArtist: "İmaChat Sound",
      musicArtworkUrl: "https://example.com/cover.jpg",
      musicAudioUrl: longMusicUrl,
      musicDurationSec: 30,
      musicStartSec: 0,
      musicDisplayStyle: "GLASS_PILL",
      expiresAt: futureDate(),
      createdAt: now,
    })
  );
});

test("Unlimited bans, account appeals/reopening, and @imachat channel moderation enforce strict rules", async () => {
  const IMACHAT_UID = "imachat_official_uid";
  const imachatDb = testEnv.authenticatedContext(IMACHAT_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    imachatDb.collection("public_profiles").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      usernameLower: "imachat",
      displayName: "İmaChat Resmi",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // @imachat applies unlimited ("Sınırsız") suspension to Bob (suspendedUntil == null)
  await assertSucceeds(
    imachatDb.collection("user_moderation").doc(BOB_UID).set({
      uid: BOB_UID,
      status: "SUSPENDED",
      reason: "Sınırsız erişim engeli",
      durationLabel: "Sınırsız",
      suspendedUntil: null,
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: now,
    })
  );

  // Bob submits an APPEAL report and can query his own reports
  await assertSucceeds(
    bobDb.collection("reports").doc("appeal_bob_1").set({
      reporterUid: BOB_UID,
      targetId: BOB_UID,
      targetType: "APPEAL",
      reason: "Hesap Açma Talebi",
      details: "Kurallara uyacağım, hesabımın açılmasını rica ederim.",
      status: "OPEN",
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("reports").where("reporterUid", "==", BOB_UID).get());

  // Bob CANNOT reopen his own account; @imachat CAN accept appeal and reopen Bob
  await assertFails(
    bobDb.collection("user_moderation").doc(BOB_UID).set({
      uid: BOB_UID,
      status: "ACTIVE",
      reason: "",
      durationLabel: "",
      suspendedUntil: null,
      updatedByUid: BOB_UID,
      updatedByUsername: "bob_dev",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    imachatDb.collection("user_moderation").doc(BOB_UID).set({
      uid: BOB_UID,
      status: "ACTIVE",
      reason: "",
      durationLabel: "",
      suspendedUntil: null,
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(
    imachatDb.collection("reports").doc("appeal_bob_1").update({
      status: "RESOLVED",
      resolutionNote: "İtiraz kabul edildi ve hesap yeniden açıldı.",
      resolvedByUid: IMACHAT_UID,
      resolvedAt: pastDate(100),
    })
  );

  // Alice creates a channel; cannot self-moderate or forge moderationStatus != ACTIVE at creation
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_mod_test").set({
      name: "Teknoloji Kanalı",
      description: "Haberler",
      ownerUid: ALICE_UID,
      adminUids: [ALICE_UID],
      showInSuggestions: false,
      senderDisplayMode: "HIDDEN",
      customSenderName: "",
      subscribersCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("channels").doc("ch_mod_test").update({
      moderationStatus: "CLOSED",
      updatedAt: pastDate(50),
    })
  );

  // Official @imachat can list all channels (including unlisted) and suspend/close/reopen channels
  await assertSucceeds(imachatDb.collection("channels").get());
  await assertSucceeds(
    imachatDb.collection("channels").doc("ch_mod_test").update({
      moderationStatus: "SUSPENDED",
      moderationReason: "Geçici erişim engeli",
      moderationDurationLabel: "Sınırsız",
      moderatedUntil: null,
      moderatedByUid: IMACHAT_UID,
      moderatedAt: pastDate(50),
      updatedAt: pastDate(50),
    })
  );

  // Restricted channel blocks posting and new subscriptions, while leaving (-1) stays allowed
  await assertFails(
    aliceDb.collection("channels").doc("ch_mod_test").collection("messages").doc("cm_blocked").set({
      channelId: "ch_mod_test",
      senderUid: ALICE_UID,
      senderDisplayLabel: "",
      text: "Engelli kanal mesajı",
      reactionCounts: {},
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("channels").doc("ch_mod_test").update({
      subscribersCount: 2,
      updatedAt: pastDate(40),
    })
  );
  await assertSucceeds(
    bobDb.collection("channels").doc("ch_mod_test").update({
      subscribersCount: 0,
      updatedAt: pastDate(35),
    })
  );

  // @imachat closes and then reopens the channel; Alice can post again after reopening
  await assertSucceeds(
    imachatDb.collection("channels").doc("ch_mod_test").update({
      moderationStatus: "CLOSED",
      moderationReason: "Kanal kapatıldı",
      moderationDurationLabel: "Kalıcı Kapatma",
      moderatedUntil: null,
      moderatedByUid: IMACHAT_UID,
      moderatedAt: pastDate(30),
      updatedAt: pastDate(30),
    })
  );
  await assertSucceeds(
    imachatDb.collection("channels").doc("ch_mod_test").update({
      moderationStatus: "ACTIVE",
      moderationReason: "",
      moderationDurationLabel: "",
      moderatedUntil: null,
      moderatedByUid: IMACHAT_UID,
      moderatedAt: pastDate(20),
      updatedAt: pastDate(20),
    })
  );
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_mod_test").collection("messages").doc("cm_reopened").set({
      channelId: "ch_mod_test",
      senderUid: ALICE_UID,
      senderDisplayLabel: "",
      text: "Kanal yeniden açıldı!",
      reactionCounts: {},
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Official İmaChat Kanalı enforces @imachat ownership and notifications allow marking read cleanly", async () => {
  const IMACHAT_UID = "imachat_official_uid";
  const imachatDb = testEnv.authenticatedContext(IMACHAT_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    imachatDb.collection("public_profiles").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      usernameLower: "imachat",
      displayName: "İmaChat Resmi",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user CANNOT claim ownership or admin rights on official_imachat_channel
  await assertFails(
    aliceDb.collection("channels").doc("official_imachat_channel").set({
      name: "Sahte İmaChat Kanalı",
      description: "Yetkisiz",
      photoUrl: "",
      ownerUid: ALICE_UID,
      adminUids: [ALICE_UID],
      showInSuggestions: true,
      senderDisplayMode: "CUSTOM",
      customSenderName: "@imachat",
      subscribersCount: 0,
      lastMessageText: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-zero subscribersCount on bootstrap by non-@imachat is also rejected
  await assertFails(
    aliceDb.collection("channels").doc("official_imachat_channel").set({
      name: "İmaChat Kanalı",
      description: "Resmi kanal",
      photoUrl: "",
      ownerUid: IMACHAT_UID,
      adminUids: [IMACHAT_UID],
      showInSuggestions: true,
      senderDisplayMode: "CUSTOM",
      customSenderName: "@imachat",
      subscribersCount: 5,
      lastMessageText: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Signed-in user can bootstrap official_imachat_channel ONLY for real @imachat with 0 subscribers
  await assertSucceeds(
    aliceDb.collection("channels").doc("official_imachat_channel").set({
      name: "İmaChat Kanalı",
      description: "İmaChat resmi duyuru, güncelleme ve yenilik kanalı.",
      photoUrl: "",
      ownerUid: IMACHAT_UID,
      adminUids: [IMACHAT_UID],
      showInSuggestions: true,
      senderDisplayMode: "CUSTOM",
      customSenderName: "@imachat",
      subscribersCount: 0,
      lastMessageText: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user CANNOT post to official_imachat_channel; @imachat CAN post
  await assertFails(
    aliceDb.collection("channels").doc("official_imachat_channel").collection("messages").doc("m_fail").set({
      channelId: "official_imachat_channel",
      senderUid: ALICE_UID,
      senderDisplayLabel: "@imachat",
      text: "Yetkisiz duyuru",
      reactionCounts: {},
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    imachatDb.collection("channels").doc("official_imachat_channel").collection("messages").doc("m_ok").set({
      channelId: "official_imachat_channel",
      senderUid: IMACHAT_UID,
      senderDisplayLabel: "@imachat",
      text: "Resmi İmaChat Kanalı yayında!",
      reactionCounts: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Notification with long actorUsername (>30 up to 60 chars) can be created and marked read cleanly
  const longUsername = "uzun_kullanici_adi_test_1234567890_abcdef";
  await assertSucceeds(
    bobDb.collection("notifications").doc("notif_long_actor").set({
      recipientUid: ALICE_UID,
      actorUid: BOB_UID,
      actorUsername: longUsername,
      actorDisplayName: "Bob",
      type: "NEW_FOLLOWER",
      title: "Yeni takipçi",
      body: "Bob seni takip etmeye başladı",
      targetId: BOB_UID,
      read: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("notifications").doc("notif_long_actor").update({ read: true })
  );
  // Recipient cannot alter other notification fields while marking read
  await assertFails(
    aliceDb.collection("notifications").doc("notif_long_actor").update({
      read: true,
      title: "Değiştirilmiş başlık",
    })
  );
});

test("Channel deletion works for owners and @imachat (with messages), and recipients can single/batch delete notifications", async () => {
  const IMACHAT_UID = "imachat_official_uid";
  const imachatDb = testEnv.authenticatedContext(IMACHAT_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    imachatDb.collection("public_profiles").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      usernameLower: "imachat",
      displayName: "İmaChat Resmi",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates two channels, each with a message
  for (const chId of ["ch_owner_del", "ch_admin_del"]) {
    await assertSucceeds(
      aliceDb.collection("channels").doc(chId).set({
        name: `Kanal ${chId}`,
        description: "Test",
        ownerUid: ALICE_UID,
        adminUids: [ALICE_UID],
        showInSuggestions: true,
        senderDisplayMode: "HIDDEN",
        customSenderName: "",
        subscribersCount: 1,
        createdAt: now,
        updatedAt: now,
      })
    );
    await assertSucceeds(
      aliceDb.collection("channels").doc(chId).collection("messages").doc("msg_1").set({
        channelId: chId,
        senderUid: ALICE_UID,
        senderDisplayLabel: "",
        text: "Test duyuru",
        reactionCounts: {},
        createdAt: now,
        updatedAt: now,
      })
    );
  }

  // Non-owner Bob cannot delete Alice's channel or its message
  await assertFails(
    bobDb.collection("channels").doc("ch_owner_del").collection("messages").doc("msg_1").delete()
  );
  await assertFails(
    bobDb.collection("channels").doc("ch_owner_del").delete()
  );

  // Owner Alice deletes her channel messages then channel
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_owner_del").collection("messages").doc("msg_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_owner_del").delete()
  );

  // @imachat (even though not in adminUids/ownerUid) deletes Alice's second channel messages then channel
  await assertSucceeds(
    imachatDb.collection("channels").doc("ch_admin_del").collection("messages").doc("msg_1").delete()
  );
  await assertSucceeds(
    imachatDb.collection("channels").doc("ch_admin_del").delete()
  );

  // Notifications: Bob sends 3 notifications to Alice
  for (const nId of ["n_del_1", "n_del_2", "n_del_3"]) {
    await assertSucceeds(
      bobDb.collection("notifications").doc(nId).set({
        recipientUid: ALICE_UID,
        actorUid: BOB_UID,
        actorUsername: "bob_dev",
        actorDisplayName: "Bob",
        type: "NEW_FOLLOWER",
        title: `Bildirim ${nId}`,
        body: `Detaylı bildirim içeriği ${nId}`,
        targetId: BOB_UID,
        read: false,
        createdAt: now,
      })
    );
  }

  // Non-recipient Bob cannot delete Alice's notifications
  await assertFails(bobDb.collection("notifications").doc("n_del_1").delete());

  // Recipient Alice can single-delete and batch-delete her own notifications
  await assertSucceeds(aliceDb.collection("notifications").doc("n_del_1").delete());
  const batch = aliceDb.batch();
  batch.delete(aliceDb.collection("notifications").doc("n_del_2"));
  batch.delete(aliceDb.collection("notifications").doc("n_del_3"));
  await assertSucceeds(batch.commit());
});

test("Status music positioning (COMPACT_CHIP), privacy audience isolation, and @imachat profile freeze sync enforce rules", async () => {
  const IMACHAT_UID = "imachat_official_uid";
  const imachatDb = testEnv.authenticatedContext(IMACHAT_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    imachatDb.collection("public_profiles").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      usernameLower: "imachat",
      displayName: "İmaChat Resmi",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      uid: BOB_UID,
      username: "bob_dev",
      usernameLower: "bob_dev",
      displayName: "Bob",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // @imachat can freeze and unfreeze Bob's public profile; Charlie cannot
  await assertFails(
    charlieDb.collection("public_profiles").doc(BOB_UID).update({
      accountFrozen: true,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    imachatDb.collection("public_profiles").doc(BOB_UID).update({
      accountFrozen: true,
      updatedAt: pastDate(450),
    })
  );
  await assertSucceeds(
    imachatDb.collection("public_profiles").doc(BOB_UID).update({
      accountFrozen: false,
      updatedAt: pastDate(400),
    })
  );

  // COMPACT_CHIP + musicOffsetX/Y/Scale succeeds; invalid non-number musicScale fails
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_compact_music").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Küçük müzik kartı testi",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 30,
      musicVideoId: "dQw4w9WgXcQ",
      musicTitle: "Örnek Şarkı",
      musicArtist: "Sanatçı",
      musicArtworkUrl: "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
      musicDurationSec: 180,
      musicStartSec: 10,
      musicDisplayStyle: "COMPACT_CHIP",
      musicOffsetX: 0.12,
      musicOffsetY: -0.25,
      musicScale: 0.85,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("statuses").doc("st_compact_music_bad_scale").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Geçersiz ölçek",
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 30,
      musicVideoId: "dQw4w9WgXcQ",
      musicDisplayStyle: "COMPACT_CHIP",
      musicScale: "big",
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // CLOSE_FRIENDS ("Seçili Kişiler") permits selected Bob and blocks unselected Charlie
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_selected_only").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Sadece Bob görsün",
      privacy: "CLOSE_FRIENDS",
      visibilityPublic: false,
      audienceUids: [ALICE_UID, BOB_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 30,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("statuses").doc("st_selected_only").get());
  await assertFails(charlieDb.collection("statuses").doc("st_selected_only").get());

  // FOLLOWERS status blocks non-follower Charlie even if in stale audienceUids until follow doc exists
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_followers_strict").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Takipçi kontrolü",
      privacy: "FOLLOWERS",
      visibilityPublic: false,
      audienceUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 30,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );
  await assertFails(charlieDb.collection("statuses").doc("st_followers_strict").get());
  await assertSucceeds(
    charlieDb.collection("follows").doc(`${CHARLIE_UID}_${ALICE_UID}`).set({
      followerUid: CHARLIE_UID,
      targetUid: ALICE_UID,
      followerUsername: "charlie_dev",
      targetUsername: "alice_dev",
      targetPrivate: false,
      createdAt: now,
    })
  );
  await assertSucceeds(charlieDb.collection("statuses").doc("st_followers_strict").get());
});

test("Profile posts likes, comments, share/comment controls, and owner-only saved_posts enforce strict rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Alice creates a public post with comments and shares enabled and counters hidden
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_interact_1").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      title: "Yeni Gönderi",
      description: "Etkileşim testi",
      imageUrls: ["data:image/jpeg;base64,AAA"],
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      hideLikeCount: true,
      hideCommentCount: false,
      hideShareCount: true,
      allowComments: true,
      allowShare: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob likes the post and increments likesCount
  await assertSucceeds(
    bobDb.collection("posts").doc("post_interact_1").collection("likes").doc(BOB_UID).set({
      likerUid: BOB_UID,
      authorUid: ALICE_UID,
      visibilityPublic: true,
      likerUsername: "bob_dev",
      likerDisplayName: "Bob",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_interact_1").update({
      likesCount: 1,
    })
  );

  // Bob comments on the post and increments commentsCount
  await assertSucceeds(
    bobDb.collection("posts").doc("post_interact_1").collection("comments").doc("c_bob_1").set({
      postId: "post_interact_1",
      authorUid: ALICE_UID,
      commenterUid: BOB_UID,
      visibilityPublic: true,
      commenterUsername: "bob_dev",
      commenterDisplayName: "Bob",
      text: "Harika fotoğraf!",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_interact_1").update({
      commentsCount: 1,
    })
  );

  // Bob saves the post in his private saved_posts subcollection; Charlie cannot read/write Bob's saved_posts
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("saved_posts").doc("post_interact_1").set({
      postId: "post_interact_1",
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      title: "Yeni Gönderi",
      description: "Etkileşim testi",
      coverImageUrl: "data:image/jpeg;base64,AAA",
      savedAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("users").doc(BOB_UID).collection("saved_posts").doc("post_interact_1").get()
  );
  await assertFails(
    charlieDb.collection("users").doc(BOB_UID).collection("saved_posts").doc("post_interact_1").delete()
  );

  // Non-owner Bob CANNOT change allowComments or hideLikeCount
  await assertFails(
    bobDb.collection("posts").doc("post_interact_1").update({
      allowComments: false,
      updatedAt: pastDate(200),
    })
  );

  // Owner Alice disables comments and shares on her post
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_interact_1").update({
      allowComments: false,
      allowShare: false,
      updatedAt: pastDate(150),
    })
  );

  // Now Charlie CANNOT create a new comment or increment sharesCount/commentsCount
  await assertFails(
    charlieDb.collection("posts").doc("post_interact_1").collection("comments").doc("c_charlie_blocked").set({
      postId: "post_interact_1",
      authorUid: ALICE_UID,
      commenterUid: CHARLIE_UID,
      visibilityPublic: true,
      commenterUsername: "charlie_dev",
      text: "Engellenmeli",
      createdAt: pastDate(100),
    })
  );
  await assertFails(
    charlieDb.collection("posts").doc("post_interact_1").update({
      sharesCount: 1,
    })
  );

  // Author Alice can delete Bob's comment and decrement commentsCount even when allowComments is false
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_interact_1").collection("comments").doc("c_bob_1").delete()
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_interact_1").update({
      commentsCount: 0,
    })
  );
});

test("Group members can leave voluntarily, admins can kick members, and non-admins cannot kick", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("group_kick_leave").set({
      chatType: "GROUP",
      createdBy: ALICE_UID,
      groupName: "Sohbet Grubu",
      groupDescription: "Test grubu",
      groupPhotoUrl: "",
      onlyAdminsCanMessage: false,
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      adminUids: [ALICE_UID],
      memberSummaries: {
        [ALICE_UID]: { uid: ALICE_UID, displayName: "Alice" },
        [BOB_UID]: { uid: BOB_UID, displayName: "Bob" },
        [CHARLIE_UID]: { uid: CHARLIE_UID, displayName: "Charlie" },
      },
      unreadCounts: {
        [ALICE_UID]: 0,
        [BOB_UID]: 2,
        [CHARLIE_UID]: 1,
      },
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin Bob CANNOT kick Charlie
  await assertFails(
    bobDb.collection("chats").doc("group_kick_leave").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(500),
    })
  );

  // Non-admin Bob CANNOT promote himself to admin while leaving or staying
  await assertFails(
    bobDb.collection("chats").doc("group_kick_leave").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      adminUids: [ALICE_UID, CHARLIE_UID],
      updatedAt: pastDate(450),
    })
  );

  // Non-admin Bob CAN voluntarily leave the group cleanly
  await assertSucceeds(
    bobDb.collection("chats").doc("group_kick_leave").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      adminUids: [ALICE_UID],
      memberSummaries: {
        [ALICE_UID]: { uid: ALICE_UID, displayName: "Alice" },
        [CHARLIE_UID]: { uid: CHARLIE_UID, displayName: "Charlie" },
      },
      unreadCounts: {
        [ALICE_UID]: 0,
        [CHARLIE_UID]: 1,
      },
      updatedAt: pastDate(400),
    })
  );

  // Bob is no longer a member and cannot read the group anymore
  await assertFails(bobDb.collection("chats").doc("group_kick_leave").get());

  // Admin Alice CAN kick Charlie? Wait: test both kick and admin transfer on leave.
  // First add Bob back as admin-action, then Alice kicks Bob, then Alice leaves promoting Charlie.
  await assertSucceeds(
    aliceDb.collection("chats").doc("group_kick_leave").update({
      memberUids: [ALICE_UID, CHARLIE_UID, BOB_UID],
      memberSummaries: {
        [ALICE_UID]: { uid: ALICE_UID, displayName: "Alice" },
        [CHARLIE_UID]: { uid: CHARLIE_UID, displayName: "Charlie" },
        [BOB_UID]: { uid: BOB_UID, displayName: "Bob" },
      },
      updatedAt: pastDate(350),
    })
  );

  // Admin Alice kicks Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc("group_kick_leave").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      memberSummaries: {
        [ALICE_UID]: { uid: ALICE_UID, displayName: "Alice" },
        [CHARLIE_UID]: { uid: CHARLIE_UID, displayName: "Charlie" },
      },
      updatedAt: pastDate(300),
    })
  );
  await assertFails(bobDb.collection("chats").doc("group_kick_leave").get());

  // Last admin Alice leaves while Charlie remains, auto-promoting Charlie to admin
  await assertSucceeds(
    aliceDb.collection("chats").doc("group_kick_leave").update({
      memberUids: [CHARLIE_UID],
      adminUids: [CHARLIE_UID],
      memberSummaries: {
        [CHARLIE_UID]: { uid: CHARLIE_UID, displayName: "Charlie" },
      },
      unreadCounts: {
        [CHARLIE_UID]: 1,
      },
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(charlieDb.collection("chats").doc("group_kick_leave").get());
  await assertFails(aliceDb.collection("chats").doc("group_kick_leave").get());
});

test("Chat perUserLastMessageText updates work for regular members and reject invalid types or non-members", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("group_preview_sync").set({
      chatType: "GROUP",
      createdBy: ALICE_UID,
      groupName: "Önizleme Testi",
      onlyAdminsCanMessage: false,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      lastMessageText: "Selam",
      perUserLastMessageText: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular member Bob can update perUserLastMessageText after deleteForMe
  await assertSucceeds(
    bobDb.collection("chats").doc("group_preview_sync").update({
      lastMessageText: "Selam",
      lastMessageType: "TEXT",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: pastDate(500),
      perUserLastMessageText: { [BOB_UID]: "" },
      updatedAt: pastDate(400),
    })
  );

  // Non-map perUserLastMessageText is rejected
  await assertFails(
    bobDb.collection("chats").doc("group_preview_sync").update({
      perUserLastMessageText: "invalid_string",
      updatedAt: pastDate(300),
    })
  );

  // Non-member Charlie cannot update chat previews
  await assertFails(
    charlieDb.collection("chats").doc("group_preview_sync").update({
      perUserLastMessageText: { [CHARLIE_UID]: "" },
      updatedAt: pastDate(200),
    })
  );
});

test("Channel admins can edit channel messages with edited=true while non-admins cannot", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_edit_1").set({
      name: "Duyurular",
      description: "Kanal",
      photoUrl: "",
      ownerUid: ALICE_UID,
      adminUids: [ALICE_UID],
      showInSuggestions: false,
      senderDisplayMode: "ADMIN_NAME",
      customSenderName: "",
      subscribersCount: 1,
      lastMessageText: "İlk duyuru",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_edit_1").collection("messages").doc("cm_1").set({
      channelId: "ch_edit_1",
      senderUid: ALICE_UID,
      senderDisplayLabel: "Alice",
      text: "İlk duyuru",
      mediaUrl: "",
      reactionCounts: {},
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin Alice can edit text and set edited=true
  await assertSucceeds(
    aliceDb.collection("channels").doc("ch_edit_1").collection("messages").doc("cm_1").update({
      text: "Güncellenmiş duyuru",
      edited: true,
      updatedAt: pastDate(400),
    })
  );

  // Non-admin Bob cannot edit message text
  await assertFails(
    bobDb.collection("channels").doc("ch_edit_1").collection("messages").doc("cm_1").update({
      text: "Yetkisiz düzenleme",
      edited: true,
      updatedAt: pastDate(300),
    })
  );

  // Invalid non-boolean edited is rejected
  await assertFails(
    aliceDb.collection("channels").doc("ch_edit_1").collection("messages").doc("cm_1").update({
      text: "Hatalı alan",
      edited: "yes",
      updatedAt: pastDate(200),
    })
  );
});

test("Account closure clears username, email, and follows with 30-day window and allows reactivation with a new username", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);
  const thirtyDaysLater = futureDate(30 * 24 * 60 * 60 * 1000);

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_old").set({
      uid: ALICE_UID,
      username: "alice_old",
      email: "alice@imachat.app",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_old",
      email: "alice@imachat.app",
      displayName: "Alice",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 1,
      followingCount: 1,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_old",
      usernameLower: "alice_old",
      displayName: "Alice",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 1,
      followingCount: 1,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      uid: BOB_UID,
      username: "bob_dev",
      usernameLower: "bob_dev",
      displayName: "Bob",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 1,
      followingCount: 1,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).set({
      followerUid: ALICE_UID,
      targetUid: BOB_UID,
      followerUsername: "alice_old",
      targetUsername: "bob_dev",
      targetPrivate: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerUid: BOB_UID,
      targetUid: ALICE_UID,
      followerUsername: "bob_dev",
      targetUsername: "alice_old",
      targetPrivate: false,
      createdAt: now,
    })
  );

  // Active (non-frozen) user CANNOT clear username or email
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "",
      email: "",
      accountFrozen: false,
      updatedAt: pastDate(1000),
    })
  );

  // Closing account: delete username doc, delete both follow edges, update Bob's counters, and set accountFrozen=true with 30d window
  await assertSucceeds(aliceDb.collection("usernames").doc("alice_old").delete());
  await assertSucceeds(aliceDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).delete());
  await assertSucceeds(aliceDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).delete());
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(BOB_UID).update({
      followersCount: 0,
      followingCount: 0,
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "",
      email: "",
      followersCount: 0,
      followingCount: 0,
      accountFrozen: true,
      onlineNow: false,
      closedAt: pastDate(900),
      scheduledDeletionAt: thirtyDaysLater,
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      username: "",
      usernameLower: "",
      followersCount: 0,
      followingCount: 0,
      accountFrozen: true,
      onlineNow: false,
      closedAt: pastDate(900),
      scheduledDeletionAt: thirtyDaysLater,
      updatedAt: pastDate(900),
    })
  );

  // Closed account can be reactivated within 30 days by reserving a new username and clearing closure timestamps
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_new").set({
      uid: ALICE_UID,
      username: "alice_new",
      email: "alice@imachat.app",
      createdAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      username: "alice_new",
      email: "alice@imachat.app",
      accountFrozen: false,
      onlineNow: true,
      closedAt: null,
      scheduledDeletionAt: null,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      username: "alice_new",
      usernameLower: "alice_new",
      accountFrozen: false,
      onlineNow: true,
      closedAt: null,
      scheduledDeletionAt: null,
      updatedAt: pastDate(400),
    })
  );
});

test("Profile posts allow POST_SHARE recording when allowShare is true and deny non-owner edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_share_ok").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      title: "Paylaşılabilir Gönderi",
      description: "Sohbetlerde paylaşılabilir",
      imageUrls: ["data:image/jpeg;base64,AAA"],
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      allowShare: true,
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can increment sharesCount on a public post with allowShare = true
  await assertSucceeds(
    bobDb.collection("posts").doc("post_share_ok").update({
      sharesCount: 1,
    })
  );

  // DM POST_SHARE message succeeds
  await assertSucceeds(
    bobDb.collection("chats").doc(`dm_${ALICE_UID}_${BOB_UID}`).set({
      chatType: "DIRECT",
      createdBy: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      inviteCode: "",
      leftMemberUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(`dm_${ALICE_UID}_${BOB_UID}`).collection("messages").doc("msg_post_share").set({
      chatId: `dm_${ALICE_UID}_${BOB_UID}`,
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Buna bak!",
      messageType: "POST_SHARE",
      sharedPostId: "post_share_ok",
      sharedPostAuthorUid: ALICE_UID,
      sharedPostAuthorName: "Alice",
      sharedPostAuthorUsername: "alice_dev",
      sharedPostTitle: "Paylaşılabilir Gönderi",
      sharedPostDescription: "Sohbetlerde paylaşılabilir",
      sharedPostImageUrl: "data:image/jpeg;base64,AAA",
      deletedForEveryone: false,
      edited: false,
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Non-owner Bob cannot disable allowShare on Alice's post
  await assertFails(
    bobDb.collection("posts").doc("post_share_ok").update({
      allowShare: false,
      updatedAt: pastDate(200),
    })
  );
});

test("Group invite links: admin creation/revocation, blocked list query, valid self-join, and invalid join rejections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("group_inv_1").set({
      chatType: "GROUP",
      createdBy: ALICE_UID,
      groupName: "Davet Grubu",
      groupDescription: "Bağlantı ile katılın",
      groupPhotoUrl: "",
      inviteCode: "AbC23456XyZ9",
      onlyAdminsCanMessage: false,
      memberUids: [ALICE_UID, BOB_UID],
      leftMemberUids: [],
      adminUids: [ALICE_UID],
      memberSummaries: {
        [ALICE_UID]: { uid: ALICE_UID, displayName: "Alice" },
        [BOB_UID]: { uid: BOB_UID, displayName: "Bob" },
      },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin Bob CANNOT create group_invites doc
  await assertFails(
    bobDb.collection("group_invites").doc("AbC23456XyZ9").set({
      inviteCode: "AbC23456XyZ9",
      chatId: "group_inv_1",
      groupName: "Davet Grubu",
      groupDescription: "Bağlantı ile katılın",
      groupPhotoUrl: "",
      createdBy: BOB_UID,
      memberCount: 2,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin Alice CAN create group_invites doc
  await assertSucceeds(
    aliceDb.collection("group_invites").doc("AbC23456XyZ9").set({
      inviteCode: "AbC23456XyZ9",
      chatId: "group_inv_1",
      groupName: "Davet Grubu",
      groupDescription: "Bağlantı ile katılın",
      groupPhotoUrl: "",
      createdBy: ALICE_UID,
      memberCount: 2,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Collection listing is forbidden, exact doc get succeeds for signed-in Charlie
  await assertFails(charlieDb.collection("group_invites").get());
  await assertSucceeds(charlieDb.collection("group_invites").doc("AbC23456XyZ9").get());

  // Charlie CANNOT self-promote to admin when joining via invite
  await assertFails(
    charlieDb.collection("chats").doc("group_inv_1").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      adminUids: [ALICE_UID, CHARLIE_UID],
      memberSummaries: {
        [ALICE_UID]: { uid: ALICE_UID, displayName: "Alice" },
        [BOB_UID]: { uid: BOB_UID, displayName: "Bob" },
        [CHARLIE_UID]: { uid: CHARLIE_UID, displayName: "Charlie" },
      },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0, [CHARLIE_UID]: 0 },
      updatedAt: pastDate(2000),
    })
  );

  // Valid self-join by Charlie succeeds
  await assertSucceeds(
    charlieDb.collection("chats").doc("group_inv_1").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      adminUids: [ALICE_UID],
      memberSummaries: {
        [ALICE_UID]: { uid: ALICE_UID, displayName: "Alice" },
        [BOB_UID]: { uid: BOB_UID, displayName: "Bob" },
        [CHARLIE_UID]: { uid: CHARLIE_UID, displayName: "Charlie" },
      },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0, [CHARLIE_UID]: 0 },
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    charlieDb.collection("group_invites").doc("AbC23456XyZ9").update({
      memberCount: 3,
      updatedAt: pastDate(1400),
    })
  );

  // Admin Alice revokes invite; joining after revocation fails
  await assertSucceeds(aliceDb.collection("group_invites").doc("AbC23456XyZ9").delete());
  await assertSucceeds(
    aliceDb.collection("chats").doc("group_inv_1").update({
      inviteCode: "",
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    charlieDb.collection("chats").doc("group_inv_1").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: pastDate(500),
    })
  );
});

test("Two-option group leave: Option 1 keeps read-only history without send/react; Option 2 deletes messages for user and leaves", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("group_leave_modes").set({
      chatType: "GROUP",
      createdBy: ALICE_UID,
      groupName: "Ayrılma Modu Grubu",
      onlyAdminsCanMessage: false,
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      leftMemberUids: [],
      adminUids: [ALICE_UID],
      memberSummaries: {
        [ALICE_UID]: { uid: ALICE_UID, displayName: "Alice" },
        [BOB_UID]: { uid: BOB_UID, displayName: "Bob" },
        [CHARLIE_UID]: { uid: CHARLIE_UID, displayName: "Charlie" },
      },
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 1, [CHARLIE_UID]: 0 },
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("group_leave_modes").collection("messages").doc("msg_old").set({
      chatId: "group_leave_modes",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      text: "Eski mesaj",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: pastDate(4000),
      updatedAt: pastDate(4000),
    })
  );

  // Option 1: Bob leaves group only (moves from memberUids -> leftMemberUids)
  await assertSucceeds(
    bobDb.collection("chats").doc("group_leave_modes").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      leftMemberUids: [BOB_UID],
      unreadCounts: { [ALICE_UID]: 0, [CHARLIE_UID]: 0 },
      updatedAt: pastDate(3000),
    })
  );

  // Bob can still read the group room and query old messages he was part of
  await assertSucceeds(bobDb.collection("chats").doc("group_leave_modes").get());
  await assertSucceeds(bobDb.collection("chats").where("leftMemberUids", "array-contains", BOB_UID).get());
  await assertSucceeds(
    bobDb.collection("chats").doc("group_leave_modes").collection("messages").doc("msg_old").get()
  );

  // Bob CANNOT send new messages or add reactions/poll votes after leaving
  await assertFails(
    bobDb.collection("chats").doc("group_leave_modes").collection("messages").doc("msg_after_leave").set({
      chatId: "group_leave_modes",
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      text: "Yetkisiz mesaj",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("group_leave_modes").collection("messages").doc("msg_old").update({
      reactions: { [BOB_UID]: "❤️" },
      updatedAt: pastDate(1900),
    })
  );

  // New message by Alice does NOT include Bob in memberUids, so Bob cannot read it
  await assertSucceeds(
    aliceDb.collection("chats").doc("group_leave_modes").collection("messages").doc("msg_new").set({
      chatId: "group_leave_modes",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, CHARLIE_UID],
      text: "Bob ayrıldıktan sonraki mesaj",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: pastDate(1500),
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("group_leave_modes").collection("messages").doc("msg_new").get()
  );

  // Option 2: Charlie deletes messages for himself and leaves completely (not in memberUids or leftMemberUids)
  await assertSucceeds(
    charlieDb.collection("chats").doc("group_leave_modes").collection("messages").doc("msg_old").update({
      deletedForUids: [CHARLIE_UID],
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    charlieDb.collection("chats").doc("group_leave_modes").update({
      memberUids: [ALICE_UID],
      unreadCounts: { [ALICE_UID]: 0 },
      updatedAt: pastDate(1100),
    })
  );
  await assertFails(charlieDb.collection("chats").doc("group_leave_modes").get());

  // Bob removes the left group from his list cleanly
  await assertSucceeds(
    bobDb.collection("chats").doc("group_leave_modes").update({
      leftMemberUids: [],
      updatedAt: pastDate(900),
    })
  );
  await assertFails(bobDb.collection("chats").doc("group_leave_modes").get());
});

test("Profile supports up to 3 photos in photoUrls with one main photoUrl and rejects > 3", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_dev",
      email: "alice@imachat.app",
      displayName: "Alice",
      photoUrl: "https://cdn.example.com/p1.jpg",
      photoUrls: ["https://cdn.example.com/p1.jpg", "https://cdn.example.com/p2.jpg", "https://cdn.example.com/p3.jpg"],
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_dev",
      usernameLower: "alice_dev",
      displayName: "Alice",
      photoUrl: "https://cdn.example.com/p1.jpg",
      photoUrls: ["https://cdn.example.com/p1.jpg", "https://cdn.example.com/p2.jpg", "https://cdn.example.com/p3.jpg"],
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Promoting second photo to main photo succeeds
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      photoUrl: "https://cdn.example.com/p2.jpg",
      photoUrls: ["https://cdn.example.com/p2.jpg", "https://cdn.example.com/p1.jpg", "https://cdn.example.com/p3.jpg"],
      updatedAt: pastDate(3000),
    })
  );

  // More than 3 photos is rejected
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      photoUrls: [
        "https://cdn.example.com/p1.jpg",
        "https://cdn.example.com/p2.jpg",
        "https://cdn.example.com/p3.jpg",
        "https://cdn.example.com/p4.jpg",
      ],
      updatedAt: pastDate(2000),
    })
  );

  // Non-owner cannot change another user's profile photos
  await assertFails(
    bobDb.collection("public_profiles").doc(ALICE_UID).update({
      photoUrl: "https://cdn.example.com/evil.jpg",
      photoUrls: ["https://cdn.example.com/evil.jpg"],
      updatedAt: pastDate(1000),
    })
  );
});

test("POST_SHARE message supports up to 60-char sharedPostAuthorUsername and app_config/app_update rules enforce @imachat writes", async () => {
  const IMACHAT_UID = "imachat_official_uid";
  const now = pastDate(10_000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice",
      email: "alice@example.com",
      createdAt: now,
    });
    await db.collection("users").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      email: "imachat@imachat.app",
      createdAt: now,
    });
    await db.collection("public_profiles").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      usernameLower: "imachat",
      displayName: "İmaChat Resmi",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("chats").doc("alice_bob_share").set({
      id: "alice_bob_share",
      chatType: "DIRECT",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      lastMessageText: "",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const imachatDb = testEnv.authenticatedContext(IMACHAT_UID, { email: "imachat@imachat.app" }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const longUsername = "very_long_username_over_thirty_five_chars_ok";
  await assertSucceeds(
    aliceDb.collection("chats").doc("alice_bob_share").collection("messages").doc("msg_post_share_1").set({
      chatId: "alice_bob_share",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "",
      messageType: "POST_SHARE",
      sharedPostId: "post_1",
      sharedPostAuthorUid: ALICE_UID,
      sharedPostAuthorName: "Alice",
      sharedPostAuthorUsername: longUsername,
      sharedPostTitle: "Paylaşılan Gönderi",
      sharedPostDescription: "Açıklama",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // App update config writable only by @imachat, readable by signed-in users
  await assertFails(
    bobDb.collection("app_config").doc("app_update").set({
      versionCode: 3,
      versionName: "1.2",
      updatedByUid: BOB_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    imachatDb.collection("app_config").doc("app_update").set({
      versionCode: 3,
      versionName: "1.2",
      downloadPageUrl: "https://github.com/imachat-org/imachat/releases/latest",
      releaseNotes: "v1.2 güncellemesi",
      forceUpdate: false,
      updatedByUid: IMACHAT_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("app_config").doc("app_update").get());
  await assertFails(unauthDb.collection("app_config").doc("app_update").get());
});

test("POST_SHARE batch (message create + chat update) succeeds for DM, non-admin group member, and self chat without expression overflow", async () => {
  const now = pastDate(10_000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("chats").doc("dm_alice_bob_post").set({
      chatType: "DIRECT",
      createdBy: ALICE_UID,
      groupName: "",
      groupDescription: "",
      groupPhotoUrl: "",
      inviteCode: "",
      onlyAdminsCanMessage: false,
      memberUids: [ALICE_UID, BOB_UID],
      leftMemberUids: [],
      adminUids: [ALICE_UID, BOB_UID],
      memberSummaries: {
        [ALICE_UID]: { displayName: "Alice", username: "alice", photoUrl: "", onlineNow: true },
        [BOB_UID]: { displayName: "Bob", username: "bob", photoUrl: "", onlineNow: true },
      },
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: "",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("chats").doc("grp_post_share").set({
      chatType: "GROUP",
      createdBy: ALICE_UID,
      groupName: "Test Grubu",
      groupDescription: "",
      groupPhotoUrl: "",
      inviteCode: "",
      onlyAdminsCanMessage: false,
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      leftMemberUids: [],
      adminUids: [ALICE_UID],
      memberSummaries: {
        [ALICE_UID]: { displayName: "Alice", username: "alice", photoUrl: "", onlineNow: true },
        [BOB_UID]: { displayName: "Bob", username: "bob", photoUrl: "", onlineNow: true },
        [CHARLIE_UID]: { displayName: "Charlie", username: "charlie", photoUrl: "", onlineNow: true },
      },
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0, [CHARLIE_UID]: 0 },
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderId: "",
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // 1) Non-creator member sends POST_SHARE in DM chat (batch: create message + update chat)
  const dmBatch = bobDb.batch();
  dmBatch.set(
    bobDb.collection("chats").doc("dm_alice_bob_post").collection("messages").doc("pm_1"),
    {
      chatId: "dm_alice_bob_post",
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      text: "",
      messageType: "POST_SHARE",
      sharedPostId: "post_abc",
      sharedPostAuthorUid: ALICE_UID,
      sharedPostAuthorName: "Alice",
      sharedPostAuthorUsername: "alice",
      sharedPostTitle: "Merhaba",
      sharedPostDescription: "Deneme açıklaması",
      sharedPostImageUrl: "https://cdn.example.com/photo.jpg",
      reactions: {},
      deliveredToUids: [BOB_UID],
      deliveredAtBy: {},
      readByUids: [BOB_UID],
      readAtBy: {},
      starredByUids: [],
      deletedForUids: [],
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    }
  );
  dmBatch.update(bobDb.collection("chats").doc("dm_alice_bob_post"), {
    lastMessageText: "🖼️ Merhaba",
    perUserLastMessageText: {},
    lastMessageType: "POST_SHARE",
    lastMessageSenderId: BOB_UID,
    lastMessageAt: now,
    unreadCounts: { [ALICE_UID]: 1, [BOB_UID]: 0 },
    hiddenByUids: [],
    typingUids: [],
    updatedAt: now,
  });
  await assertSucceeds(dmBatch.commit());

  // 2) Non-admin group member sends POST_SHARE in GROUP chat (batch: create message + update chat)
  const grpBatch = bobDb.batch();
  grpBatch.set(
    bobDb.collection("chats").doc("grp_post_share").collection("messages").doc("pm_2"),
    {
      chatId: "grp_post_share",
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      text: "Bakın!",
      messageType: "POST_SHARE",
      sharedPostId: "post_abc",
      sharedPostAuthorUid: ALICE_UID,
      sharedPostAuthorName: "Alice",
      sharedPostAuthorUsername: "alice_very_long_username_over_thirty_characters_ok",
      sharedPostTitle: "Grup Paylaşımı",
      reactions: {},
      deliveredToUids: [BOB_UID],
      deliveredAtBy: {},
      readByUids: [BOB_UID],
      readAtBy: {},
      starredByUids: [],
      deletedForUids: [],
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    }
  );
  grpBatch.update(bobDb.collection("chats").doc("grp_post_share"), {
    lastMessageText: "🖼️ Bakın!",
    perUserLastMessageText: {},
    lastMessageType: "POST_SHARE",
    lastMessageSenderId: BOB_UID,
    lastMessageAt: now,
    unreadCounts: { [ALICE_UID]: 1, [BOB_UID]: 0, [CHARLIE_UID]: 1 },
    hiddenByUids: [],
    typingUids: [],
    updatedAt: now,
  });
  await assertSucceeds(grpBatch.commit());
});

test("app_config/error_mode is writable only by @imachat, readable by signed-in users, and rejects invalid payloads", async () => {
  const IMACHAT_UID = "imachat_official_error_uid";
  const now = pastDate(5_000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("public_profiles").doc(IMACHAT_UID).set({
      uid: IMACHAT_UID,
      username: "imachat",
      usernameLower: "imachat",
      displayName: "İmaChat",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    });
  });

  const imachatDb = testEnv.authenticatedContext(IMACHAT_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  // Regular user cannot create/update error_mode
  await assertFails(
    aliceDb.collection("app_config").doc("error_mode").set({
      enabled: true,
      errorCode: 404,
      title: "404 · Sayfa Bulunamadı",
      message: "Yetkisiz deneme",
      updatedByUid: ALICE_UID,
      updatedByUsername: "alice",
      updatedAt: now,
    })
  );

  // @imachat cannot write out-of-range HTTP status code
  await assertFails(
    imachatDb.collection("app_config").doc("error_mode").set({
      enabled: true,
      errorCode: 200,
      title: "Geçersiz Kod",
      message: "400-599 aralığında olmalı",
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: now,
    })
  );

  // @imachat CAN enable and disable error_mode
  await assertSucceeds(
    imachatDb.collection("app_config").doc("error_mode").set({
      enabled: true,
      errorCode: 404,
      title: "404 · Sayfa Bulunamadı",
      message: "İstenen uygulama özelliği şu anda kullanılamıyor veya bulunamadı.",
      updatedByUid: IMACHAT_UID,
      updatedByUsername: "imachat",
      updatedAt: now,
    })
  );

  // Signed-in user can read; unauthenticated user cannot
  await assertSucceeds(aliceDb.collection("app_config").doc("error_mode").get());
  await assertFails(unauthDb.collection("app_config").doc("error_mode").get());

  // @imachat can turn it back off
  await assertSucceeds(
    imachatDb.collection("app_config").doc("error_mode").update({
      enabled: false,
      updatedAt: pastDate(1_000),
    })
  );
});

test("Status question box sticker allows private responses visible only to author and sender, plus re-shared answer status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(4_000);

  // Alice creates a public status with a custom question box prompt
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_qbox_1").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "",
      backgroundColorHex: "#2878F0",
      questionBoxPrompt: "Bana istediğin bir şeyi sor!",
      questionBoxOffsetX: 0.0,
      questionBoxOffsetY: 0.14,
      questionBoxScale: 1.0,
      allowShare: true,
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 30,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // Bob submits a question response
  await assertSucceeds(
    bobDb.collection("statuses").doc("st_qbox_1").collection("questions").doc("q_bob_1").set({
      authorUid: ALICE_UID,
      senderUid: BOB_UID,
      senderUsername: "bob_dev",
      senderDisplayName: "Bob",
      senderPhotoUrl: "",
      prompt: "Bana istediğin bir şeyi sor!",
      text: "En sevdiğin uygulama özelliği nedir?",
      createdAt: now,
    })
  );

  // Author Alice and sender Bob CAN read Bob's response; Charlie CANNOT
  await assertSucceeds(aliceDb.collection("statuses").doc("st_qbox_1").collection("questions").doc("q_bob_1").get());
  await assertSucceeds(bobDb.collection("statuses").doc("st_qbox_1").collection("questions").doc("q_bob_1").get());
  await assertFails(charlieDb.collection("statuses").doc("st_qbox_1").collection("questions").doc("q_bob_1").get());

  // Author Alice can list all responses for her status
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_qbox_1").collection("questions").where("authorUid", "==", ALICE_UID).get()
  );

  // Alice re-shares Bob's response in a new status
  await assertSucceeds(
    aliceDb.collection("statuses").doc("st_qbox_reply").set({
      authorUid: ALICE_UID,
      authorUsername: "alice_dev",
      authorDisplayName: "Alice",
      statusType: "TEXT",
      textContent: "Kesinlikle durum soru kutusu!",
      backgroundColorHex: "#142D4E",
      questionReplyPrompt: "Bana istediğin bir şeyi sor!",
      questionReplyText: "En sevdiğin uygulama özelliği nedir?",
      questionReplyAuthorName: "Bob",
      questionReplyOffsetX: 0.0,
      questionReplyOffsetY: -0.06,
      questionReplyScale: 1.0,
      allowShare: true,
      privacy: "PUBLIC",
      visibilityPublic: true,
      audienceUids: [ALICE_UID],
      viewsCount: 0,
      likesCount: 0,
      commentsCount: 0,
      durationSec: 30,
      expiresAt: futureDate(),
      createdAt: now,
    })
  );

  // Charlie cannot delete Bob's question response; Alice can
  await assertFails(charlieDb.collection("statuses").doc("st_qbox_1").collection("questions").doc("q_bob_1").delete());
  await assertSucceeds(aliceDb.collection("statuses").doc("st_qbox_1").collection("questions").doc("q_bob_1").delete());
});

test("User can toggle hideChannelsTab in own settings; invalid types and non-owner access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  const settingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences");
  await assertSucceeds(
    settingsRef.set({
      uid: ALICE_UID,
      whoCanMessage: "EVERYONE",
      lastSeenVisible: true,
      onlineStatusVisible: true,
      readReceiptsEnabled: true,
      statusPrivacyDefault: "PUBLIC",
      themeMode: "SYSTEM",
      fontScale: "MEDIUM",
      hideChannelsTab: false,
      updatedAt: now,
    })
  );

  // Alice can hide Channels tab on her own account
  await assertSucceeds(
    settingsRef.update({
      uid: ALICE_UID,
      hideChannelsTab: true,
      updatedAt: pastDate(500),
    })
  );

  // Invalid non-boolean value is denied
  await assertFails(
    settingsRef.update({
      uid: ALICE_UID,
      hideChannelsTab: "yes",
      updatedAt: pastDate(400),
    })
  );

  // Bob cannot read or modify Alice's hideChannelsTab preference
  const bobViewRef = bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences");
  await assertFails(bobViewRef.get());
  await assertFails(
    bobViewRef.update({
      uid: ALICE_UID,
      hideChannelsTab: false,
      updatedAt: pastDate(300),
    })
  );
});

test("Chat members can send PROFILE_SHARE messages; invalid bio length and non-members denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_prof_share").set({
      chatType: "DIRECT",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can share Bob's (or her own) profile card into the chat
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_prof_share").collection("messages").doc("msg_prof_1").set({
      chatId: "chat_prof_share",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Bu profile göz at!",
      messageType: "PROFILE_SHARE",
      sharedProfileUid: BOB_UID,
      sharedProfileUsername: "bob_dev",
      sharedProfileDisplayName: "Bob",
      sharedProfilePhotoUrl: "",
      sharedProfileBio: "Android geliştirici",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Too-long bio is denied
  await assertFails(
    aliceDb.collection("chats").doc("chat_prof_share").collection("messages").doc("msg_prof_bad").set({
      chatId: "chat_prof_share",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "",
      messageType: "PROFILE_SHARE",
      sharedProfileUid: BOB_UID,
      sharedProfileUsername: "bob_dev",
      sharedProfileDisplayName: "Bob",
      sharedProfilePhotoUrl: "",
      sharedProfileBio: "x".repeat(301),
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-member Charlie cannot send a PROFILE_SHARE message into Alice-Bob chat
  await assertFails(
    charlieDb.collection("chats").doc("chat_prof_share").collection("messages").doc("msg_prof_ch").set({
      chatId: "chat_prof_share",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      memberUids: [ALICE_UID, BOB_UID],
      text: "",
      messageType: "PROFILE_SHARE",
      sharedProfileUid: CHARLIE_UID,
      sharedProfileUsername: "charlie",
      sharedProfileDisplayName: "Charlie",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Voice calls, ICE candidates, whoCanCall, and call settings enforce strict participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();

  // Owners can save whoCanCall on public_profiles and call preferences on settings
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      username: "alice_dev",
      usernameLower: "alice_dev",
      displayName: "Alice",
      privateAccount: false,
      allowMessageWithoutFollow: true,
      whoCanCall: "FOLLOWERS",
      onlineNow: true,
      followersCount: 0,
      followingCount: 0,
      accountFrozen: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      uid: ALICE_UID,
      whoCanMessage: "EVERYONE",
      lastSeenVisible: true,
      onlineStatusVisible: true,
      readReceiptsEnabled: true,
      statusPrivacyDefault: "PUBLIC",
      themeMode: "SYSTEM",
      fontScale: "MEDIUM",
      whoCanCall: "FOLLOWERS",
      callNotifications: true,
      callSpeakerDefault: false,
      callNoiseSuppression: true,
      callVibrate: true,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE_UID).update({
      whoCanCall: "INVALID_OPTION",
      updatedAt: pastDate(200),
    })
  );

  // Caller Alice creates a RINGING voice call to Bob
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      callerUsername: "alice_dev",
      callerDisplayName: "Alice",
      callerPhotoUrl: "",
      calleeUsername: "bob_dev",
      calleeDisplayName: "Bob",
      calleePhotoUrl: "",
      status: "RINGING",
      offerSdp: "",
      answerSdp: "",
      durationSec: 0,
      endedByUid: "",
      hiddenForUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-call, spoofing callerUid, or creating non-RINGING call must fail
  await assertFails(
    aliceDb.collection("calls").doc("call_self").set({
      callerUid: ALICE_UID,
      calleeUid: ALICE_UID,
      participantUids: [ALICE_UID, ALICE_UID],
      status: "RINGING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc("call_spoof").set({
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      status: "RINGING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc("call_accepted").set({
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      status: "ACCEPTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Caller and callee can read/list/update; non-participant Charlie is denied
  await assertSucceeds(aliceDb.collection("calls").doc("call_1").get());
  await assertSucceeds(bobDb.collection("calls").doc("call_1").get());
  await assertSucceeds(
    bobDb.collection("calls").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
  await assertFails(
    charlieDb.collection("calls").where("participantUids", "array-contains", BOB_UID).get()
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      offerSdp: "v=0\r\no=- 1 1 IN IP4 127.0.0.1\r\n",
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "ACCEPTED",
      answerSdp: "v=0\r\no=- 2 2 IN IP4 127.0.0.1\r\n",
      answeredAt: pastDate(250),
      updatedAt: pastDate(250),
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      updatedAt: pastDate(200),
    })
  );

  // ICE candidates: participants can add/list their own; spoofed sender or outsider blocked
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("cand_a1").set({
      senderUid: ALICE_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 udp 2122260223 192.0.2.1 50000 typ host",
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").collection("candidates").get()
  );
  await assertFails(
    bobDb.collection("calls").doc("call_1").collection("candidates").doc("cand_spoof").set({
      senderUid: ALICE_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:2 1 udp 2122260223 192.0.2.2 50001 typ host",
      createdAt: now,
    })
  );
  await assertFails(
    charlieDb.collection("calls").doc("call_1").collection("candidates").get()
  );
  await assertFails(
    charlieDb.collection("calls").doc("call_1").collection("candidates").doc("cand_c1").set({
      senderUid: CHARLIE_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:3 1 udp 2122260223 192.0.2.3 50002 typ host",
      createdAt: now,
    })
  );

  // Ending & hiding from history allowed for participants
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      durationSec: 42,
      endedByUid: BOB_UID,
      endedAt: pastDate(150),
      hiddenForUids: [BOB_UID],
      updatedAt: pastDate(150),
    })
  );
  await assertFails(charlieDb.collection("calls").doc("call_1").delete());
});

test("Voice calls log CALL messages in DM chat and VOICE_CALL notifications securely", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;

  // Alice and Bob share a DM chat room
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).set({
      chatType: "DIRECT",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      lastMessageText: "📞 Sesli arama yapılıyor...",
      lastMessageType: "CALL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice creates a CALL message and a regular TEXT message
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).collection("messages").doc("call_c1").set({
      chatId: dmId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Sesli arama yapılıyor...",
      messageType: "CALL",
      mediaName: "RINGING",
      mediaDurationSec: 0,
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).collection("messages").doc("txt_t1").set({
      chatId: dmId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Selam",
      messageType: "TEXT",
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Callee Bob CAN update call status fields on Alice's CALL message
  await assertSucceeds(
    bobDb.collection("chats").doc(dmId).collection("messages").doc("call_c1").update({
      text: "Sesli arama • 01:23",
      mediaName: "ENDED",
      mediaDurationSec: 83,
      updatedAt: pastDate(200),
    })
  );

  // Callee Bob CANNOT edit text of Alice's regular TEXT message
  await assertFails(
    bobDb.collection("chats").doc(dmId).collection("messages").doc("txt_t1").update({
      text: "Değiştirildi",
      updatedAt: pastDate(200),
    })
  );

  // Caller Alice CAN create a VOICE_CALL notification for Bob
  await assertSucceeds(
    aliceDb.collection("notifications").doc("call_c1").set({
      recipientUid: BOB_UID,
      actorUid: ALICE_UID,
      actorUsername: "alice_dev",
      actorDisplayName: "Alice",
      type: "VOICE_CALL",
      title: "Alice",
      body: "📞 Seni sesli aradı",
      targetId: "c1",
      read: false,
      createdAt: now,
    })
  );

  // Non-participant Charlie CANNOT read/create/update call message or VOICE_CALL notification
  await assertFails(charlieDb.collection("chats").doc(dmId).collection("messages").doc("call_c1").get());
  await assertFails(
    charlieDb.collection("chats").doc(dmId).collection("messages").doc("call_c1").update({
      text: "Sahte",
      mediaName: "MISSED",
      mediaDurationSec: 0,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(charlieDb.collection("notifications").doc("call_c1").get());
});

test("Video calls, group_calls, onlyAdminsCanCall, and adding participants enforce permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate();
  const grpId = "grp_video_test_1";
  const dmId = `dm_${ALICE_UID}_${BOB_UID}`;

  // 1) DM video call + CALL message mediaUrl update by callee
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).set({
      chatType: "DIRECT",
      createdBy: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID, BOB_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      lastMessageText: "📹 Görüntülü arama yapılıyor...",
      lastMessageType: "CALL",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("vcall_1").set({
      callerUid: ALICE_UID,
      calleeUid: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      mediaType: "VIDEO",
      status: "RINGING",
      offerSdp: "",
      answerSdp: "",
      durationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(dmId).collection("messages").doc("call_vcall_1").set({
      chatId: dmId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Görüntülü arama yapılıyor...",
      messageType: "CALL",
      mediaName: "RINGING",
      mediaUrl: "VIDEO",
      mediaDurationSec: 0,
      deletedForEveryone: false,
      edited: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("chats").doc(dmId).collection("messages").doc("call_vcall_1").update({
      text: "Görüntülü arama • 00:45",
      mediaName: "ENDED",
      mediaUrl: "VIDEO",
      mediaDurationSec: 45,
      updatedAt: pastDate(100),
    })
  );

  // 2) Group chat with onlyAdminsCanCall = true
  await assertSucceeds(
    aliceDb.collection("chats").doc(grpId).set({
      chatType: "GROUP",
      createdBy: ALICE_UID,
      groupName: "Video Ekibi",
      onlyAdminsCanMessage: false,
      onlyAdminsCanCall: true,
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      pinnedByUids: [],
      archivedByUids: [],
      mutedByUids: [],
      hiddenByUids: [],
      typingUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-admin Bob CANNOT toggle onlyAdminsCanCall or start a group call
  await assertFails(
    bobDb.collection("chats").doc(grpId).update({
      onlyAdminsCanCall: false,
      updatedAt: pastDate(50),
    })
  );
  // Admin Alice CAN toggle onlyAdminsCanCall
  await assertSucceeds(
    aliceDb.collection("chats").doc(grpId).update({
      onlyAdminsCanCall: false,
      updatedAt: pastDate(60),
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(grpId).update({
      onlyAdminsCanCall: true,
      updatedAt: pastDate(55),
    })
  );
  await assertFails(
    bobDb.collection("group_calls").doc("gcall_denied").set({
      chatId: grpId,
      starterUid: BOB_UID,
      mediaType: "VIDEO",
      participantUids: [ALICE_UID, BOB_UID],
      joinedUids: [BOB_UID],
      declinedUids: [],
      status: "ACTIVE",
      durationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin Alice CAN create a shared group VIDEO call
  await assertSucceeds(
    aliceDb.collection("group_calls").doc("gcall_1").set({
      chatId: grpId,
      groupName: "Video Ekibi",
      starterUid: ALICE_UID,
      mediaType: "VIDEO",
      participantUids: [ALICE_UID, BOB_UID],
      joinedUids: [ALICE_UID],
      declinedUids: [],
      memberSummaries: { [ALICE_UID]: { displayName: "Alice" } },
      status: "ACTIVE",
      durationSec: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-member Charlie CANNOT read gcall_1 before being added
  await assertFails(charlieDb.collection("group_calls").doc("gcall_1").get());

  // Existing participant Bob CAN join and add Charlie to the active group call
  await assertSucceeds(
    bobDb.collection("group_calls").doc("gcall_1").update({
      joinedUids: [ALICE_UID, BOB_UID],
      participantUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      memberSummaries: {
        [ALICE_UID]: { displayName: "Alice" },
        [CHARLIE_UID]: { displayName: "Charlie" },
      },
      updatedAt: pastDate(50),
    })
  );

  // Now Charlie CAN read gcall_1 and join!
  await assertSucceeds(charlieDb.collection("group_calls").doc("gcall_1").get());
  await assertSucceeds(
    charlieDb.collection("group_calls").doc("gcall_1").update({
      joinedUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: pastDate(20),
    })
  );

  // Existing participant CANNOT remove others from participantUids
  await assertFails(
    charlieDb.collection("group_calls").doc("gcall_1").update({
      participantUids: [ALICE_UID, CHARLIE_UID],
      updatedAt: pastDate(10),
    })
  );

  // Peer signaling & ICE candidates work for participants
  await assertSucceeds(
    aliceDb.collection("group_calls").doc("gcall_1").collection("peers").doc(`${ALICE_UID}__${BOB_UID}`).set({
      fromUid: ALICE_UID,
      toUid: BOB_UID,
      offerSdp: "v=0",
      answerSdp: "",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("group_calls").doc("gcall_1").collection("candidates").doc("gcand_1").set({
      senderUid: BOB_UID,
      sdpMid: `${ALICE_UID}|0`,
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.1 54321 typ host",
      createdAt: now,
    })
  );
});




