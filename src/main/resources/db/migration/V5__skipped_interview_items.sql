CREATE TABLE interview_item_new (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    interview_id    INTEGER NOT NULL REFERENCES interview(id) ON DELETE CASCADE,
    question_id     INTEGER REFERENCES question(id) ON DELETE SET NULL,
    topic_id        INTEGER REFERENCES topic(id) ON DELETE SET NULL,
    position        INTEGER NOT NULL,
    topic_name      TEXT NOT NULL,
    question_text   TEXT NOT NULL,
    question_answer TEXT NOT NULL DEFAULT '',
    difficulty      TEXT NOT NULL,
    verdict         TEXT CHECK (verdict IN ('PASS', 'FAIL', 'SKIP')),
    comment         TEXT NOT NULL DEFAULT '',
    answered_at     TEXT,
    UNIQUE (interview_id, position)
);

INSERT INTO interview_item_new
    (id, interview_id, question_id, topic_id, position, topic_name, question_text, question_answer,
     difficulty, verdict, comment, answered_at)
SELECT id, interview_id, question_id, topic_id, position, topic_name, question_text, question_answer,
       difficulty, verdict, comment, answered_at
FROM interview_item;

DROP TABLE interview_item;
ALTER TABLE interview_item_new RENAME TO interview_item;
CREATE INDEX idx_item_interview ON interview_item(interview_id);
CREATE INDEX idx_item_topic ON interview_item(topic_id);
