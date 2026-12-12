-- Spanish versions of the class text typed in the admin page, shown when a visitor switches the website
-- to Spanish (EN | ES in the header). NULL = show the English text.
ALTER TABLE dance_class
    ADD COLUMN name_es        VARCHAR(100),
    ADD COLUMN description_es VARCHAR(1000),
    ADD COLUMN level_es       VARCHAR(60);

ALTER TABLE class_category
    ADD COLUMN name_es VARCHAR(100);

-- Spanish for the starting catalog (V2), only where the English text is still the original one.
-- Anything already edited in the admin page is left for the admin to translate there.
UPDATE class_category SET name_es = 'Barre y Ballet' WHERE slug = 'barre-ballet' AND name = 'Barre & Ballet';
UPDATE class_category SET name_es = 'Latino y Urbano' WHERE slug = 'latin-urban' AND name = 'Latin & Urban';

UPDATE dance_class SET description_es =
    'Entrenamiento de bajo impacto y alta intensidad en la barra de ballet. Movimientos pequeños que desarrollan fuerza, postura y equilibrio.'
    WHERE slug = 'barre' AND description = 'Low-impact, high-burn workout at the ballet barre. Small movements that build strength, posture and balance.';
UPDATE dance_class SET description_es =
    'Técnica clásica desde cero: posiciones, port de bras, giros y elegancia.'
    WHERE slug = 'ballet' AND description = 'Classical technique from the ground up: positions, port de bras, turns and grace.';
UPDATE dance_class SET description_es =
    'Grooves, juego de pies y coreografías con la música de hoy. Ven preparado para sudar.'
    WHERE slug = 'hip-hop' AND description = 'Grooves, footwork and choreography to today''s music. Come ready to sweat.';
UPDATE dance_class SET description_es =
    'El baile latino más fácil para empezar: pasos sencillos, muchas vueltas y diversión sin parar.'
    WHERE slug = 'merengue' AND description = 'The easiest Latin dance to start with: simple steps, lots of turns, nonstop fun.';
UPDATE dance_class SET description_es =
    'Aprende el paso básico, la conexión en pareja y el estilo sensual de este clásico dominicano.'
    WHERE slug = 'bachata' AND description = 'Learn the basic, partner connection and sensual styling of this Dominican classic.';
UPDATE dance_class SET description_es =
    'Coreografía llena de energía con perreo, ritmo de dembow y actitud.'
    WHERE slug = 'reggaeton' AND description = 'High-energy choreography with perreo, dembow rhythm and attitude.';

-- Levels: the common ones, wherever they're used
UPDATE dance_class SET level_es = 'Todos los niveles' WHERE level = 'All levels';
UPDATE dance_class SET level_es = 'Principiante' WHERE level = 'Beginner';
UPDATE dance_class SET level_es = 'Principiante a intermedio' WHERE level = 'Beginner to intermediate';
UPDATE dance_class SET level_es = 'Intermedio' WHERE level = 'Intermediate';
UPDATE dance_class SET level_es = 'Avanzado' WHERE level = 'Advanced';
