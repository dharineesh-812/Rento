-- Rento Universal Rental Marketplace v2.0
-- Creates isolated per-service schemas and least-privilege users (ADR-02).
-- Local development only; passwords are supplied via environment or dev defaults below.

CREATE DATABASE IF NOT EXISTS rento_auth
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS rento_core
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS rento_payment
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS rento_notification
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'rento_auth_user'@'%' IDENTIFIED BY 'rento_auth_dev';
CREATE USER IF NOT EXISTS 'rento_core_user'@'%' IDENTIFIED BY 'rento_core_dev';
CREATE USER IF NOT EXISTS 'rento_payment_user'@'%' IDENTIFIED BY 'rento_payment_dev';
CREATE USER IF NOT EXISTS 'rento_notification_user'@'%' IDENTIFIED BY 'rento_notification_dev';

GRANT ALL PRIVILEGES ON rento_auth.* TO 'rento_auth_user'@'%';
GRANT ALL PRIVILEGES ON rento_core.* TO 'rento_core_user'@'%';
GRANT ALL PRIVILEGES ON rento_payment.* TO 'rento_payment_user'@'%';
GRANT ALL PRIVILEGES ON rento_notification.* TO 'rento_notification_user'@'%';

FLUSH PRIVILEGES;
