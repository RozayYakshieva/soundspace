ALTER TABLE tracks DROP CONSTRAINT tracks_file_size_valid;
ALTER TABLE tracks ADD CONSTRAINT tracks_file_size_valid CHECK (file_size BETWEEN 1 AND 52428800);
