-- 20261115-chenweihua：考试管理系统建表（决策 E1 后端落地，契约见 oa-web/docs/20261115-考试管理系统-后端契约文档-P0.md）。
-- 设计：每张表 = 可查询标量列（建索引）+ data text 存完整 DTO JSON（整块读写，免 jsonb TypeHandler，与 avue_config.option_json 同范式）。
-- 逻辑删除 del_flag 显式处理（不用 @TableLogic）；乐观锁 version 显式 WHERE（不用 @Version）；不加外键。
-- 幂等：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS。

-- 1. 题目分类
CREATE TABLE IF NOT EXISTS exam_category (
    id           BIGINT       NOT NULL,
    name         VARCHAR(100) NOT NULL,
    parent_id    BIGINT,
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_category PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_category_parent ON exam_category (parent_id) WHERE del_flag = '0';
COMMENT ON TABLE exam_category IS '考试-题目分类（无限层级）';

-- 2. 题目
CREATE TABLE IF NOT EXISTS exam_question (
    id           BIGINT       NOT NULL,
    type         VARCHAR(20)  NOT NULL,
    category_id  BIGINT,
    difficulty   INT,
    status       VARCHAR(20)  DEFAULT 'draft',
    stem         TEXT,
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_question PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_question_cat ON exam_question (category_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_exam_question_type ON exam_question (type, status) WHERE del_flag = '0';
COMMENT ON TABLE exam_question IS '考试-题目（六题型，data 存选项/答案/子题/解析）';

-- 3. 试卷
CREATE TABLE IF NOT EXISTS exam_paper (
    id           BIGINT       NOT NULL,
    name         VARCHAR(200) NOT NULL,
    mode         VARCHAR(20),
    total_score  NUMERIC(10,2),
    pass_score   NUMERIC(10,2),
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_paper PRIMARY KEY (id)
);
COMMENT ON TABLE exam_paper IS '考试-试卷（data 存大题分节与随机规则）';

-- 4. 考试
CREATE TABLE IF NOT EXISTS exam_exam (
    id           BIGINT       NOT NULL,
    name         VARCHAR(200) NOT NULL,
    paper_id     BIGINT,
    kind         VARCHAR(20),
    status       VARCHAR(20)  DEFAULT 'draft',
    start_time   TIMESTAMP,
    end_time     TIMESTAMP,
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_exam PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_exam_status ON exam_exam (status) WHERE del_flag = '0';
COMMENT ON TABLE exam_exam IS '考试-考试（data 存防作弊/参考范围/成绩策略）';

-- 5. 考生库
CREATE TABLE IF NOT EXISTS exam_candidate (
    id           BIGINT       NOT NULL,
    name         VARCHAR(100) NOT NULL,
    emp_no       VARCHAR(64),
    dept         VARCHAR(100),
    status       VARCHAR(20)  DEFAULT 'active',
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_candidate PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_candidate_emp ON exam_candidate (emp_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_exam_candidate_dept ON exam_candidate (dept) WHERE del_flag = '0';
COMMENT ON TABLE exam_candidate IS '考试-考生库';

-- 6. 参考名单
CREATE TABLE IF NOT EXISTS exam_candidate_rel (
    id           BIGINT       NOT NULL,
    exam_id      BIGINT       NOT NULL,
    candidate_id BIGINT       NOT NULL,
    status       VARCHAR(20)  DEFAULT 'pending',
    ticket_no    VARCHAR(64),
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_candidate_rel PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_rel_exam ON exam_candidate_rel (exam_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_exam_rel_cand ON exam_candidate_rel (candidate_id) WHERE del_flag = '0';
COMMENT ON TABLE exam_candidate_rel IS '考试-参考名单（exam_id+candidate_id 业务唯一）';

-- 7. 作答会话
CREATE TABLE IF NOT EXISTS exam_session (
    id           BIGINT       NOT NULL,
    exam_id      BIGINT       NOT NULL,
    candidate_id BIGINT       NOT NULL,
    status       VARCHAR(20)  DEFAULT 'ongoing',
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_session PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_session_exam ON exam_session (exam_id, candidate_id, status) WHERE del_flag = '0';
COMMENT ON TABLE exam_session IS '考试-作答会话（data 存题目快照/答案/违规/警告）';

-- 8. 阅卷任务
CREATE TABLE IF NOT EXISTS exam_grading_task (
    id           BIGINT       NOT NULL,
    exam_id      BIGINT       NOT NULL,
    session_id   BIGINT,
    question_id  BIGINT,
    candidate_id BIGINT,
    status       VARCHAR(20)  DEFAULT 'pending',
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_grading_task PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_grading_exam ON exam_grading_task (exam_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_exam_grading_session ON exam_grading_task (session_id) WHERE del_flag = '0';
COMMENT ON TABLE exam_grading_task IS '考试-主观题阅卷任务';

-- 9. 成绩
CREATE TABLE IF NOT EXISTS exam_score (
    id           BIGINT       NOT NULL,
    exam_id      BIGINT       NOT NULL,
    candidate_id BIGINT       NOT NULL,
    session_id   BIGINT,
    status       VARCHAR(20)  DEFAULT 'unpublished',
    total_score  NUMERIC(10,2),
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_score PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_score_exam ON exam_score (exam_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_exam_score_cand ON exam_score (candidate_id) WHERE del_flag = '0';
COMMENT ON TABLE exam_score IS '考试-成绩（data 存申诉/改判留痕）';

-- 10. 证书
CREATE TABLE IF NOT EXISTS exam_certificate (
    id           BIGINT       NOT NULL,
    exam_id      BIGINT,
    candidate_id BIGINT,
    score_id     BIGINT,
    cert_no      VARCHAR(64),
    status       VARCHAR(20)  DEFAULT 'valid',
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_certificate PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_cert_no ON exam_certificate (cert_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_exam_cert_cand ON exam_certificate (candidate_id) WHERE del_flag = '0';
COMMENT ON TABLE exam_certificate IS '考试-证书（cert_no 含校验位）';

-- 11. 证书模板
CREATE TABLE IF NOT EXISTS exam_cert_template (
    id           BIGINT       NOT NULL,
    name         VARCHAR(200) NOT NULL,
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_cert_template PRIMARY KEY (id)
);
COMMENT ON TABLE exam_cert_template IS '考试-证书模板';

-- 12. 全局设置（单行）
CREATE TABLE IF NOT EXISTS exam_settings (
    id           BIGINT       NOT NULL,
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_settings PRIMARY KEY (id)
);
COMMENT ON TABLE exam_settings IS '考试-全局设置（默认参数/判分策略/角色矩阵，单行）';

-- 13. 操作日志
CREATE TABLE IF NOT EXISTS exam_audit_log (
    id           BIGINT       NOT NULL,
    actor        VARCHAR(100),
    role         VARCHAR(20),
    action       VARCHAR(100),
    log_time     BIGINT,
    data         TEXT,
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1)      DEFAULT '0',
    version      INT          DEFAULT 0,
    CONSTRAINT pk_exam_audit_log PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_exam_audit_time ON exam_audit_log (log_time) WHERE del_flag = '0';
COMMENT ON TABLE exam_audit_log IS '考试-操作审计日志';