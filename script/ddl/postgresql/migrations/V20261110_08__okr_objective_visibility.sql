-- ============================================================================
-- 20261110-chenweihua：OKR 目标可见性档位（需求 8「新建目标时可设置可见性，后续可改」）
--
-- 背景：
--   fe_okr_objective 只有 is_public 一列表达「上不上公开墙」，其余可见人群完全由
--   sys_dept 数据权限（本部门及下级）推导，作者无法说「这条只给指定的几个人看」，
--   也无法说「这条全公司都能看」。新建目标的表单上因此没有权限设置项。
--
-- 改法：
--   新增 visibility 列，码值与 ObjectiveVisibilityEnum 一一对应（6 档）：
--     private     仅自己（负责人 + 创建人）
--     specified   指定成员（复用 fe_okr_objective_collaborator 名单，不新建表）
--     dept        仅本部门
--     dept_sub    本部门及下级（默认）
--     company     全公司
--     public_wall 全公司 + 上公开墙
--
--   默认取 dept_sub：与既有数据权限口径（本部门及下级）同形，存量目标不会因为多出
--   这一列而改变可见人群；判定逻辑见 ObjectiveApplicationService#readableBy。
--
--   ⚠️ 与 is_public 的关系：迁移时把存量 is_public='1' 的行标成 public_wall，
--   让两列在落地时刻自洽。此后服务层按 visibility 反推 is_public
--   （public_wall→'1'，其余→'0'），避免出现「档位不是 public_wall 却挂在墙上」
--   这种公开墙列表与详情页口径打架的数据。
--
--   不加 CHECK 约束：码值校验放在 ObjectiveVisibilityEnum.ofCode，未知码回落到
--   「按既有数据权限判定」，比让整条写入 SQL 直接失败更安全——存量脏数据不该阻塞业务。
--   可见性判定全在应用层内存里做（与 detail / listByCycle 共用同一套谓词，
--   下推 SQL 会让分页 total 与行数自相矛盾），因此本列不单独建索引。
-- ============================================================================

BEGIN;

ALTER TABLE fe_okr_objective
    ADD COLUMN IF NOT EXISTS visibility varchar(20) NOT NULL DEFAULT 'dept_sub';

-- 存量公开墙目标跟随到 public_wall 档（幂等：重复执行只是把已经是 public_wall 的行再写一遍同值）
UPDATE fe_okr_objective
SET visibility = 'public_wall'
WHERE is_public = '1'
  AND visibility <> 'public_wall';

COMMENT ON COLUMN fe_okr_objective.visibility IS
    '可见性档位：private 仅自己 / specified 指定成员（取协作人名单）/ dept 仅本部门 / dept_sub 本部门及下级（默认）/ company 全公司 / public_wall 全公司并上公开墙；未知码按既有数据权限口径放行';

COMMIT;
