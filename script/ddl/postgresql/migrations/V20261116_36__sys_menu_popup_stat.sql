-- 20261116-chenweihua：菜单访问弹框次数统计。
-- 只服务需要限次的策略（周/月/日/累计）；「每次访问都弹」不落表。
-- period_key 取 yyyy-MM-dd（周/月/日策略，按当天首次或当天次数判定）或 total（累计策略），
-- 复合主键即查询索引，也是 upsert 的冲突目标。
CREATE TABLE IF NOT EXISTS sys_menu_popup_stat (
    menu_id     BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    period_key  VARCHAR(20) NOT NULL,
    pop_count   INTEGER     NOT NULL DEFAULT 0,
    update_time TIMESTAMP,
    PRIMARY KEY (menu_id, user_id, period_key)
);

COMMENT ON TABLE sys_menu_popup_stat IS '菜单访问弹框弹出次数统计';
COMMENT ON COLUMN sys_menu_popup_stat.period_key IS 'yyyy-MM-dd（周/月/日策略当天）或 total（累计策略）';
