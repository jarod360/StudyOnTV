import { readFileSync } from 'node:fs';
import assert from 'node:assert/strict';
const engine = readFileSync('app/native/app/src/main/java/com/studyontv/tv/LearningEngine.kt', 'utf8');
const store = readFileSync('app/native/app/src/main/java/com/studyontv/tv/LocalStore.kt', 'utf8');
let tests = 0;
const test = (name, f) => { f(); console.log(`ok ${++tests} - ${name}`); };
const next = engine.slice(engine.indexOf('private fun nextQuestion('), engine.indexOf('private fun publicRound('));
const query = store.slice(store.indexOf('internal fun pickRoundQuestion('), store.indexOf('fun countQuestions('));
test('persisted round coverage enters production picker', () => {
  assert.match(next, /round\.optJSONArray\("presentedIds"\)/);
  assert.match(next, /store\.pickRoundQuestion/);
  assert.match(next, /put\("presentedIds", JSONArray\(picked.second.toList\(\)\)\)/);
});
test('coverage is not sent to student browser', () => assert.match(engine, /copy\.remove\("presentedIds"\)/));
test('same question materializer used by bank and picker', () => {
  assert.match(store, /out\.put\(questionFromCursor\(c\)\)/);
  assert.match(query, /questionFromCursor\(c\)/);
});
test('existing random or spaced-priority ordering is shared', () => {
  assert.match(store, /val source = questionSource\(spaced\)/);
  assert.match(store, /val order = questionOrder\(spaced\)/);
  assert.match(query, /ORDER BY \$\{questionOrder\(spaced\)\}/);
});
test('ID coverage is uncapped, selection is parameter-bound and transactional', () => {
  assert.match(query, /SELECT questions.id FROM/);
  assert.doesNotMatch(query, /LIMIT 5000|NOT IN|joinToString/);
  assert.match(query, /id=\? LIMIT 1", arrayOf\(pick.id\)/);
  assert.match(query, /db\.beginTransaction\(\)/);
  assert.match(query, /finally \{ db.endTransaction\(\) \}/);
});
test('picker never lowers target or edits answer/pass/reward accounting', () => {
  assert.doesNotMatch(next, /put\("(?:target|answered|correct|streak|earnedMs|credit_ms)"/);
  assert.match(next, /"nonce", UUID.randomUUID\(\).toString\(\)/);
  assert.match(next, /题库为空，请由家长添加题目/);
});
console.log(`Passed ${tests} round-picker source integration checks (not device execution)`);
