ALTER TABLE search_request
    ADD COLUMN availability_mode VARCHAR(30) NOT NULL DEFAULT 'SPECIFIC_DATES',
    ADD COLUMN range_date_from DATE,
    ADD COLUMN range_date_to DATE,
    ADD COLUMN range_time_from TIME WITHOUT TIME ZONE,
    ADD COLUMN range_time_to TIME WITHOUT TIME ZONE;

ALTER TABLE search_request
    ADD CONSTRAINT ck_search_request_availability_mode CHECK (
        availability_mode IN ('SPECIFIC_DATES', 'DATE_RANGE')
    ),
    ADD CONSTRAINT ck_search_request_date_range CHECK (
        (
            availability_mode = 'SPECIFIC_DATES'
            AND range_date_from IS NULL
            AND range_date_to IS NULL
            AND range_time_from IS NULL
            AND range_time_to IS NULL
        )
        OR
        (
            availability_mode = 'DATE_RANGE'
            AND range_date_from IS NOT NULL
            AND range_date_to IS NOT NULL
            AND range_date_to >= range_date_from
            AND range_date_to - range_date_from < 90
            AND range_time_from IS NOT NULL
            AND range_time_to IS NOT NULL
            AND range_time_to > range_time_from
        )
    );

CREATE TABLE search_request_weekday (
    search_request_id UUID NOT NULL,
    weekday VARCHAR(20) NOT NULL,
    PRIMARY KEY (search_request_id, weekday),
    CONSTRAINT fk_search_request_weekday_request
        FOREIGN KEY (search_request_id) REFERENCES search_request (id) ON DELETE CASCADE,
    CONSTRAINT ck_search_request_weekday CHECK (
        weekday IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')
    )
);
