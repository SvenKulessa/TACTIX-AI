-- Manual, separate approval only. Run atomically as a corrective migration.
-- Abort on drift, live data, dependencies, or lack of unrestricted visibility.
SET LOCAL lock_timeout = '3s';
SET LOCAL row_security = off;
LOCK TABLE tactix_e01.jobs, tactix_e01.events IN ACCESS EXCLUSIVE MODE NOWAIT;
DO $$
BEGIN
    IF obj_description('tactix_e01'::regnamespace, 'pg_namespace')
           IS DISTINCT FROM 'TACTIX_SUPABASE_E01 R1 / FC-MOBILE_27'
       OR EXISTS (SELECT FROM tactix_e01.jobs)
       OR EXISTS (SELECT FROM tactix_e01.events)
    THEN
        RAISE EXCEPTION 'E01 is not an empty, identified installation';
    END IF;
END;
$$;
DROP FUNCTION tactix_e01.transition(text, text, bigint, text, text, text, text, text, integer, text);
DROP FUNCTION tactix_e01.enqueue(jsonb, bigint, text, text, text, text);
DROP TABLE tactix_e01.events;
DROP TABLE tactix_e01.jobs;
DROP SCHEMA tactix_e01;
