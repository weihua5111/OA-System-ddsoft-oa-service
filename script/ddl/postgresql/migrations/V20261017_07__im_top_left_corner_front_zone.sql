-- =====================================================================
-- 20261017-chenweihua：im_top_left_corner 增加前端分区字段 front_zone
--
-- 背景（IM 模块审计 P1-6 尾项）：
--   GET /fe/im/app/getImAppList 建好 top / rightTop / rightCenter / rightBottom
--   四个空分组后从不填充，恒返回四组空数组。前端
--   oa-web/src/store/modules/systemDesign.ts 的 setImAppList 硬编码上述 4 个 key
--   消费该结构。
--
--   表里原有一列 corner_position，取值 TOP_LEFT / TOP_RIGHT / BOTTOM_LEFT /
--   BOTTOM_RIGHT，与前端分区是两套不同词表：数量同为 4 但无对应关系
--   （BOTTOM_LEFT/BOTTOM_RIGHT 在前端根本没有对应分区）。
--   在没有产品口径的情况下做任何映射都是猜测，因此本次不改写 corner_position
--   的语义，也不新增推断逻辑，改为新增一列直接存前端分区值，由配置方按前端
--   契约填写 —— 数据驱动。
--
--   后端口径固化在 org.flowengine.im.domain.model.value.FrontZone：
--   未知值与空值一律回落到 top（表名与领域默认位置 CornerPosition.TOP_LEFT
--   都指向顶部），保证展示型接口不会因单行脏数据整体失败。
--
-- 现状：该表 0 行，加列与加约束都不存在数据冲突风险。
-- 脚本可重复执行。
--
-- 前端契约位置：oa-web/src/store/modules/systemDesign.ts setImAppList。
--   前端若新增分区，需同步放宽下方 CHECK 约束与 FrontZone.values()。
-- =====================================================================

-- 分区代码存前端原样的 camelCase 值，长度按最长的 rightCenter 预留余量
ALTER TABLE im_top_left_corner
    ADD COLUMN IF NOT EXISTS front_zone varchar(32);

COMMENT ON COLUMN im_top_left_corner.front_zone IS
    '前端应用面板分区：top / rightTop / rightCenter / rightBottom；为空或未知值按 top 处理（见 FrontZone 值对象）';

-- 取值约束：把词表固定在数据库，避免拼错的分区值静默落库后前端看不见。
-- 允许 NULL —— 未指定分区的历史配置由应用层归一化为 top，不强制回填。
-- PostgreSQL 不支持 ADD CONSTRAINT IF NOT EXISTS，用 DO 块判存在性保证可重复执行。
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'ck_im_top_left_corner_front_zone'
          AND conrelid = 'im_top_left_corner'::regclass
    ) THEN
        ALTER TABLE im_top_left_corner
            ADD CONSTRAINT ck_im_top_left_corner_front_zone
            CHECK (front_zone IS NULL
                   OR front_zone IN ('top', 'rightTop', 'rightCenter', 'rightBottom'));
    END IF;
END $$;

-- getImAppList 走的查询是 selectActiveByUserId（user_id + is_enabled + 时间窗）。
-- 该表当前 0 行、且每用户配置数是个位数，加索引只会增加写入开销；
-- 数据量上来后按需补 (user_id) WHERE del_flag = 0 的部分索引。
