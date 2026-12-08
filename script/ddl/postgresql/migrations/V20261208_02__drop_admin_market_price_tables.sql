-- ================================================================
-- 删除 admin-api 市场商品（价格/产品/订单）相关表
-- 生成日期: 2026-12-08
-- 背景：flowengine-admin-api 内的 market 商品域（PriceController /
--       PriceApplicationService / PriceMapper / PriceAuditMapper /
--       Product·Order·Category mapper 与 entity）自始无前端调用方
--       （oa-web 全仓无 /fe/market/product/price 引用），且
--       IProductService / IPriceService / IOrderService 三个接口
--       无任何实现类，属死代码。2026-12-08 已整体删除对应 Java 代码。
-- 范围：fe_price / fe_price_audit（由 V20261205_02 建出）
--       fe_product / fe_product_category / fe_product_order（ddl 中无建表语句，
--       用 IF EXISTS 兜底，库中不存在时为 no-op）
-- 说明：建表迁移保持不动（已应用的迁移不可修改），本迁移只做删除。
-- ================================================================

DROP TABLE IF EXISTS fe_price_audit;
DROP TABLE IF EXISTS fe_price;
DROP TABLE IF EXISTS fe_product_order;
DROP TABLE IF EXISTS fe_product_category;
DROP TABLE IF EXISTS fe_product;
