#!/bin/bash
# 데이터 볼륨이 비어 있을 때만 MySQL 이미지가 실행한다
set -euo pipefail

create_service_database() {
    local database="$1" username="$2" password="$3"

    MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=socket -uroot <<SQL
CREATE DATABASE IF NOT EXISTS \`${database}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '${username}'@'%' IDENTIFIED BY '${password}';
GRANT ALL PRIVILEGES ON \`${database}\`.* TO '${username}'@'%';
SQL
}

create_service_database ieum_member "$MEMBER_DB_USERNAME" "$MEMBER_DB_PASSWORD"
create_service_database ieum_planning "$PLANNING_DB_USERNAME" "$PLANNING_DB_PASSWORD"
