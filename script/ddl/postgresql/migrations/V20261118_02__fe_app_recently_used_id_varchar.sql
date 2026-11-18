-- 20261118-chenweihua：修复「常用应用」点击记录恒失败（表恒空、面板恒空态）。
-- 根因：库裡预存的旧版 fe_app_recently_used 表 id 列为 bigint（历史遗留结构，仓库内无对应 DDL），
-- 而点击上报 upsertClick / insert 写入的是字符串 id（UUID / 雪花字符串），PostgreSQL 没有
-- varchar→bigint 隐式转换，每次点击都报 column "id" is of type bigint but expression is of
-- type character varying，异常被上层 catch 吞掉，前端只看到空列表。
-- V20261118_01 的 CREATE TABLE IF NOT EXISTS 遇到预存旧表会跳过建表，故旧结构一直未被纠正。
-- 这里把 id 统一改为 varchar(64)，与 V20261118_01 的设计及 Java 侧 String id 对齐；
-- Java 零改动。USING id::varchar 保证即使旧表有数据也能平滑转换（当前 0 行，无负担）。
-- 本语句对已是 varchar(64) 的库重复执行亦安全（同类型 ALTER 仅重写，不报错）。
ALTER TABLE fe_app_recently_used ALTER COLUMN id TYPE VARCHAR(64) USING id::varchar;
