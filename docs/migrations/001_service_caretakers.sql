-- Adds the service_caretakers table (requirement 7: "priskirti prižiūrėtojus") to an EXISTING pet_registry
-- database, without deleting any data. A new database made from docs/schema.sql already has it.
-- Run: mysql -u root pet_registry < docs/migrations/001_service_caretakers.sql   (or phpMyAdmin → SQL)
-- It is safe to run twice.
CREATE TABLE IF NOT EXISTS service_caretakers (
    service_id   INT NOT NULL,
    caretaker_id INT NOT NULL,
    PRIMARY KEY (service_id, caretaker_id),
    CONSTRAINT fk_sc_service   FOREIGN KEY (service_id)   REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT fk_sc_caretaker FOREIGN KEY (caretaker_id) REFERENCES users(id)    ON DELETE CASCADE
) ENGINE=InnoDB;
