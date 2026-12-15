import test from 'node:test';
import assert from 'node:assert/strict';
import { validateLogin, validateReportInput } from './validation';

test('report form: item and problem are required, the note is optional', () => {
  assert.deepEqual(validateReportInput({ inventoryItemId: 'inv_001', issueType: 'BROKEN' }), []);
  assert.deepEqual(validateReportInput({ inventoryItemId: 'inv_001', issueType: 'BROKEN', comment: '' }), []);
  const missing = validateReportInput({});
  assert.deepEqual(missing.map((e) => e.field).sort(), ['inventoryItemId', 'issueType']);
});

test('report form: a note must be 3 to 200 characters when present', () => {
  assert.equal(validateReportInput({ inventoryItemId: 'a', issueType: 'BROKEN', comment: 'hi' }).length, 1);
  assert.equal(validateReportInput({ inventoryItemId: 'a', issueType: 'BROKEN', comment: 'ok!' }).length, 0);
  assert.equal(validateReportInput({ inventoryItemId: 'a', issueType: 'BROKEN', comment: 'x'.repeat(201) }).length, 1);
});

test('login form', () => {
  assert.deepEqual(validateLogin('student.a@campus.edu', 'pw'), []);
  assert.deepEqual(validateLogin('not-an-email', '').map((e) => e.field), ['email', 'password']);
});
