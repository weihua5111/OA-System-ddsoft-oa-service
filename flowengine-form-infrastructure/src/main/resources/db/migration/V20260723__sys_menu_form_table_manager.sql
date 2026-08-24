-- =============================================================================
-- 20260723-菜单：表单物理业务表管理（管理员）
--
-- 注：sys_menu.menu_id 是 bigint 非自增，必须预生成雪花 ID。
-- 这里用 DO $$ 块 + floor(random()*X)::bigint + 19位基址模拟，避免依赖 Sequence。
-- 安全做法：在应用代码里创建菜单（推荐）；这里仅做幂等 SQL 兜底。
-- =============================================================================

DO $$
DECLARE
    v_new_id bigint;
    v_btn_id bigint;
BEGIN
    -- 检查「表单物理表管理」是否存在
    IF NOT EXISTS (
        SELECT 1 FROM sys_menu WHERE menu_name = '表单物理表管理' AND parent_id = 2063793710856826881
    ) THEN
        v_new_id := (2073606572999675905 + floor(random() * 100000000)::bigint);
        INSERT INTO sys_menu (
            menu_id, menu_name, parent_id, sort, path, component,
            is_frame, is_cache, menu_type, visible, status,
            perms, icon, create_by, create_time, remark, top_menu_id
        ) VALUES (
            v_new_id,
            '表单物理表管理',
            2063793710856826881,
            99,
            'form-table-manager',
            'workflow_admin_form-table-manager',
            1, 0, 'C', '0', '0',
            'workflow:formTable:list',
            '#',
            1, NOW(),
            '表单物理业务表管理：迁移状态、物理表列表、手动迁移',
            1
        );
        RAISE NOTICE '[formdata-menu] 创建菜单 menu_id=%', v_new_id;
    END IF;

    -- 按钮：手动迁移
    IF EXISTS (SELECT 1 FROM sys_menu WHERE menu_name = '表单物理表管理' AND parent_id = 2063793710856826881)
       AND NOT EXISTS (
            SELECT 1 FROM sys_menu WHERE menu_name = '手动迁移' AND perms = 'workflow:formTable:migrate'
       ) THEN
        v_btn_id := (2073606572999675905 + floor(random() * 100000000)::bigint);
        INSERT INTO sys_menu (
            menu_id, menu_name, parent_id, sort, path, component,
            is_frame, is_cache, menu_type, visible, status,
            perms, icon, create_by, create_time, remark, top_menu_id
        ) VALUES (
            v_btn_id,
            '手动迁移',
            (SELECT menu_id FROM sys_menu WHERE menu_name = '表单物理表管理' AND parent_id = 2063793710856826881 LIMIT 1),
            1, '#', '', 1, 0, 'F', '0', '0',
            'workflow:formTable:migrate',
            '#',
            1, NOW(),
            '手动触发 Flowable 变量 / 草稿数据迁移',
            1
        );
        RAISE NOTICE '[formdata-menu] 创建按钮 menu_id=%', v_btn_id;
    END IF;

    -- 按钮：报表导出
    IF EXISTS (SELECT 1 FROM sys_menu WHERE menu_name = '表单物理表管理' AND parent_id = 2063793710856826881)
       AND NOT EXISTS (
            SELECT 1 FROM sys_menu WHERE menu_name = '报表导出' AND perms = 'workflow:formTable:report'
       ) THEN
        v_btn_id := (2073606572999675905 + floor(random() * 100000000)::bigint);
        INSERT INTO sys_menu (
            menu_id, menu_name, parent_id, sort, path, component,
            is_frame, is_cache, menu_type, visible, status,
            perms, icon, create_by, create_time, remark, top_menu_id
        ) VALUES (
            v_btn_id,
            '报表导出',
            (SELECT menu_id FROM sys_menu WHERE menu_name = '表单物理表管理' AND parent_id = 2063793710856826881 LIMIT 1),
            2, '#', '', 1, 0, 'F', '0', '0',
            'workflow:formTable:report',
            '#',
            1, NOW(),
            '物理表数据量统计 + CSV 导出',
            1
        );
        RAISE NOTICE '[formdata-menu] 创建报表按钮 menu_id=%', v_btn_id;
    END IF;
END $$;
