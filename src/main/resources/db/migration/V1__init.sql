CREATE TABLE topic (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    name        TEXT NOT NULL COLLATE NOCASE,
    description TEXT NOT NULL DEFAULT '',
    created_at  TEXT NOT NULL,
    updated_at  TEXT NOT NULL
);

CREATE UNIQUE INDEX idx_topic_name ON topic(name);

CREATE TABLE question (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    topic_id   INTEGER NOT NULL REFERENCES topic(id) ON DELETE CASCADE,
    text       TEXT NOT NULL,
    answer     TEXT NOT NULL DEFAULT '',
    notes      TEXT NOT NULL DEFAULT '',
    difficulty TEXT NOT NULL CHECK (difficulty IN ('JUNIOR','MIDDLE','SENIOR')),
    tags       TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE INDEX idx_question_topic ON question(topic_id);

CREATE TABLE interview (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    candidate_name TEXT NOT NULL,
    type           TEXT NOT NULL CHECK (type IN ('TOPIC','FULL')),
    status         TEXT NOT NULL CHECK (status IN ('IN_PROGRESS','COMPLETED')),
    topic_id       INTEGER REFERENCES topic(id) ON DELETE SET NULL,
    topics_label   TEXT NOT NULL DEFAULT '',
    note           TEXT NOT NULL DEFAULT '',
    started_at     TEXT NOT NULL,
    finished_at    TEXT
);

CREATE INDEX idx_interview_started ON interview(started_at);

CREATE TABLE interview_topic (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    interview_id    INTEGER NOT NULL REFERENCES interview(id) ON DELETE CASCADE,
    topic_id        INTEGER REFERENCES topic(id) ON DELETE SET NULL,
    topic_name      TEXT NOT NULL,
    requested_count INTEGER NOT NULL,
    question_count  INTEGER NOT NULL
);

CREATE INDEX idx_interview_topic ON interview_topic(interview_id);

CREATE TABLE interview_item (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    interview_id    INTEGER NOT NULL REFERENCES interview(id) ON DELETE CASCADE,
    question_id     INTEGER REFERENCES question(id) ON DELETE SET NULL,
    topic_id        INTEGER REFERENCES topic(id) ON DELETE SET NULL,
    position        INTEGER NOT NULL,
    topic_name      TEXT NOT NULL,
    question_text   TEXT NOT NULL,
    question_answer TEXT NOT NULL DEFAULT '',
    difficulty      TEXT NOT NULL,
    verdict         TEXT CHECK (verdict IN ('PASS', 'FAIL')),
    comment         TEXT NOT NULL DEFAULT '',
    answered_at     TEXT,
    UNIQUE (interview_id, position)
);

CREATE INDEX idx_item_interview ON interview_item(interview_id);
CREATE INDEX idx_item_topic ON interview_item(topic_id)
