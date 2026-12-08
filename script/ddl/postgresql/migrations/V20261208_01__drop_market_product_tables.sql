-- ================================================================
-- 删除市场商品（market product）相关表
-- 生成日期: 2026-12-08
-- 背景：市场商品功能从未接入运行时（flowengine-application-oa 无 Controller、
--       flowengine-business-infrastructure 仅被该孤儿模块依赖），前端 oa-web 的
--       /market/product/** 接口自始无后端实现，调用必然 404。
--       2026-12-07 第四批已删除 application-oa / business-* 模块，本迁移收尾清理
--       V20261205_03__domain_market_product_missing_tables.sql 建出的 5 张空表。
-- 范围：fe_market_product / _category / _order / _price / _price_log
-- 说明：建表迁移保持不动（已应用的迁移不可修改），本迁移只做删除。
-- ================================================================

DROP TABLE IF EXISTS fe_market_product_price_log;
DROP TABLE IF EXISTS fe_market_product_price;
DROP TABLE IF EXISTS fe_market_product_order;
DROP TABLE IF EXISTS fe_market_product_category;
DROP TABLE IF EXISTS fe_market_product;
