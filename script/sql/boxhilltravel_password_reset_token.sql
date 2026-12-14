-- #124: "forgot password" reset links. Only a hash of the token is stored.
CREATE TABLE customer_password_reset_token (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    user_id bigint NOT NULL COMMENT 'sys_user.user_id',
    token_hash varchar(64) NOT NULL COMMENT 'SHA-256 hash of the raw reset token',
    expire_time datetime NOT NULL COMMENT 'When this link stops working',
    used_time datetime DEFAULT NULL COMMENT 'When this link was used, if it was',
    create_dept bigint DEFAULT NULL,
    create_by bigint DEFAULT NULL,
    create_time datetime DEFAULT NULL,
    update_by bigint DEFAULT NULL,
    update_time datetime DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_token_hash (token_hash),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Customer "forgot password" reset tokens';
