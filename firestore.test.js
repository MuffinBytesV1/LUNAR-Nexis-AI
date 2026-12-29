const test = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'symbiote-shift-rules-test';

function validSavePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    coins: 500,
    currentLevel: 2,
    highestUnlockedLevel: 2,
    completedLevelsCount: 1,
    totalGuardsAbsorbed: 3,
    unlockedSymbiotes: ['obsidian'],
    equippedSymbioteId: 'obsidian',
    soundEnabled: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test('Symbiote Shift game_saves rules', async (t) => {
  const env = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085,
    },
  });
  t.after(async () => {
    await env.cleanup();
  });

  await t.test('denies unauthenticated read and write', async () => {
    const anonDb = env.unauthenticatedContext().firestore();
    await assertFails(anonDb.doc('game_saves/userA').get());
    await assertFails(anonDb.doc('game_saves/userA').set(validSavePayload('userA')));
  });

  await t.test('allows owner create, read, and update with valid data', async () => {
    const aliceDb = env.authenticatedContext('alice').firestore();
    const docRef = aliceDb.doc('game_saves/alice');
    const createdAt = new Date(Date.now() - 2000);
    await assertSucceeds(docRef.set(validSavePayload('alice', { createdAt, updatedAt: createdAt })));
    await assertSucceeds(docRef.get());
    await assertSucceeds(
      docRef.update({
        coins: 2000,
        unlockedSymbiotes: ['obsidian', 'crimson'],
        equippedSymbioteId: 'crimson',
        updatedAt: new Date(Date.now() - 500),
      }),
    );
  });

  await t.test('denies cross-user reads, writes, and list queries', async () => {
    const bobDb = env.authenticatedContext('bob').firestore();
    await assertFails(bobDb.doc('game_saves/alice').get());
    await assertFails(bobDb.doc('game_saves/alice').set(validSavePayload('alice')));
    await assertFails(bobDb.collection('game_saves').get());
  });

  await t.test('enforces level 1..3000, valid symbiotes, and starter ownership', async () => {
    const charlieDb = env.authenticatedContext('charlie').firestore();
    await assertFails(charlieDb.doc('game_saves/charlie').set(validSavePayload('charlie', { currentLevel: 3001 })));
    await assertFails(charlieDb.doc('game_saves/charlie').set(validSavePayload('charlie', { highestUnlockedLevel: 3001 })));
    await assertFails(charlieDb.doc('game_saves/charlie').set(validSavePayload('charlie', { unlockedSymbiotes: ['crimson'] })));
    await assertFails(charlieDb.doc('game_saves/charlie').set(validSavePayload('charlie', { equippedSymbioteId: 'crimson' })));
    await assertFails(charlieDb.doc('game_saves/charlie').set(validSavePayload('charlie', { coins: -10 })));
  });
});
