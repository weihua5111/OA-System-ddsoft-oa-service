package org.flowengine.infrastructure.pm.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 轻量用户选择器查询（20261127-chenweihua，契约 05 §30）
 * <p>
 * 只读 sys_user/sys_dept 投影，不落 PM 实体；租户条件由 TenantLineInnerInterceptor 自动追加。
 * PG 会把未加引号的别名折叠为小写，故别名必须双引号保留驼峰。
 */
@Mapper
public interface PmUserMapper {

    @Select("<script>"
            + "SELECT u.user_id AS \"userId\", u.nick_name AS \"nickName\", d.dept_name AS \"deptName\" "
            + "FROM sys_user u LEFT JOIN sys_dept d ON u.dept_id = d.dept_id AND d.del_flag = '0' "
            + "WHERE u.del_flag = '0' AND u.status = '0' "
            + "<if test=\"keyword != null and keyword != ''\">"
            + "AND (u.user_name LIKE CONCAT('%', #{keyword}, '%') OR u.nick_name LIKE CONCAT('%', #{keyword}, '%')) "
            + "</if>"
            + "ORDER BY u.user_id LIMIT 50"
            + "</script>")
    List<Map<String, Object>> searchUsers(@Param("keyword") String keyword);
}