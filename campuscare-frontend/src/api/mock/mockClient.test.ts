import test from 'node:test';
import assert from 'node:assert/strict';
import { MockApiClient } from './mockClient';
import { ApiError } from '../types';
import { DEMO_PASSWORD } from './seed';

const NOW = Date.parse('2026-12-02T12:00:00Z');

async function clientAs(email: string): Promise<MockApiClient> {
  const api = new MockApiClient({ now: () => NOW });
  const { token } = await api.login(email, DEMO_PASSWORD);
  api.setToken(token);
  return api;
}

async function rejects(promise: Promise<unknown>, status: number, code?: string): Promise<ApiError> {
  try {
    await promise;
  } catch (e) {
    assert.ok(e instanceof ApiError, 'expected an ApiError');
    assert.equal(e.status, status);
    if (code) assert.equal(e.code, code);
    return e;
  }
  assert.fail(`expected the call to fail with ${status}`);
}

/** The id of an item, found by where it is (the numbers of the ids are not part of the contract). */
async function itemId(api: MockApiClient, building: string, space: string, name: string): Promise<string> {
  const found = (await api.listInventory({ building })).find((i) => i.space === space && i.name === name);
  assert.ok(found, `no ${name} in ${building}, ${space}`);
  return found!.id;
}

/** CCTV is safety-critical, so the priority must be HIGH. Building A belongs to staff-1. */
async function cctvReport(api: MockApiClient) {
  return { inventoryItemId: await itemId(api, 'Building A', 'Level 2', 'CCTV'), issueType: 'BROKEN' as const, comment: 'Camera feed is offline' };
}

test('login accepts demo accounts and rejects a wrong password', async () => {
  const api = new MockApiClient();
  const ok = await api.login('Student.A@campus.edu', DEMO_PASSWORD);
  assert.equal(ok.user.role, 'student');
  await rejects(api.login('student.a@campus.edu', 'nope'), 401, 'INVALID_CREDENTIALS');
});

test('requests without a valid token get 401', async () => {
  const api = new MockApiClient();
  await rejects(api.listReports(), 401, 'UNAUTHORIZED');
  api.setToken('made-up');
  await rejects(api.getMe(), 401);
});

test('each role only sees its own reports', async () => {
  const student = await clientAs('student.a@campus.edu');
  const own = await student.listReports({ perPage: 100 });
  assert.ok(own.items.length > 0 && own.items.every((r) => r.ownerId === 'user-a'));

  const staff = await clientAs('staff.1@campus.edu');
  const assigned = await staff.listReports({ perPage: 100 });
  assert.ok(assigned.items.length > 0 && assigned.items.every((r) => r.assignedTo === 'staff-1'));

  const admin = await clientAs('admin@campus.edu');
  const all = await admin.listReports({ perPage: 100 });
  assert.equal(all.meta.total, 7);
});

test("a student cannot read someone else's report (404, same as missing)", async () => {
  const a = await clientAs('student.a@campus.edu');
  await rejects(a.getReport('rep_103'), 404, 'NOT_FOUND');
  await rejects(a.getReport('rep_999'), 404, 'NOT_FOUND');
  assert.equal((await a.getReport('rep_101')).id, 'rep_101');
});

test('filters, sorting and paging', async () => {
  const admin = await clientAs('admin@campus.edu');
  const high = await admin.listReports({ priority: 'HIGH', perPage: 100 });
  assert.deepEqual(high.items.map((r) => r.id).sort(), ['rep_103', 'rep_106']);
  const byPriority = await admin.listReports({ sort: '-priority', perPage: 100 });
  assert.equal(byPriority.items[0]!.priority, 'HIGH');
  const page2 = await admin.listReports({ perPage: 3, page: 2 });
  assert.equal(page2.items.length, 3);
  assert.equal(page2.meta.total, 7);
});

test('creating a report: triage, routing and visibility for the assigned staff member', async () => {
  const api = new MockApiClient({ now: () => NOW });
  const student = await api.login('student.a@campus.edu', DEMO_PASSWORD);
  api.setToken(student.token);
  const created = await api.createReport(await cctvReport(api));
  assert.equal(created.status, 'PENDING');
  assert.equal(created.priority, 'HIGH'); // safety-critical item
  assert.equal(created.aiTriaged, true);
  assert.equal(created.assignedTo, 'staff-1'); // Building A
  assert.equal(created.ownerId, 'user-a');
  assert.equal(created.inspectedAt, null);

  const staff = await api.login('staff.1@campus.edu', DEMO_PASSWORD);
  api.setToken(staff.token);
  assert.equal((await api.getReport(created.id)).id, created.id);
});

test('new reports notify the assigned staff member', async () => {
  const api = new MockApiClient({ now: () => NOW });
  const student = await api.login('student.a@campus.edu', DEMO_PASSWORD);
  api.setToken(student.token);
  const created = await api.createReport(await cctvReport(api));
  const staff = await api.login('staff.1@campus.edu', DEMO_PASSWORD);
  api.setToken(staff.token);
  const list = await api.listNotifications();
  const news = list.find((n) => n.reportId === created.id);
  assert.ok(news, 'staff got a notification');
  assert.equal(news!.type, 'NEW_REPORT');
  assert.equal(news!.read, false);
  await api.markNotificationRead(news!.id);
  assert.equal((await api.listNotifications()).find((n) => n.id === news!.id)!.read, true);
});

test('validation errors list every wrong field', async () => {
  const a = await clientAs('student.a@campus.edu');
  const err = await rejects(a.createReport({ inventoryItemId: 'inv_999999', issueType: 'EXPLODED' as never, comment: 'x' }), 400, 'VALIDATION_ERROR');
  const fields = err.details.map((d) => d.field).sort();
  assert.deepEqual(fields, ['comment', 'inventoryItemId', 'issueType']);
});

test('the comment is optional', async () => {
  const a = await clientAs('student.a@campus.edu');
  const created = await a.createReport({ inventoryItemId: await itemId(a, 'Building B', 'Level 1', 'Chair'), issueType: 'MISSING' });
  assert.equal(created.comment, null);
});

test('an identical open report is a duplicate (409)', async () => {
  const a = await clientAs('student.a@campus.edu');
  const cctv = await cctvReport(a);
  await a.createReport(cctv);
  await rejects(a.createReport(cctv), 409, 'CONFLICT');
});

test('staff cannot create reports (403)', async () => {
  const staff = await clientAs('staff.1@campus.edu');
  await rejects(staff.createReport(await cctvReport(staff)), 403, 'FORBIDDEN');
});

test('AI outage: the report is still accepted with default MEDIUM priority (FR-11)', async () => {
  const a = await clientAs('student.a@campus.edu');
  a.setAiAvailable(false);
  const created = await a.createReport(await cctvReport(a));
  assert.equal(created.priority, 'MEDIUM');
  assert.equal(created.aiTriaged, false);
  assert.equal(created.assignedTo, 'staff-1');
});

test('owners can edit while pending, not after (409); admin can always edit', async () => {
  const a = await clientAs('student.a@campus.edu');
  const chairA2 = await itemId(a, 'Building A', 'Level 2', 'Chair');
  const smartboard = await itemId(a, 'Building B', 'B101 - Classroom', 'Smartboard');
  const cctvA1 = await itemId(a, 'Building A', 'Level 1', 'CCTV');
  const edited = await a.updateReport('rep_101', { inventoryItemId: chairA2, issueType: 'MISSING', comment: 'Chair was taken away' });
  assert.equal(edited.issueType, 'MISSING');
  assert.equal(edited.comment, 'Chair was taken away');
  await rejects(a.updateReport('rep_102', { inventoryItemId: smartboard, issueType: 'BROKEN' }), 409, 'CONFLICT');
  await rejects(a.updateReport('rep_103', { inventoryItemId: cctvA1, issueType: 'BROKEN' }), 404);

  const admin = await clientAs('admin@campus.edu');
  assert.equal((await admin.updateReport('rep_102', { inventoryItemId: cctvA1, issueType: 'MISSING' })).issueType, 'MISSING');
});

test('changing the item re-routes and re-triages the report', async () => {
  const a = await clientAs('student.a@campus.edu');
  const cctvC = await itemId(a, 'Building C', 'Level 1', 'CCTV');
  const moved = await a.updateReport('rep_101', { inventoryItemId: cctvC, issueType: 'BROKEN' }); // CCTV, Building C
  assert.equal(moved.assignedTo, 'staff-1');
  assert.equal(moved.priority, 'HIGH');
});

test('deleting: owner while pending, 404 for others, 403 for staff, 404 afterwards', async () => {
  const b = await clientAs('student.b@campus.edu');
  await rejects(b.deleteReport('rep_101'), 404);
  await b.deleteReport('rep_105');
  await rejects(b.getReport('rep_105'), 404);
  await rejects(b.deleteReport('rep_105'), 404);
  await rejects(b.deleteReport('rep_106'), 409); // in progress
  const staff = await clientAs('staff.1@campus.edu');
  await rejects(staff.deleteReport('rep_101'), 403);
});

test('status workflow records inspection and resolution times', async () => {
  const api = new MockApiClient({ now: () => NOW });
  const staff = await api.login('staff.1@campus.edu', DEMO_PASSWORD);
  api.setToken(staff.token);
  await rejects(api.updateStatus('rep_101', 'RESOLVED'), 409); // cannot skip a step
  const started = await api.updateStatus('rep_101', 'IN_PROGRESS');
  assert.equal(started.status, 'IN_PROGRESS');
  assert.equal(started.minutesToInspect, 300); // reported 5 hours before NOW
  const done = await api.updateStatus('rep_101', 'RESOLVED');
  assert.equal(done.minutesToResolve, 300);
  await rejects(api.updateStatus('rep_101', 'PENDING'), 409);
});

test('only staff and admins can change status; staff only for their own reports', async () => {
  const student = await clientAs('student.a@campus.edu');
  await rejects(student.updateStatus('rep_101', 'IN_PROGRESS'), 403, 'FORBIDDEN');
  const other = await clientAs('staff.2@campus.edu');
  await rejects(other.updateStatus('rep_101', 'IN_PROGRESS'), 404); // belongs to staff-1
});

test('status changes notify the reporter', async () => {
  const api = new MockApiClient({ now: () => NOW });
  const staff = await api.login('staff.1@campus.edu', DEMO_PASSWORD);
  api.setToken(staff.token);
  await api.updateStatus('rep_101', 'IN_PROGRESS');
  const student = await api.login('student.a@campus.edu', DEMO_PASSWORD);
  api.setToken(student.token);
  const list = await api.listNotifications();
  assert.ok(list.some((n) => n.reportId === 'rep_101' && n.type === 'STATUS_CHANGED' && !n.read));
});

test('metrics are admin-only and consistent', async () => {
  const student = await clientAs('student.a@campus.edu');
  await rejects(student.getMetrics(), 403);
  const admin = await clientAs('admin@campus.edu');
  const m = await admin.getMetrics();
  assert.equal(m.totalReports, 7);
  assert.equal(m.byStatus.PENDING + m.byStatus.IN_PROGRESS + m.byStatus.RESOLVED, m.totalReports);
  assert.equal(m.openReportsByBuilding.reduce((s, b) => s + b.open, 0), m.byStatus.PENDING + m.byStatus.IN_PROGRESS);
  assert.ok((m.averageMinutesToInspect ?? 0) > 0);
  assert.ok((m.averageMinutesToResolve ?? 0) > (m.averageMinutesToInspect ?? 0));
});

test('weekly summaries: AI text, and a plain template when the AI is down (FR-10, FR-11)', async () => {
  const admin = await clientAs('admin@campus.edu');
  assert.ok((await admin.listSummaries()).length >= 1);
  const ai = await admin.generateSummary();
  assert.equal(ai.source, 'AI');
  assert.ok(ai.highlights.length >= 3);
  admin.setAiAvailable(false);
  const fallback = await admin.generateSummary();
  assert.equal(fallback.source, 'FALLBACK');
  assert.equal(admin.isAiAvailable(), false);
  assert.equal((await admin.getSystemStatus()).aiTriage, 'DOWN');
  const student = await clientAs('student.a@campus.edu');
  await rejects(student.listSummaries(), 403);
});

test('resetDemoData restores the original reports', async () => {
  const a = await clientAs('student.a@campus.edu');
  await a.createReport(await cctvReport(a));
  a.resetDemoData();
  const { token } = await a.login('student.a@campus.edu', DEMO_PASSWORD);
  a.setToken(token);
  assert.equal((await a.listReports({ perPage: 100 })).meta.total, 3);
});

// ---------------------------------------------------------------- the campus (buildings, floors, places, items)

test('the campus has six buildings with their assigned levels', async () => {
  const api = await clientAs('student.a@campus.edu');
  const buildings = await api.listBuildings();
  assert.deepEqual(buildings.map((b) => b.name), ['Building A', 'Building B', 'Building C', 'Building D', 'Building E', 'Building L']);
  assert.deepEqual(buildings.find((b) => b.name === 'Building A')!.floors, [1, 2, 3, 4]);
  assert.deepEqual(buildings.find((b) => b.name === 'Building B')!.floors, [0, 1, 2, 3]);
  assert.deepEqual(buildings.find((b) => b.name === 'Building C')!.floors, [1, 2]);
  assert.deepEqual(buildings.find((b) => b.name === 'Building D')!.floors, [0, 1, 2, 3, 4]);
  assert.deepEqual(buildings.find((b) => b.name === 'Building E')!.floors, [0, 1, 2, 3, 4]);
  assert.deepEqual(buildings.find((b) => b.name === 'Building L')!.floors, [0, 1, 2, 3]);
  assert.equal(buildings.find((b) => b.name === 'Building C')!.description, 'Canteen');
  assert.equal(buildings.find((b) => b.name === 'Building L')!.description, 'Library');
  assert.equal(buildings.find((b) => b.name === 'Building A')!.description, null);
});

test('rooms are tailored by type, Window is Window/Glass, and fixed items cannot be reported missing', async () => {
  const api = await clientAs('student.a@campus.edu');
  const buildings = await api.listBuildings();
  const bA = buildings.find((b) => b.name === 'Building A')!;
  const printRoom = bA.spaces.find((s) => s.name === 'A203 - Print & Copy Room')!;
  const printItems = (await api.listInventory({ spaceId: printRoom.id })).map((i) => i.name);
  assert.ok(printItems.includes('Printer'));
  assert.ok(!printItems.includes('Whiteboard'));
  assert.ok(!printItems.includes('Smartboard'));
  assert.ok(!printItems.includes('Sofa'));

  const all = await api.listInventory();
  assert.equal(all.length, 3118);
  assert.ok(all.some((i) => i.name === 'Window/Glass'));
  assert.ok(!all.some((i) => i.name === 'Window'));

  const ac = await itemId(api, 'Building A', 'Level 1', 'Air conditioner');
  await rejects(api.createReport({ inventoryItemId: ac, issueType: 'MISSING' }), 400, 'VALIDATION_ERROR');
});

test('only CCTV is safety-critical, and the inventory can be filtered by building', async () => {
  const api = await clientAs('student.a@campus.edu');
  const all = await api.listInventory();
  assert.deepEqual([...new Set(all.filter((i) => i.safetyCritical).map((i) => i.name))], ['CCTV']);
  assert.ok((await api.listInventory({ building: 'building e' })).length > 0);
  assert.ok((await api.listInventory({ building: 'Building A' })).length > 0);
  assert.equal((await api.listInventory({ building: 'Building Z' })).length, 0);
});

test('reports from Bakhtiyar in any building go to Farid and notify Admin', async () => {
  const api = new MockApiClient({ now: () => NOW });
  const bakhtiyar = await api.login('student.b@campus.edu', DEMO_PASSWORD);
  api.setToken(bakhtiyar.token);
  for (const building of ['Building C', 'Building D', 'Building E', 'Building L']) {
    const created = await api.createReport({ inventoryItemId: await itemId(api, building, 'Level 1', 'Light'), issueType: 'BROKEN' });
    assert.equal(created.assignedTo, 'staff-1', building);
    assert.equal(created.assignedToName, 'Farid Maintenance');
    assert.equal(created.inventoryItem.location, 'Level 1');
    assert.equal(created.inventoryItem.floor, 1);
  }
  const farid = await api.login('staff.1@campus.edu', DEMO_PASSWORD);
  api.setToken(farid.token);
  assert.ok((await api.listNotifications()).some((n) => n.title === 'New report: Light'));
  const admin = await api.login('admin@campus.edu', DEMO_PASSWORD);
  api.setToken(admin.token);
  assert.ok((await api.listNotifications()).some((n) => n.title === 'New report: Light'));
});

test('an item in a hall reports its room and level', async () => {
  const api = await clientAs('student.a@campus.edu');
  const chair = await itemId(api, 'Building B', 'B030 - Books & Bytes Cafeteria', 'Chair');
  const created = await api.createReport({ inventoryItemId: chair, issueType: 'BROKEN', comment: 'A leg is loose' });
  assert.equal(created.inventoryItem.location, 'B030 - Books & Bytes Cafeteria (Level 0)');
  assert.equal(created.inventoryItem.spaceType, 'CAFETERIA');
  assert.equal(created.inventoryItem.floor, 0);
  assert.equal(created.priority, 'LOW'); // furniture
  assert.equal(created.assignedTo, 'staff-1');
});

test('the dashboard lists all six buildings', async () => {
  const admin = await clientAs('admin@campus.edu');
  const m = await admin.getMetrics();
  assert.equal(m.openReportsByBuilding.length, 6);
  assert.equal(m.openReportsByBuilding.find((b) => b.building === 'Building D')!.open, 0);
});
