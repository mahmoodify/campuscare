-- Verifies that the database enforces the rules of CampusCare.
-- It tries to break every rule and checks that PostgreSQL refuses, then checks the reporting views against known numbers.
-- Everything runs inside one transaction that is rolled back at the end, so no data is left behind.
-- Needs the migrations V1 to V4 (it checks the campus structure of V4 and adds its own test items, which are rolled back). Run it with:
--   Get-Content database/verify_schema.sql | docker compose exec -T db psql -U campuscare -d campuscare -v ON_ERROR_STOP=1
-- Every check prints PASS. Any failure stops the script with an error message.

\set QUIET on
BEGIN;

CREATE PROCEDURE pg_temp.expect_fail(label text, stmt text, expected_sqlstate text)
LANGUAGE plpgsql AS $$
BEGIN
    EXECUTE stmt;
    RAISE EXCEPTION 'NOT REFUSED: %', label;
EXCEPTION WHEN OTHERS THEN
    IF SQLERRM LIKE 'NOT REFUSED:%' THEN RAISE; END IF;
    IF SQLSTATE <> expected_sqlstate THEN
        RAISE EXCEPTION 'WRONG ERROR for "%": got % (%), expected %', label, SQLSTATE, SQLERRM, expected_sqlstate;
    END IF;
    RAISE NOTICE 'PASS  refused: %', label;
END $$;

CREATE PROCEDURE pg_temp.expect_true(label text, check_sql text)
LANGUAGE plpgsql AS $$
DECLARE ok boolean;
BEGIN
    EXECUTE check_sql INTO ok;
    IF ok IS DISTINCT FROM TRUE THEN RAISE EXCEPTION 'FAILED: %', label; END IF;
    RAISE NOTICE 'PASS  %', label;
END $$;

-- Test people (distinct emails, so the script also works next to the demo accounts) ---------------
INSERT INTO users (name, email, password_hash, role) VALUES
    ('T Student', 'student@verify.test', 'x', 'STUDENT'),
    ('T Student 2', 'student2@verify.test', 'x', 'STUDENT'),
    ('T Staff', 'staff@verify.test', 'x', 'STAFF'),
    ('T Admin', 'admin@verify.test', 'x', 'ADMIN');
INSERT INTO user_buildings (user_id, building_id)
    SELECT u.id, b.id FROM users u, buildings b WHERE u.email = 'staff@verify.test' AND b.name = 'Building A';

-- Campus structure of V4 ------------------------------------------------------------------------------
CALL pg_temp.expect_true('6 buildings: A, B, C (canteen), D, E and L (library)',
    $q$SELECT count(*) = 6 AND bool_or(name = 'Building C' AND description = 'Canteen') AND bool_or(name = 'Building L' AND description = 'Library') FROM buildings$q$);
CALL pg_temp.expect_true('4 floors (-1, 1, 2, 3) in every building except C, which has 2',
    $q$SELECT bool_and(CASE WHEN b.name = 'Building C' THEN n = 2 ELSE n = 4 END)
       FROM (SELECT b.id, b.name, count(*) AS n FROM buildings b JOIN spaces s ON s.building_id = b.id AND s.kind = 'AREA' GROUP BY b.id, b.name) b$q$);
CALL pg_temp.expect_true('main auditoriums in C and E, cafeterias in B (floor -1), E (1) and C (1), coffee shops in L and C',
    $q$SELECT
        (SELECT string_agg(b.name, ',' ORDER BY b.name) FROM spaces s JOIN buildings b ON b.id = s.building_id WHERE s.kind = 'AUDITORIUM') = 'Building C,Building E'
        AND (SELECT string_agg(b.name || ':' || s.floor_number, ',' ORDER BY b.name) FROM spaces s JOIN buildings b ON b.id = s.building_id WHERE s.kind = 'CAFETERIA') = 'Building B:-1,Building C:1,Building E:1'
        AND (SELECT string_agg(b.name, ',' ORDER BY b.name) FROM spaces s JOIN buildings b ON b.id = s.building_id WHERE s.kind = 'COFFEE_SHOP') = 'Building C,Building L'$q$);
CALL pg_temp.expect_true('29 places and 320 inventory items; every area has the 12 item types, halls 8, microphones nowhere',
    $q$SELECT (SELECT count(*) FROM spaces) = 29 AND (SELECT count(*) FROM inventory_items) = 320
        AND (SELECT bool_and(n = 12) FROM (SELECT count(*) n FROM inventory_items i JOIN spaces s ON s.id = i.space_id WHERE s.kind = 'AREA' GROUP BY s.id) a)
        AND (SELECT bool_and(n = 8) FROM (SELECT count(*) n FROM inventory_items i JOIN spaces s ON s.id = i.space_id WHERE s.kind <> 'AREA' GROUP BY s.id) h)
        AND NOT EXISTS (SELECT 1 FROM inventory_items WHERE name = 'Microphone')$q$);
CALL pg_temp.expect_fail('a general area without a floor',
    $q$INSERT INTO spaces (building_id, floor_number, name, kind) SELECT id, NULL, 'Floor X', 'AREA' FROM buildings WHERE name = 'Building A'$q$, '23514');
CALL pg_temp.expect_fail('a second general area on the same floor',
    $q$INSERT INTO spaces (building_id, floor_number, name, kind) SELECT id, 1, 'Floor 1 again', 'AREA' FROM buildings WHERE name = 'Building A'$q$, '23505');
CALL pg_temp.expect_fail('two places with the same name in one building',
    $q$INSERT INTO spaces (building_id, floor_number, name, kind) SELECT id, 2, 'Cafeteria', 'CAFETERIA' FROM buildings WHERE name = 'Building B'$q$, '23505');
CALL pg_temp.expect_fail('unknown kind of place',
    $q$INSERT INTO spaces (building_id, floor_number, name, kind) SELECT id, 2, 'Pool', 'POOL' FROM buildings WHERE name = 'Building A'$q$, '23514');
CALL pg_temp.expect_fail('an item whose building is not the building of its place',
    $q$INSERT INTO inventory_items (name, category, building_id, space_id, safety_critical)
       SELECT 'Odd', 'furniture', (SELECT id FROM buildings WHERE name = 'Building A'), s.id, FALSE
       FROM spaces s JOIN buildings b ON b.id = s.building_id WHERE b.name = 'Building B' LIMIT 1$q$, '23503');
CALL pg_temp.expect_fail('the same item twice in one place',
    $q$INSERT INTO inventory_items (name, category, building_id, space_id, safety_critical)
       SELECT 'Sofa', 'furniture', s.building_id, s.id, FALSE FROM spaces s WHERE s.kind = 'AREA' LIMIT 1$q$, '23505');
CALL pg_temp.expect_fail('a place that has items cannot be deleted',
    $q$DELETE FROM spaces WHERE id = (SELECT min(id) FROM spaces)$q$, '23503');

-- Test items: a room in buildings A, B and C with the items the checks below report about (unique names) ----
INSERT INTO spaces (building_id, floor_number, name, kind)
SELECT id, 1, 'Verify room', 'ROOM' FROM buildings WHERE name IN ('Building A', 'Building B', 'Building C');
INSERT INTO inventory_items (name, category, building_id, space_id, safety_critical)
SELECT t.name, t.category, s.building_id, s.id, t.critical
FROM (VALUES
        ('Building A', 'Ceiling light',     'lighting',    FALSE),
        ('Building A', 'Fire extinguisher', 'fire-safety', TRUE),
        ('Building B', 'Projector',         'equipment',   FALSE),
        ('Building B', 'Lecture chair',     'furniture',   FALSE),
        ('Building B', 'Water fountain',    'plumbing',    FALSE),
        ('Building C', 'Test whiteboard',   'equipment',   FALSE),
        ('Building C', 'Stair handrail',    'structure',   TRUE)
     ) AS t(building, name, category, critical)
JOIN buildings b ON b.name = t.building
JOIN spaces s ON s.building_id = b.id AND s.name = 'Verify room';

-- Users ----------------------------------------------------------------------------------------
CALL pg_temp.expect_fail('email with capital letters',
    $q$INSERT INTO users (name, email, password_hash, role) VALUES ('X','Capital@verify.test','x','STUDENT')$q$, '23514');
CALL pg_temp.expect_fail('duplicate email',
    $q$INSERT INTO users (name, email, password_hash, role) VALUES ('X','student@verify.test','x','STUDENT')$q$, '23505');
CALL pg_temp.expect_fail('unknown role',
    $q$INSERT INTO users (name, email, password_hash, role) VALUES ('X','x1@verify.test','x','TEACHER')$q$, '23514');
CALL pg_temp.expect_fail('email without a domain',
    $q$INSERT INTO users (name, email, password_hash, role) VALUES ('X','not-an-email','x','STUDENT')$q$, '23514');
CALL pg_temp.expect_fail('push token that is not an Expo token',
    $q$UPDATE users SET push_token = 'abc' WHERE email = 'staff@verify.test'$q$, '23514');
UPDATE users SET push_token = 'ExponentPushToken[abc123]' WHERE email = 'staff@verify.test';
CALL pg_temp.expect_true('valid Expo push token is accepted',
    $q$SELECT push_token = 'ExponentPushToken[abc123]' FROM users WHERE email = 'staff@verify.test'$q$);

-- Buildings of staff -----------------------------------------------------------------------------
CALL pg_temp.expect_fail('a student cannot be responsible for a building',
    $q$INSERT INTO user_buildings (user_id, building_id)
       SELECT u.id, b.id FROM users u, buildings b WHERE u.email = 'student@verify.test' AND b.name = 'Building B'$q$, '23503');
CALL pg_temp.expect_fail('a staff member with buildings cannot become a student',
    $q$UPDATE users SET role = 'STUDENT' WHERE email = 'staff@verify.test'$q$, '23503');

-- Reports ----------------------------------------------------------------------------------------
INSERT INTO reports (inventory_item_id, issue_type, note, priority, ai_triaged, owner_id, assigned_to_id, created_at)
SELECT i.id, 'BROKEN', 'Flickers all the time', 'MEDIUM', TRUE, o.id, s.id, now() - interval '5 hours'
FROM inventory_items i, users o, users s
WHERE i.name = 'Ceiling light' AND o.email = 'student@verify.test' AND s.email = 'staff@verify.test';

CALL pg_temp.expect_true('new report starts as PENDING',
    $q$SELECT status = 'PENDING' AND inspected_at IS NULL FROM reports r JOIN users u ON u.id = r.owner_id WHERE u.email = 'student@verify.test'$q$);

CALL pg_temp.expect_fail('the same person cannot have two open reports for the same item and problem',
    $q$INSERT INTO reports (inventory_item_id, issue_type, priority, ai_triaged, owner_id, created_at)
       SELECT i.id, 'BROKEN', 'LOW', TRUE, o.id, now() FROM inventory_items i, users o
       WHERE i.name = 'Ceiling light' AND o.email = 'student@verify.test'$q$, '23505');
INSERT INTO reports (inventory_item_id, issue_type, priority, ai_triaged, owner_id, created_at)
SELECT i.id, 'BROKEN', 'MEDIUM', TRUE, o.id, now() FROM inventory_items i, users o
WHERE i.name = 'Ceiling light' AND o.email = 'student2@verify.test';
CALL pg_temp.expect_true('another person can report the same item',
    $q$SELECT count(*) = 1 FROM reports r JOIN users u ON u.id = r.owner_id WHERE u.email = 'student2@verify.test'$q$);

INSERT INTO reports (inventory_item_id, issue_type, priority, ai_triaged, owner_id, created_at)
SELECT i.id, 'MISSING', 'MEDIUM', TRUE, o.id, now() FROM inventory_items i, users o
WHERE i.name = 'Ceiling light' AND o.email = 'student@verify.test';
CALL pg_temp.expect_true('the same person can report a different problem with the same item',
    $q$SELECT count(*) = 1 FROM reports r JOIN users u ON u.id = r.owner_id
     WHERE u.email = 'student@verify.test' AND r.issue_type = 'MISSING'$q$);

CALL pg_temp.expect_fail('a report cannot be assigned to a student',
    $q$INSERT INTO reports (inventory_item_id, issue_type, priority, ai_triaged, owner_id, assigned_to_id, created_at)
       SELECT i.id, 'BROKEN', 'LOW', TRUE, o.id, o.id, now() FROM inventory_items i, users o
       WHERE i.name = 'Test whiteboard' AND o.email = 'student@verify.test'$q$, '23503');
CALL pg_temp.expect_fail('note shorter than 3 characters',
    $q$UPDATE reports SET note = 'ab' WHERE note = 'Flickers all the time'$q$, '23514');
CALL pg_temp.expect_fail('note longer than 200 characters',
    $q$UPDATE reports SET note = repeat('x', 201) WHERE note = 'Flickers all the time'$q$, '22001');
CALL pg_temp.expect_fail('unknown status',
    $q$UPDATE reports SET status = 'DONE' WHERE note = 'Flickers all the time'$q$, '23514');
CALL pg_temp.expect_fail('unknown priority',
    $q$UPDATE reports SET priority = 'URGENT' WHERE note = 'Flickers all the time'$q$, '23514');
CALL pg_temp.expect_fail('unknown issue type',
    $q$UPDATE reports SET issue_type = 'STOLEN' WHERE note = 'Flickers all the time'$q$, '23514');
CALL pg_temp.expect_fail('IN_PROGRESS without the inspection time',
    $q$UPDATE reports SET status = 'IN_PROGRESS' WHERE note = 'Flickers all the time'$q$, '23514');
CALL pg_temp.expect_fail('RESOLVED without the resolution time',
    $q$UPDATE reports SET status = 'RESOLVED', inspected_at = now() WHERE note = 'Flickers all the time'$q$, '23514');
CALL pg_temp.expect_fail('a time of inspection before the report was created',
    $q$UPDATE reports SET status = 'IN_PROGRESS', inspected_at = created_at - interval '1 minute' WHERE note = 'Flickers all the time'$q$, '23514');
CALL pg_temp.expect_fail('PENDING with an inspection time',
    $q$UPDATE reports SET inspected_at = now() WHERE note = 'Flickers all the time'$q$, '23514');

-- the normal workflow works, and after resolving, the same report may be filed again
UPDATE reports SET status = 'IN_PROGRESS', inspected_at = now() - interval '4 hours' WHERE note = 'Flickers all the time';
UPDATE reports SET status = 'RESOLVED', resolved_at = now() - interval '1 hour' WHERE note = 'Flickers all the time';
CALL pg_temp.expect_true('PENDING -> IN_PROGRESS -> RESOLVED is accepted',
    $q$SELECT status = 'RESOLVED' FROM reports WHERE note = 'Flickers all the time'$q$);
INSERT INTO reports (inventory_item_id, issue_type, priority, ai_triaged, owner_id, created_at)
SELECT i.id, 'BROKEN', 'MEDIUM', TRUE, o.id, now() FROM inventory_items i, users o
WHERE i.name = 'Ceiling light' AND o.email = 'student@verify.test';
CALL pg_temp.expect_true('after resolving, the same person can report the same problem again',
    $q$SELECT count(*) = 2 FROM reports r JOIN users u ON u.id = r.owner_id JOIN inventory_items i ON i.id = r.inventory_item_id
     WHERE u.email = 'student@verify.test' AND i.name = 'Ceiling light' AND r.issue_type = 'BROKEN'$q$);

-- Deleting data ------------------------------------------------------------------------------------
CALL pg_temp.expect_fail('a building that has items cannot be deleted',
    $q$DELETE FROM buildings WHERE name = 'Building A'$q$, '23503');
CALL pg_temp.expect_fail('a person who owns reports cannot be deleted',
    $q$DELETE FROM users WHERE email = 'student@verify.test'$q$, '23503');
CALL pg_temp.expect_fail('an item that has reports cannot be deleted',
    $q$DELETE FROM inventory_items WHERE name = 'Ceiling light'$q$, '23503');

INSERT INTO notifications (user_id, type, title, body, report_id, created_at)
SELECT s.id, 'NEW_REPORT', 'New report', 'Something broke.', r.id, now()
FROM users s, reports r WHERE s.email = 'staff@verify.test' AND r.note = 'Flickers all the time';
DELETE FROM reports WHERE note = 'Flickers all the time';
CALL pg_temp.expect_true('deleting a report deletes its notifications',
    $q$SELECT count(*) = 0 FROM notifications n JOIN users u ON u.id = n.user_id WHERE u.email = 'staff@verify.test'$q$);

INSERT INTO reports (inventory_item_id, issue_type, priority, ai_triaged, owner_id, assigned_to_id, created_at)
SELECT i.id, 'BROKEN', 'LOW', TRUE, o.id, s.id, now() FROM inventory_items i, users o, users s
WHERE i.name = 'Test whiteboard' AND o.email = 'student@verify.test' AND s.email = 'staff@verify.test';
DELETE FROM user_buildings WHERE user_id = (SELECT id FROM users WHERE email = 'staff@verify.test');
DELETE FROM users WHERE email = 'staff@verify.test';
CALL pg_temp.expect_true('deleting a staff member leaves their reports unassigned',
    $q$SELECT assigned_to_id IS NULL FROM reports r JOIN inventory_items i ON i.id = r.inventory_item_id WHERE i.name = 'Test whiteboard'$q$);

-- Notifications and summaries --------------------------------------------------------------------
CALL pg_temp.expect_fail('unknown notification type',
    $q$INSERT INTO notifications (user_id, type, title, body, created_at)
       SELECT id, 'SPAM', 't', 'b', now() FROM users WHERE email = 'admin@verify.test'$q$, '23514');
CALL pg_temp.expect_fail('summary whose counts do not add up',
    $q$INSERT INTO weekly_summaries (week_start, week_end, generated_at, source, headline, total_reports, resolved_reports, open_reports)
       VALUES (now() - interval '7 days', now(), now(), 'AI', 'h', 5, 1, 1)$q$, '23514');
CALL pg_temp.expect_fail('summary that ends before it starts',
    $q$INSERT INTO weekly_summaries (week_start, week_end, generated_at, source, headline, total_reports, resolved_reports, open_reports)
       VALUES (now(), now() - interval '7 days', now(), 'AI', 'h', 0, 0, 0)$q$, '23514');
CALL pg_temp.expect_fail('unknown summary source',
    $q$INSERT INTO weekly_summaries (week_start, week_end, generated_at, source, headline, total_reports, resolved_reports, open_reports)
       VALUES (now() - interval '7 days', now(), now(), 'MAGIC', 'h', 0, 0, 0)$q$, '23514');

-- Reporting views against known numbers -------------------------------------------------------------
-- Start from a clean slate inside this transaction, then load the same seven reports as the demo data.
DELETE FROM notifications;
DELETE FROM reports;
DELETE FROM user_buildings;
DELETE FROM users;
INSERT INTO users (name, email, password_hash, role) VALUES
    ('Aysel', 'a@verify.test', 'x', 'STUDENT'), ('Bakhtiyar', 'b@verify.test', 'x', 'STUDENT'),
    ('Farid', 'f@verify.test', 'x', 'STAFF'), ('Leyla', 'l@verify.test', 'x', 'STAFF');

CREATE PROCEDURE pg_temp.demo_report(item text, kind text, st text, prio text, owner text, staff text,
                                     created_h numeric, inspected_h numeric, resolved_h numeric)
LANGUAGE sql AS $$
    INSERT INTO reports (inventory_item_id, issue_type, priority, ai_triaged, owner_id, assigned_to_id, status,
                         created_at, inspected_at, resolved_at)
    SELECT i.id, kind, prio, TRUE, o.id, s.id, st,
           now() - created_h * interval '1 hour',
           now() - inspected_h * interval '1 hour',
           now() - resolved_h * interval '1 hour'
    FROM inventory_items i, users o, users s
    WHERE i.name = item AND o.email = owner AND s.email = staff;
$$;

CALL pg_temp.demo_report('Ceiling light',        'BROKEN',  'PENDING',     'MEDIUM', 'a@verify.test', 'f@verify.test', 5,  NULL,  NULL);
CALL pg_temp.demo_report('Projector',            'MISSING', 'IN_PROGRESS', 'MEDIUM', 'a@verify.test', 'f@verify.test', 26, 25.5,  NULL);
CALL pg_temp.demo_report('Fire extinguisher',    'MISSING', 'PENDING',     'HIGH',   'b@verify.test', 'f@verify.test', 2,  NULL,  NULL);
CALL pg_temp.demo_report('Test whiteboard',           'BROKEN',  'RESOLVED',    'MEDIUM', 'b@verify.test', 'l@verify.test', 52, 51.25, 48.5);
CALL pg_temp.demo_report('Lecture chair',        'BROKEN',  'PENDING',     'LOW',    'b@verify.test', 'f@verify.test', 1,  NULL,  NULL);
CALL pg_temp.demo_report('Stair handrail',       'BROKEN',  'IN_PROGRESS', 'HIGH',   'b@verify.test', 'l@verify.test', 8,  7,     NULL);
CALL pg_temp.demo_report('Water fountain',       'BROKEN',  'RESOLVED',    'MEDIUM', 'a@verify.test', 'f@verify.test', 74, 72,    70);

CALL pg_temp.expect_true('v_maintenance_metrics: 7 reports, 3 pending, 2 in progress, 2 resolved',
    $q$SELECT total_reports = 7 AND pending = 3 AND in_progress = 2 AND resolved = 2 FROM v_maintenance_metrics$q$);
CALL pg_temp.expect_true('v_maintenance_metrics: average 63.8 minutes to inspect and 225.0 to resolve',
    $q$SELECT average_minutes_to_inspect = 63.8 AND average_minutes_to_resolve = 225.0 FROM v_maintenance_metrics$q$);
CALL pg_temp.expect_true('v_open_reports_by_building: A=2 (1 high), B=2, C=1 (1 high), D, E and L have none',
    $q$SELECT bool_and(
        (building = 'Building A' AND open_reports = 2 AND open_high_priority = 1) OR
        (building = 'Building B' AND open_reports = 2 AND open_high_priority = 0) OR
        (building = 'Building C' AND open_reports = 1 AND open_high_priority = 1) OR
        (building IN ('Building D', 'Building E', 'Building L') AND open_reports = 0 AND open_high_priority = 0))
     AND count(*) = 6 FROM v_open_reports_by_building$q$);
CALL pg_temp.expect_true('v_report_details: minutes to inspect and to resolve per report',
    $q$SELECT minutes_to_inspect = 45 AND minutes_to_resolve = 210 FROM v_report_details WHERE item_name = 'Test whiteboard'$q$);
CALL pg_temp.expect_true('v_report_details: shows the floor and the place of the item',
    $q$SELECT floor = 1 AND space = 'Verify room' AND space_kind = 'ROOM' AND building = 'Building C' FROM v_report_details WHERE item_name = 'Stair handrail'$q$);
CALL pg_temp.expect_true('v_report_details: unresolved reports have no minutes to resolve',
    $q$SELECT minutes_to_resolve IS NULL FROM v_report_details WHERE item_name = 'Projector'$q$);

ROLLBACK;
\echo All checks passed. Nothing was saved (the transaction was rolled back).
