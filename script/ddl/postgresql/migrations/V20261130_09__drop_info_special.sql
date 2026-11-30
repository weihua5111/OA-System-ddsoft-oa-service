-- 下线信息专题：删除 info_special 表（2026-11-30）
--
-- 背景：信息专题功能整体下线 —— 前端 /info/special、/info/special/detail/:id、
--       /info/special/manage 三个页面删除；后端 InfoSpecialController（/fe/info-c/special）
--       及 Service / Mapper / PO 删除。
--
-- 历史：此脚本原为手工执行的 sql/20261123_drop_info_special.sql，未进 Flyway 链
--       ⇒ 用旧 dump 起的新环境里这张表还在（且菜单/权限引用残留）。
--
-- 执行前置核对（已在开发库验证）：行数 0，无外键引用，无依赖视图。
-- 保留：info_article.special 列与历史归属值不动（发布页仍原样透传）。
-- 幂等：DROP TABLE IF EXISTS；重放安全。
-- 事务：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。

DROP TABLE IF EXISTS public.info_special;
