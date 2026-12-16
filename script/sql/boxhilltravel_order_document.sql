-- #124: vouchers and travel documents attached to an order, stored via sys_oss.
CREATE TABLE holidays_order_document (
    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    order_id bigint NOT NULL COMMENT 'holidays_order.id',
    oss_id bigint NOT NULL COMMENT 'sys_oss.oss_id',
    label varchar(100) DEFAULT NULL COMMENT 'e.g. "E-ticket", "Visa invitation letter"',
    document_type varchar(30) DEFAULT NULL COMMENT 'e.g. VOUCHER, TICKET, VISA, OTHER',
    create_dept bigint DEFAULT NULL,
    create_by bigint DEFAULT NULL,
    create_time datetime DEFAULT NULL,
    update_by bigint DEFAULT NULL,
    update_time datetime DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_order_id (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Order vouchers and travel documents';
