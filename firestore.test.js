const test = require('node:test');
const fs = require('node:fs');
const crypto = require('node:crypto');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'demo-circle';
const DB_ID = 'ai-studio-android-circlepr-0bdb03ee-3d7f-4d4c-a513-9ff9f22ba92c';

let testEnv;

function sha256(str) {
  return crypto.createHash('sha256').update(str).digest('hex');
}

function dbFor(ctx) {
  return ctx.firestore({ databaseId: DB_ID });
}

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: '127.0.0.1',
      port: 8085,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
    },
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test('Unauthenticated users cannot read or write any collection', async () => {
  const unauthDb = dbFor(testEnv.unauthenticatedContext());
  await assertFails(unauthDb.doc('users/u1').get());
  await assertFails(unauthDb.doc('communities/c1').get());
  await assertFails(unauthDb.doc('privateChats/chat1').get());
  await assertFails(unauthDb.doc('users/u1').set({
    userId: 'u1', displayName: 'Anon', status: 'ACTIVE', warningCount: 0,
  }));
});

test('Users own private profile; cross-user PII read and status self-escalation fail', async () => {
  const aliceDb = dbFor(testEnv.authenticatedContext('alice', { email: 'alice@example.com', email_verified: true }));
  const bobDb = dbFor(testEnv.authenticatedContext('bob', { email: 'bob@example.com', email_verified: true }));

  await assertSucceeds(aliceDb.doc('users/alice').set({
    userId: 'alice', email: 'alice@example.com', username: 'alice', displayName: 'Alice',
    status: 'ACTIVE', warningCount: 0, moderationReason: null, accountPrivate: false,
  }));
  await assertSucceeds(aliceDb.doc('users/alice').get());
  await assertFails(bobDb.doc('users/alice').get());
  await assertFails(aliceDb.doc('users/alice').update({ status: 'SUSPENDED' }));
  await assertFails(aliceDb.doc('users/alice').update({ warningCount: 99 }));
});

test('Public profiles enforce query filter for non-private accounts and forbid email PII', async () => {
  const aliceDb = dbFor(testEnv.authenticatedContext('alice'));
  const bobDb = dbFor(testEnv.authenticatedContext('bob'));

  await assertSucceeds(aliceDb.doc('publicProfiles/alice').set({
    userId: 'alice', username: 'alice', displayName: 'Alice', accountPrivate: false, online: true,
  }));
  await assertFails(bobDb.doc('publicProfiles/bob').set({
    userId: 'bob', username: 'bob', displayName: 'Bob', email: 'leak@test.com', accountPrivate: false,
  }));
  await assertSucceeds(bobDb.collection('publicProfiles').where('accountPrivate', '==', false).get());
});

test('Private community isolation, hash-verified join, Co-Admin restrictions, and member posts', async () => {
  const ownerDb = dbFor(testEnv.authenticatedContext('owner1'));
  const memberDb = dbFor(testEnv.authenticatedContext('member1'));
  const outsiderDb = dbFor(testEnv.authenticatedContext('outsider1'));

  const keyHash = sha256('PASSCODE:ABCD-1234');

  // Create community + owner membership + secret + accessKey
  await assertSucceeds(ownerDb.doc('communities/comm1').set({
    ownerId: 'owner1', coAdminId: null, name: 'Founders Circle', status: 'ACTIVE', memberCount: 1, postCount: 0,
  }));
  await assertSucceeds(ownerDb.doc('communities/comm1/members/owner1').set({
    userId: 'owner1', role: 'OWNER', displayName: 'Owner',
  }));
  await assertSucceeds(ownerDb.doc('communities/comm1/secrets/access').set({
    inviteCode: 'CIR-AAAA-BBBB', passcode: 'ABCD-1234',
  }));
  await assertSucceeds(ownerDb.doc(`accessKeys/${keyHash}`).set({
    keyHash, communityId: 'comm1', ownerId: 'owner1', keyType: 'PASSCODE', active: true, maxUses: 0, usedCount: 0,
  }));

  // Outsider cannot read private community, secrets, or list accessKeys
  await assertFails(outsiderDb.doc('communities/comm1').get());
  await assertFails(outsiderDb.doc('communities/comm1/secrets/access').get());
  await assertFails(outsiderDb.collection('accessKeys').get());

  // Member joins using valid SHA-256 keyHash
  await assertSucceeds(memberDb.doc(`accessKeys/${keyHash}`).get());
  await assertSucceeds(memberDb.doc('communities/comm1/members/member1').set({
    userId: 'member1', role: 'MEMBER', displayName: 'Member One', joinedViaKeyHash: keyHash,
  }));
  await assertSucceeds(memberDb.doc(`accessKeys/${keyHash}`).update({ usedCount: 1 }));

  // Member can read community & post, but CANNOT read owner secrets or delete community
  await assertSucceeds(memberDb.doc('communities/comm1').get());
  await assertFails(memberDb.doc('communities/comm1/secrets/access').get());
  await assertSucceeds(memberDb.doc('communities/comm1/posts/p1').set({
    communityId: 'comm1', authorId: 'member1', caption: 'Hello circle!', pinned: false,
  }));
  await assertFails(memberDb.doc('communities/comm1').delete());

  // Owner promotes member1 to CO_ADMIN; CO_ADMIN still cannot delete community
  await assertSucceeds(ownerDb.doc('communities/comm1').update({ coAdminId: 'member1' }));
  await assertSucceeds(ownerDb.doc('communities/comm1/members/member1').update({ role: 'CO_ADMIN' }));
  await assertFails(memberDb.doc('communities/comm1').delete());
});

test('Private 1-on-1 chats are strictly limited to the two participants', async () => {
  const aliceDb = dbFor(testEnv.authenticatedContext('alice'));
  const bobDb = dbFor(testEnv.authenticatedContext('bob'));
  const adminDb = dbFor(testEnv.authenticatedContext('admin1', { email: 'ab6413065@gmail.com', email_verified: true }));

  await assertSucceeds(aliceDb.doc('privateChats/alice_bob').set({
    participantUids: ['alice', 'bob'], lastMessageText: 'Hi Bob',
  }));
  await assertSucceeds(aliceDb.doc('privateChats/alice_bob/messages/m1').set({
    senderId: 'alice', text: 'Private hello',
  }));
  await assertSucceeds(bobDb.doc('privateChats/alice_bob/messages/m1').get());

  // Even Super Admin cannot browse private 1-on-1 messages unrestrictedly
  await assertFails(adminDb.doc('privateChats/alice_bob').get());
  await assertFails(adminDb.doc('privateChats/alice_bob/messages/m1').get());
});

test('Super Admin verified controls, email spoofing defense, suspended user block, immutable audit logs', async () => {
  const adminDb = dbFor(testEnv.authenticatedContext('owner_admin', { email: 'ab6413065@gmail.com', email_verified: true }));
  const spoofDb = dbFor(testEnv.authenticatedContext('spoof_user', { email: 'ab6413065@gmail.com', email_verified: false }));
  const bobDb = dbFor(testEnv.authenticatedContext('bob'));

  await assertSucceeds(bobDb.doc('users/bob').set({
    userId: 'bob', username: 'bob', displayName: 'Bob', status: 'ACTIVE', warningCount: 0, moderationReason: null,
  }));

  // Unverified spoofed email cannot access Super Admin controls
  await assertFails(spoofDb.doc('appConfig/global').set({ maintenanceMode: true }));
  await assertFails(spoofDb.doc('adminAuditLogs/log1').set({ adminUid: 'spoof_user', action: 'HACK' }));

  // Verified Super Admin updates config, suspends Bob, and writes immutable audit log
  await assertSucceeds(adminDb.doc('appConfig/global').set({ maintenanceMode: false, registrationsEnabled: true }));
  await assertSucceeds(adminDb.doc('users/bob').update({ status: 'SUSPENDED', warningCount: 1, moderationReason: 'Spam' }));
  await assertSucceeds(adminDb.doc('adminAuditLogs/log1').set({
    adminUid: 'owner_admin', action: 'USER_SUSPENDED', createdAt: new Date(Date.now() - 1000),
  }));

  // Immutable audit log cannot be altered or deleted even by Super Admin
  await assertFails(adminDb.doc('adminAuditLogs/log1').update({ action: 'EDITED' }));
  await assertFails(adminDb.doc('adminAuditLogs/log1').delete());

  // Suspended user is blocked from creating communities
  await assertFails(bobDb.doc('communities/bad_comm').set({
    ownerId: 'bob', coAdminId: null, name: 'Bad Circle', status: 'ACTIVE', visibility: 'PRIVATE',
  }));
});

test('Public communities are discoverable and directly joinable while private communities remain isolated', async () => {
  const ownerDb = dbFor(testEnv.authenticatedContext('owner2'));
  const seekerDb = dbFor(testEnv.authenticatedContext('seeker1'));

  await assertSucceeds(ownerDb.doc('communities/pub1').set({
    ownerId: 'owner2', coAdminId: null, name: 'Public Photography', visibility: 'PUBLIC', status: 'ACTIVE', memberCount: 1, postCount: 0,
  }));
  await assertSucceeds(ownerDb.doc('communities/priv1').set({
    ownerId: 'owner2', coAdminId: null, name: 'Secret Vault', visibility: 'PRIVATE', status: 'ACTIVE', memberCount: 1, postCount: 0,
  }));

  // Seeker can discover active PUBLIC communities, but cannot read PRIVATE community or bypass accessKeys
  await assertSucceeds(
    seekerDb.collection('communities').where('visibility', '==', 'PUBLIC').where('status', '==', 'ACTIVE').get()
  );
  await assertFails(seekerDb.doc('communities/priv1').get());
  await assertFails(seekerDb.doc('communities/priv1/members/seeker1').set({
    userId: 'seeker1', role: 'MEMBER', displayName: 'Seeker',
  }));

  // Seeker can directly join PUBLIC community and then post
  await assertSucceeds(seekerDb.doc('communities/pub1/members/seeker1').set({
    userId: 'seeker1', role: 'MEMBER', displayName: 'Seeker', joinedViaKeyHash: null,
  }));
  await assertSucceeds(seekerDb.doc('communities/pub1/posts/p_pub').set({
    communityId: 'pub1', authorId: 'seeker1', caption: 'Excited to join!', pinned: false,
  }));
});

test('Notification creation and recipient isolation', async () => {
  const aliceDb = dbFor(testEnv.authenticatedContext('alice'));
  const bobDb = dbFor(testEnv.authenticatedContext('bob'));
  const eveDb = dbFor(testEnv.authenticatedContext('eve'));

  await assertSucceeds(aliceDb.doc('users/bob/notifications/n1').set({
    recipientId: 'bob', senderId: 'alice', senderName: 'Alice', type: 'INVITE',
    title: 'Invited to Design Circle', body: 'Join with code CIR-1234', targetId: 'CIR-1234', read: false,
  }));
  await assertSucceeds(bobDb.doc('users/bob/notifications/n1').get());
  await assertSucceeds(bobDb.doc('users/bob/notifications/n1').update({ read: true }));
  await assertFails(eveDb.doc('users/bob/notifications/n1').get());
  await assertFails(eveDb.doc('users/bob/notifications/n2').set({
    recipientId: 'bob', senderId: 'alice', type: 'INVITE', title: 'Spoofed',
  }));
});

test('Social posts, video posts, polls, and audience isolation (PUBLIC, FRIENDS, PRIVATE)', async () => {
  const aliceDb = dbFor(testEnv.authenticatedContext('alice'));
  const bobDb = dbFor(testEnv.authenticatedContext('bob'));
  const charlieDb = dbFor(testEnv.authenticatedContext('charlie'));

  // Establish friendship between alice and bob via friendRequest
  await assertSucceeds(aliceDb.doc('friendRequests/alice_bob').set({
    fromUid: 'alice', toUid: 'bob', status: 'PENDING',
  }));
  await assertSucceeds(bobDb.doc('friendRequests/alice_bob').update({ status: 'ACCEPTED' }));
  await assertSucceeds(bobDb.doc('users/bob/friends/alice').set({ friendUid: 'alice' }));
  await assertSucceeds(bobDb.doc('users/alice/friends/bob').set({ friendUid: 'bob' }));

  // Alice publishes PUBLIC poll, FRIENDS post, and PRIVATE diary post
  await assertSucceeds(aliceDb.doc('socialPosts/pub_poll').set({
    authorId: 'alice', audience: 'PUBLIC', postType: 'POLL', caption: 'Best time?',
    pollQuestion: 'Best time?', pollOptions: ['Morning', 'Evening'], pollVotes: {}, commentsEnabled: true,
  }));
  await assertSucceeds(aliceDb.doc('socialPosts/friends_only').set({
    authorId: 'alice', audience: 'FRIENDS', postType: 'VIDEO', caption: 'Friends clip', commentsEnabled: true,
  }));
  await assertSucceeds(aliceDb.doc('socialPosts/private_note').set({
    authorId: 'alice', audience: 'PRIVATE', postType: 'TEXT', caption: 'Personal draft',
  }));

  // Bob (friend) can read PUBLIC and FRIENDS posts and vote on poll, but NOT PRIVATE
  await assertSucceeds(bobDb.doc('socialPosts/pub_poll').get());
  await assertSucceeds(bobDb.doc('socialPosts/pub_poll').update({ pollVotes: { bob: 0 } }));
  await assertSucceeds(bobDb.doc('socialPosts/friends_only').get());
  await assertFails(bobDb.doc('socialPosts/private_note').get());

  // Charlie (stranger) can read PUBLIC post, but NOT FRIENDS or PRIVATE
  await assertSucceeds(charlieDb.doc('socialPosts/pub_poll').get());
  await assertFails(charlieDb.doc('socialPosts/friends_only').get());
  await assertFails(charlieDb.doc('socialPosts/private_note').get());
});

test('Stories, private collections, drafts, and group conversations enforce participant isolation', async () => {
  const aliceDb = dbFor(testEnv.authenticatedContext('alice'));
  const bobDb = dbFor(testEnv.authenticatedContext('bob'));
  const eveDb = dbFor(testEnv.authenticatedContext('eve'));

  await assertSucceeds(aliceDb.doc('stories/s1').set({
    authorId: 'alice', audience: 'PUBLIC', caption: 'Sunrise', viewerUids: [], reactions: {},
  }));
  await assertSucceeds(bobDb.doc('stories/s1').update({ viewerUids: ['bob'], reactions: { bob: '🔥' } }));
  await assertFails(bobDb.doc('stories/s1').delete());
  await assertSucceeds(aliceDb.doc('stories/s1').delete());

  // Private collections & drafts strictly self-only
  await assertSucceeds(aliceDb.doc('users/alice/collections/col1').set({ name: 'Design Inspo' }));
  await assertFails(bobDb.doc('users/alice/collections/col1').get());
  await assertSucceeds(aliceDb.doc('users/alice/drafts/d1').set({ caption: 'WIP' }));
  await assertFails(bobDb.doc('users/alice/drafts/d1').get());

  // Group chat with 3 participants
  await assertSucceeds(aliceDb.doc('privateChats/grp1').set({
    participantUids: ['alice', 'bob', 'carol'], isGroup: true, groupName: 'Weekend Crew',
  }));
  await assertSucceeds(bobDb.doc('privateChats/grp1/messages/m1').set({ senderId: 'bob', text: 'Hey team' }));
  await assertSucceeds(bobDb.doc('privateChats/grp1/messages/m1').update({ text: 'Hey team!', edited: true }));
  await assertFails(eveDb.doc('privateChats/grp1').get());
  await assertFails(eveDb.doc('privateChats/grp1/messages/m1').get());
});

test('Messenger privateChats handles empty queries, non-existent deterministic IDs, and strict participant/field guards', async () => {
  const aliceDb = dbFor(testEnv.authenticatedContext('alice'));
  const bobDb = dbFor(testEnv.authenticatedContext('bob'));
  const eveDb = dbFor(testEnv.authenticatedContext('eve'));
  const adminDb = dbFor(testEnv.authenticatedContext('owner_admin', { email: 'ab6413065@gmail.com', email_verified: true }));

  // Empty conversation list query succeeds for authenticated participant, fails if unfiltered
  const emptySnap = await assertSucceeds(
    aliceDb.collection('privateChats').where('participantUids', 'array-contains', 'alice').get()
  );
  if (emptySnap.size !== 0) {
    throw new Error(`Expected 0 chats, got ${emptySnap.size}`);
  }
  await assertFails(aliceDb.collection('privateChats').get());
  await assertFails(eveDb.collection('privateChats').where('participantUids', 'array-contains', 'alice').get());

  // Non-existent deterministic 1-on-1 chat GET succeeds ONLY for its two participants (prevents Null value error)
  const preCreateDoc = await assertSucceeds(aliceDb.doc('privateChats/alice_bob').get());
  if (preCreateDoc.exists) {
    throw new Error('Expected non-existent deterministic chat doc');
  }
  await assertSucceeds(bobDb.doc('privateChats/alice_bob').get());
  await assertFails(eveDb.doc('privateChats/alice_bob').get());
  await assertFails(adminDb.doc('privateChats/alice_bob').get());
  await assertFails(aliceDb.doc('privateChats/nonexistent_random_id').get());

  // Create chat with full app payload matching UserAndSocialRepository.openOrCreatePrivateChat
  await assertSucceeds(aliceDb.doc('privateChats/alice_bob').set({
    participantUids: ['alice', 'bob'],
    participantNames: { alice: 'Alice', bob: 'Bob' },
    isGroup: false,
    groupName: null,
    isRequest: false,
    acceptedByUids: ['alice', 'bob'],
    lastMessageText: 'Private conversation started',
    lastMessageSenderId: 'alice',
    typingUid: null,
    readByUids: ['alice'],
  }));

  // Populated list query returns Alice's chat and 0 for Eve
  const aliceChats = await assertSucceeds(
    aliceDb.collection('privateChats').where('participantUids', 'array-contains', 'alice').get()
  );
  if (aliceChats.size !== 1) {
    throw new Error(`Expected 1 chat for Alice, got ${aliceChats.size}`);
  }
  const eveChats = await assertSucceeds(
    eveDb.collection('privateChats').where('participantUids', 'array-contains', 'eve').get()
  );
  if (eveChats.size !== 0) {
    throw new Error(`Expected 0 chats for Eve, got ${eveChats.size}`);
  }

  // Empty messages subcollection query succeeds for participant, fails for outsider & Super Admin
  const emptyMsgs = await assertSucceeds(
    aliceDb.collection('privateChats/alice_bob/messages').get()
  );
  if (emptyMsgs.size !== 0) {
    throw new Error(`Expected 0 messages, got ${emptyMsgs.size}`);
  }
  await assertFails(eveDb.collection('privateChats/alice_bob/messages').get());
  await assertFails(adminDb.collection('privateChats/alice_bob/messages').get());

  // Allowed metadata updates succeed (sendPrivateMessage + markChatReadAndTyping + acceptMessageRequest)
  await assertSucceeds(bobDb.doc('privateChats/alice_bob').update({
    lastMessageText: 'Hey Alice!',
    lastMessageSenderId: 'bob',
    typingUid: null,
    readByUids: ['bob'],
  }));
  await assertSucceeds(aliceDb.doc('privateChats/alice_bob').update({
    typingUid: 'alice',
    readByUids: ['alice', 'bob'],
  }));
  await assertSucceeds(bobDb.doc('privateChats/alice_bob').update({
    isRequest: false,
    acceptedByUids: ['alice', 'bob'],
  }));

  // Mutating participantUids, isGroup, or arbitrary unapproved fields fails
  await assertFails(aliceDb.doc('privateChats/alice_bob').update({
    participantUids: ['alice', 'bob', 'eve'],
  }));
  await assertFails(aliceDb.doc('privateChats/alice_bob').update({
    isGroup: true,
  }));
  await assertFails(aliceDb.doc('privateChats/alice_bob').update({
    unauthorizedField: 'injected',
  }));
  await assertFails(eveDb.doc('privateChats/alice_bob').update({
    lastMessageText: 'Hijacked',
  }));
  await assertFails(eveDb.doc('privateChats/alice_bob/messages/m_bad').set({
    senderId: 'eve', text: 'Intrusion',
  }));
});

test('Community messaging strictly checks membership and moderator role for announcements', async () => {
  const ownerDb = dbFor(testEnv.authenticatedContext('owner_c'));
  const modDb = dbFor(testEnv.authenticatedContext('mod_c'));
  const memberDb = dbFor(testEnv.authenticatedContext('member_c'));
  const outsiderDb = dbFor(testEnv.authenticatedContext('outsider_c'));

  await assertSucceeds(ownerDb.doc('communities/c_msg').set({
    ownerId: 'owner_c', coAdminId: null, name: 'Engineering Hub', visibility: 'PUBLIC', status: 'ACTIVE', memberCount: 1, postCount: 0,
  }));
  await assertSucceeds(ownerDb.doc('communities/c_msg/members/owner_c').set({
    userId: 'owner_c', role: 'OWNER', displayName: 'Owner',
  }));
  await assertSucceeds(memberDb.doc('communities/c_msg/members/member_c').set({
    userId: 'member_c', role: 'MEMBER', displayName: 'Member',
  }));
  await assertSucceeds(modDb.doc('communities/c_msg/members/mod_c').set({
    userId: 'mod_c', role: 'MEMBER', displayName: 'Mod',
  }));
  await assertSucceeds(ownerDb.doc('communities/c_msg/members/mod_c').update({ role: 'MODERATOR' }));

  // Outsider cannot read or write community messages
  await assertFails(outsiderDb.collection('communities/c_msg/messages').get());
  await assertFails(outsiderDb.doc('communities/c_msg/messages/m0').set({
    communityId: 'c_msg', senderId: 'outsider_c', text: 'Sneak in', messageType: 'TEXT',
  }));

  // Regular member can send TEXT, read messages, but CANNOT send ANNOUNCEMENT or delete others' messages
  await assertSucceeds(memberDb.doc('communities/c_msg/messages/m1').set({
    communityId: 'c_msg', senderId: 'member_c', text: 'Hello everyone', messageType: 'TEXT',
  }));
  await assertSucceeds(memberDb.collection('communities/c_msg/messages').get());
  await assertFails(memberDb.doc('communities/c_msg/messages/m2').set({
    communityId: 'c_msg', senderId: 'member_c', text: 'Fake announcement', messageType: 'ANNOUNCEMENT',
  }));

  // Moderator & Owner CAN send ANNOUNCEMENT and moderate messages
  await assertSucceeds(modDb.doc('communities/c_msg/messages/m3').set({
    communityId: 'c_msg', senderId: 'mod_c', text: 'Release tonight!', messageType: 'ANNOUNCEMENT',
  }));
  await assertSucceeds(modDb.doc('communities/c_msg/messages/m1').delete());
  await assertFails(memberDb.doc('communities/c_msg/messages/m3').delete());
});

test('Legacy user documents missing optional moderation fields can still update profile without self-escalation', async () => {
  const legacyDb = dbFor(testEnv.authenticatedContext('legacy_user', { email: 'legacy@example.com', email_verified: true }));

  // Simulate legacy user doc created without moderationReason or warningCount
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await dbFor(ctx).doc('users/legacy_user').set({
      userId: 'legacy_user',
      email: 'legacy@example.com',
      username: 'legacy',
      displayName: 'Legacy User',
      status: 'ACTIVE',
    });
  });

  // Updating safe profile fields works cleanly
  await assertSucceeds(legacyDb.doc('users/legacy_user').update({
    displayName: 'Legacy User Updated',
    online: true,
  }));

  // Self-escalation is still blocked
  await assertFails(legacyDb.doc('users/legacy_user').update({
    status: 'BANNED',
  }));
  await assertFails(legacyDb.doc('users/legacy_user').update({
    warningCount: 5,
  }));
});

test('Public community Admin-Only Mode, per-member Mute, and Member-Add toggle enforcement', async () => {
  const ownerDb = dbFor(testEnv.authenticatedContext('pub_owner'));
  const coAdminDb = dbFor(testEnv.authenticatedContext('pub_coadmin'));
  const memberDb = dbFor(testEnv.authenticatedContext('pub_member'));
  const newFriendDb = dbFor(testEnv.authenticatedContext('pub_friend'));

  await assertSucceeds(ownerDb.doc('communities/c_gran').set({
    ownerId: 'pub_owner',
    coAdminId: null,
    name: 'Public Creators',
    visibility: 'PUBLIC',
    adminOnlyMode: false,
    allowMembersToAddMembers: true,
    status: 'ACTIVE',
    memberCount: 1,
    postCount: 0,
  }));
  await assertSucceeds(ownerDb.doc('communities/c_gran/members/pub_owner').set({
    userId: 'pub_owner', role: 'OWNER', muted: false, displayName: 'Owner',
  }));
  await assertSucceeds(memberDb.doc('communities/c_gran/members/pub_member').set({
    userId: 'pub_member', role: 'MEMBER', muted: false, displayName: 'Member',
  }));
  await assertSucceeds(coAdminDb.doc('communities/c_gran/members/pub_coadmin').set({
    userId: 'pub_coadmin', role: 'MEMBER', muted: false, displayName: 'CoAdmin',
  }));
  await assertSucceeds(ownerDb.doc('communities/c_gran/members/pub_coadmin').update({ role: 'CO_ADMIN' }));

  // Default Public community: regular member can chat, post, and add a friend
  await assertSucceeds(memberDb.doc('communities/c_gran/messages/m_ok').set({
    communityId: 'c_gran', senderId: 'pub_member', text: 'Hey all', messageType: 'TEXT',
  }));
  await assertSucceeds(memberDb.doc('communities/c_gran/posts/p_ok').set({
    communityId: 'c_gran', authorId: 'pub_member', caption: 'My update', pinned: false,
  }));
  await assertSucceeds(memberDb.doc('communities/c_gran/members/pub_friend').set({
    userId: 'pub_friend', role: 'MEMBER', muted: false, displayName: 'Friend',
  }));
  await assertSucceeds(memberDb.doc('users/pub_friend/memberships/c_gran').set({
    communityId: 'c_gran', communityName: 'Public Creators', role: 'MEMBER', visibility: 'PUBLIC',
  }));

  // Per-member mute: Co-Admin mutes pub_member -> pub_member blocked from chatting & posting, while pub_friend can still chat
  await assertSucceeds(coAdminDb.doc('communities/c_gran/members/pub_member').update({ muted: true }));
  await assertFails(memberDb.doc('communities/c_gran/messages/m_muted').set({
    communityId: 'c_gran', senderId: 'pub_member', text: 'Blocked', messageType: 'TEXT',
  }));
  await assertFails(memberDb.doc('communities/c_gran/posts/p_muted').set({
    communityId: 'c_gran', authorId: 'pub_member', caption: 'Blocked', pinned: false,
  }));
  await assertSucceeds(newFriendDb.doc('communities/c_gran/messages/m_friend_ok').set({
    communityId: 'c_gran', senderId: 'pub_friend', text: 'Still allowed', messageType: 'TEXT',
  }));

  // Global Admin-Only Mode: Owner turns on adminOnlyMode -> regular unmuted member blocked, Co-Admin still allowed
  await assertSucceeds(ownerDb.doc('communities/c_gran').update({ adminOnlyMode: true, allowMembersToAddMembers: false }));
  await assertFails(newFriendDb.doc('communities/c_gran/messages/m_admin_only').set({
    communityId: 'c_gran', senderId: 'pub_friend', text: 'Blocked by admin-only', messageType: 'TEXT',
  }));
  await assertFails(newFriendDb.doc('communities/c_gran/members/pub_stranger').set({
    userId: 'pub_stranger', role: 'MEMBER', muted: false, displayName: 'Stranger',
  }));
  await assertSucceeds(coAdminDb.doc('communities/c_gran/messages/m_coadmin_ok').set({
    communityId: 'c_gran', senderId: 'pub_coadmin', text: 'Admin update', messageType: 'TEXT',
  }));
});

test('Private community ownership transfer promotes target to OWNER and demotes previous owner to CO_ADMIN', async () => {
  const ownerDb = dbFor(testEnv.authenticatedContext('tr_owner'));
  const coAdminDb = dbFor(testEnv.authenticatedContext('tr_coadmin'));
  const outsiderDb = dbFor(testEnv.authenticatedContext('tr_outsider'));

  await assertSucceeds(ownerDb.doc('communities/c_priv').set({
    ownerId: 'tr_owner',
    ownerName: 'Original Owner',
    coAdminId: null,
    name: 'Founders Vault',
    visibility: 'PRIVATE',
    status: 'ACTIVE',
    memberCount: 2,
    postCount: 0,
  }));
  await assertSucceeds(ownerDb.doc('communities/c_priv/members/tr_owner').set({
    userId: 'tr_owner', role: 'OWNER', muted: false, displayName: 'Original Owner',
  }));
  await assertSucceeds(ownerDb.doc('communities/c_priv/members/tr_coadmin').set({
    userId: 'tr_coadmin', role: 'MEMBER', muted: false, displayName: 'Next Owner',
  }));
  await assertSucceeds(ownerDb.doc('communities/c_priv/secrets/access').set({
    inviteCode: 'SECRET123', passcode: '999999',
  }));

  // Non-owner cannot transfer ownership
  await assertFails(coAdminDb.doc('communities/c_priv').update({
    ownerId: 'tr_coadmin', ownerName: 'Next Owner', coAdminId: 'tr_owner',
  }));

  // Owner cannot transfer ownership to a non-member
  await assertFails(ownerDb.doc('communities/c_priv').update({
    ownerId: 'tr_outsider', ownerName: 'Outsider', coAdminId: 'tr_owner',
  }));

  // Atomic ownership transfer batch by current OWNER succeeds
  const batch = ownerDb.batch();
  batch.update(ownerDb.doc('communities/c_priv'), {
    ownerId: 'tr_coadmin',
    ownerName: 'Next Owner',
    coAdminId: 'tr_owner',
  });
  batch.update(ownerDb.doc('communities/c_priv/members/tr_coadmin'), { role: 'OWNER', muted: false });
  batch.update(ownerDb.doc('communities/c_priv/members/tr_owner'), { role: 'CO_ADMIN' });
  await assertSucceeds(batch.commit());

  // After transfer: new OWNER can read secrets vault; previous owner (now CO_ADMIN) cannot read secrets vault or delete community
  await assertSucceeds(coAdminDb.doc('communities/c_priv/secrets/access').get());
  await assertFails(ownerDb.doc('communities/c_priv/secrets/access').get());
  await assertFails(ownerDb.doc('communities/c_priv').delete());
  await assertFails(outsiderDb.doc('communities/c_priv').get());
});

test('Private chat allows FILE cloud attachments for participants only', async () => {
  const aliceDb = dbFor(testEnv.authenticatedContext('file_alice'));
  const bobDb = dbFor(testEnv.authenticatedContext('file_bob'));

  await assertSucceeds(aliceDb.doc('privateChats/file_alice_file_bob').set({
    participantUids: ['file_alice', 'file_bob'],
    isGroup: false,
    lastMessageText: '',
  }));
  await assertSucceeds(bobDb.doc('privateChats/file_alice_file_bob/messages/m_file1').set({
    chatId: 'file_alice_file_bob',
    senderId: 'file_bob',
    text: 'Shared PDF',
    fileUrl: 'https://firebasestorage.googleapis.com/v0/b/bucket/o/spec.pdf?alt=media',
    fileName: 'spec.pdf',
    fileSizeKb: 420,
    messageType: 'FILE',
  }));
});




