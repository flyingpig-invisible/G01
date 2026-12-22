-- ============================================================
-- 智能知识库问答平台 数据库结构
-- 适用：MySQL 8.x
-- 空库一次执行即可：CREATE DATABASE ... 后 source 本文件
-- ============================================================

CREATE DATABASE IF NOT EXISTS kb_platform DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE kb_platform;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS qa_message;
DROP TABLE IF EXISTS qa_session;
DROP TABLE IF EXISTS qa_feedback;
DROP TABLE IF EXISTS status_change_log;
DROP TABLE IF EXISTS handle_record;
DROP TABLE IF EXISTS qa_ticket;
DROP TABLE IF EXISTS document_chunk;
DROP TABLE IF EXISTS kb_document;
DROP TABLE IF EXISTS chronic_disease;
DROP TABLE IF EXISTS sys_user;
SET FOREIGN_KEY_CHECKS = 1;

-- ------------------------------------------------------------
-- 1. 用户表
-- ------------------------------------------------------------
CREATE TABLE sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(32)  NOT NULL COMMENT '登录名',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 密文',
    real_name   VARCHAR(32)  NOT NULL COMMENT '姓名',
    role_code   VARCHAR(16)  NOT NULL COMMENT '角色：PATIENT/DOCTOR/ADMIN',
    department  VARCHAR(32)  DEFAULT NULL COMMENT '科室（医生注册时必填，如 心血管内科、内分泌科）',
    phone       VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 禁用',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username),
    KEY idx_user_role_status (role_code, status)
) ENGINE = InnoDB COMMENT = '用户表';

-- ------------------------------------------------------------
-- 2. 慢性病分类表（主数据）
-- ------------------------------------------------------------
CREATE TABLE chronic_disease (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    disease_code  VARCHAR(32)  NOT NULL COMMENT '疾病编码',
    disease_name  VARCHAR(64)  NOT NULL COMMENT '疾病名称',
    description   VARCHAR(255) DEFAULT NULL COMMENT '说明',
    sort_no       INT          NOT NULL DEFAULT 99 COMMENT '排序',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_disease_code (disease_code),
    KEY idx_disease_status (status)
) ENGINE = InnoDB COMMENT = '慢性病分类表';

-- ------------------------------------------------------------
-- 3. 知识资料表（主数据）
-- ------------------------------------------------------------
CREATE TABLE kb_document (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    disease_id     BIGINT        NOT NULL COMMENT '所属疾病',
    title          VARCHAR(128)  NOT NULL COMMENT '标题',
    file_path      VARCHAR(255)  NOT NULL COMMENT '本地文件相对路径（相对上传目录）',
    file_name      VARCHAR(255)  NOT NULL COMMENT '原始文件名',
    file_size      BIGINT        NOT NULL DEFAULT 0 COMMENT '文件字节数',
    file_hash      CHAR(64)      NOT NULL COMMENT '文件内容 SHA-256，防止重复上传',
    source         VARCHAR(255)  DEFAULT NULL COMMENT '资料来源',
    uploader_id    BIGINT        NOT NULL COMMENT '上传人',
    status         VARCHAR(16)   NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PENDING/PUBLISHED/REJECTED/OFFLINE',
    reject_reason  VARCHAR(255)  DEFAULT NULL COMMENT '驳回原因',
    published_at   DATETIME      DEFAULT NULL COMMENT '发布时间',
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version        INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    PRIMARY KEY (id),
    KEY idx_doc_disease (disease_id),
    KEY idx_doc_status (status),
    KEY idx_doc_uploader (uploader_id),
    UNIQUE KEY uk_doc_file_hash (file_hash),
    CONSTRAINT fk_doc_disease FOREIGN KEY (disease_id) REFERENCES chronic_disease (id),
    CONSTRAINT fk_doc_uploader FOREIGN KEY (uploader_id) REFERENCES sys_user (id)
) ENGINE = InnoDB COMMENT = '知识资料表';

-- ------------------------------------------------------------
-- 4. 资料切片表（AI 检索单元）
-- ------------------------------------------------------------
CREATE TABLE document_chunk (
    id           BIGINT   NOT NULL AUTO_INCREMENT,
    document_id  BIGINT   NOT NULL COMMENT '所属资料',
    chunk_no     INT      NOT NULL COMMENT '片段序号',
    content         TEXT        NOT NULL COMMENT '从文件抽取的片段文本',
    embedding       MEDIUMTEXT  DEFAULT NULL COMMENT '向量（JSON 数组，重建索引用）',
    embedding_model VARCHAR(64) DEFAULT NULL COMMENT '生成向量的模型名',
    created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_chunk_doc_no (document_id, chunk_no),
    CONSTRAINT fk_chunk_document FOREIGN KEY (document_id) REFERENCES kb_document (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT = '资料切片表';

-- ------------------------------------------------------------
-- 5. 问答单据表（业务单据）
-- ------------------------------------------------------------
CREATE TABLE qa_ticket (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    ticket_no    VARCHAR(32)   NOT NULL COMMENT '单据号',
    patient_id   BIGINT        NOT NULL COMMENT '提问患者',
    disease_id   BIGINT        NOT NULL COMMENT '疾病分类',
    question     VARCHAR(500)  NOT NULL COMMENT '问题',
    session_id   BIGINT        DEFAULT NULL COMMENT '所属会话',
    answer       TEXT          DEFAULT NULL COMMENT '答案',
    status       VARCHAR(16)   NOT NULL DEFAULT 'ASKED' COMMENT 'ASKED/ANSWERED/NO_EVIDENCE/TRANSFER/FEEDBACK/CLOSED',
    evidence     MEDIUMTEXT    DEFAULT NULL COMMENT '引用依据（JSON）',
    evidence_flag VARCHAR(16)  NOT NULL DEFAULT 'NONE' COMMENT '依据标记：FOUND 检索到 / NONE 未检索到',
    answer_source VARCHAR(32)  DEFAULT NULL COMMENT '作答依据来源：KB/USER_DATA/KB_AND_USER/NONE/MANUAL',
    handler_id   BIGINT        DEFAULT NULL COMMENT '处理人',
    doctor_id    BIGINT        DEFAULT NULL COMMENT '转人工指派的医生（逻辑外键 sys_user.id，便于按医生查待办）',
    answered_at  DATETIME      DEFAULT NULL COMMENT '作答时间',
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version      INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ticket_no (ticket_no),
    KEY idx_ticket_patient (patient_id),
    KEY idx_ticket_disease (disease_id),
    KEY idx_ticket_status (status),
    KEY idx_ticket_handler (handler_id),
    KEY idx_ticket_session (session_id),
    KEY idx_ticket_evidence_flag (evidence_flag),
    KEY idx_ticket_doctor (doctor_id),
    CONSTRAINT fk_ticket_patient FOREIGN KEY (patient_id) REFERENCES sys_user (id),
    CONSTRAINT fk_ticket_disease FOREIGN KEY (disease_id) REFERENCES chronic_disease (id),
    CONSTRAINT fk_ticket_handler FOREIGN KEY (handler_id) REFERENCES sys_user (id)
) ENGINE = InnoDB COMMENT = '问答单据表';

-- ------------------------------------------------------------
-- 5.1 问答会话表（多轮对话）
-- ------------------------------------------------------------
CREATE TABLE qa_session (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    session_no  VARCHAR(32)  NOT NULL COMMENT '会话号',
    patient_id  BIGINT       NOT NULL COMMENT '所属患者',
    disease_id  BIGINT       DEFAULT NULL COMMENT '默认疾病分类',
    title       VARCHAR(100) NOT NULL DEFAULT '新对话' COMMENT '会话标题（取首个问题）',
    message_count INT        NOT NULL DEFAULT 0 COMMENT '消息条数',
    last_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后活跃时间',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 已删除',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_no (session_no),
    KEY idx_session_patient (patient_id, last_time),
    CONSTRAINT fk_session_patient FOREIGN KEY (patient_id) REFERENCES sys_user (id),
    CONSTRAINT fk_session_disease FOREIGN KEY (disease_id) REFERENCES chronic_disease (id)
) ENGINE = InnoDB COMMENT = '问答会话表';

-- ------------------------------------------------------------
-- 5.2 会话消息表
-- ------------------------------------------------------------
CREATE TABLE qa_message (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    session_id  BIGINT        NOT NULL COMMENT '所属会话',
    ticket_id   BIGINT        DEFAULT NULL COMMENT '关联的业务单据',
    role        VARCHAR(16)   NOT NULL COMMENT 'USER / ASSISTANT',
    content     TEXT          NOT NULL COMMENT '消息内容',
    evidence    MEDIUMTEXT    DEFAULT NULL COMMENT '引用依据（JSON）',
    extra       VARCHAR(255)  DEFAULT NULL COMMENT '附加标记，如 NO_EVIDENCE',
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_message_session (session_id, id),
    KEY idx_message_ticket (ticket_id),
    CONSTRAINT fk_message_session FOREIGN KEY (session_id) REFERENCES qa_session (id) ON DELETE CASCADE,
    CONSTRAINT fk_message_ticket FOREIGN KEY (ticket_id) REFERENCES qa_ticket (id)
) ENGINE = InnoDB COMMENT = '会话消息表';

-- ------------------------------------------------------------
-- 6. 处理记录表
-- ------------------------------------------------------------
CREATE TABLE handle_record (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    biz_type    VARCHAR(16)  NOT NULL COMMENT 'DOCUMENT/TICKET',
    biz_id      BIGINT       NOT NULL COMMENT '业务单据 ID',
    action      VARCHAR(32)  NOT NULL COMMENT '处理动作',
    handler_id  BIGINT       DEFAULT NULL COMMENT '处理人（NULL 表示系统）',
    remark      VARCHAR(255) DEFAULT NULL COMMENT '备注',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_handle_biz (biz_type, biz_id, created_at),
    KEY idx_handle_handler (handler_id),
    CONSTRAINT fk_handle_user FOREIGN KEY (handler_id) REFERENCES sys_user (id)
) ENGINE = InnoDB COMMENT = '处理记录表';

-- ------------------------------------------------------------
-- 7. 状态变更日志表
-- ------------------------------------------------------------
CREATE TABLE status_change_log (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    biz_type     VARCHAR(16)  NOT NULL COMMENT 'DOCUMENT/TICKET',
    biz_id       BIGINT       NOT NULL COMMENT '业务单据 ID',
    from_status  VARCHAR(16)  DEFAULT NULL COMMENT '原状态',
    to_status    VARCHAR(16)  NOT NULL COMMENT '新状态',
    handler_id   BIGINT       DEFAULT NULL COMMENT '处理人（NULL 表示系统）',
    remark       VARCHAR(255) DEFAULT NULL COMMENT '备注',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_slog_biz (biz_type, biz_id, created_at),
    KEY idx_slog_handler (handler_id),
    CONSTRAINT fk_slog_user FOREIGN KEY (handler_id) REFERENCES sys_user (id)
) ENGINE = InnoDB COMMENT = '状态变更日志表';

-- ------------------------------------------------------------
-- 8. 答题反馈表
-- ------------------------------------------------------------
CREATE TABLE qa_feedback (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    ticket_id     BIGINT       NOT NULL COMMENT '问答单据',
    patient_id    BIGINT       NOT NULL COMMENT '反馈患者',
    satisfaction  TINYINT      NOT NULL COMMENT '满意度 1-5',
    useful        TINYINT      NOT NULL COMMENT '是否解决问题 1/0',
    comment       VARCHAR(255) DEFAULT NULL COMMENT '评论',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_feedback_ticket (ticket_id),
    KEY idx_feedback_patient (patient_id),
    CONSTRAINT fk_feedback_ticket FOREIGN KEY (ticket_id) REFERENCES qa_ticket (id),
    CONSTRAINT fk_feedback_patient FOREIGN KEY (patient_id) REFERENCES sys_user (id)
) ENGINE = InnoDB COMMENT = '答题反馈表';
