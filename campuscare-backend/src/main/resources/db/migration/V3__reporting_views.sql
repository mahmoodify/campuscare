-- Read-only views that make the data easy to query (psql, pgAdmin, Excel, Power BI).
-- The application does not use them; it reads the tables directly.

-- One row per report with everything a person wants to see, and the elapsed minutes (FR-05, FR-06).
CREATE VIEW v_report_details AS
SELECT
    r.id                                                         AS report_id,
    r.status,
    r.priority,
    r.issue_type,
    r.note,
    r.ai_triaged,
    i.name                                                       AS item_name,
    i.category,
    i.safety_critical,
    b.name                                                       AS building,
    i.location,
    o.name                                                       AS reported_by,
    a.name                                                       AS assigned_to,
    r.created_at,
    r.inspected_at,
    r.resolved_at,
    ROUND(EXTRACT(EPOCH FROM (r.inspected_at - r.created_at)) / 60) AS minutes_to_inspect,
    ROUND(EXTRACT(EPOCH FROM (r.resolved_at  - r.created_at)) / 60) AS minutes_to_resolve
FROM reports r
JOIN inventory_items i ON i.id = r.inventory_item_id
JOIN buildings b       ON b.id = i.building_id
JOIN users o           ON o.id = r.owner_id
LEFT JOIN users a      ON a.id = r.assigned_to_id;

-- FR-08: open reports per building (buildings without open reports show 0).
CREATE VIEW v_open_reports_by_building AS
SELECT
    b.name                                                       AS building,
    COUNT(r.id)                                                  AS open_reports,
    COUNT(r.id) FILTER (WHERE r.priority = 'HIGH')               AS open_high_priority
FROM buildings b
LEFT JOIN inventory_items i ON i.building_id = b.id
LEFT JOIN reports r         ON r.inventory_item_id = i.id AND r.status <> 'RESOLVED'
GROUP BY b.id, b.name;

-- FR-08: the numbers of the administrator dashboard, in one row.
CREATE VIEW v_maintenance_metrics AS
SELECT
    COUNT(*)                                                     AS total_reports,
    COUNT(*) FILTER (WHERE status = 'PENDING')                   AS pending,
    COUNT(*) FILTER (WHERE status = 'IN_PROGRESS')               AS in_progress,
    COUNT(*) FILTER (WHERE status = 'RESOLVED')                  AS resolved,
    ROUND(AVG(minutes_to_inspect), 1)                            AS average_minutes_to_inspect,
    ROUND(AVG(minutes_to_resolve), 1)                            AS average_minutes_to_resolve
FROM v_report_details;

COMMENT ON VIEW v_report_details IS 'One row per report with item, building, people and elapsed minutes.';
COMMENT ON VIEW v_open_reports_by_building IS 'Open and open high-priority reports per building.';
COMMENT ON VIEW v_maintenance_metrics IS 'Dashboard numbers: counts per status and average minutes to inspect and to resolve.';
