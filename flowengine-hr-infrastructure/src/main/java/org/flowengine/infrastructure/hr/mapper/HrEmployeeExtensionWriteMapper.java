package org.flowengine.infrastructure.hr.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工扩展信息只写 Mapper（sys_user_extension 四列：bank_card / job_level_id / hire_date / primary_post_id）。
 * 20261117-chenweihua：偏差说明（b0-t6 需求说明允许）——admin SysUserExtensionService 在
 * flowengine-admin-api（依赖重），hr 不反向依赖 admin，这里只写生效联动所需四列，
 * 不做整行读写（读走 HrEmployeeProjectionMapper join 投影）。
 * primary_post_id 承载主岗（修复轮 R1 裁决：sys_user 无 post_id 列、sys_user_post 无主岗标志）。
 *
 * <p>tenant_id 不显式写入：sys_user_extension 不在 tenant.excludes 名单，
 * TenantLineInnerInterceptor 对 INSERT 自动追加租户列、对 UPDATE 自动追加租户条件。
 * 列别名/参数一律小写下划线口径；id 由仓储实现以 IdWorker 雪花生成（与 ASSIGN_ID 同源）。
 */
@Mapper
public interface HrEmployeeExtensionWriteMapper {

    /** 入职生效建档：新建扩展行（仅四业务列 + 审计列，其余列留空） */
    @Insert("""
        INSERT INTO sys_user_extension
            (id, user_id, job_level_id, hire_date, bank_card, primary_post_id,
             del_flag, create_by, create_time, update_by, update_time)
        VALUES
            (#{id}, #{userId}, #{jobLevelId}, #{hireDate}, #{bankCard}, #{primaryPostId},
             '0', #{operator}, #{now}, #{operator}, #{now})
        """)
    int insertHireInfo(@Param("id") Long id,
                       @Param("userId") Long userId,
                       @Param("jobLevelId") Long jobLevelId,
                       @Param("hireDate") LocalDate hireDate,
                       @Param("bankCard") String bankCard,
                       @Param("primaryPostId") Long primaryPostId,
                       @Param("operator") String operator,
                       @Param("now") LocalDateTime now);

    /** 调级：UPDATE 该用户全部未删除扩展行（投影按 max(id) 收敛读，全量更新保持多行一致） */
    @Update("""
        UPDATE sys_user_extension
        SET job_level_id = #{jobLevelId}, update_by = #{operator}, update_time = #{now}
        WHERE user_id = #{userId} AND del_flag = '0'
        """)
    int updateJobLevel(@Param("userId") Long userId,
                       @Param("jobLevelId") Long jobLevelId,
                       @Param("operator") String operator,
                       @Param("now") LocalDateTime now);

    /** 异动主岗：UPDATE 该用户全部未删除扩展行（与 updateJobLevel 同多行一致口径） */
    @Update("""
        UPDATE sys_user_extension
        SET primary_post_id = #{primaryPostId}, update_by = #{operator}, update_time = #{now}
        WHERE user_id = #{userId} AND del_flag = '0'
        """)
    int updatePrimaryPost(@Param("userId") Long userId,
                          @Param("primaryPostId") Long primaryPostId,
                          @Param("operator") String operator,
                          @Param("now") LocalDateTime now);
}