-- Announcements' text is now formatted on the admin page (bold, lists, links, small headings) and saved as
-- HTML, cleaned by the server to a safe set of tags (com.miva.admin.RichText). HTML is longer than the
-- plain text it replaces, so the columns grow; earlier plain text becomes one paragraph, its special
-- characters escaped and its line breaks kept.
ALTER TABLE announcement ALTER COLUMN body TYPE VARCHAR(5000);
ALTER TABLE announcement ALTER COLUMN body_es TYPE VARCHAR(5000);

UPDATE announcement
SET body = '<p>' || replace(replace(replace(replace(body, '&', '&amp;'), '<', '&lt;'), '>', '&gt;'), E'\n', '<br>') || '</p>'
WHERE body IS NOT NULL;

UPDATE announcement
SET body_es = '<p>' || replace(replace(replace(replace(body_es, '&', '&amp;'), '<', '&lt;'), '>', '&gt;'), E'\n', '<br>') || '</p>'
WHERE body_es IS NOT NULL;
