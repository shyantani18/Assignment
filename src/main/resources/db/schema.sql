-- TalentFlow Candidate Service - PostgreSQL 16 Schema
-- Designed for correctness, normalized skill filtering, soft deletes, and future full-text search evolution.

CREATE TABLE IF NOT EXISTS skills (
    id           UUID PRIMARY KEY,
    name         VARCHAR(60) NOT NULL UNIQUE,
    display_name VARCHAR(60) NOT NULL
);

CREATE TABLE IF NOT EXISTS candidates (
    id                  UUID PRIMARY KEY,
    full_name           VARCHAR(150) NOT NULL,
    email               VARCHAR(254) NOT NULL,
    phone               VARCHAR(30),
    location            VARCHAR(120) NOT NULL,
    current_title       VARCHAR(150) NOT NULL,
    years_of_experience INTEGER      NOT NULL CHECK (years_of_experience >= 0 AND years_of_experience <= 60),
    status              VARCHAR(30)  NOT NULL,
    source              VARCHAR(30)  NOT NULL,
    expected_salary     NUMERIC(12, 2) CHECK (expected_salary IS NULL OR expected_salary >= 0),
    currency            VARCHAR(3)   NOT NULL DEFAULT 'USD',
    notice_period_days  INTEGER      CHECK (notice_period_days IS NULL OR (notice_period_days >= 0 AND notice_period_days <= 365)),
    resume_url          VARCHAR(500),
    notes               TEXT,
    deleted             BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMPTZ,
    version             BIGINT       NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS candidate_skills (
    candidate_id UUID NOT NULL REFERENCES candidates (id) ON DELETE CASCADE,
    skill_id     UUID NOT NULL REFERENCES skills (id) ON DELETE RESTRICT,
    PRIMARY KEY (candidate_id, skill_id)
);

-- Enforce case-insensitive email uniqueness among active (non-deleted) candidates.
-- Soft-deleted candidates can re-apply cleanly without violating the unique constraint.
CREATE UNIQUE INDEX IF NOT EXISTS uq_candidates_active_email
    ON candidates (LOWER(email))
    WHERE deleted = FALSE;

-- B-tree indexes supporting common filter & sort combinations on active records.
CREATE INDEX IF NOT EXISTS idx_candidates_active_status_created
    ON candidates (status, created_at DESC)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_candidates_active_location_lower
    ON candidates (LOWER(location))
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_candidates_active_experience
    ON candidates (years_of_experience)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_candidates_active_salary
    ON candidates (expected_salary)
    WHERE deleted = FALSE;

CREATE INDEX IF NOT EXISTS idx_candidates_active_source
    ON candidates (source)
    WHERE deleted = FALSE;

-- Reverse lookup index for fast skill-based filtering (skill_id -> candidate_id).
CREATE INDEX IF NOT EXISTS idx_candidate_skills_skill_id
    ON candidate_skills (skill_id, candidate_id);

-- Scale evolution notes (enable when table exceeds ~100k rows):
-- CREATE EXTENSION IF NOT EXISTS pg_trgm;
-- CREATE INDEX idx_candidates_search_trgm ON candidates
--     USING GIN ((LOWER(full_name || ' ' || email || ' ' || current_title)) gin_trgm_ops)
--     WHERE deleted = FALSE;
