-- =============================================
-- 20261122-02 集市/社区子模块：补齐缺失的 2 张业务表
-- 背景：flowengine-market-api 的以下接口都有真实 DB 读写，但建表脚本从未落库，
--       调用即报 relation "xxx" does not exist：
--       · /wiki/entry/*        -> MarketWikiEntryMapper   -> market_wiki_entry
--       · /answer/question/*   -> MarketQuestionMapper    -> market_question
-- 列定义来源：各 PO 全字段 + Mapper 中原子更新用到的列
--           （read_count / favorite_count / like_count）+ 租户拦截器要求的 tenant_id。
-- 说明：market_process_template 不落库（ProcessTemplateServiceImpl 为纯内存 mock）；
--       课程/招标模块（market_course / market_tender）已整体下线，不再建表。
-- 幂等：全部 IF NOT EXISTS，可重复执行。
-- =============================================

-- ------------------------- 百科词条 -------------------------
CREATE TABLE IF NOT EXISTS market_wiki_entry (
    id              VARCHAR(32) PRIMARY KEY,
    entry_title     VARCHAR(200) NOT NULL,
    entry_content   TEXT,
    category_id     VARCHAR(32),
    user_id         VARCHAR(32),
    read_count      INTEGER NOT NULL DEFAULT 0,
    favorite_count  INTEGER NOT NULL DEFAULT 0,
    like_count      INTEGER NOT NULL DEFAULT 0,
    version         INTEGER NOT NULL DEFAULT 1,
    status          VARCHAR(10) NOT NULL DEFAULT '0',
    create_time     TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    del_flag        INTEGER NOT NULL DEFAULT 0,
    tenant_id       VARCHAR(20) NOT NULL DEFAULT '000000'
);
CREATE INDEX IF NOT EXISTS idx_market_wiki_entry_tenant_id ON market_wiki_entry (tenant_id);
CREATE INDEX IF NOT EXISTS idx_market_wiki_entry_category_id ON market_wiki_entry (category_id);
COMMENT ON TABLE market_wiki_entry IS '集市-百科词条表';
COMMENT ON COLUMN market_wiki_entry.status IS '状态：1-已发布，0-草稿';

-- ------------------------- 问答 -------------------------
CREATE TABLE IF NOT EXISTS market_question (
    id                  VARCHAR(32) PRIMARY KEY,
    title               VARCHAR(200) NOT NULL,
    content             TEXT,
    author_id           VARCHAR(32),
    author_name         VARCHAR(100),
    category_id         VARCHAR(32),
    tags                VARCHAR(500),
    read_count          INTEGER NOT NULL DEFAULT 0,
    view_count          INTEGER NOT NULL DEFAULT 0,
    answer_count        INTEGER NOT NULL DEFAULT 0,
    like_count          INTEGER NOT NULL DEFAULT 0,
    status              INTEGER NOT NULL DEFAULT 1,
    is_top              INTEGER NOT NULL DEFAULT 0,
    is_resolved         INTEGER NOT NULL DEFAULT 0,
    accepted_answer_id  VARCHAR(32),
    create_time         TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    update_time         TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP,
    del_flag            INTEGER NOT NULL DEFAULT 0,
    tenant_id           VARCHAR(20) NOT NULL DEFAULT '000000'
);
CREATE INDEX IF NOT EXISTS idx_market_question_tenant_id ON market_question (tenant_id);
CREATE INDEX IF NOT EXISTS idx_market_question_category_id ON market_question (category_id);
CREATE INDEX IF NOT EXISTS idx_market_question_author_id ON market_question (author_id);
COMMENT ON TABLE market_question IS '集市-问答问题表';
COMMENT ON COLUMN market_question.status IS '状态：1-已发布，0-草稿，-1-已删除';

