-- 2026-11-25 chenweihua
-- 老设计器（yft-design，/design/*）整体下线：删除 6 张专用表
--
-- 背景：前端 src/views/design（631 → 21 文件，仅保留选择器）、design-entry、ai-project、
--       design-template 已删除；后端 9 个控制器 + 44 个专属类已删除并编译通过。
-- 备份：.db-backup/20261125-design-tables.sql（pg_dump，含结构与全部数据）
--
-- 保留：sys_page_design —— 属于 Studio/system-design（/system-design/page），不在下线范围。
-- 说明：仓库中本就没有这 6 张表的建表脚本（历史库手工/迁移而来），
--       故此处只做幂等 DROP，供其他环境同步。

DROP TABLE IF EXISTS public.sys_design_page_version;
DROP TABLE IF EXISTS public.sys_design_page;
DROP TABLE IF EXISTS public.sys_design_project;
DROP TABLE IF EXISTS public.sys_design_template_collect;
DROP TABLE IF EXISTS public.sys_design_template;
DROP TABLE IF EXISTS public.sys_design_workspace;
