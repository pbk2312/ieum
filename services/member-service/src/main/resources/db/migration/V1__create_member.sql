CREATE TABLE members (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    nickname      VARCHAR(20)   NOT NULL,
    profile_image VARCHAR(2048) NULL,
    status        VARCHAR(20)   NOT NULL,
    version       BIGINT        NOT NULL,
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    PRIMARY KEY (id)
);

-- DB 기본 collation 은 대소문자를 구분하지 않아 서로 다른 외부 계정을 같은 값으로 본다
CREATE TABLE member_oauth_accounts (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    member_id        BIGINT       NOT NULL,
    provider         VARCHAR(20)  NOT NULL,
    provider_user_id VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL,
    created_at       DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_member_oauth_accounts_provider_user UNIQUE (provider, provider_user_id),
    INDEX idx_member_oauth_accounts_member_id (member_id),
    CONSTRAINT fk_member_oauth_accounts_member FOREIGN KEY (member_id) REFERENCES members (id)
);
