-- A hash index stores a fixed-size key and rechecks equality against the full email.
ALTER TABLE users ADD CONSTRAINT users_email_lower_excl EXCLUDE USING hash (lower(email) WITH =);
DROP INDEX users_email_lower_uidx;
