ALTER TABLE question ADD COLUMN external_id TEXT;

CREATE UNIQUE INDEX idx_question_external ON question(topic_id, external_id);
