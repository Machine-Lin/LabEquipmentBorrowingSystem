-- =============================================================
-- 实验室设备借用管理系统 初始化数据脚本
-- 依据：《数据库设计文档.md》V1.0 第5章
-- 要求：先执行 01_schema.sql 建库建表后再执行本脚本
-- 说明：角色、权限、管理员、system账号、分类、系统参数
-- =============================================================

USE lab_equipment_borrowing;

-- -------------------------------------------------------------
-- 1. 角色数据（t_role）
-- -------------------------------------------------------------
INSERT INTO t_role (id, role_code, role_name, description) VALUES
  (1, 'ADMIN', '管理员',   '拥有全部功能权限的管理员'),
  (2, 'USER',  '普通用户', '设备使用者');

-- -------------------------------------------------------------
-- 2. 权限数据（t_permission）
-- 与《数据库设计文档 5.1 权限清单》、《接口设计文档 权限列》一一对应
-- -------------------------------------------------------------
INSERT INTO t_permission (id, perm_code, perm_name, description) VALUES
  (1,  'equipment:view',      '查看设备',     '查看设备列表与详情'),
  (2,  'equipment:add',       '新增设备',     '登记新设备'),
  (3,  'equipment:edit',      '编辑设备',     '编辑设备档案与报修/维修完成'),
  (4,  'equipment:delete',    '删除/报废设备', '删除或报废设备'),
  (5,  'equipment:category',  '分类管理',     '设备分类增删改'),
  (6,  'equipment:import',    '批量导入',     '设备台账批量导入'),
  (7,  'equipment:export',    '导出设备台账', '设备台账导出'),
  (8,  'borrow:create',       '发起借用申请', '创建/编辑/提交借用申请及查看我的申请'),
  (9,  'borrow:cancel',       '取消申请',     '取消借用申请'),
  (10, 'borrow:view',         '查看借用记录', '查看借用/归还记录'),
  (11, 'borrow:approve',      '审批借用申请', '审批通过/驳回'),
  (12, 'user:manage',         '用户与角色管理', '用户、角色、权限管理'),
  (13, 'return:register',     '归还登记',     '普通用户发起归还'),
  (14, 'return:verify',       '归还验核',     '管理员归还验核与异常登记'),
  (15, 'overdue:remind',      '逾期提醒与催还', '逾期汇总、提醒、催还'),
  (16, 'statistics:view',     '查看统计报表', '统计报表查看与导出'),
  (17, 'message:view',        '查看消息',     '站内消息查看'),
  (18, 'system:config',       '系统参数配置', '系统参数配置'),
  (19, 'log:view',            '查看操作日志', '操作日志查看');

-- -------------------------------------------------------------
-- 3. 角色权限分配（t_role_permission）
-- ADMIN：全部权限（1~19）
-- USER ：equipment:view、borrow:create、borrow:cancel、borrow:view、return:register、message:view
-- -------------------------------------------------------------
INSERT INTO t_role_permission (role_id, permission_id)
SELECT 1, id FROM t_permission;

INSERT INTO t_role_permission (role_id, permission_id)
SELECT 2, id FROM t_permission
WHERE perm_code IN ('equipment:view','borrow:create','borrow:cancel','borrow:view','return:register','message:view');

-- -------------------------------------------------------------
-- 4. 内置账号（t_user / t_user_role）
-- admin（id=1，角色 ADMIN）；system（id=999，仅登记供定时任务写审计日志）
-- 注意：password 为 BCrypt 密文。admin 初始明文密码 Admin@123，
--       首个 {bcrypt}$2a$10$... 为示意密文，正式环境必须由后端启动时注入真实 BCrypt 值，
--       或执行以下占位密文（对应明文 Admin@123 的自行生成值）：
-- -------------------------------------------------------------
INSERT INTO t_user (id, login_no, password, real_name, phone, email, status, credit_score, deleted) VALUES
  (1,   'admin',  '{bcrypt}$2a$10$fYEDe3Qzzw/77I6xqX09ducEoi8l6ZyZh4LQEOTAeHG0YF2tO6vB2', '系统管理员', '13800000000', 'admin@example.com', 1, 100, 0),
  (999, 'system', 'disabled', '系统任务', NULL, NULL, 1, 100, 0);

INSERT INTO t_user_role (user_id, role_id) VALUES (1, 1);

-- -------------------------------------------------------------
-- 5. 设备分类种子数据（t_equipment_category，树形多级）
-- -------------------------------------------------------------
INSERT INTO t_equipment_category (id, parent_id, category_name, sort_no) VALUES
  (1,  0, '电子测量仪器',     1),
  (2,  1, '示波器',           1),
  (3,  1, '万用表',           2),
  (4,  1, '信号发生器',       3),
  (5,  0, '开发板/嵌入式',    2),
  (6,  0, '计算机与周边',     3),
  (7,  6, '笔记本',           1),
  (8,  6, '显示器',           2),
  (9,  0, '网络与通信设备',   4),
  (10, 0, '其他',             99);

-- -------------------------------------------------------------
-- 6. 系统参数种子数据（t_system_config）
-- -------------------------------------------------------------
INSERT INTO t_system_config (config_key, config_value, description) VALUES
  ('remind_days',         '1',     '临期提醒天数 N（默认提前1天）'),
  ('max_borrow_days',     '14',    '单次最长借用时限（天）'),
  ('max_borrow_count',    '5',     '同用户同时借用数量上限'),
  ('overdue_daily_fee',   '0',     '逾期每日费用（0=不收费）'),
  ('default_role',        'USER',  '新注册用户默认角色'),
  ('mail_enabled',        'false', '是否启用邮件通知'),
  ('overdue_check_time',  '09:00', '每日逾期检测定时时间'),
  ('ai_enabled',          'false', '是否启用 AI 智能审批建议'),
  ('ai_base_url',         'https://api.deepseek.com/v1', 'AI 接口地址（默认 DeepSeek）'),
  ('ai_model',            'deepseek-chat', 'AI 模型名称'),
  ('ai_api_key',          '',      'AI 接口密钥（敏感字段，仅管理员配置）'),
  ('ai_auto_approve_enabled', 'false', '是否启用 AI 自动审批（急用临期申请）'),
  ('ai_auto_approve_minutes', '30', 'AI 自动审批提前触发分钟数（距借用开始时间）'),
  ('credit_full_score', '100', '信用分基础分（默认100）'),
  ('credit_deduct_per_overdue', '10', '每次逾期扣分（默认10）'),
  ('credit_deduct_mismatch', '10', '归还声明与验核不符每次扣分（默认10）'),
  ('credit_deduct_damage', '20', '设备损坏责任每次扣分（默认20）'),
  ('credit_deduct_lost', '50', '设备丢失责任每次扣分（默认50）'),
  ('credit_restore_days', '45', '违规扣分恢复天数（超过该天数自动恢复，记录保留）'),
  ('urgent_verify_min_credit', '80', '急用归还核验最低信用分（默认80）'),
  ('urgent_verify_returner_min_credit', '80', '急用归还核验归还人最低信用分（默认80）');