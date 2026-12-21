-- 컨테이너 최초 초기화(빈 볼륨) 시에만 실행됨.
-- 이미 초기화된 볼륨에는 적용되지 않으므로 그 경우 README의 수동 생성 명령을 사용할 것.
CREATE DATABASE IF NOT EXISTS ticketing_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT ALL PRIVILEGES ON ticketing_test.* TO 'ticketing'@'%';
FLUSH PRIVILEGES;
