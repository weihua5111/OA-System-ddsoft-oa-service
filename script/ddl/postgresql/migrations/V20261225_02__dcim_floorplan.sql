-- ============================================================================
-- DCIM 机房图纸与图元编辑器（V20261225_01）
-- 图纸文档按租户 + 名称唯一，图元/图层/连线作为 JSON 存 docJson；
-- 沿用显式 del_flag / revision / tenant_id / 审计列约定，不引入外键。
-- ============================================================================

CREATE TABLE IF NOT EXISTS fe_dcim_floorplan (
  id bigint NOT NULL,
  drawing_name varchar(256) NOT NULL,
  site_name varchar(256),
  doc_json text,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_floorplan IS 'DCIM 机房图纸文档；图元/图层/标注以 JSON 存，按租户+图纸名唯一';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_floorplan_name ON fe_dcim_floorplan (tenant_id, drawing_name) WHERE del_flag = '0';

-- 资产-DCIM-机房图纸-查询
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12780, '资产-DCIM-机房图纸-查询', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:floorplan:list', '#', 1, NOW(), 'DCIM 机房图纸：asset:dcim:floorplan:list', 1151, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:floorplan:list');

-- 资产-DCIM-机房图纸-保存
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12781, '资产-DCIM-机房图纸-保存', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:floorplan:edit', '#', 1, NOW(), 'DCIM 机房图纸：asset:dcim:floorplan:edit', 1152, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:floorplan:edit');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, menu_id FROM sys_menu
WHERE perms LIKE 'asset:dcim:floorplan:%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                  WHERE rm.role_id = 1 AND rm.menu_id = sys_menu.menu_id);
