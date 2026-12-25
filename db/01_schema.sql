-- =============================================================
-- 实验室设备借用管理系统 建库建表脚本
-- 依据：《数据库设计文档.md》V1.0
-- 要求：MySQL 8.x（InnoDB / utf8mb4 / utf8mb4_general_ci）
-- 说明：核心业务表仅逻辑外键；t_user_role / t_role_permission 使用物理外键
-- =============================================================

CREATE DATABASE IF NOT EXISTS lab_equipment_borrowing
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE lab_equipment_borrowing;

-- -------------------------------------------------------------
-- 1. t_user 用户表（M01）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_user;
CREATE TABLE t_user (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  login_no     VARCHAR(32)  NOT NULL COMMENT '学号/工号，唯一登录标识',
  password     VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
  real_name    VARCHAR(64)  NOT NULL COMMENT '姓名',
  phone        VARCHAR(20)  NULL COMMENT '联系电话',
  email        VARCHAR(128) NULL COMMENT '邮箱（预留邮件通知）',
  status       TINYINT      NOT NULL DEFAULT 1 COMMENT '0=禁用 1=正常',
  credit_score INT          NOT NULL DEFAULT 100 COMMENT '信用分（预留逾期信用分功能）',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '0=未删除 1=已删除（软删除）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_login_no (login_no),
  KEY idx_user_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '用户表';

-- -------------------------------------------------------------
-- 2. t_role 角色表（M01）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_role;
CREATE TABLE t_role (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_code   VARCHAR(32)  NOT NULL COMMENT '角色编码：ADMIN / USER',
  role_name   VARCHAR(64)  NOT NULL COMMENT '角色名称',
  description VARCHAR(255) NULL COMMENT '描述',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '角色表';

-- -------------------------------------------------------------
-- 3. t_permission 权限表（M01）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_permission;
CREATE TABLE t_permission (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  perm_code   VARCHAR(64)  NOT NULL COMMENT '权限编码，如 equipment:add',
  perm_name   VARCHAR(64)  NOT NULL COMMENT '权限名称',
  description VARCHAR(255) NULL COMMENT '描述',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_perm_code (perm_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '权限表';

-- -------------------------------------------------------------
-- 4. t_user_role 用户角色关联表（M01，物理外键）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_user_role;
CREATE TABLE t_user_role (
  id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id BIGINT NOT NULL COMMENT '用户 ID（FK→t_user）',
  role_id BIGINT NOT NULL COMMENT '角色 ID（FK→t_role）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_role (user_id, role_id),
  KEY idx_user_role_role (role_id),
  CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES t_user (id),
  CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES t_role (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '用户角色关联表';

-- -------------------------------------------------------------
-- 5. t_role_permission 角色权限关联表（M01，物理外键）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_role_permission;
CREATE TABLE t_role_permission (
  id            BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_id       BIGINT NOT NULL COMMENT '角色 ID（FK→t_role）',
  permission_id BIGINT NOT NULL COMMENT '权限 ID（FK→t_permission）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_perm (role_id, permission_id),
  KEY idx_role_perm_permission (permission_id),
  CONSTRAINT fk_role_perm_role FOREIGN KEY (role_id) REFERENCES t_role (id),
  CONSTRAINT fk_role_perm_perm FOREIGN KEY (permission_id) REFERENCES t_permission (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '角色权限关联表';

-- -------------------------------------------------------------
-- 6. t_equipment_category 设备分类表（M02）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_equipment_category;
CREATE TABLE t_equipment_category (
  id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
  parent_id     BIGINT      NOT NULL DEFAULT 0 COMMENT '父级分类 ID，0 表示顶级',
  category_name VARCHAR(64) NOT NULL COMMENT '分类名称',
  sort_no       INT         NOT NULL DEFAULT 0 COMMENT '排序号',
  create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_category_parent (parent_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '设备分类表';

-- -------------------------------------------------------------
-- 7. t_equipment 设备表（M02/M03）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_equipment;
CREATE TABLE t_equipment (
  id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
  equipment_no   VARCHAR(64)   NOT NULL COMMENT '设备编号，业务唯一',
  name           VARCHAR(128)  NOT NULL COMMENT '设备名称',
  model          VARCHAR(64)   NULL COMMENT '型号',
  brand          VARCHAR(64)   NULL COMMENT '品牌',
  category_id    BIGINT        NULL COMMENT '分类 ID（FK→t_equipment_category，逻辑外键）',
  serial_no      VARCHAR(64)   NULL COMMENT '序列号',
  purchase_date  DATE          NULL COMMENT '购置日期',
  price          DECIMAL(12,2) NULL COMMENT '价值（元）',
  location       VARCHAR(128)  NULL COMMENT '存放位置',
  image_url      VARCHAR(255)  NULL COMMENT '设备图片 URL',
  status         VARCHAR(32)   NOT NULL DEFAULT 'IN_STOCK' COMMENT '状态：IN_STOCK在库 BORROWED借出 RETURN_VERIFY_PENDING归还待验核 REPAIRING维修中 MAINTENANCE维护中 SCRAPPED报废',
  stock_quantity INT           NOT NULL DEFAULT 1 COMMENT '库存数量',
  qr_code        VARCHAR(128)  NULL COMMENT '二维码内容（预留扫码功能）',
  remark         VARCHAR(500)  NULL COMMENT '备注',
  create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  deleted        TINYINT       NOT NULL DEFAULT 0 COMMENT '0=未删除 1=已删除（软删除，保留历史借还记录）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_equipment_no (equipment_no),
  KEY idx_equipment_category (category_id),
  KEY idx_equipment_status (status),
  KEY idx_equipment_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '设备表';

-- -------------------------------------------------------------
-- 8. t_borrow_application 借用申请表（M04/M05）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_borrow_application;
CREATE TABLE t_borrow_application (
  id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  application_no    VARCHAR(32)  NOT NULL COMMENT '申请单号，业务唯一',
  user_id           BIGINT       NOT NULL COMMENT '申请人 ID（FK→t_user，逻辑外键）',
  equipment_id      BIGINT       NOT NULL COMMENT '设备 ID（FK→t_equipment，逻辑外键）',
  borrow_quantity   INT          NOT NULL DEFAULT 1 COMMENT '借用数量（≤ 设备库存）',
  expect_start_time DATETIME     NOT NULL COMMENT '预计开始时间',
  expect_end_time   DATETIME     NOT NULL COMMENT '预计结束时间（应还时间）',
  purpose           VARCHAR(500) NOT NULL COMMENT '用途说明',
  is_urgent         TINYINT      NOT NULL DEFAULT 0 COMMENT '是否急用申请：0普通 1急用（审批通过时需先释放归还待核验库存）',
  status            VARCHAR(32)  NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT草稿 PENDING待审批 APPROVED已通过 REJECTED已驳回 CANCELLED已取消',
  approver_id       BIGINT       NULL COMMENT '审批人 ID（FK→t_user，逻辑外键）',
  approve_time      DATETIME     NULL COMMENT '审批时间',
  approve_remark    VARCHAR(500) NULL COMMENT '审批意见（驳回必填）',
  approve_source    VARCHAR(16)  NOT NULL DEFAULT 'MANUAL' COMMENT '审批来源：MANUAL人工 AI智能',
  certify_time      DATETIME     NULL COMMENT 'AI 审批管理员认定时间',
  certify_remark    VARCHAR(500) NULL COMMENT 'AI 审批认定意见',
  summary           TEXT         NULL COMMENT 'AI 审批建议摘要（预留 AI 功能）',
  auto_evaluate_time DATETIME    NULL COMMENT 'AI 自动审批评估时间（标记是否已自动评估）',
  create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_application_no (application_no),
  KEY idx_app_user (user_id),
  KEY idx_app_equipment (equipment_id),
  KEY idx_app_status (status),
  KEY idx_app_user_status (user_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '借用申请表';

-- -------------------------------------------------------------
-- 9. t_borrow_record 借用记录表（M05/M06/M07）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_borrow_record;
CREATE TABLE t_borrow_record (
  id                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  application_id     BIGINT       NULL COMMENT '申请单 ID（FK→t_borrow_application，唯一；急用部分释放产生的拆分记录可为空）',
  user_id            BIGINT       NOT NULL COMMENT '借用人 ID（FK→t_user，逻辑外键）',
  equipment_id       BIGINT       NOT NULL COMMENT '设备 ID（FK→t_equipment，逻辑外键）',
  borrow_quantity    INT          NOT NULL DEFAULT 1 COMMENT '借用数量',
  borrowed_time      DATETIME     NOT NULL COMMENT '借出时间（审批通过时写入）',
  expect_return_time DATETIME     NOT NULL COMMENT '应还时间（取申请预计结束时间）',
  actual_return_time DATETIME     NULL COMMENT '实际归还时间（验核通过写入）',
  status             VARCHAR(32)  NOT NULL DEFAULT 'BORROWING' COMMENT '状态：BORROWING借用中 RETURN_VERIFY_PENDING归还待验核 RETURNED已归还 ABNORMAL异常',
  is_overdue         TINYINT      NOT NULL DEFAULT 0 COMMENT '0=未逾期 1=已逾期（定时任务标记）',
  last_remind_date   DATE         NULL COMMENT '最近提醒日期（防重复提醒）',
  verify_result      VARCHAR(32)  NULL COMMENT '验核结果：OK完好 DAMAGE损坏 LOST丢失',
  verify_user_id     BIGINT       NULL COMMENT '验核人 ID（FK→t_user，逻辑外键）',
  verify_time        DATETIME     NULL COMMENT '验核时间',
  verify_remark      VARCHAR(500) NULL COMMENT '验核备注',
  verify_source      VARCHAR(32)  NULL COMMENT '验核来源：URGENT_AI急用申请AI自动归还借出 MANUAL人工验核',
  create_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_record_application (application_id),
  KEY idx_record_user (user_id),
  KEY idx_record_equipment (equipment_id),
  KEY idx_record_status (status),
  KEY idx_record_due_overdue (status, is_overdue, expect_return_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '借用记录表';

-- -------------------------------------------------------------
-- 10. t_return_record 归还记录表（M06）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_return_record;
CREATE TABLE t_return_record (
  id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  borrow_record_id BIGINT       NOT NULL COMMENT '借用记录 ID（FK→t_borrow_record，逻辑外键）',
  return_user_id   BIGINT       NOT NULL COMMENT '归还登记人 ID（FK→t_user，逻辑外键）',
  return_time      DATETIME     NOT NULL COMMENT '归还登记时间（发起归还时写入）',
  return_condition      VARCHAR(32)  NULL COMMENT '归还状态声明：OK完好 DAMAGE破损（用户发起归还时填写）',
  return_condition_desc VARCHAR(500) NULL COMMENT '破损描述（声明破损时填写）',
  verify_user_id   BIGINT       NULL COMMENT '验核人 ID（FK→t_user，逻辑外键）',
  verify_result    VARCHAR(32)  NULL COMMENT '验核结果：OK/DAMAGE/LOST',
  verify_time      DATETIME     NULL COMMENT '验核时间',
  exception_desc   VARCHAR(500) NULL COMMENT '损坏/丢失说明',
  create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_return_borrow (borrow_record_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '归还记录表';

-- -------------------------------------------------------------
-- 11. t_repair_record 维修/报修记录表（M03）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_repair_record;
CREATE TABLE t_repair_record (
  id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  equipment_id     BIGINT       NOT NULL COMMENT '设备 ID（FK→t_equipment，逻辑外键）',
  borrow_record_id BIGINT       NULL COMMENT '来源借用记录 ID（FK→t_borrow_record，由归还验核异常自动生成时回填）',
  report_user_id   BIGINT       NOT NULL COMMENT '报修人 ID（FK→t_user，逻辑外键）',
  reason           VARCHAR(500) NOT NULL COMMENT '报修原因',
  status           VARCHAR(32)  NOT NULL DEFAULT 'REPAIRING' COMMENT 'REPAIRING维修中 FINISHED维修完成 SCRAPPED报废',
  repair_time      DATETIME     NULL COMMENT '维修完成时间',
  repair_result    VARCHAR(500) NULL COMMENT '维修结果说明',
  create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  KEY idx_repair_equipment (equipment_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '维修/报修记录表';

-- -------------------------------------------------------------
-- 12. t_overdue_reminder 逾期提醒记录表（M07）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_overdue_reminder;
CREATE TABLE t_overdue_reminder (
  id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  borrow_record_id BIGINT       NOT NULL COMMENT '借用记录 ID（FK→t_borrow_record，逻辑外键）',
  remind_type      VARCHAR(32)  NOT NULL COMMENT 'NEAR_EXPIRY临期 OVERDUE逾期 RECALL催还',
  remind_user_id   BIGINT       NULL COMMENT '被提醒人 ID（FK→t_user，空=管理员视角）',
  remind_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提醒时间',
  result           VARCHAR(255) NULL COMMENT '催还结果记录（如：已通知/已归还/无响应）',
  create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_remind_borrow (borrow_record_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '逾期提醒记录表';

-- -------------------------------------------------------------
-- 13. t_message 站内消息表（M09）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_message;
CREATE TABLE t_message (
  id          BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
  receiver_id BIGINT         NOT NULL COMMENT '接收人 ID（FK→t_user，逻辑外键）',
  title       VARCHAR(128)   NOT NULL COMMENT '消息标题',
  content     VARCHAR(1000)  NULL COMMENT '消息内容',
  msg_type    VARCHAR(32)    NOT NULL COMMENT 'APPROVE_RESULT审批结果 RETURN_NOTICE归还通知 OVERDUE_REMIND逾期 REMIND临期 RECALL催还',
  is_read     TINYINT        NOT NULL DEFAULT 0 COMMENT '0=未读 1=已读',
  create_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
  deleted     TINYINT        NOT NULL DEFAULT 0 COMMENT '0=未删除 1=已删除',
  PRIMARY KEY (id),
  KEY idx_msg_receiver (receiver_id, is_read)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '站内消息表';

-- -------------------------------------------------------------
-- 14. t_operation_log 操作日志表（M10）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_operation_log;
CREATE TABLE t_operation_log (
  id             BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
  operator_id    BIGINT         NOT NULL COMMENT '操作人 ID（FK→t_user）；定时任务等系统操作记录为内置 system 用户(id=999)',
  operator_name  VARCHAR(64)    NULL COMMENT '操作人姓名快照',
  operation_type VARCHAR(32)    NOT NULL COMMENT '操作类型：LOGIN/APPROVE/RETURN/REPAIR/SCRAP/EQUIPMENT_EDIT ...',
  target_type    VARCHAR(32)    NULL COMMENT '目标类型，如 EQUIPMENT/BORROW_APPLICATION',
  target_id      BIGINT         NULL COMMENT '目标主键',
  detail         VARCHAR(1000)  NULL COMMENT '操作详情',
  create_time    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (id),
  KEY idx_log_operator (operator_id),
  KEY idx_log_time (create_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '操作日志表';

-- -------------------------------------------------------------
-- 15. t_system_config 系统参数配置表（M10/M11）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_system_config;
CREATE TABLE t_system_config (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  config_key   VARCHAR(64)  NOT NULL COMMENT '配置键，业务唯一',
  config_value VARCHAR(500) NOT NULL COMMENT '配置值',
  description  VARCHAR(255) NULL COMMENT '配置说明',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_config_key (config_key)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '系统参数配置表';

-- -------------------------------------------------------------
-- 16. t_credit_deduction 信用分扣分记录表（信用分体系）
--     记录失信（归还声明与验核不符）、设备损坏、设备丢失等行为的扣分事件，
--     与逾期扣分共同构成用户当前信用分的扣减来源。
-- -------------------------------------------------------------
DROP TABLE IF EXISTS t_credit_deduction;
CREATE TABLE t_credit_deduction (
  id               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id          BIGINT       NOT NULL COMMENT '被扣分用户 ID（FK→t_user，逻辑外键）',
  borrow_record_id BIGINT       NOT NULL COMMENT '来源借用记录 ID（FK→t_borrow_record，逻辑外键）',
  deduction_type   VARCHAR(32)  NOT NULL COMMENT '扣分类型：MISMATCH 失信声明不符 / DAMAGE 设备损坏 / LOST 设备丢失',
  deduction_score  INT          NOT NULL COMMENT '本次扣分数值',
  reason           VARCHAR(255) NOT NULL COMMENT '扣分原因',
  create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '扣分时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_deduction_borrow_type (borrow_record_id, deduction_type),
  KEY idx_deduction_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '信用分扣分记录表';