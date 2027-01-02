-- event_date 와 start_time 은 한국 시간이다. 시간을 정하지 않은 후보는 start_time 이 NULL 이다
-- UNIQUE 는 NULL 을 서로 다른 값으로 보므로 후보의 중복은 모임 행을 잠그고 코드로 막는다
CREATE TABLE schedule_candidates (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    gathering_id BIGINT      NOT NULL,
    event_date   DATE        NOT NULL,
    start_time   TIME        NULL,
    proposer_id  BIGINT      NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    confirmed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    INDEX idx_schedule_candidates_gathering_id (gathering_id),
    CONSTRAINT fk_schedule_candidates_gathering FOREIGN KEY (gathering_id) REFERENCES gatherings (id)
);

CREATE TABLE schedule_votes (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    candidate_id BIGINT      NOT NULL,
    member_id    BIGINT      NOT NULL,
    voted_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_schedule_votes_candidate_member UNIQUE (candidate_id, member_id),
    CONSTRAINT fk_schedule_votes_candidate FOREIGN KEY (candidate_id) REFERENCES schedule_candidates (id)
);
