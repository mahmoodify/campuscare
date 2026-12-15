-- Example queries for CampusCare. Open this file in pgAdmin (Query Tool) or run it with psql:
--   Get-Content database/queries.sql | docker compose exec -T db psql -U campuscare -d campuscare
-- All of them only read data.

-- 1. Open reports, most urgent first (what a maintenance team looks at every morning)
SELECT report_id, priority, status, item_name, building, floor, space, issue_type, assigned_to, reported_by, created_at
FROM v_report_details
WHERE status <> 'RESOLVED'
ORDER BY CASE priority WHEN 'HIGH' THEN 3 WHEN 'MEDIUM' THEN 2 ELSE 1 END DESC, created_at DESC;

-- 2. The numbers of the administrator dashboard (FR-08)
SELECT * FROM v_maintenance_metrics;

-- 3. Open reports per building (FR-08)
SELECT * FROM v_open_reports_by_building ORDER BY building;

-- 4. Workload per maintenance staff member
SELECT u.name AS staff_member,
       COUNT(*) FILTER (WHERE r.status = 'PENDING')      AS waiting,
       COUNT(*) FILTER (WHERE r.status = 'IN_PROGRESS')  AS in_progress,
       COUNT(*) FILTER (WHERE r.status = 'RESOLVED')     AS resolved
FROM users u
LEFT JOIN reports r ON r.assigned_to_id = u.id
WHERE u.role = 'STAFF'
GROUP BY u.id, u.name
ORDER BY u.name;

-- 5. Which building does each staff member look after (FR-03)?
SELECT u.name AS staff_member, string_agg(b.name, ', ' ORDER BY b.name) AS buildings
FROM users u
JOIN user_buildings ub ON ub.user_id = u.id
JOIN buildings b ON b.id = ub.building_id
GROUP BY u.id, u.name
ORDER BY u.name;

-- 6. Reports that have been waiting for inspection for more than one hour
SELECT report_id, priority, item_name, building, assigned_to,
       ROUND(EXTRACT(EPOCH FROM (now() - created_at)) / 3600, 1) AS hours_waiting
FROM v_report_details
WHERE status = 'PENDING' AND created_at < now() - interval '1 hour'
ORDER BY created_at;

-- 7. Items that are reported most often (candidates for replacement)
SELECT item_name, building, COUNT(*) AS reports, COUNT(*) FILTER (WHERE status <> 'RESOLVED') AS still_open
FROM v_report_details
GROUP BY item_name, building
ORDER BY reports DESC, item_name;

-- 8. Average minutes to inspect and to resolve, per building and category (FR-05, FR-06)
SELECT building, category,
       COUNT(*)                          AS reports,
       ROUND(AVG(minutes_to_inspect), 1) AS avg_minutes_to_inspect,
       ROUND(AVG(minutes_to_resolve), 1) AS avg_minutes_to_resolve
FROM v_report_details
GROUP BY building, category
ORDER BY building, category;

-- 9. Reports that were accepted while the AI service was unavailable (FR-11)
SELECT report_id, priority, item_name, building, created_at
FROM v_report_details
WHERE NOT ai_triaged
ORDER BY created_at DESC;

-- 10. Open safety-critical issues
SELECT report_id, item_name, building, floor, space, status, assigned_to
FROM v_report_details
WHERE safety_critical AND status <> 'RESOLVED'
ORDER BY created_at;

-- 11. Reports per week and how many of them are resolved
SELECT date_trunc('week', created_at)::date AS week_starting,
       COUNT(*)                              AS reports,
       COUNT(*) FILTER (WHERE status = 'RESOLVED') AS resolved
FROM reports
GROUP BY 1
ORDER BY 1 DESC;

-- 12. Unread notifications per person
SELECT u.name, u.role, COUNT(*) AS unread
FROM notifications n
JOIN users u ON u.id = n.user_id
WHERE NOT n.is_read
GROUP BY u.id, u.name, u.role
ORDER BY unread DESC, u.name;

-- 13. Latest weekly summaries
SELECT s.generated_at, s.source, s.headline, s.total_reports, s.resolved_reports, s.open_reports
FROM weekly_summaries s
ORDER BY s.generated_at DESC
LIMIT 5;

-- 14. Accounts by role
SELECT role, COUNT(*) AS accounts FROM users GROUP BY role ORDER BY role;

-- Inventory ---------------------------------------------------------------------------------------

-- How many items every place has (places = floors, auditoriums, cafeterias, coffee shops, rooms)
SELECT building, floor, space, space_kind, COUNT(*) AS items
FROM v_inventory
GROUP BY building, floor, space, space_kind
ORDER BY building, floor NULLS LAST, space;

-- Where is a kind of item? (change the name: 'Smartboard', 'Camera', 'Microphone' ...)
SELECT building, floor, space, item_name
FROM v_inventory
WHERE item_name = 'Smartboard'
ORDER BY building, floor NULLS LAST;
