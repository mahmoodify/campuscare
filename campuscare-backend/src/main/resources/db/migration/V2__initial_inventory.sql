-- Initial campus inventory: three buildings and the preset items students can report.
-- Add real buildings and items with new migrations (V4__..., V5__...) or with normal INSERT statements.

INSERT INTO buildings (name) VALUES
    ('Building A'),
    ('Building B'),
    ('Building C');

INSERT INTO inventory_items (name, category, building_id, location, safety_critical) VALUES
    ('Ceiling light',         'lighting',    (SELECT id FROM buildings WHERE name = 'Building A'), 'Room 204',              FALSE),
    ('Emergency exit sign',   'fire-safety', (SELECT id FROM buildings WHERE name = 'Building A'), 'Ground floor corridor', TRUE),
    ('Fire extinguisher',     'fire-safety', (SELECT id FROM buildings WHERE name = 'Building A'), 'Second floor corridor', TRUE),
    ('Projector',             'equipment',   (SELECT id FROM buildings WHERE name = 'Building B'), 'Room 101',              FALSE),
    ('Lecture chair',         'furniture',   (SELECT id FROM buildings WHERE name = 'Building B'), 'Room 101',              FALSE),
    ('Water fountain',        'plumbing',    (SELECT id FROM buildings WHERE name = 'Building B'), 'Ground floor',          FALSE),
    ('Stair handrail',        'structure',   (SELECT id FROM buildings WHERE name = 'Building C'), 'Main staircase',        TRUE),
    ('Laboratory microscope', 'equipment',   (SELECT id FROM buildings WHERE name = 'Building C'), 'Lab 3',                 FALSE),
    ('Whiteboard',            'equipment',   (SELECT id FROM buildings WHERE name = 'Building C'), 'Room 12',               FALSE);
