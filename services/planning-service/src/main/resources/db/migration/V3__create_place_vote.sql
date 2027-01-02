-- proposer_id, member_id 는 member-service 의 회원 ID 라서 외래 키를 걸 수 없다
-- 같은 장소인지는 링크와 이름을 함께 봐야 알 수 있어 모임 행을 잠그고 코드로 막는다
CREATE TABLE place_candidates (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    meetup_id    BIGINT       NOT NULL,
    name         VARCHAR(50)  NOT NULL,
    map_url      VARCHAR(500) NULL,
    memo         VARCHAR(100) NULL,
    proposer_id  BIGINT       NOT NULL,
    created_at   DATETIME(6)  NOT NULL,
    confirmed_at DATETIME(6)  NULL,
    PRIMARY KEY (id),
    INDEX idx_place_candidates_meetup_id (meetup_id),
    CONSTRAINT fk_place_candidates_meetup FOREIGN KEY (meetup_id) REFERENCES meetups (id)
);

CREATE TABLE place_votes (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    candidate_id BIGINT      NOT NULL,
    member_id    BIGINT      NOT NULL,
    voted_at     DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_place_votes_candidate_member UNIQUE (candidate_id, member_id),
    CONSTRAINT fk_place_votes_candidate FOREIGN KEY (candidate_id) REFERENCES place_candidates (id)
);
