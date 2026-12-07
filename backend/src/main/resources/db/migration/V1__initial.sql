CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE residents (
  id UUID PRIMARY KEY,
  full_name VARCHAR(100) NOT NULL,
  email_ciphertext TEXT NOT NULL,
  email_lookup VARCHAR(64) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(12) NOT NULL CHECK (role IN ('RESIDENT','ADMIN')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE parking_spots (
  id UUID PRIMARY KEY,
  label VARCHAR(24) NOT NULL UNIQUE,
  level VARCHAR(40) NOT NULL DEFAULT 'Ground level',
  owner_id UUID REFERENCES residents(id) ON DELETE RESTRICT,
  active BOOLEAN NOT NULL DEFAULT true,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_spots_owner ON parking_spots(owner_id);

CREATE TABLE availability_windows (
  id UUID PRIMARY KEY,
  spot_id UUID NOT NULL REFERENCES parking_spots(id) ON DELETE RESTRICT,
  starts_at TIMESTAMPTZ NOT NULL,
  ends_at TIMESTAMPTZ NOT NULL,
  active BOOLEAN NOT NULL DEFAULT true,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ck_availability_time CHECK (ends_at > starts_at),
  CONSTRAINT ex_spot_availability_overlap EXCLUDE USING gist
    (spot_id WITH =, tstzrange(starts_at, ends_at, '[)') WITH &&)
    WHERE (active = true)
);
CREATE INDEX ix_availability_future ON availability_windows(ends_at);

CREATE TABLE reservations (
  id UUID PRIMARY KEY,
  availability_id UUID NOT NULL REFERENCES availability_windows(id) ON DELETE RESTRICT,
  spot_id UUID NOT NULL REFERENCES parking_spots(id) ON DELETE RESTRICT,
  booked_by_id UUID NOT NULL REFERENCES residents(id) ON DELETE RESTRICT,
  starts_at TIMESTAMPTZ NOT NULL,
  ends_at TIMESTAMPTZ NOT NULL,
  status VARCHAR(12) NOT NULL CHECK (status IN ('ACTIVE','CANCELLED')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ck_reservation_time CHECK (ends_at > starts_at),
  CONSTRAINT ex_spot_reservation_overlap EXCLUDE USING gist
    (spot_id WITH =, tstzrange(starts_at, ends_at, '[)') WITH &&)
    WHERE (status = 'ACTIVE')
);
CREATE INDEX ix_reservation_user ON reservations(booked_by_id, ends_at);
CREATE INDEX ix_reservation_availability ON reservations(availability_id, status);

CREATE TABLE invitations (
  id UUID PRIMARY KEY,
  code_lookup VARCHAR(64) NOT NULL UNIQUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ NOT NULL,
  used_by UUID REFERENCES residents(id) ON DELETE RESTRICT
);

CREATE TABLE audit_events (
  id UUID PRIMARY KEY,
  actor_id UUID REFERENCES residents(id) ON DELETE SET NULL,
  event_type VARCHAR(60) NOT NULL,
  subject_id UUID,
  occurred_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_latest ON audit_events(occurred_at DESC);

-- The application login has DML privileges, never DDL or database superuser rights.
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO repark_app;
