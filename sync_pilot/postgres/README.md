# TACTIX_SUPABASE_E01 · Private job coordination

The migration installs storage and two invoker functions in `tactix_e01`.
It creates no jobs, schedules, runtime connections, API grants or login roles.
It leaves the E11 governance process and the existing pilot journal alone.
The schema is not an authorization service. No agent or app has been connected.

## Boundary

A future trusted server must authenticate the caller, verify an independent
admission, fetch fresh GitHub refs and script digest, and check scope, expiry
and holds before **every** operation. Actor names and hashes are comparisons,
never credentials. A privileged database caller can bypass the state machine.
Do not issue administrator credentials to a worker or a client.
No API roles have access. Both tables enforce RLS without allow policies.
The existing mobile authentication and offline data paths stay unchanged.

## State and recovery

- `enqueue(envelope, revision, verified_main, verified_head, script_digest, payload_digest)`
  accepts exactly the E15.3 fields project, sender, recipient, main_sha,
  mission_id, task and sequence. Use positive integer revisions and nonnegative
  integer sequences. Job IDs use the pilot's SHA-256 over compact JSON
  `[project, task, revision]`. The independent event ID covers
  `[project, mission_id, task, sequence]`. Reusing an identity with changed
  content fails. Store digests only, never raw evidence.
- `transition(key, operation, fence, actor, worker, main, head, script, ttl, evidence)`
  locks a single job. The recipient claims with the current fence and a TTL
  of 1–300 seconds. CLAIM increments the fence. ACK moves CLAIMED to RUNNING.
  A heartbeat cannot revive an expired lease. Pass NULL for unused parameters.
  Use one short transaction per operation, commit, then check the result and
  remaining lease before work. Carry the fence into any future write target.
- SUBMIT stores a SHA-256 receipt and enters REVIEW. A repeated identical
  submission returns the same receipt. No automatic approval or completion.
  Read jobs and ordered events on an ambiguous response before retrying.
- One active or unreconciled job blocks another claim. Only the coordinator
  can request RECOVER with the previous worker and fence after expiry.
  RECOVERY_REQUIRED blocks all claims. Reconcile external effects first,
  then REQUEUE with the new fence and a digest of the reconciliation evidence.
  Both transitions increment the fence. No automatic retry or stale dispatch.
  Changed source bindings require separate reconciliation, never a blind replay.

## Verification and rollback

Use an unprivileged user, Python 3.12+, libpq and PostgreSQL server tools.
Install the hash-pinned test dependencies from `requirements-test.txt` in
a disposable environment. Run unittest discovery from the repository root
with `-s sync_pilot` and separately `-s sync_pilot/postgres`. Set `PG_BINDIR`
if pg_config is not available. The integration suite initializes its own
temporary loopback-only server with a random password and synthetic roles.
It never uses a Supabase URL or live application data.

Apply the up migration once, transactionally. Match the filename version
to the recorded migration history before any future CLI push. Do not repair
unrelated history. For a separately approved rollback, run
`supabase/rollback/tactix_e01_claims.sql` as a single corrective transaction.
It checks the schema marker and locks both tables. Any records, dependencies,
or conflicting locks stop the rollback. Never drop populated evidence.
