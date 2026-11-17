-- ============================================================================
-- V20261117_10 人事管理 · 社保方案城市年度唯一性根治（20261117-chenweihua B2-T6）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b2-t6-brief.md
-- 背景  ：V20261117_08 对 hr_social_scheme 的 (city, year) 仅建普通索引
--         idx_hr_social_scheme_city_year，服务层 requireCityYearUnique 为「先查后写」，
--         两事务并发建同城同年方案存在双插窗口（HrSocialSchemeApplicationServiceImpl 类头注释备案）。
--         本迁移补部分唯一索引根治：并发双插由唯一冲突使后到事务整体回滚，不再产生同城同年双方案
--         （双方案会让参保登记取到歧义比例/上下限，T5 核算社保扣款口径漂移）。
-- 口径  ：照 V20261117_06——部分索引 WHERE del_flag='0'（逻辑删后可复用同城同年重建）；
--         服务层前置查重保留作双保险（中文提示「该城市该年度已有社保方案」先于库约束，
--         唯一索引兜底并发窗口）；08 的普通索引保留不动（已应用迁移禁改；与新唯一索引前缀同列，
--         冗余但无害，后续清理任务再裁决）。
-- 前置  ：加索引前 psql 核实 (city, year) WHERE del_flag='0' 无重复行
--         （20261118 实测 hr_social_scheme 0 行，空表安全；见 b2-t6-report.md 迁移证据）。
-- 版本号：psql 查 flyway_schema_history 最新 20261117.09 + 目录占用至 _09，严格递增取 _10。
-- 目标库：PostgreSQL @ 127.0.0.1:5432 / db=postgres（Docker 转发实例；localhost 会命中
--         本机另一旧 postgres 实例——flyway 停在 20261028，勿误连，见 b1-t6-report.md）。
-- 幂等性：CREATE UNIQUE INDEX IF NOT EXISTS，重放安全（psql 两遍 exit 0 验证）。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP。
-- ============================================================================

-- 社保方案：同城市同年度至多一条未删除方案（requireCityYearUnique 前置查重的库级兜底）
CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_social_scheme_city_year
    ON hr_social_scheme (city, year) WHERE del_flag = '0';
