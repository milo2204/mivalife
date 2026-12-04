-- Rename the first class category (id 1, created in V2 as 'barre-ballet' / 'Barre & Ballet').
-- The Barre and Ballet classes stay in it; the website shows the new name automatically.
UPDATE class_category
SET slug = 'miva-fitness',
    name = 'MIVA Fitness'
WHERE id = 1;
