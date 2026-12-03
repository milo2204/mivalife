-- =====================================================================
-- MIVA LIFE: starting class catalog and weekly timetable
-- SAMPLE DATA: descriptions, levels, durations and times are placeholders,
-- the same ones the website showed before the database existed.
-- Before the first deploy you can edit this file. After it has run,
-- put changes in a new migration (V3__update_schedule.sql, ...).
-- =====================================================================

INSERT INTO class_category (slug, name, sort_order) VALUES
    ('barre-ballet', 'Barre & Ballet', 1),
    ('latin-urban',  'Latin & Urban',  2);

INSERT INTO dance_class (slug, name, category_id, description, level, duration_min, sort_order) VALUES
    ('barre', 'Barre', (SELECT id FROM class_category WHERE slug = 'barre-ballet'),
     'Low-impact, high-burn workout at the ballet barre. Small movements that build strength, posture and balance.',
     'All levels', 50, 1),
    ('ballet', 'Ballet', (SELECT id FROM class_category WHERE slug = 'barre-ballet'),
     'Classical technique from the ground up: positions, port de bras, turns and grace.',
     'Beginner', 60, 2),
    ('hip-hop', 'Hip Hop', (SELECT id FROM class_category WHERE slug = 'latin-urban'),
     'Grooves, footwork and choreography to today''s music. Come ready to sweat.',
     'All levels', 60, 3),
    ('merengue', 'Merengue', (SELECT id FROM class_category WHERE slug = 'latin-urban'),
     'The easiest Latin dance to start with: simple steps, lots of turns, nonstop fun.',
     'Beginner', 45, 4),
    ('bachata', 'Bachata', (SELECT id FROM class_category WHERE slug = 'latin-urban'),
     'Learn the basic, partner connection and sensual styling of this Dominican classic.',
     'Beginner to intermediate', 60, 5),
    ('reggaeton', 'Reggaeton', (SELECT id FROM class_category WHERE slug = 'latin-urban'),
     'High-energy choreography with perreo, dembow rhythm and attitude.',
     'All levels', 50, 6);

-- Weekly slots (1 = Monday ... 7 = Sunday), valid from a fixed date in the past
INSERT INTO class_schedule (dance_class_id, day_of_week, start_time, valid_from) VALUES
    ((SELECT id FROM dance_class WHERE slug = 'barre'),     1, '09:00:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'barre'),     3, '09:00:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'barre'),     6, '10:00:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'ballet'),    2, '18:00:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'ballet'),    4, '18:00:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'hip-hop'),   1, '19:00:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'hip-hop'),   6, '12:00:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'merengue'),  3, '19:00:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'bachata'),   2, '19:30:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'bachata'),   5, '19:30:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'reggaeton'), 4, '19:30:00', DATE '2026-01-01'),
    ((SELECT id FROM dance_class WHERE slug = 'reggaeton'), 6, '13:15:00', DATE '2026-01-01');
