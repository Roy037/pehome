-- Same column type as the project's other enum columns, which is what schema validation expects.
ALTER TABLE subscribers
    MODIFY COLUMN frequency ENUM('DAILY', 'EVERY_3_DAYS', 'WEEKLY') NOT NULL DEFAULT 'WEEKLY';
