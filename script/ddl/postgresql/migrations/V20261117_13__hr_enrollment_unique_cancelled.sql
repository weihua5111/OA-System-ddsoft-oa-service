-- ============================================================================
-- V20261117_13 人事管理 · 培训报名唯一索引口径对齐「取消不占」（20261117-chenweihua B3-T3 修复轮 R1 Important-1）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b3-t3-report.md（修复轮 R1）
-- 背景  ：V20261117_11 的 uk_hr_training_enrollment (plan_id, course_id, user_id)
--         WHERE del_flag='0' 不排除 cancelled——前端 enrollment.vue 明文「取消不占」
--         （头注释 L3 / occupiedOf L57 / resolveEnroll L154 均 status !== 'cancelled'），
--         服务层 create 照前端语义对取消后重报 insert 新行（HrTrainingEnrollmentApplicationServiceImpl
--         update 注释「取消后重报走新建」），旧索引下取消→重报必撞唯一冲突 500。
-- 裁决  ：控制方裁决改索引口径而非服务改复用旧行——部分唯一索引排除 cancelled，
--         同人同计划同课程至多一条「未删除且非取消」报名；取消行不占唯一键，重报新建行合法。
--         服务层三键非取消态防重保留作双保险（中文提示先于库约束，唯一索引兜底并发窗口）。
--         不改 _11 文件（已应用迁移文件冻结）；新迁移改 schema 对象合规（照 _06/_10 先例）。
-- 前置  ：加索引前 psql 核实 (plan_id, course_id, user_id) WHERE del_flag='0'
--         AND status<>'cancelled' 无重复行（20261118 实测 hr_training_enrollment 0 行，
--         空表安全；见 b3-t3-report.md 修复轮 R1 迁移证据）。
-- 版本号：psql 查 flyway_schema_history 最新 20261117.09 + 目录占用至 _12，严格递增取 _13。
-- 目标库：PostgreSQL @ 127.0.0.1:5432 / db=postgres（Docker oa-postgres 转发实例；localhost 会命中
--         本机另一旧 postgres 实例——flyway 停在 20261028，勿误连，见 b1-t6-report.md）。
-- 幂等性：DROP INDEX IF EXISTS + CREATE UNIQUE INDEX，重放安全（psql 两遍 exit 0 验证）。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：仅 DROP INDEX IF EXISTS uk_hr_training_enrollment（同名重建，无数据删除）。
-- ============================================================================

-- 培训报名：同人同计划同课程至多一条未删除且非取消报名（取消不占，重报新建行）
DROP INDEX IF EXISTS uk_hr_training_enrollment;
CREATE UNIQUE INDEX uk_hr_training_enrollment
    ON hr_training_enrollment (plan_id, course_id, user_id)
    WHERE del_flag = '0' AND status <> 'cancelled';

-- 表注释同步口径（_11 原注释「未删除内唯一」未排除 cancelled，与取消重报语义冲突）
COMMENT ON TABLE hr_training_enrollment IS '培训报名（计划×课程×员工；同人同计划同课程未删除且非取消内唯一防重复报名，取消不占可重报新建行，部分唯一索引库级兜底；completed 沉淀学分证书）';
