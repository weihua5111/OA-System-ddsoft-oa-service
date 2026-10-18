-- 站内信三表 PO/表结构对齐
-- 20261017-chenweihua
--
-- 背景：补齐 ImMailServiceImpl 空壳时核对出两类 PO 与实表的不一致：
--   1) ImMailbox / ImMailCompose 实体没有 title、overview 两个字段，三张表也没有这两列。
--      /im/mail/inbox 与 /im/mail/sent、/im/mail/draft 返回的实体只有 mailId，
--      前端要渲染标题与摘要必须逐条再调 /im/mail/{id}，一个列表页就是 N+1 次请求。
--   2) im_mail / im_mailbox / im_mail_compose 的 del_flag 是 character varying，
--      而 PO 字段是 Integer，Mapper 只能在每条 SELECT 里写
--      CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END 兜底（共 10 处正则表达式）。
--
-- 为什么新增 title/overview 而不是让列表接口 JOIN im_mail：
--   收件箱/发件箱是按 receiver_id / sender_id + del_flag 检索的独立列表，
--   冗余一份标题与摘要能让列表接口自包含，用一次写放大换掉读放大；
--   im_mail 仍是正文唯一真源——删邮件时 im_mailbox 行会同步软删，不产生双写不一致。
--
-- 为什么 del_flag 直接改类型而不是继续靠 CASE 兜底：
--   三表现有 del_flag 取值全部是 '0'/'1'（无非数字脏数据，已核对），
--   改 integer 后 PO 的 Integer 字段与列类型一致，10 处正则表达式可以删掉。
--   USING 子句保留同样的兜底语义（脏值归 0），脚本对历史脏数据依然安全。
--   注意：列类型改动前后 Mapper 的 SELECT 都是直接取 del_flag，
--   PD 驱动把 varchar '0' 也能按 Integer 读出，所以 DDL 与发版顺序无关，不会出现中间态报错。
--
-- 列类型用 varchar 而非 varchar(255)：
--   im_mail.title 本身就是无长度上限的 varchar，副本若限长则长标题会在发信时插入失败。
--
-- 幂等：ADD COLUMN IF NOT EXISTS；改类型包在 information_schema 判定里，可重复执行。
--   历史行只回填 title/overview（来自 im_mail），im_mail.overview 为空的行保持 NULL——
--   补一个假的摘要比留空更坏。

-- ========== 一、收件箱 / 发件记录补齐标题与摘要 ==========
ALTER TABLE im_mailbox ADD COLUMN IF NOT EXISTS title varchar;
ALTER TABLE im_mailbox ADD COLUMN IF NOT EXISTS overview varchar;

ALTER TABLE im_mail_compose ADD COLUMN IF NOT EXISTS title varchar;
ALTER TABLE im_mail_compose ADD COLUMN IF NOT EXISTS overview varchar;

-- 历史行回填：title/overview 以 im_mail 为准
UPDATE im_mailbox mb
SET title = m.title, overview = m.overview
FROM im_mail m
WHERE mb.mail_id = m.id;

UPDATE im_mail_compose mc
SET title = m.title, overview = m.overview
FROM im_mail m
WHERE mc.mail_id = m.id;

-- ========== 二、del_flag 与 PO 的 Integer 字段对齐 ==========
-- 先 DROP DEFAULT：列上的默认值是 '0'::character varying，改类型时无法隐式转成 integer，
-- 不先摘掉会报「字段 del_flag 的默认值不能转换成类型 integer」。
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = current_schema() AND table_name = 'im_mail'
                 AND column_name = 'del_flag' AND data_type <> 'integer') THEN
        ALTER TABLE im_mail ALTER COLUMN del_flag DROP DEFAULT;
        ALTER TABLE im_mail ALTER COLUMN del_flag TYPE integer
            USING CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = current_schema() AND table_name = 'im_mailbox'
                 AND column_name = 'del_flag' AND data_type <> 'integer') THEN
        ALTER TABLE im_mailbox ALTER COLUMN del_flag DROP DEFAULT;
        ALTER TABLE im_mailbox ALTER COLUMN del_flag TYPE integer
            USING CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = current_schema() AND table_name = 'im_mail_compose'
                 AND column_name = 'del_flag' AND data_type <> 'integer') THEN
        ALTER TABLE im_mail_compose ALTER COLUMN del_flag DROP DEFAULT;
        ALTER TABLE im_mail_compose ALTER COLUMN del_flag TYPE integer
            USING CASE WHEN del_flag ~ '^[0-9]+$' THEN del_flag::int ELSE 0 END;
    END IF;
END $$;

-- 默认值同步成整数（列类型变了但 DEFAULT 还留在字符串字面量上会显得口径不一）
ALTER TABLE im_mail ALTER COLUMN del_flag SET DEFAULT 0;
ALTER TABLE im_mailbox ALTER COLUMN del_flag SET DEFAULT 0;
ALTER TABLE im_mail_compose ALTER COLUMN del_flag SET DEFAULT 0;
