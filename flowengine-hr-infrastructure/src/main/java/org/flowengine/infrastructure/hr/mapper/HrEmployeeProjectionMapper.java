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
 * <p>主岗位取 COALESCE(extension.primary_post_id, min(sys_user_post.post_id))：
 * 主岗真源由 extension.primary_post_id 承载（修复轮 R1 裁决：sys_user 无 post_id 列、
 * sys_user_post 无主岗标志），存量无标记用户回退最小 post_id 兼容。
 * sys_user_post 在 tenant.excludes 名单内（无 tenant_id 列），子查询不会被租户拦截器强加条件。
 * sys_post 实表无 del_flag 列，只能按 status 过滤。
 * 员工状态真源是 sys_user.status（sys_user_extension 实表无 employee_status 列）。
 * extension.user_id 无唯一约束（实测仅普通索引），join 以 max(id) 收敛单行，
 * 防止脏数据导致花名册行翻倍 / detail selectOne 抛 TooManyResultsException。
 *
 * <p>20261117-chenweihua：注解 SQL 被 MyBatis 当 XML 片段解析，比较运算符禁用裸 &lt;（如 &lt;&gt;）——
 * 启动期 SAXParseException 直接炸 mapper 注册（实测崩溃），不等值一律 !=（PG 等价）；
 * 回归守卫见 HrMapperAnnotationSqlXmlTest。
 */
@Mapper
public interface HrEmployeeProjectionMapper {

    // ==================== 派生字段子查询片段（T6 投影补全） ====================
    // 20261117-chenweihua：派生字段一律相关子查询取单值（LIMIT 1），不 join 单据表 —— 避免行翻倍。
    // 「最近生效」排序口径：业务日期倒序（NULLS LAST）+ id 倒序兜底同日多单。
    // hr_* 表带 tenant_id 且不在 tenant.excludes，租户拦截器对整个语句（含子查询）统一追加条件。

    /** 最近生效入职单的试用月数（V20261117_03 起 hr_onboarding.user_id 生效回写后可关联） */
    String LATEST_PROBATION_MONTHS = """
        (SELECT ob.probation_months FROM hr_onboarding ob
          WHERE ob.user_id = u.user_id AND ob.del_flag = '0' AND ob.approval_status = 'effected'
          ORDER BY ob.planned_entry_date DESC NULLS LAST, ob.id DESC LIMIT 1)""";

    /** 最近生效转正单的转正日期 */
    String LATEST_REGULAR_DATE = """
        (SELECT rg.regular_date FROM hr_regularization rg
          WHERE rg.user_id = u.user_id AND rg.del_flag = '0' AND rg.approval_status = 'effected'
          ORDER BY rg.regular_date DESC NULLS LAST, rg.id DESC LIMIT 1)""";

    /** 最近生效离职单的离职类型（前端 leaveReason 以离职类型承载，同口径） */
    String LATEST_LEAVE_TYPE = """
        (SELECT ofb.type FROM hr_offboarding ofb
          WHERE ofb.user_id = u.user_id AND ofb.del_flag = '0' AND ofb.approval_status = 'effected'
          ORDER BY ofb.last_work_date DESC NULLS LAST, ofb.id DESC LIMIT 1)""";

    /** 最近生效离职单的最后工作日 */
    String LATEST_LEAVE_DATE = """
        (SELECT ofb.last_work_date FROM hr_offboarding ofb
          WHERE ofb.user_id = u.user_id AND ofb.del_flag = '0' AND ofb.approval_status = 'effected'
          ORDER BY ofb.last_work_date DESC NULLS LAST, ofb.id DESC LIMIT 1)""";

    /** 入职日期：extension.hire_date 优先（T6 生效写入），回退 sys_user.entry_date（存量系统用户） */
    String ENTRY_DATE_EXPR = "COALESCE(e.hire_date, u.entry_date)";

    /**
     * 主岗位：extension.primary_post_id 承载（入职/异动生效写入），回退 min(sys_user_post.post_id)
     * 兼容存量无主岗标记用户（修复轮 R1：min 口径在新主岗 id > 旧主岗 id 时读侧主岗不变，台账失真）。
     */
    String PRIMARY_POST_EXPR =
            "COALESCE(e.primary_post_id, (SELECT min(up.post_id) FROM sys_user_post up WHERE up.user_id = u.user_id))";

    /**
     * 试用期满日：入职日期 + 试用月数（月末钳制由 make_interval 保证）。
     * date+interval 原生返回 timestamp，外包 ::date 定型 —— formal_date 的 COALESCE 全 date 分支
     * 类型一致，LocalDate 映射不受 timestamp 混型影响（修复轮 R1 Important-1）。
     */
    String PROBATION_END_EXPR =
            "(" + ENTRY_DATE_EXPR + " + make_interval(months => COALESCE(" + LATEST_PROBATION_MONTHS + ", 0)))::date";

    /** 员工投影列清单（page/detail 共用，避免两处漂移） */
    String EMPLOYEE_COLUMNS = """
        SELECT u.user_id, u.user_name, u.nick_name, u.sex, u.employee_no,
               u.dept_id, d.dept_name,
        """ + "        " + PRIMARY_POST_EXPR + " AS post_id,\n" + """
               (SELECT p.post_name FROM sys_post p
                 WHERE p.post_id =
        """ + "           " + PRIMARY_POST_EXPR + ") AS post_name,\n" + """
               u.status, (u.status = '0') AS account_active,
               u.phonenumber, u.email, u.avatar, u.user_level, u.address,
               COALESCE(e.id_card, u.id_card) AS id_card,
        """ + "        " + ENTRY_DATE_EXPR + " AS entry_date,\n" + """
               COALESCE(
        """ + "           " + LATEST_REGULAR_DATE + ",\n" + """
                   u.formal_date,
        """ + "           CASE WHEN " + ENTRY_DATE_EXPR + " IS NOT NULL THEN " + PROBATION_END_EXPR + " END\n" + """
               ) AS formal_date,
        """ + "        " + LATEST_PROBATION_MONTHS + " AS probation_months,\n" + """
               CASE
                   WHEN
        """ + "           " + LATEST_LEAVE_TYPE + " IS NOT NULL\n" + """
                   THEN CASE WHEN
        """ + "           " + LATEST_LEAVE_TYPE + " = '退休' THEN 'retired' ELSE 'left' END\n" + """
                   WHEN
        """ + "           " + LATEST_REGULAR_DATE + " IS NULL AND " + ENTRY_DATE_EXPR + " IS NOT NULL\n" + """
                        AND
        """ + "           " + PROBATION_END_EXPR + " > CURRENT_DATE\n" + """
                   THEN 'probation'
                   ELSE 'regular'
               END AS emp_status,
        """ + "        " + LATEST_LEAVE_DATE + " AS leave_date,\n" + """
        """ + "        " + LATEST_LEAVE_TYPE + " AS leave_reason,\n" + """
               e.bank_card, e.job_level_id AS level_id,
               COALESCE(
                   (SELECT ed.degree FROM hr_education ed
                     WHERE ed.user_id = u.user_id AND ed.del_flag = '0'
                       AND ed.degree IS NOT NULL AND ed.degree != ''
                     ORDER BY CASE ed.degree WHEN '博士' THEN 1 WHEN '硕士' THEN 2 WHEN '本科' THEN 3 WHEN '大专' THEN 4 ELSE 5 END,
                              ed.end_date DESC NULLS LAST, ed.id DESC LIMIT 1),
                   u.education) AS education,
               u.remark, u.create_time,
               e.birth_date AS birthday, e.first_work_date AS work_start_date,
               e.native_place, e.nation, e.nationality,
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

    /** 员工全部岗位 id（post_id 升序；主岗以投影 PRIMARY_POST_EXPR 为准，首个不必是主岗） */
    @Select("SELECT up.post_id FROM sys_user_post up WHERE up.user_id = #{userId} ORDER BY up.post_id")
    List<Long> selectPostIdsByUserId(@Param("userId") Long userId);

    /**
     * 当年工号最大流水（T6 工号生成器）：前缀 + 4 位任意字符（与前端 nextEmployeeNo 的
     * 「前缀开头且长度 8」口径一致）；同长字符串 max 即数值最大，非数字后缀由生成器解析兜底。
     * 工号真源在 sys_user.employee_no（extension 无此列，需求说明口径按实表修正）。
     */
    @Select("SELECT max(u.employee_no) FROM sys_user u WHERE u.del_flag = '0' AND u.employee_no LIKE CONCAT(#{prefix}, '____')")
    String selectMaxEmployeeNoByPrefix(@Param("prefix") String prefix);

    /** 工号存在性（含停用账号；逻辑删账号的工号可复用，与前端 employees 列表口径一致） */
    @Select("SELECT count(1) FROM sys_user u WHERE u.del_flag = '0' AND u.employee_no = #{employeeNo}")
    long countByEmployeeNo(@Param("employeeNo") String employeeNo);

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