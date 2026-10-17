-- =====================================================================
-- 20261017-chenweihua：补建 IM 监控关系持久化表
--
-- 背景（IM 模块审计 P1-10）：
--   监控关系此前只存 Redis（key 固定 30 天过期），过期后无声消失，没有任何持久化。
--   代码侧其实已经准备好了持久化对象 ImMonitoringOperationPO
--   （@TableName("im_monitoring_operation")）+ ImMonitoringOperationMapper，
--   但全库、全仓都找不到这张表：to_regclass('public.im_monitoring_operation') 返回 NULL，
--   项目也从未有过对应迁移。结果是这条持久化链路从未真正跑通过。
--
--   附带发现：ImMonitoringOperationMapper 原有的 4 个自定义方法既无 XML 也无注解，
--   MyBatis 找不到对应语句，一旦调用就是 BindingException。已在 Mapper 侧补齐实现，
--   本迁移只负责把表建出来。
--
-- 列结构按 PO 的驼峰↔下划线映射推导，字段含义与 ImMonitoringOperationPO 一一对应。
--
-- tenant_id 显式建列：MP 的 TenantLineInnerInterceptor 会给所有未排除表注入租户条件，
--   缺列会直接 PSQLException。虽然 TenantColumnBootstrap 启动时会自动补齐，
--   但那属于兜底；这里与 im_* 其它表保持一致，让 schema 自身完整。
--
-- 幂等：CREATE TABLE IF NOT EXISTS + 索引 IF NOT EXISTS + DO 块判约束存在性，
--   可重复执行（PG 不支持 ADD CONSTRAINT IF NOT EXISTS，故用 DO 块）。
-- =====================================================================

CREATE TABLE IF NOT EXISTS im_monitoring_operation (
    -- 主键由应用侧 UUID.randomUUID() 赋值（PO 上是 IdType.ASSIGN_UUID），故不用序列
    id                  varchar(64)  NOT NULL,
    -- 发起监控的人
    user_id             varchar(64)  NOT NULL,
    -- 被监控的人
    target_user_id      varchar(64)  NOT NULL,
    -- 被监控人昵称/头像快照，冗余存储避免列表页每次回查用户表
    target_user_name    varchar(128),
    target_user_avatar  varchar(512),
    -- 1=生效 0=失效，与 ImMonitoringOperationDomainService 的常量口径一致
    status              varchar(2)   DEFAULT '1',
    create_time         timestamp             DEFAULT now(),
    -- 为空表示长期有效；清理任务 deleteExpiredMonitors 依赖 NULL 判断，不能给默认值
    expire_time         timestamp,
    remark              varchar(512),
    tenant_id           varchar(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_im_monitoring_operation PRIMARY KEY (id)
);

-- 按监控人查询列表（selectByUserId / countByUserIdAndTargetUserId 的主路径）
CREATE INDEX IF NOT EXISTS idx_im_monitoring_user_id
    ON im_monitoring_operation (user_id);

-- 按被监控人反查
CREATE INDEX IF NOT EXISTS idx_im_monitoring_target_user_id
    ON im_monitoring_operation (target_user_id);

-- 清理过期记录走 expire_time
CREATE INDEX IF NOT EXISTS idx_im_monitoring_expire_time
    ON im_monitoring_operation (expire_time);

-- 同一租户下同一对关系只允许一条。
-- 应用层 addMonitoring 已有 count 前置校验，但那是先查后插、并非原子，
-- 并发添加会同时通过校验。这里用唯一约束兜底，把重复行挡在库外，
-- 冲突异常由 ImMonitoringSessionService 的写库兜底逻辑记 ERROR 后放行，
-- 不会影响接口返回（Redis 才是权威来源，库只是持久化副本）。
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uk_im_monitoring_user_target'
    ) THEN
        ALTER TABLE im_monitoring_operation
            ADD CONSTRAINT uk_im_monitoring_user_target
            UNIQUE (tenant_id, user_id, target_user_id);
    END IF;
END
$$;
