// Firestore security-rules tests. Run from this directory: npm ci && npm test
// (starts the Firestore emulator; needs Java 21+). Also runs in CI.
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { doc, setDoc, getDoc, deleteDoc, serverTimestamp } from 'firebase/firestore';
import { readFileSync } from 'fs';

const { emulators } = JSON.parse(readFileSync(new URL('./firebase.test.json', import.meta.url), 'utf8'));
const env = await initializeTestEnvironment({
  projectId: 'demo-gmtask',
  firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), 'utf8'), host: '127.0.0.1', port: emulators.firestore.port },
});
const alice = env.authenticatedContext('alice').firestore();
const bob = env.authenticatedContext('bob').firestore();
const anon = env.unauthenticatedContext().firestore();

// Exactly what SyncMapper.taskToRemote / noteToRemote / tombstoneToRemote write (+ serverUpdatedAt).
const task = (id, extra = {}) => ({
  syncId: id, schemaVersion: 1, title: 'خرید', description: '', category: 'شخصی', categoryColor: null,
  priority: 'HIGH', dueDateJalali: '1403/07/01', dueTime: null, isCompleted: false, completedTimestamp: null,
  hasAlarm: true, recurrence: 'NONE', recurrenceInterval: 1, recurrenceDaysOfWeek: null,
  recurrenceEndDateJalali: null, recurrenceCount: null, recurrenceCurrentIndex: 1, parentSyncId: null,
  createdAt: 1000, updatedAt: 2000, deleted: false, tags: '', serverUpdatedAt: serverTimestamp(), ...extra,
});
const note = (id, extra = {}) => ({
  syncId: id, schemaVersion: 1, title: '', dateJalali: '1403/07/01', content: 'متن', tags: '',
  tagColorHex: '#3B82F6', isPinned: false, updatedAt: 2000, deleted: false, serverUpdatedAt: serverTimestamp(), ...extra,
});
const tomb = (id) => ({ syncId: id, schemaVersion: 1, updatedAt: 3000, deleted: true, serverUpdatedAt: serverTimestamp() });

let failures = 0;
async function check(name, p) {
  try { await p; console.log('ok   ', name); } catch (e) { failures++; console.log('FAIL ', name, '-', e.message); }
}

await check('owner writes a real task', assertSucceeds(setDoc(doc(alice, 'users/alice/tasks/t1'), task('t1'))));
await check('owner merges a tombstone onto it', assertSucceeds(setDoc(doc(alice, 'users/alice/tasks/t1'), tomb('t1'), { merge: true })));
await check('owner writes a fresh tombstone', assertSucceeds(setDoc(doc(alice, 'users/alice/tasks/t2'), tomb('t2'))));
await check('owner writes a recurring child', assertSucceeds(setDoc(doc(alice, 'users/alice/tasks/t3'),
  task('t3', { recurrence: 'WEEKLY', recurrenceDaysOfWeek: '0,2', recurrenceCount: 5, parentSyncId: 't1', dueTime: '09:30', completedTimestamp: 5 }))));
await check('owner writes a tagged task', assertSucceeds(setDoc(doc(alice, 'users/alice/tasks/t9'), task('t9', { tags: 'پروژه, فوری' }))));
await check('task written before tags existed still accepted', assertSucceeds(setDoc(doc(alice, 'users/alice/tasks/t10'), (({ tags, ...rest }) => rest)(task('t10')))));
await check('non-string tags rejected', assertFails(setDoc(doc(alice, 'users/alice/tasks/t11'), task('t11', { tags: 5 }))));
await check('owner writes a note', assertSucceeds(setDoc(doc(alice, 'users/alice/notes/n1'), note('n1'))));
await check('owner writes a pinned note', assertSucceeds(setDoc(doc(alice, 'users/alice/notes/n3'), note('n3', { isPinned: true }))));
await check('non-boolean isPinned rejected', assertFails(setDoc(doc(alice, 'users/alice/notes/n4'), note('n4', { isPinned: 'yes' }))));
// Long notes: about 300 KB of Persian text (≈ 165,000 characters) syncs; Firestore's own 1 MiB
// document limit is the only ceiling.
const longText = 'یادداشت بلند با متن فارسی و English 123. '.repeat(4000);
await check('owner writes a very long note', assertSucceeds(setDoc(doc(alice, 'users/alice/notes/n5'), note('n5', { content: longText }))));
await check('long task description accepted', assertSucceeds(setDoc(doc(alice, 'users/alice/tasks/t12'), task('t12', { description: longText }))));
// Firestore itself refuses it (INVALID_ARGUMENT), before the rules run.
const rejected = (p) => p.then(() => { throw new Error('write was accepted'); }, () => undefined);
await check('note over the 1 MiB document limit rejected', rejected(setDoc(doc(alice, 'users/alice/notes/n6'), note('n6', { content: 'x'.repeat(1100 * 1024) }))));
await check('owner reads own task', assertSucceeds(getDoc(doc(alice, 'users/alice/tasks/t1'))));

await check('other user cannot read', assertFails(getDoc(doc(bob, 'users/alice/tasks/t1'))));
await check('other user cannot write', assertFails(setDoc(doc(bob, 'users/alice/tasks/x'), task('x'))));
await check('signed-out cannot read', assertFails(getDoc(doc(anon, 'users/alice/tasks/t1'))));
await check('unknown field rejected', assertFails(setDoc(doc(alice, 'users/alice/tasks/t4'), task('t4', { evil: 'x' }))));
await check('wrong type rejected', assertFails(setDoc(doc(alice, 'users/alice/tasks/t5'), task('t5', { isCompleted: 'yes' }))));
await check('live task without title rejected', assertFails(setDoc(doc(alice, 'users/alice/tasks/t6'), task('t6', { title: null }))));
await check('syncId must match doc id', assertFails(setDoc(doc(alice, 'users/alice/tasks/t7'), task('other'))));
await check('client-chosen serverUpdatedAt rejected', assertFails(setDoc(doc(alice, 'users/alice/tasks/t8'), task('t8', { serverUpdatedAt: new Date(0) }))));
await check('hard delete rejected', assertFails(deleteDoc(doc(alice, 'users/alice/tasks/t1'))));
await check('root document write rejected', assertFails(setDoc(doc(alice, 'users/alice'), { anything: 1 })));
await check('note unknown field rejected', assertFails(setDoc(doc(alice, 'users/alice/notes/n2'), note('n2', { priority: 'HIGH' }))));
await check('legacy collections closed', assertFails(setDoc(doc(alice, 'sync_spaces/abc'), { a: 1 })));

await env.cleanup();
console.log(failures === 0 ? 'ALL RULES TESTS PASSED' : `${failures} RULES TESTS FAILED`);
process.exit(failures === 0 ? 0 : 1);
