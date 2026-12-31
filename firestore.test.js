const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');
const { test, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');

const DB_ID = 'ai-studio-android-reformed-30e180b5-9c85-4f13-ab48-e98699ca446c';
const PROJECT_ID = process.env.GCP_PROJECT || 'demo-no-project';
const ADMIN_EMAIL = 'godswordgodstruth@gmail.com';

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085'
).split(':');
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync('firestore.rules', 'utf8'),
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

function getDb(authContext) {
  return authContext.firestore({ databaseId: DB_ID });
}

test('unauthenticated users are denied everywhere', async () => {
  const unauth = getDb(testEnv.unauthenticatedContext());
  await assertFails(unauth.collection('articles').where('status', '==', 'published').get());
  await assertFails(unauth.collection('directory').where('visibility', '==', 'members').get());
  await assertFails(unauth.doc('users/alice').get());
  await assertFails(unauth.doc('articles/art1').set({ title: 'Nope' }));
});

test('private user profiles are strictly owner-only', async () => {
  const alice = getDb(
    testEnv.authenticatedContext('alice', { email: 'alice@example.com', email_verified: true })
  );
  const bob = getDb(
    testEnv.authenticatedContext('bob', { email: 'bob@example.com', email_verified: true })
  );
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.doc('users/alice').set({
      userId: 'alice',
      displayName: 'Alice',
      email: 'alice@example.com',
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(alice.doc('users/alice').get());
  await assertFails(bob.doc('users/alice').get());
  await assertFails(bob.doc('users/alice').update({ displayName: 'Hacked' }));

  // Extra 'id' field rejected
  await assertFails(
    bob.doc('users/bob').set({
      id: 'bob',
      userId: 'bob',
      displayName: 'Bob',
      email: 'bob@example.com',
      createdAt: now,
      updatedAt: now,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bob.doc('users/bob').set({
      userId: 'bob',
      displayName: 'Bob',
      email: 'bob@example.com',
      createdAt: new Date(Date.now() + 600000),
      updatedAt: now,
    })
  );
});

test('member directory allows opt-in listing and blocks cross-user edits', async () => {
  const alice = getDb(testEnv.authenticatedContext('alice'));
  const bob = getDb(testEnv.authenticatedContext('bob'));
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.doc('directory/alice').set({
      userId: 'alice',
      displayName: 'Alice Carter',
      role: 'Member',
      location: 'Tennessee',
      bio: 'Happy to connect with fellow members.',
      contactNote: 'Reach me through the community page.',
      visibility: 'members',
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bob.doc('directory/bob').set({
      userId: 'bob',
      displayName: 'Bob Private',
      visibility: 'hidden',
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bob.collection('directory').where('visibility', '==', 'members').get());
  await assertFails(bob.collection('directory').get());
  await assertSucceeds(bob.doc('directory/bob').get());
  await assertFails(alice.doc('directory/bob').get());
  await assertFails(bob.doc('directory/alice').update({ displayName: 'Wrong' }));
  await assertFails(bob.doc('directory/alice').delete());

  await assertSucceeds(
    alice.doc('directory/alice').update({
      role: 'Service Lead',
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    alice.doc('directory/alice').update({
      userId: 'bob',
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test('articles allow member publishing, reading, author edits, and safe reporting', async () => {
  const alice = getDb(testEnv.authenticatedContext('alice'));
  const bob = getDb(testEnv.authenticatedContext('bob'));
  const spoofedAdmin = getDb(
    testEnv.authenticatedContext('spoof', { email: ADMIN_EMAIL, email_verified: false })
  );
  const realAdmin = getDb(
    testEnv.authenticatedContext('admin', { email: ADMIN_EMAIL, email_verified: true })
  );
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.doc('articles/art1').set({
      authorId: 'alice',
      authorName: 'Alice Carter',
      title: 'Serving Our Neighbors This Weekend',
      category: 'Service',
      body: 'We are gathering together to help repair a neighbor porch and share a warm meal.',
      status: 'published',
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bob.collection('articles').get());
  await assertSucceeds(bob.collection('articles').where('status', '==', 'published').get());
  await assertSucceeds(bob.doc('articles/art1').get());

  await assertFails(bob.doc('articles/art1').update({ title: 'Tampered Title' }));
  await assertFails(bob.doc('articles/art1').delete());

  await assertSucceeds(
    alice.doc('articles/art1').update({
      title: 'Updated Weekend Service Note',
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    bob.doc('articles/art_bad').set({
      authorId: 'bob',
      authorName: 'Bob',
      title: 'Hi',
      category: 'InvalidCat',
      body: 'Short',
      status: 'published',
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bob.doc('article_reports/rep1').set({
      reporterId: 'bob',
      articleId: 'art1',
      reason: 'Testing moderation report submission.',
      createdAt: now,
    })
  );
  await assertFails(bob.collection('article_reports').get());

  await assertFails(
    bob.doc('article_reports/rep_missing').set({
      reporterId: 'bob',
      articleId: 'does_not_exist',
      reason: 'Missing article should fail.',
      createdAt: now,
    })
  );

  await assertFails(spoofedAdmin.collection('article_reports').get());
  await assertFails(spoofedAdmin.doc('articles/art1').delete());

  await assertSucceeds(realAdmin.collection('article_reports').get());
  await assertSucceeds(realAdmin.doc('articles/art1').delete());
});
