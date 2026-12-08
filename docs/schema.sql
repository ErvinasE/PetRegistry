-- ============================================================
--  Pet Registry – LAB2 database schema (matches docs/lab1-classes.puml)
--  MySQL 8+ or MariaDB 10.4+ (XAMPP)
--  Run: mysql -u root < schema.sql   (or phpMyAdmin → Import)
--  It DELETES an existing pet_registry database first, then creates the tables and demo data.
--  Column names = Java field names in snake_case.
-- ============================================================
DROP DATABASE IF EXISTS pet_registry;
CREATE DATABASE pet_registry CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE pet_registry;

CREATE TABLE companies (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(120) NOT NULL,
    company_code  CHAR(9)      NOT NULL UNIQUE,
    city          VARCHAR(80)  NOT NULL,
    address       VARCHAR(200),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    latitude      DECIMAL(9,6) NULL,      -- optional: for "distance" search
    longitude     DECIMAL(9,6) NULL
) ENGINE=InnoDB;

-- User + 4 subclasses in one table; `role` says which Java class to create.
CREATE TABLE users (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    role             ENUM('ADMIN','COMPANY_MANAGER','CARETAKER','PET_OWNER') NOT NULL,
    username         VARCHAR(30)  NOT NULL UNIQUE,
    password_hash    CHAR(60)     NOT NULL,
    email            VARCHAR(120) NOT NULL UNIQUE,
    first_name       VARCHAR(60)  NOT NULL,
    last_name        VARCHAR(60)  NOT NULL,
    phone            VARCHAR(20),
    blocked          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    address          VARCHAR(200),          -- PetOwner
    bio              TEXT,                  -- Caretaker
    experience_years INT,                   -- Caretaker
    max_concurrent_animals INT NULL,        -- Caretaker: most animals at the same time (NULL = 1)
    company_id       INT NULL,              -- Caretaker (optional), CompanyManager (required)
    CONSTRAINT fk_users_company FOREIGN KEY (company_id) REFERENCES companies(id)
) ENGINE=InnoDB;

CREATE TABLE services (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    company_id       INT NOT NULL,
    title            VARCHAR(120) NOT NULL,
    description      TEXT,
    type             ENUM('VETERINARY','GROOMING','PET_SITTING','DOG_WALKING','BOARDING') NOT NULL,
    price            DECIMAL(10,2) NOT NULL,
    duration_minutes INT NOT NULL,
    location         ENUM('PROVIDER_PREMISES','CLIENT_HOME','OUTDOORS') NOT NULL,
    status           ENUM('ACTIVE','TEMPORARILY_UNAVAILABLE','INACTIVE') NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT fk_services_company FOREIGN KEY (company_id) REFERENCES companies(id)
) ENGINE=InnoDB;

-- Service.allowedSpecies and Service.allowedSizes (one row per value)
CREATE TABLE service_species (
    service_id INT NOT NULL,
    species    ENUM('DOG','CAT','BIRD','RODENT','OTHER') NOT NULL,
    PRIMARY KEY (service_id, species),
    CONSTRAINT fk_ss_service FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE service_sizes (
    service_id INT NOT NULL,
    size       ENUM('SMALL','MEDIUM','LARGE') NOT NULL,
    PRIMARY KEY (service_id, size),
    CONSTRAINT fk_sz_service FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Service.caretakers: the caretakers assigned to a service (requirement 7).
-- No rows for a service = any caretaker of its company may do it.
CREATE TABLE service_caretakers (
    service_id   INT NOT NULL,
    caretaker_id INT NOT NULL,
    PRIMARY KEY (service_id, caretaker_id),
    CONSTRAINT fk_sc_service   FOREIGN KEY (service_id)   REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT fk_sc_caretaker FOREIGN KEY (caretaker_id) REFERENCES users(id)    ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE pets (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    owner_id    INT NOT NULL,
    name        VARCHAR(60) NOT NULL,
    species     ENUM('DOG','CAT','BIRD','RODENT','OTHER') NOT NULL,
    size        ENUM('SMALL','MEDIUM','LARGE') NOT NULL,
    birth_date  DATE,
    weight_kg   DECIMAL(5,2) NOT NULL,
    notes       TEXT,
    photo_path  VARCHAR(255),
    CONSTRAINT fk_pets_owner FOREIGN KEY (owner_id) REFERENCES users(id)
) ENGINE=InnoDB;

-- `start`/`end` are SQL keywords, so the columns are start_at / end_at.
CREATE TABLE reservations (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    owner_id     INT NOT NULL,
    pet_id       INT NOT NULL,
    service_id   INT NOT NULL,
    caretaker_id INT NULL,
    start_at     DATETIME NOT NULL,
    end_at       DATETIME NOT NULL,
    status       ENUM('PENDING','CONFIRMED','IN_PROGRESS','COMPLETED','CANCELLED','REJECTED') NOT NULL DEFAULT 'PENDING',
    price        DECIMAL(10,2) NOT NULL,
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- the caretaker's report of the visit (requirement 11)
    actual_start        DATETIME NULL,
    actual_end          DATETIME NULL,
    actions_description TEXT NULL,
    fed                 BOOLEAN NULL,
    walk_distance_km    DECIMAL(6,2) NULL,
    CONSTRAINT fk_res_owner     FOREIGN KEY (owner_id)     REFERENCES users(id),
    CONSTRAINT fk_res_pet       FOREIGN KEY (pet_id)       REFERENCES pets(id),
    CONSTRAINT fk_res_service   FOREIGN KEY (service_id)   REFERENCES services(id),
    CONSTRAINT fk_res_caretaker FOREIGN KEY (caretaker_id) REFERENCES users(id)
) ENGINE=InnoDB;

-- Review.target (Rateable) is stored in two columns: exactly one is filled.
CREATE TABLE reviews (
    id                  INT AUTO_INCREMENT PRIMARY KEY,
    reservation_id      INT NOT NULL,
    author_id           INT NOT NULL,
    target_user_id      INT NULL,           -- target is a PetOwner or Caretaker
    target_company_id   INT NULL,           -- target is a Company
    rating              TINYINT NOT NULL,
    pet_behavior_rating TINYINT NULL,
    comment             TEXT,
    active              BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rev_res     FOREIGN KEY (reservation_id)    REFERENCES reservations(id),
    CONSTRAINT fk_rev_author  FOREIGN KEY (author_id)         REFERENCES users(id),
    CONSTRAINT fk_rev_tuser   FOREIGN KEY (target_user_id)    REFERENCES users(id),
    CONSTRAINT fk_rev_tcomp   FOREIGN KEY (target_company_id) REFERENCES companies(id),
    CONSTRAINT uq_one_review_per_author UNIQUE (reservation_id, author_id),
    CONSTRAINT chk_rating   CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT chk_behavior CHECK (pet_behavior_rating IS NULL OR pet_behavior_rating BETWEEN 1 AND 5)
) ENGINE=InnoDB;

-- ===== Calendar (requirement 8): working hours, breaks, time off. day_of_week: 1 = Monday ... 7 = Sunday.
-- A caretaker with NO rows in work_hours uses the default 08:00-20:00 every day.
CREATE TABLE work_hours (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    caretaker_id INT NOT NULL,
    day_of_week  TINYINT NOT NULL,
    start_time   TIME NOT NULL,
    end_time     TIME NOT NULL,
    CONSTRAINT fk_wh_caretaker FOREIGN KEY (caretaker_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_wh_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT chk_wh_time CHECK (start_time < end_time)
) ENGINE=InnoDB;

CREATE TABLE work_breaks (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    caretaker_id INT NOT NULL,
    day_of_week  TINYINT NULL,                 -- NULL = every day
    start_time   TIME NOT NULL,
    end_time     TIME NOT NULL,
    CONSTRAINT fk_wb_caretaker FOREIGN KEY (caretaker_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_wb_time CHECK (start_time < end_time)
) ENGINE=InnoDB;

-- Vacation or "not provided" period of ONE caretaker, or of a whole company (exactly one of the two ids is filled).
CREATE TABLE time_off (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    caretaker_id INT NULL,
    company_id   INT NULL,
    from_at      DATETIME NOT NULL,
    to_at        DATETIME NOT NULL,
    kind         ENUM('VACATION','UNAVAILABLE') NOT NULL,
    note         VARCHAR(200),
    CONSTRAINT fk_to_caretaker FOREIGN KEY (caretaker_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_to_company   FOREIGN KEY (company_id)   REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT chk_to_period CHECK (from_at < to_at)
) ENGINE=InnoDB;

-- ===== Messages on a reservation (requirement 10). read_at NULL = unread. edited_at NULL = never edited.
CREATE TABLE messages (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    reservation_id INT NOT NULL,
    sender_id      INT NOT NULL,
    recipient_id   INT NULL,                   -- NULL = for everybody in the reservation
    body           TEXT NOT NULL,
    sent_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at        DATETIME NULL,
    edited_at      DATETIME NULL,
    CONSTRAINT fk_msg_res       FOREIGN KEY (reservation_id) REFERENCES reservations(id) ON DELETE CASCADE,
    CONSTRAINT fk_msg_sender    FOREIGN KEY (sender_id)      REFERENCES users(id),
    CONSTRAINT fk_msg_recipient FOREIGN KEY (recipient_id)   REFERENCES users(id)
) ENGINE=InnoDB;

-- ===== Doing the service (requirement 11): photos and incidents of a reservation
CREATE TABLE reservation_photos (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    reservation_id INT NOT NULL,
    file_name      VARCHAR(100) NOT NULL,      -- the file on the server, inside the uploads folder
    original_name  VARCHAR(200),
    content_type   VARCHAR(50)  NOT NULL,
    uploaded_by    INT NOT NULL,
    uploaded_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ph_res  FOREIGN KEY (reservation_id) REFERENCES reservations(id) ON DELETE CASCADE,
    CONSTRAINT fk_ph_user FOREIGN KEY (uploaded_by)    REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE incidents (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    reservation_id INT NOT NULL,
    reported_by    INT NOT NULL,
    description    TEXT NOT NULL,
    created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_inc_res  FOREIGN KEY (reservation_id) REFERENCES reservations(id) ON DELETE CASCADE,
    CONSTRAINT fk_inc_user FOREIGN KEY (reported_by)    REFERENCES users(id)
) ENGINE=InnoDB;

-- ===== Public comments on a provider profile (requirement 13). The provider is a caretaker OR a company.
-- parent_id points to the comment this one answers (NULL = a new top comment). Depth is not limited.
-- removed = TRUE: an administrator removed it; the text is hidden but the replies stay.
CREATE TABLE provider_comments (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    caretaker_id INT NULL,
    company_id   INT NULL,
    author_id    INT NOT NULL,
    parent_id    INT NULL,
    body         TEXT NOT NULL,
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    edited_at    DATETIME NULL,
    removed      BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_pc_caretaker FOREIGN KEY (caretaker_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_pc_company   FOREIGN KEY (company_id)   REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_pc_author    FOREIGN KEY (author_id)    REFERENCES users(id),
    CONSTRAINT fk_pc_parent    FOREIGN KEY (parent_id)    REFERENCES provider_comments(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Test login: admin / admin123 (BCrypt hash)
INSERT INTO users (role, username, password_hash, email, first_name, last_name)
VALUES ('ADMIN', 'admin', '$2a$12$ahmucL96a9hkPm/YVpoGzu5CWhYRoNpSE.WplMYbmFRSHfGIejqWK',
        'admin@petregistry.local', 'System', 'Admin');

-- ============================================================
--  DEMO DATA START
--  The same data the app shows in memory mode (SeedData.java), so the tabs are not empty
--  after connecting. Every demo user's password is "Slaptazodis1".
--  Reservation dates are relative to the import day (CURDATE()), so "future" bookings stay in the future.
--  The test scripts cut this block out to get an empty database (see README.md).
-- ============================================================
INSERT INTO companies (id, name, company_code, city, address) VALUES
    (1, 'Letenėlė', '123456789', 'Vilnius', 'Gedimino pr. 1'),
    (2, 'Uodegėlė', '987654321', 'Kaunas',  'Laisvės al. 10');
UPDATE companies SET latitude = 54.687200, longitude = 25.279700 WHERE id = 1;
UPDATE companies SET latitude = 54.898500, longitude = 23.903600 WHERE id = 2;

-- ids 2–9 (admin is 1). company_id: managers = their company, caretakers = employer or NULL (independent).
INSERT INTO users (id, role, username, password_hash, email, first_name, last_name, phone,
                   address, bio, experience_years, company_id) VALUES
    (2, 'COMPANY_MANAGER', 'rasa',   '$2a$10$rAUQ4cJek5cKykmZYPPi5OpDQR8vSIk.W1DxFU8kBGrnFUu0z2.my', 'rasa@letenele.lt',   'Rasa',   'Jonaitė',      '+37061111111', NULL, NULL, NULL, 1),
    (3, 'COMPANY_MANAGER', 'mantas', '$2a$10$rAUQ4cJek5cKykmZYPPi5OpDQR8vSIk.W1DxFU8kBGrnFUu0z2.my', 'mantas@uodegele.lt', 'Mantas', 'Kazlauskas',   '+37062222222', NULL, NULL, NULL, 2),
    (4, 'CARETAKER',       'tomas',  '$2a$10$rAUQ4cJek5cKykmZYPPi5OpDQR8vSIk.W1DxFU8kBGrnFUu0z2.my', 'tomas@letenele.lt',  'Tomas',  'Petraitis',    '+37063333333', NULL, 'Myliu šunis, vedžioju kasdien.', 4, 1),
    (5, 'CARETAKER',       'egle',   '$2a$10$rAUQ4cJek5cKykmZYPPi5OpDQR8vSIk.W1DxFU8kBGrnFUu0z2.my', 'egle@uodegele.lt',   'Eglė',   'Vaitkutė',     '+37064444444', NULL, 'Veterinarijos studentė.', 2, 2),
    (6, 'CARETAKER',       'lukas',  '$2a$10$rAUQ4cJek5cKykmZYPPi5OpDQR8vSIk.W1DxFU8kBGrnFUu0z2.my', 'lukas@gmail.com',    'Lukas',  'Stankevičius', NULL,           NULL, 'Dirbu savarankiškai.', 7, NULL),
    (7, 'PET_OWNER',       'anna',   '$2a$10$rAUQ4cJek5cKykmZYPPi5OpDQR8vSIk.W1DxFU8kBGrnFUu0z2.my', 'anna@gmail.com',     'Anna',   'Kazlauskienė', '+37065555555', 'Vilnius, Žirmūnų g. 5', NULL, NULL, NULL),
    (8, 'PET_OWNER',       'jonas',  '$2a$10$rAUQ4cJek5cKykmZYPPi5OpDQR8vSIk.W1DxFU8kBGrnFUu0z2.my', 'jonas@gmail.com',    'Jonas',  'Jonaitis',     '+37066666666', 'Kaunas, Savanorių pr. 20', NULL, NULL, NULL),
    (9, 'PET_OWNER',       'greta',  '$2a$10$rAUQ4cJek5cKykmZYPPi5OpDQR8vSIk.W1DxFU8kBGrnFUu0z2.my', 'greta@gmail.com',    'Greta',  'Paulauskaitė', NULL,           'Vilnius, Antakalnio g. 12', NULL, NULL, NULL);

INSERT INTO pets (id, owner_id, name, species, size, birth_date, weight_kg) VALUES
    (1, 7, 'Reksas',   'DOG',    'LARGE',  '2019-04-12', 32.50),
    (2, 7, 'Murka',    'CAT',    'SMALL',  '2021-08-03',  4.20),
    (3, 8, 'Bimas',    'DOG',    'MEDIUM', '2022-01-20', 14.00),
    (4, 8, 'Žydrukas', 'BIRD',   'SMALL',  '2023-06-01',  0.10),
    (5, 9, 'Pūkas',    'RODENT', 'SMALL',  '2024-02-14',  0.30);

INSERT INTO services (id, company_id, title, description, type, price, duration_minutes, location) VALUES
    (1, 1, 'Šunų vedžiojimas',        'Šunų vedžiojimas',        'DOG_WALKING', 15.00,   60, 'OUTDOORS'),
    (2, 1, 'Kailio kirpimas',         'Kailio kirpimas',         'GROOMING',    35.00,   90, 'PROVIDER_PREMISES'),
    (3, 1, 'Priežiūra namuose',       'Priežiūra namuose',       'PET_SITTING', 25.00,  120, 'CLIENT_HOME'),
    (4, 2, 'Veterinaro konsultacija', 'Veterinaro konsultacija', 'VETERINARY',  40.00,   30, 'PROVIDER_PREMISES'),
    (5, 2, 'Gyvūnų viešbutis',        'Gyvūnų viešbutis',        'BOARDING',    30.00, 1440, 'PROVIDER_PREMISES');

INSERT INTO service_species (service_id, species) VALUES
    (1, 'DOG'),
    (2, 'DOG'), (2, 'CAT'),
    (3, 'DOG'), (3, 'CAT'), (3, 'BIRD'), (3, 'RODENT'), (3, 'OTHER'),
    (4, 'DOG'), (4, 'CAT'), (4, 'BIRD'), (4, 'RODENT'), (4, 'OTHER'),
    (5, 'DOG'), (5, 'CAT');

INSERT INTO service_sizes (service_id, size) VALUES
    (1, 'SMALL'), (1, 'MEDIUM'), (1, 'LARGE'),
    (2, 'SMALL'), (2, 'MEDIUM'), (2, 'LARGE'),
    (3, 'SMALL'), (3, 'MEDIUM'), (3, 'LARGE'),
    (4, 'SMALL'), (4, 'MEDIUM'), (4, 'LARGE'),
    (5, 'SMALL'), (5, 'MEDIUM');

-- Tomas (4) is assigned to the grooming service (2). The other services have no rows,
-- so any caretaker of their company may do them.
INSERT INTO service_caretakers (service_id, caretaker_id) VALUES (2, 4);

-- One reservation per status. end_at = start_at + the service's duration; price copied from the service.
-- TIMESTAMP(date, '10:00:00') = that day at 10:00.
INSERT INTO reservations (id, owner_id, pet_id, service_id, caretaker_id, start_at, end_at, status, price) VALUES
    (1, 7, 1, 1, 4, TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '10:00:00'),
                    TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '10:00:00') + INTERVAL 60 MINUTE,    'PENDING',     15.00),
    (2, 8, 3, 2, 4, TIMESTAMP(CURDATE() + INTERVAL 5 DAY, '10:00:00'),
                    TIMESTAMP(CURDATE() + INTERVAL 5 DAY, '10:00:00') + INTERVAL 90 MINUTE,    'CONFIRMED',   35.00),
    (3, 9, 5, 4, 5, TIMESTAMP(CURDATE(), '10:00:00'),
                    TIMESTAMP(CURDATE(), '10:00:00') + INTERVAL 30 MINUTE,                     'IN_PROGRESS', 40.00),
    (4, 7, 2, 5, 5, TIMESTAMP(CURDATE() - INTERVAL 10 DAY, '10:00:00'),
                    TIMESTAMP(CURDATE() - INTERVAL 10 DAY, '10:00:00') + INTERVAL 1440 MINUTE, 'COMPLETED',   30.00),
    (5, 8, 4, 3, 4, TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '10:00:00'),
                    TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '10:00:00') + INTERVAL 120 MINUTE,   'CANCELLED',   25.00);

-- Both reviews are on the COMPLETED reservation, one by each participant.
INSERT INTO reviews (id, reservation_id, author_id, target_user_id, target_company_id, rating, pet_behavior_rating, comment) VALUES
    (1, 4, 7, 5, NULL, 5, NULL, 'Murka grįžo laiminga, ačiū!'),
    (2, 4, 5, 7, NULL, 4, 5,    'Maloni šeimininkė, aiškios instrukcijos.');

-- Calendar demo: caretakers 4, 5, 6 work Monday-Friday 09:00-18:00 with a lunch break 13:00-14:00.
-- Tomas (4) can look after 2 animals at the same time; the others after 1 (NULL = 1).
UPDATE users SET max_concurrent_animals = 2 WHERE id = 4;
INSERT INTO work_hours (caretaker_id, day_of_week, start_time, end_time) VALUES
    (4,1,'09:00','18:00'),(4,2,'09:00','18:00'),(4,3,'09:00','18:00'),(4,4,'09:00','18:00'),(4,5,'09:00','18:00'),
    (5,1,'09:00','18:00'),(5,2,'09:00','18:00'),(5,3,'09:00','18:00'),(5,4,'09:00','18:00'),(5,5,'09:00','18:00'),
    (6,1,'09:00','18:00'),(6,2,'09:00','18:00'),(6,3,'09:00','18:00'),(6,4,'09:00','18:00'),(6,5,'09:00','18:00');
INSERT INTO work_breaks (caretaker_id, day_of_week, start_time, end_time) VALUES
    (4, NULL, '13:00', '14:00'), (5, NULL, '13:00', '14:00'), (6, NULL, '13:00', '14:00');
INSERT INTO time_off (caretaker_id, company_id, from_at, to_at, kind, note) VALUES
    (6, NULL, TIMESTAMP(CURDATE() + INTERVAL 60 DAY, '00:00:00'), TIMESTAMP(CURDATE() + INTERVAL 67 DAY, '00:00:00'), 'VACATION', 'Atostogos');

-- Execution report of the COMPLETED reservation 4 and of the IN_PROGRESS reservation 3
UPDATE reservations SET actual_start = start_at, actual_end = end_at,
       actions_description = 'Pamaitinta, išvalytas narvelis, pažaista.', fed = TRUE
 WHERE id = 4;
UPDATE reservations SET actual_start = start_at, actions_description = 'Apžiūra pradėta.' WHERE id = 3;
INSERT INTO incidents (reservation_id, reported_by, description) VALUES
    (3, 5, 'Gyvūnas buvo nervingas, todėl apžiūra užtruko.');

-- Messages: reservation 2 (owner 8, caretaker 4, manager 2 of company 1), reservation 4 (owner 7, caretaker 5)
INSERT INTO messages (reservation_id, sender_id, recipient_id, body, sent_at, read_at, edited_at) VALUES
    (2, 8, 4,    'Sveiki, Bimas bijo triukšmo. Ar galėtumėte atvykti ramiai?', NOW() - INTERVAL 2 HOUR, NOW() - INTERVAL 1 HOUR, NULL),
    (2, 4, 8,    'Sveiki, žinoma, viskas bus gerai.',                           NOW() - INTERVAL 50 MINUTE, NULL, NULL),
    (2, 2, NULL, 'Primename: atvykite 10 min. anksčiau.',                       NOW() - INTERVAL 20 MINUTE, NULL, NULL),
    (4, 7, 5,    'Ačiū, Murka pasiilgo namų!',                                  NOW() - INTERVAL 9 DAY, NOW() - INTERVAL 9 DAY, NULL);

-- Public comments (a tree): comment 1 has reply 2, which has reply 3; comment 4 is on a company profile
INSERT INTO provider_comments (id, caretaker_id, company_id, author_id, parent_id, body, created_at, edited_at, removed) VALUES
    (1, 5, NULL, 7, NULL, 'Ar Eglė prižiūri ir triušius?', NOW() - INTERVAL 3 DAY, NULL, FALSE),
    (2, 5, NULL, 5, 1,    'Taip, graužikus prižiūriu be problemų.', NOW() - INTERVAL 2 DAY, NULL, FALSE),
    (3, 5, NULL, 8, 2,    'Puiku, ačiū už atsakymą!', NOW() - INTERVAL 1 DAY, NULL, FALSE),
    (4, NULL, 1, 9, NULL, 'Kiek laiko trunka kailio kirpimas?', NOW() - INTERVAL 1 DAY, NULL, FALSE);
-- ============================================================
--  DEMO DATA END
-- ============================================================
