-- TACTIX_SUPABASE_E01. Run once in a single migration transaction.
-- No extension, scheduler, public API, application role or initial job.
SET LOCAL lock_timeout = '3s';
SET LOCAL statement_timeout = '15s';

CREATE SCHEMA tactix_e01;
REVOKE ALL ON SCHEMA tactix_e01 FROM PUBLIC, anon, authenticated, authenticator, service_role;
COMMENT ON SCHEMA tactix_e01 IS 'TACTIX_SUPABASE_E01 R1 / FC-MOBILE_27';

CREATE TABLE tactix_e01.jobs (
    job_id text PRIMARY KEY CHECK (job_id ~ '^[0-9a-f]{64}$'),
    event_id text NOT NULL UNIQUE CHECK (event_id ~ '^[0-9a-f]{64}$'),
    project text NOT NULL CHECK (project = 'FC-MOBILE_27'),
    task text NOT NULL CHECK (task ~ '^[A-Za-z0-9_-]{1,100}$'
                              AND task <> 'TACTIX_GOVERNANCE_AUTOMATION_E11'),
    revision bigint NOT NULL CHECK (revision > 0),
    mission_id text NOT NULL CHECK (mission_id ~ '^[A-Za-z0-9_-]{1,100}$'),
    sequence_no bigint NOT NULL CHECK (sequence_no >= 0),
    recipient text NOT NULL CHECK (recipient IN
        ('SUNNY','AEGIS','FORGE','PIXEL','SENTINEL','PULSE','SCOUT','VISION','KICK','NEXUS')),
    main_sha text NOT NULL CHECK (main_sha ~ '^[0-9a-f]{40}$'),
    head_sha text NOT NULL CHECK (head_sha ~ '^[0-9a-f]{40}$'),
    script_sha256 text NOT NULL CHECK (script_sha256 ~ '^[0-9a-f]{64}$'),
    payload_sha256 text NOT NULL CHECK (payload_sha256 ~ '^[0-9a-f]{64}$'),
    state text NOT NULL DEFAULT 'READY',
    fence bigint NOT NULL DEFAULT 0 CHECK (fence >= 0),
    worker text CHECK (worker ~ '^[A-Za-z0-9_-]{1,80}$'),
    lease_until timestamptz,
    receipt_sha256 text CHECK (receipt_sha256 ~ '^[0-9a-f]{64}$'),
    UNIQUE (project, task, revision),
    CHECK (
        (state = 'READY' AND worker IS NULL AND lease_until IS NULL)
        OR (state IN ('CLAIMED','RUNNING') AND worker IS NOT NULL AND lease_until IS NOT NULL)
        OR (state IN ('RECOVERY_REQUIRED','REVIEW') AND worker IS NOT NULL AND lease_until IS NULL)
    ),
    CHECK ((state = 'REVIEW') = (receipt_sha256 IS NOT NULL))
);

-- A timed-out job still blocks other writers until explicit recovery.
CREATE UNIQUE INDEX one_active_writer ON tactix_e01.jobs ((1))
    WHERE state IN ('CLAIMED','RUNNING','RECOVERY_REQUIRED');

CREATE TABLE tactix_e01.events (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_id text NOT NULL REFERENCES tactix_e01.jobs(job_id),
    event_type text NOT NULL CHECK (event_type IN
        ('ENQUEUE','CLAIM','ACK','HEARTBEAT','SUBMIT','RECOVER','REQUEUE')),
    fence bigint NOT NULL,
    worker text,
    occurred_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    evidence_sha256 text CHECK (evidence_sha256 ~ '^[0-9a-f]{64}$')
);
CREATE INDEX events_by_job ON tactix_e01.events (job_id, id);
ALTER TABLE tactix_e01.jobs ENABLE ROW LEVEL SECURITY;
ALTER TABLE tactix_e01.jobs FORCE ROW LEVEL SECURITY;
ALTER TABLE tactix_e01.events ENABLE ROW LEVEL SECURITY;
ALTER TABLE tactix_e01.events FORCE ROW LEVEL SECURITY;

-- A trusted caller must independently verify the GitHub source and admission.
-- Preserve the PR5 job key and the E15.3 event key. Only ASCII identifiers
-- and canonical integer counters enter either JSON array.
CREATE FUNCTION tactix_e01.enqueue(
    envelope jsonb, rev bigint, verified_main text, verified_head text,
    script_digest text, payload_digest text
) RETURNS text LANGUAGE plpgsql SECURITY INVOKER SET search_path = '' AS $$
DECLARE
    j tactix_e01.jobs%ROWTYPE;
    k text;
    e text;
    seq bigint;
BEGIN
    IF jsonb_typeof(envelope) IS DISTINCT FROM 'object'
        OR envelope - ARRAY['project','sender','recipient','main_sha','mission_id','task','sequence']
            IS DISTINCT FROM '{}'::jsonb
        OR EXISTS (
            SELECT FROM unnest(ARRAY['project','sender','recipient','main_sha','mission_id','task']) f
            WHERE jsonb_typeof(envelope -> f) IS DISTINCT FROM 'string'
        )
        OR envelope ->> 'sender' IS DISTINCT FROM 'ATLAS'
        OR envelope ->> 'project' IS DISTINCT FROM 'FC-MOBILE_27'
        OR envelope ->> 'main_sha' IS DISTINCT FROM verified_main
        OR jsonb_typeof(envelope -> 'sequence') IS DISTINCT FROM 'number'
        OR (envelope ->> 'sequence') !~ '^[0-9]+$'
    THEN
        RAISE EXCEPTION 'invalid envelope or stale source' USING ERRCODE = '22023';
    END IF;
    seq := (envelope ->> 'sequence')::bigint;
    k := encode(sha256(convert_to(format('["FC-MOBILE_27","%s",%s]',
        envelope ->> 'task', rev), 'UTF8')), 'hex');
    e := encode(sha256(convert_to(format('["FC-MOBILE_27","%s","%s",%s]',
        envelope ->> 'mission_id', envelope ->> 'task', seq), 'UTF8')), 'hex');

    INSERT INTO tactix_e01.jobs (job_id, event_id, project, task, revision, mission_id,
        sequence_no, recipient, main_sha, head_sha, script_sha256, payload_sha256)
    VALUES (k, e, envelope ->> 'project', envelope ->> 'task', rev, envelope ->> 'mission_id',
        seq, envelope ->> 'recipient', verified_main, verified_head, script_digest, payload_digest)
    -- A simultaneous replay can collide on any of the three unique indexes.
    -- Resolve all of them against the canonical job before accepting a replay.
    ON CONFLICT DO NOTHING;
    IF FOUND THEN
        INSERT INTO tactix_e01.events (job_id, event_type, fence) VALUES (k, 'ENQUEUE', 0);
    ELSE
        SELECT * INTO j FROM tactix_e01.jobs WHERE job_id = k;
        IF NOT FOUND OR
           (j.project, j.task, j.revision, j.event_id, j.mission_id, j.sequence_no,
            j.recipient, j.main_sha, j.head_sha, j.script_sha256, j.payload_sha256)
            IS DISTINCT FROM
           (envelope ->> 'project', envelope ->> 'task', rev, e, envelope ->> 'mission_id', seq,
            envelope ->> 'recipient', verified_main, verified_head, script_digest, payload_digest)
        THEN
            RAISE EXCEPTION 'revision conflict' USING ERRCODE = '23505';
        END IF;
    END IF;
    RETURN k;
END;
$$;

-- All lease/state changes take the same row lock before sampling server time.
-- Clients must pass freshly verified SHAs, recipient, worker and expected fence.
CREATE FUNCTION tactix_e01.transition(
    k text, op text, expected_fence bigint, actor text, worker_id text,
    verified_main text, verified_head text, script_digest text,
    ttl_seconds integer DEFAULT NULL, evidence text DEFAULT NULL
) RETURNS tactix_e01.jobs LANGUAGE plpgsql SECURITY INVOKER SET search_path = '' AS $$
DECLARE
    j tactix_e01.jobs%ROWTYPE;
    t timestamptz;
BEGIN
    SELECT * INTO STRICT j FROM tactix_e01.jobs WHERE job_id = k FOR UPDATE;
    t := clock_timestamp();
    IF (expected_fence, verified_main, verified_head, script_digest) IS DISTINCT FROM
       (j.fence, j.main_sha, j.head_sha, j.script_sha256)
       OR worker_id IS NULL OR worker_id !~ '^[A-Za-z0-9_-]{1,80}$'
       OR op IS NULL OR op NOT IN ('CLAIM','ACK','HEARTBEAT','SUBMIT','RECOVER','REQUEUE')
       OR (op IN ('CLAIM','HEARTBEAT')) <> (ttl_seconds IS NOT NULL)
       OR (ttl_seconds IS NOT NULL AND ttl_seconds NOT BETWEEN 1 AND 300)
       OR (op IN ('SUBMIT','REQUEUE')) <> (evidence IS NOT NULL)
       OR (evidence IS NOT NULL AND evidence !~ '^[0-9a-f]{64}$')
    THEN
        RAISE EXCEPTION 'stale binding or invalid transition arguments' USING ERRCODE = '22023';
    END IF;

    IF op IN ('RECOVER','REQUEUE') THEN
        IF actor IS DISTINCT FROM 'ATLAS' OR worker_id IS DISTINCT FROM j.worker THEN
            RAISE EXCEPTION 'recovery binding mismatch';
        END IF;
        IF op = 'RECOVER' AND j.state IN ('CLAIMED','RUNNING') AND j.lease_until <= t THEN
            j.state := 'RECOVERY_REQUIRED';
            j.lease_until := NULL;
        ELSIF op = 'REQUEUE' AND j.state = 'RECOVERY_REQUIRED' THEN
            -- Only after separate reconciliation of the previous attempt.
            j.state := 'READY';
            j.worker := NULL;
        ELSE
            RAISE EXCEPTION 'recovery not permitted';
        END IF;
        j.fence := j.fence + 1;
    ELSIF actor IS DISTINCT FROM j.recipient THEN
        RAISE EXCEPTION 'recipient mismatch';
    ELSIF op = 'CLAIM' AND j.state = 'READY' THEN
        j.worker := worker_id;
        j.fence := j.fence + 1;
        j.state := 'CLAIMED';
        j.lease_until := t + make_interval(secs => ttl_seconds);
    ELSIF worker_id IS DISTINCT FROM j.worker THEN
        RAISE EXCEPTION 'worker mismatch';
    ELSIF op = 'SUBMIT' AND j.state = 'REVIEW' AND j.receipt_sha256 = evidence THEN
        RETURN j;  -- ambiguous response after commit, no duplicate event
    ELSIF j.state NOT IN ('CLAIMED','RUNNING') OR j.lease_until <= t THEN
        RAISE EXCEPTION 'lease missing or expired';
    ELSIF op = 'ACK' AND j.state = 'CLAIMED' THEN
        j.state := 'RUNNING';
    ELSIF op = 'HEARTBEAT' THEN
        j.lease_until := greatest(j.lease_until, t + make_interval(secs => ttl_seconds));
    ELSIF op = 'SUBMIT' AND j.state = 'RUNNING' THEN
        j.state := 'REVIEW';
        j.receipt_sha256 := evidence;
        j.lease_until := NULL;
    ELSE
        RAISE EXCEPTION 'transition not permitted';
    END IF;

    UPDATE tactix_e01.jobs SET state = j.state, worker = j.worker, fence = j.fence,
        lease_until = j.lease_until, receipt_sha256 = j.receipt_sha256 WHERE job_id = k;
    INSERT INTO tactix_e01.events (job_id, event_type, fence, worker, evidence_sha256)
        VALUES (k, op, j.fence, worker_id, evidence);
    IF j.lease_until IS NOT NULL AND j.lease_until <= clock_timestamp() THEN
        RAISE EXCEPTION 'lease expired while writing';
    END IF;
    RETURN j;
END;
$$;

-- Keep the entire interface closed. There is deliberately no RLS allow policy.
REVOKE ALL ON ALL TABLES IN SCHEMA tactix_e01 FROM PUBLIC, anon, authenticated, authenticator, service_role;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA tactix_e01 FROM PUBLIC, anon, authenticated, authenticator, service_role;
REVOKE ALL ON ALL FUNCTIONS IN SCHEMA tactix_e01 FROM PUBLIC, anon, authenticated, authenticator, service_role;
