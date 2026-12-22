-- admin lists sort by updated_at: rows created without one always sank to the last page
UPDATE companies SET updated_at = created_at WHERE updated_at IS NULL;
UPDATE jobs SET updated_at = created_at WHERE updated_at IS NULL;
UPDATE permissions SET updated_at = created_at WHERE updated_at IS NULL;
UPDATE resumes SET updated_at = created_at WHERE updated_at IS NULL;
UPDATE roles SET updated_at = created_at WHERE updated_at IS NULL;
UPDATE skills SET updated_at = created_at WHERE updated_at IS NULL;
UPDATE subscribers SET updated_at = created_at WHERE updated_at IS NULL;
UPDATE users SET updated_at = created_at WHERE updated_at IS NULL;
