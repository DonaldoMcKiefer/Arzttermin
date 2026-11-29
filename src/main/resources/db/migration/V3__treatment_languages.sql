CREATE TABLE practice_treatment_language (
    practice_id UUID NOT NULL,
    treatment_language VARCHAR(30) NOT NULL,
    PRIMARY KEY (practice_id, treatment_language),
    CONSTRAINT fk_practice_treatment_language_practice
        FOREIGN KEY (practice_id) REFERENCES practice (id) ON DELETE CASCADE,
    CONSTRAINT ck_practice_treatment_language CHECK (
        treatment_language IN ('GERMAN', 'ENGLISH', 'TURKISH', 'ARABIC', 'UKRAINIAN', 'RUSSIAN')
    )
);

-- Existing practices remain usable immediately after the migration.
INSERT INTO practice_treatment_language (practice_id, treatment_language)
SELECT id, 'GERMAN'
FROM practice;

-- Enrich the existing synthetic demo practices once without overwriting later user changes.
INSERT INTO practice_treatment_language (practice_id, treatment_language)
SELECT practice.id, seed.treatment_language
FROM practice
JOIN (VALUES
    ('praxis.haut', 'ENGLISH'),
    ('praxis.haut', 'TURKISH'),
    ('praxis.derma.friedrich', 'ENGLISH'),
    ('praxis.derma.friedrich', 'UKRAINIAN'),
    ('praxis.derma.invaliden', 'UKRAINIAN'),
    ('praxis.derma.invaliden', 'RUSSIAN'),
    ('praxis.derma.goerlitzer', 'TURKISH'),
    ('praxis.derma.goerlitzer', 'ARABIC'),
    ('praxis.ortho.spreebogen', 'ENGLISH'),
    ('praxis.ortho.spreebogen', 'RUSSIAN'),
    ('praxis.gyn.kreuzberg', 'TURKISH'),
    ('praxis.gyn.kreuzberg', 'ARABIC'),
    ('praxis.augen.mitte', 'ENGLISH'),
    ('praxis.augen.mitte', 'UKRAINIAN'),
    ('praxis.augen.mitte', 'RUSSIAN'),
    ('praxis.hno.prenzlauer', 'TURKISH'),
    ('praxis.hno.prenzlauer', 'ARABIC'),
    ('praxis.hausarzt.friedrich', 'ENGLISH'),
    ('praxis.hausarzt.friedrich', 'ARABIC'),
    ('praxis.hausarzt.friedrich', 'UKRAINIAN')
) AS seed(username, treatment_language)
    ON practice.username = seed.username
ON CONFLICT DO NOTHING;

ALTER TABLE search_request
    ADD COLUMN treatment_language VARCHAR(30);

ALTER TABLE search_request
    ADD CONSTRAINT ck_search_request_treatment_language CHECK (
        treatment_language IS NULL
        OR treatment_language IN ('GERMAN', 'ENGLISH', 'TURKISH', 'ARABIC', 'UKRAINIAN', 'RUSSIAN')
    );

UPDATE search_request
SET treatment_language = CASE patient_profile.username
    WHEN 'patient.anna' THEN 'GERMAN'
    WHEN 'patient.ben' THEN 'TURKISH'
    ELSE treatment_language
END
FROM patient_profile
WHERE search_request.patient_id = patient_profile.id
  AND search_request.treatment_language IS NULL
  AND patient_profile.username IN ('patient.anna', 'patient.ben');
