package org.flowengine.infrastructure.hr.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.projection.HrPostView;

import java.util.List;

/**
 * 员工/部门/岗位只读投影 Mapper（跨表 join，@Select 注解零 XML，照 AddressPermissionMapper 先例）。
 * 20261117-chenweihua：列别名一律小写下划线 —— PG 把未加引号别名折叠成小写，
 * 驼峰别名会让 mapUnderscoreToCamelCase 映射失配（技能坑⑦）。
 *
 * <p>主岗位取 sys_user_post 最小 post_id：sys_user.post_id 列无人维护（实测全空），不采信；
 * sys_user_post 在 tenant.excludes 名单内（无 tenant_id 列），子查询不会被租户拦截器强加条件。
 * sys_post 实表无 del_flag 列，只能按 status 过滤。
 * 员工状态真源是 sys_user.status（sys_user_extension 实表无 employee_status 列）。
 * extension.user_id 无唯一约束（实测仅普通索引），join 以 max(id) 收敛单行，
 * 防止脏数据导致花名册行翻倍 / detail selectOne 抛 TooManyResultsException。
 */
@Mapper
public interface HrEmployeeProjectionMapper {

    /** 员工投影列清单（page/detail 共用，避免两处漂移） */
    String EMPLOYEE_COLUMNS = """
        SELECT u.user_id, u.user_name, u.nick_name, u.sex, u.employee_no,
               u.dept_id, d.dept_name,
               (SELECT min(up.post_id) FROM sys_user_post up WHERE up.user_id = u.user_id) AS post_id,
               (SELECT p.post_name FROM sys_post p
                 WHERE p.post_id = (SELECT min(up.post_id) FROM sys_user_post up WHERE up.user_id = u.user_id)) AS post_name,
               u.status, u.phonenumber, u.email, u.avatar, u.user_level, u.education, u.address,
               COALESCE(e.id_card, u.id_card) AS id_card,
               u.entry_date, u.formal_date, u.remark, u.create_time,
               e.birth_date AS birthday, e.first_work_date, e.native_place, e.nation, e.nationality,
               e.english_name, e.political, e.marital_status, e.id_type, e.id_expiry,
               e.hukou_type, e.hukou_address, e.social_security_no, e.housing_fund_no,
               e.emergency_contact, e.emergency_phone, e.live_address, e.id_card_address
        FROM sys_user u
        LEFT JOIN sys_user_extension e ON e.user_id = u.user_id AND e.del_flag = '0'
             AND e.id = (SELECT max(e2.id) FROM sys_user_extension e2 WHERE e2.user_id = u.user_id AND e2.del_flag = '0')
        LEFT JOIN sys_dept d ON d.dept_id = u.dept_id AND d.del_flag = '0'
        """;

    /** 员工花名册分页（keyword 姓名/账号/工号模糊；分页由 PaginationInnerInterceptor 接管） */
    @Select("<script>" + EMPLOYEE_COLUMNS + """
        WHERE u.del_flag = '0'
        <if test="keyword != null and keyword != ''">
            AND (u.nick_name LIKE CONCAT('%', #{keyword}, '%')
              OR u.user_name LIKE CONCAT('%', #{keyword}, '%')
              OR u.employee_no LIKE CONCAT('%', #{keyword}, '%'))
        </if>
        <if test="deptId != null">AND u.dept_id = #{deptId}</if>
        <if test="status != null and status != ''">AND u.status = #{status}</if>
        ORDER BY u.user_id
        </script>""")
    Page<HrEmployeeView> selectEmployeePage(Page<HrEmployeeView> page,
                                            @Param("keyword") String keyword,
                                            @Param("deptId") Long deptId,
                                            @Param("status") String status);

    /** 员工档案详情 */
    @Select(EMPLOYEE_COLUMNS + " WHERE u.user_id = #{userId} AND u.del_flag = '0'")
    HrEmployeeView selectEmployeeByUserId(@Param("userId") Long userId);

    /** 员工全部岗位 id（首个为主岗位） */
    @Select("SELECT up.post_id FROM sys_user_post up WHERE up.user_id = #{userId} ORDER BY up.post_id")
    List<Long> selectPostIdsByUserId(@Param("userId") Long userId);

    /** 部门列表（负责人姓名 join sys_user） */
    @Select("<script>" + """
        SELECT d.dept_id, d.parent_id, d.dept_name, d.dept_code, d.order_num,
               d.leader, lu.nick_name AS leader_name, d.status
        FROM sys_dept d
        LEFT JOIN sys_user lu ON lu.user_id = d.leader AND lu.del_flag = '0'
        WHERE d.del_flag = '0'
        <if test="keyword != null and keyword != ''">
            AND d.dept_name LIKE CONCAT('%', #{keyword}, '%')
        </if>
        <if test="status != null and status != ''">AND d.status = #{status}</if>
        ORDER BY d.parent_id, d.order_num, d.dept_id
        </script>""")
    List<HrDeptView> selectDeptList(@Param("keyword") String keyword, @Param("status") String status);

    /** 岗位列表（sys_post 无 del_flag 列，不加该过滤） */
    @Select("<script>" + """
        SELECT p.post_id, p.dept_id, p.post_code, p.post_name, p.post_category, p.post_sort, p.status, p.remark
        FROM sys_post p
        WHERE 1 = 1
        <if test="keyword != null and keyword != ''">
            AND (p.post_name LIKE CONCAT('%', #{keyword}, '%') OR p.post_code LIKE CONCAT('%', #{keyword}, '%'))
        </if>
        <if test="status != null and status != ''">AND p.status = #{status}</if>
        ORDER BY p.post_sort, p.post_id
        </script>""")
    List<HrPostView> selectPostList(@Param("keyword") String keyword, @Param("status") String status);
}