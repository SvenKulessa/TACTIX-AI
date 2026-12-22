-- Isolated TACTIX AI PostgreSQL / Supabase Schema (strictly separated from CAPITAL-AI)
-- Apply ONLY after verifying a dedicated project/database in AIFINANCIAL org.

create table if not exists player_identity (
  id text primary key,
  canonical_name text not null,
  height_cm int,
  age int,
  created_at timestamptz not null default now()
);

create table if not exists card_version (
  id text primary key,
  player_identity_id text not null references player_identity(id),
  program_event text not null,
  primary_position text not null,
  alt_positions text[] not null default '{}',
  base_ovr int not null,
  rank_level int not null default 0,
  training_level int not null default 0,
  pace int, shooting int, passing int, dribbling int, defending int, physical int,
  weak_foot int, skill_moves int,
  source text not null,
  observed_at timestamptz not null default now(),
  confidence real not null check (confidence >= 0 and confidence <= 1),
  verification_status text not null check (verification_status in ('VERIFIED','IMPORTED','MANUAL','INFERRED','DEMO','NOT_PROVEN'))
);

create table if not exists squad_snapshot (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null,
  name text not null,
  formation text not null,
  team_ovr int not null,
  chemistry_note text,
  created_at timestamptz not null default now()
);

alter table squad_snapshot enable row level security;
create policy "squad_owner_isolation" on squad_snapshot
  for all using (auth.uid() = owner_id) with check (auth.uid() = owner_id);

create table if not exists training_session (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null,
  drill_key text not null,
  duration_minutes int not null,
  confidence_score real,
  completed boolean not null default false,
  logged_at timestamptz not null default now()
);

alter table training_session enable row level security;
create policy "training_owner_isolation" on training_session
  for all using (auth.uid() = owner_id) with check (auth.uid() = owner_id);
