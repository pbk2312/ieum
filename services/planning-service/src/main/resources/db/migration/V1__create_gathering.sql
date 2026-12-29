-- owner_id 와 member_id 는 member-service 의 회원 ID 라서 외래 키를 걸 수 없다
-- DB 기본 collation 은 대소문자를 구분하지 않아 서로 다른 초대 코드를 같은 값으로 본다
CREATE TABLE gatherings (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(30)  NOT NULL,
    description VARCHAR(500) NULL,
    owner_id    BIGINT       NOT NULL,
    invite_code VARCHAR(22)  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_gatherings_invite_code UNIQUE (invite_code)
);

CREATE TABLE gathering_participants (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    gathering_id BIGINT      NOT NULL,
    member_id    BIGINT      NOT NULL,
    joined_at    DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_gathering_participants_gathering_member UNIQUE (gathering_id, member_id),
    INDEX idx_gathering_participants_member_id (member_id),
    CONSTRAINT fk_gathering_participants_gathering FOREIGN KEY (gathering_id) REFERENCES gatherings (id)
);
