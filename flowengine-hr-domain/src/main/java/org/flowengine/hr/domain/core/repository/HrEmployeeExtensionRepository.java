package org.flowengine.hr.domain.core.repository;

import java.time.LocalDate;

/**
 * 员工扩展信息只写仓储端口（sys_user_extension 的 bank_card / job_level_id / hire_date / primary_post_id 四列）。
 * 20261117-chenweihua：偏差说明（b0-t6 需求说明允许）——admin 的 SysUserExtensionService 在
 * flowengine-admin-api 模块（依赖重，hr 不应反向依赖 admin），故 hr-infrastructure 建只写
 * 四列的 Mapper 直写；读路径仍走 HrEmployeeProjectionMapper 的 join 投影，不在此端口开口。
 * 员工主数据（sys_user）写路径依旧转发 ISysUserService，本端口不碰 sys_user。
 * primary_post_id 承载主岗（修复轮 R1 裁决），投影 COALESCE 优先取本列。
 */
public interface HrEmployeeExtensionRepository {

    /**
     * 入职生效建档：新建扩展行（hire_date/job_level_id/bank_card/primary_post_id 四列 + 审计列）。
     * 仅用于入职生效新建 sys_user 之后（此时必无扩展行）或调级/主岗写入时用户尚无扩展行的回退建档；
     * 返回影响行数。operator 为登录用户 id 字符串（应用层 HrAudit 取值，审计口径与 hr_* 表一致）。
     */
    int insertHireInfo(Long userId, Long jobLevelId, LocalDate hireDate, String bankCard,
                       Long primaryPostId, String operator);

    /**
     * 调级（转正/异动生效）：UPDATE 该用户全部未删除扩展行的 job_level_id。
     * 返回影响行数：0 表示该用户尚无扩展行（存量系统用户），调用方应回退 insertHireInfo。
     */
    int updateJobLevel(Long userId, Long jobLevelId, String operator);

    /**
     * 异动主岗（修复轮 R1）：UPDATE 该用户全部未删除扩展行的 primary_post_id。
     * 返回影响行数：0 表示尚无扩展行，调用方应回退 insertHireInfo（primaryPostId 落新行）。
     */
    int updatePrimaryPost(Long userId, Long primaryPostId, String operator);
}