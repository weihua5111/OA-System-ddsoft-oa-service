-- ============================================================================
-- 应用点击记录表 fe_app_recently_used
--
-- 背景：
--   /menu-admin/group-app-center2「常用应用」要按用户真实点击次数取前 6。
--   PO/Mapper/Repository 代码早已存在（AppRecentlyUsedPO 对应本表），但一直没有
--   建表脚本，/sys/form/app/initApp、/recentlyUsed 两个接口实际是 TODO 空实现。
--   本脚本补齐建表，配套 upsert 点击计数与按点击次数排序的查询。
--
-- 约束：
--   1. (user_id, app_id) 唯一：同一用户对同一应用只存一行，点击用
--      INSERT ... ON CONFLICT DO UPDATE click_nums + 1 原子累加，避免并发丢计数。
--   2. id 用 varchar(64)：仓储层以 UUID 字符串发号（见 AppRecentlyUsedRepositoryImpl）。
--   3. 幂等：建表/建索引 IF NOT EXISTS，手工重跑不改变结果。
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.fe_app_recently_used
(
    id          VARCHAR(64) NOT NULL,
    app_id      VARCHAR(64) NOT NULL,
    user_id     VARCHAR(64) NOT NULL,
    -- 点击来源（页面标识），仅留痕，常用应用跨来源聚合不做过滤
    source      VARCHAR(32) NOT NULL DEFAULT ''::character varying,
    click_nums  INTEGER     NOT NULL DEFAULT 1,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    CONSTRAINT pk_fe_app_recently_used PRIMARY KEY (id)
);

-- 同一用户同一应用一行，支撑 ON CONFLICT 原子累加
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_app_recently_used_user_app
    ON public.fe_app_recently_used (user_id, app_id);

-- 常用应用查询按点击次数倒序、次数相同按最近点击时间倒序
CREATE INDEX IF NOT EXISTS idx_fe_app_recently_used_user_click
    ON public.fe_app_recently_used (user_id, click_nums DESC);

COMMENT ON TABLE public.fe_app_recently_used IS '应用点击记录（常用应用按 click_nums 排序）';
