\pset pager off
\pset border 2
\pset null '(null)'

SELECT now() AT TIME ZONE 'UTC' AS captured_at_utc,
       current_database() AS database_name,
       version() AS postgres_version;

SELECT datname,
       numbackends,
       xact_commit,
       xact_rollback,
       blks_read,
       blks_hit,
       tup_returned,
       tup_fetched,
       tup_inserted,
       tup_updated,
       tup_deleted,
       deadlocks,
       temp_files,
       temp_bytes
FROM pg_stat_database
WHERE datname = current_database();

SELECT relname,
       n_live_tup,
       n_dead_tup,
       seq_scan,
       idx_scan,
       n_tup_ins,
       n_tup_upd,
       n_tup_del
FROM pg_stat_user_tables
ORDER BY relname;

SELECT (SELECT count(*) FROM patient_profile) AS patients,
       (SELECT count(*) FROM practice) AS practices,
       (SELECT count(*) FROM search_request) AS search_requests,
       (SELECT count(*) FROM appointment_slot) AS appointment_slots,
       (SELECT count(*) FROM appointment_offer) AS appointment_offers,
       (SELECT count(*) FROM booking) AS bookings,
       (SELECT count(*) FROM portal_fee) AS portal_fees,
       (SELECT count(*) FROM user_session_audit) AS session_audits,
       (SELECT count(*) FROM portal_user_account) AS registered_portal_users;

SELECT state,
       wait_event_type,
       wait_event,
       count(*) AS connections
FROM pg_stat_activity
WHERE datname = current_database()
GROUP BY state, wait_event_type, wait_event
ORDER BY state, wait_event_type, wait_event;
