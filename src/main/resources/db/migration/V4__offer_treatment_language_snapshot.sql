CREATE TABLE appointment_offer_treatment_language (
    appointment_offer_id UUID NOT NULL,
    treatment_language VARCHAR(30) NOT NULL,
    PRIMARY KEY (appointment_offer_id, treatment_language),
    CONSTRAINT fk_offer_treatment_language_offer
        FOREIGN KEY (appointment_offer_id) REFERENCES appointment_offer (id) ON DELETE CASCADE,
    CONSTRAINT ck_offer_treatment_language CHECK (
        treatment_language IN ('GERMAN', 'ENGLISH', 'TURKISH', 'ARABIC', 'UKRAINIAN', 'RUSSIAN')
    )
);

-- Preserve the language commitment for offers that predate this migration.
INSERT INTO appointment_offer_treatment_language (appointment_offer_id, treatment_language)
SELECT appointment_offer.id, practice_language.treatment_language
FROM appointment_offer
JOIN appointment_slot ON appointment_slot.id = appointment_offer.appointment_slot_id
JOIN practice_treatment_language practice_language
    ON practice_language.practice_id = appointment_slot.practice_id;

-- A requested language is the minimum binding commitment even if a practice profile
-- was changed while an older offer was still pending.
INSERT INTO appointment_offer_treatment_language (appointment_offer_id, treatment_language)
SELECT appointment_offer.id, search_request.treatment_language
FROM appointment_offer
JOIN search_request ON search_request.id = appointment_offer.search_request_id
WHERE search_request.treatment_language IS NOT NULL
ON CONFLICT DO NOTHING;
