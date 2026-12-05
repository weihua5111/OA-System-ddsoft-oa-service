-- ================================================================
-- 统一 sys_market_app_classify 分类表达式列名为 select_app
-- 生成日期: 2026-12-05
-- 背景：该列一度按 select_expr 口径设计，孪生表 sys_app_classify 用 select_app；
--       两表将来合并时列名必须一致，故以 select_app 为最终口径。
-- 幂等：已是 select_app、旧列不存在或表不存在时均为 no-op；只在 select_app
--       尚不存在且存在历史列时改名，避免中间态重名导致执行失败。
-- ================================================================

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'sys_market_app_classify'
          AND column_name = 'select_expr'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'sys_market_app_classify'
          AND column_name = 'select_app'
    ) THEN
        ALTER TABLE sys_market_app_classify RENAME COLUMN select_expr TO select_app;
        RAISE NOTICE '[market-app-classify] 已将 select_expr 改名为 select_app';
    ELSIF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'sys_market_app_classify'
          AND column_name = 'select'
    ) AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'sys_market_app_classify'
          AND column_name = 'select_app'
    ) THEN
        ALTER TABLE sys_market_app_classify RENAME COLUMN "select" TO select_app;
        RAISE NOTICE '[market-app-classify] 已将保留字列 select 改名为 select_app';
    ELSE
        RAISE NOTICE '[market-app-classify] 无需改名：select_app 已存在、表不存在，或新旧列并存的中间态需人工确认';
    END IF;

    -- 列注释同样幂等，表不存在时跳过，避免迁移因注释语句中断
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'sys_market_app_classify'
          AND column_name = 'select_app'
    ) THEN
        COMMENT ON COLUMN sys_market_app_classify.select_app IS '选择应用（与 sys_app_classify.select_app 同口径）';
    END IF;
END $$;
