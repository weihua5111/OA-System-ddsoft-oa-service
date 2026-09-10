package org.flowengine.workflow.infrastructure.sys.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;

import java.util.List;

/**
 * 系统用户查询（与 ruoyi sys_user 表对应）
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUserPO> {

    @Select("SELECT user_id AS userId, dept_id AS deptId, user_name AS userName, "
            + "nick_name AS nickName, avatar, "
            + "email, phonenumber, sex, post_id AS postId, post_name AS postName, "
            + "department_name AS departmentName, del_flag AS delFlag "
            + "FROM sys_user "
            + "WHERE user_id = #{userId} AND (del_flag = '0' OR del_flag IS NULL) LIMIT 1")
    SysUserPO selectByUserId(@Param("userId") Long userId);

    @Select("SELECT u.user_id AS userId, u.dept_id AS deptId, u.user_name AS userName, "
            + "u.nick_name AS nickName, u.avatar, "
            + "u.email, u.phonenumber, u.sex, u.post_id AS postId, u.post_name AS postName, "
            + "u.department_name AS departmentName, u.del_flag AS delFlag "
            + "FROM sys_user u "
            + "WHERE u.user_id = #{userId} AND (u.del_flag = '0' OR u.del_flag IS NULL) LIMIT 1")
    SysUserPO selectUserDetailById(@Param("userId") String userId);

    @Select("SELECT u.user_id AS userId, u.dept_id AS deptId, u.user_name AS userName, "
            + "u.nick_name AS nickName, u.avatar, "
            + "u.email, u.phonenumber, u.sex, u.post_id AS postId, u.post_name AS postName, "
            + "u.department_name AS departmentName, u.del_flag AS delFlag "
            + "FROM sys_user u "
            + "WHERE u.dept_id = #{deptId} AND (u.del_flag = '0' OR u.del_flag IS NULL)")
    List<SysUserPO> selectByDeptId(@Param("deptId") Long deptId);

    @Select("SELECT u.user_id AS userId, u.dept_id AS deptId, u.user_name AS userName, "
            + "u.nick_name AS nickName, u.avatar, "
            + "u.email, u.phonenumber, u.sex, u.post_id AS postId, u.post_name AS postName, "
            + "u.department_name AS departmentName, u.del_flag AS delFlag "
            + "FROM sys_user u "
            + "WHERE u.user_id IN <foreach collection='userIds' item='id' open='(' separator=',' close=')'>"
            + "#{id}</foreach> AND (u.del_flag = '0' OR u.del_flag IS NULL)")
    List<SysUserPO> selectByUserIds(@Param("userIds") List<String> userIds);

    @Select("SELECT u.user_id AS userId, u.dept_id AS deptId, u.user_name AS userName, "
            + "u.nick_name AS nickName, u.avatar, "
            + "u.email, u.phonenumber, u.sex, u.post_id AS postId, u.post_name AS postName, "
            + "u.department_name AS departmentName, u.del_flag AS delFlag "
            + "FROM sys_user u "
            + "WHERE u.user_id = #{userId} AND (u.del_flag = '0' OR u.del_flag IS NULL) LIMIT 1")
    SysUserPO selectByLoginName(@Param("userId") Long userId);

    @Select("SELECT user_id AS userId, dept_id AS deptId, user_name AS userName, "
            + "nick_name AS nickName, avatar, "
            + "email, phonenumber, sex, post_id AS postId, post_name AS postName, "
            + "department_name AS departmentName, del_flag AS delFlag "
            + "FROM sys_user "
            + "WHERE user_name = #{userName} OR nick_name LIKE CONCAT('%', #{userName}, '%') "
            + "AND (del_flag = '0' OR del_flag IS NULL)")
    List<SysUserPO> selectByUserNameOrNickName(@Param("userName") String userName);

    @Select("SELECT u.user_id AS userId, u.dept_id AS deptId, u.user_name AS userName, "
            + "u.nick_name AS nickName, u.avatar, "
            + "u.email, u.phonenumber, u.sex, u.post_id AS postId, u.post_name AS postName, "
            + "u.department_name AS departmentName, u.del_flag AS delFlag "
            + "FROM sys_user u "
            + "INNER JOIN sys_user_post up ON u.user_id = up.user_id "
            + "WHERE up.post_id = #{postId} AND (u.del_flag = '0' OR u.del_flag IS NULL)")
    List<SysUserPO> selectByPostId(@Param("postId") Long postId);

    /** 查询用户岗位ID列表，供流程发起权限匹配 */
    @Select("SELECT post_id FROM sys_user_post WHERE user_id = #{userId}")
    List<Long> selectPostIdsByUserId(@Param("userId") Long userId);
}
