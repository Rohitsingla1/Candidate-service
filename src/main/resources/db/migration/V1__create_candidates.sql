CREATE TABLE candidates (
    id                  UUID         PRIMARY KEY,
    first_name          VARCHAR(100) NOT NULL,
    last_name           VARCHAR(100) NOT NULL,
    email               VARCHAR(254) NOT NULL,
    phone               VARCHAR(20),
    current_title       VARCHAR(150),
    current_company     VARCHAR(150),
    location            VARCHAR(150),
    years_of_experience DOUBLE PRECISION NOT NULL,
    notice_period_days  INTEGER,
    status              VARCHAR(20)  NOT NULL,
    version             BIGINT       NOT NULL DEFAULT 0,
    created_at          TIMESTAMP    NOT NULL,
    updated_at          TIMESTAMP    NOT NULL,
    CONSTRAINT uk_candidates_email UNIQUE (email),
    CONSTRAINT ck_candidates_status CHECK (status IN ('NEW','SCREENING','INTERVIEWING','OFFERED','HIRED','REJECTED')),
    CONSTRAINT ck_candidates_experience CHECK (years_of_experience >= 0)
);

CREATE TABLE candidate_skills (
    candidate_id UUID        NOT NULL,
    skill        VARCHAR(60) NOT NULL,
    PRIMARY KEY (candidate_id, skill),
    CONSTRAINT fk_candidate_skills_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id) ON DELETE CASCADE
);

-- Indexes chosen for the filters the API exposes.
CREATE INDEX idx_candidates_status     ON candidates (status);
CREATE INDEX idx_candidates_location   ON candidates (location);
CREATE INDEX idx_candidates_experience ON candidates (years_of_experience);
CREATE INDEX idx_candidates_created_at ON candidates (created_at);
CREATE INDEX idx_candidate_skills_skill ON candidate_skills (skill, candidate_id);
