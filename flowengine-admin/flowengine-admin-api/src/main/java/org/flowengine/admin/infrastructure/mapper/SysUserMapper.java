package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;
import org.flowengine.admin.domain.entity.SysUserEntity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 系统用户Mapper接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUserEntity> {

    /**
     * 查询社区业务所需的最小用户资料。
     *
     * <p>社区问答只需要用户 ID、账号、昵称和头像。这里不能调用 BaseMapper#selectById，
     * 因为 {@link SysUserEntity} 同时承载了多个历史版本的扩展字段，而部分数据库并没有
     * company_id、salt、phone 等字段。使用明确的最小字段投影，可以避免 MyBatis-Plus
     * 自动生成包含不存在字段的 SELECT，并降低用户敏感信息被无意读取的风险。</p>
     *
     * <p>当前 PostgreSQL 的 avatar 为 BIGINT 类型（OSS 对象 ID），显式转换为文本后可与
     * {@link SysUserEntity#getAvatar()} 的 String 类型稳定映射。</p>
     *
     * @param userId 当前登录用户 ID
     * @return 社区展示所需的用户资料；用户不存在或已删除时返回 null
     */
    @Select("""
        SELECT user_id, user_name, nick_name, CAST(avatar AS VARCHAR) AS avatar
        FROM sys_user
        WHERE user_id = #{userId} AND del_flag = '0'
        LIMIT 1
        """)
    SysUserEntity selectCommunityProfileById(@Param("userId") Long userId);

    /**
     * 根据登录名查询用户
     */
    @Select("SELECT * FROM sys_user WHERE user_name = #{userName} AND del_flag = '0' LIMIT 1")
    SysUserEntity selectByUserName(@Param("userName") String userName);

    /**
     * 根据手机号查询用户
     */
    @Select("SELECT * FROM sys_user WHERE phonenumber = #{phonenumber} AND del_flag = '0' LIMIT 1")
    SysUserEntity selectByPhonenumber(@Param("phonenumber") String phonenumber);

    /**
     * 根据邮箱查询用户
     */
    @Select("SELECT * FROM sys_user WHERE email = #{email} AND del_flag = '0' LIMIT 1")
    SysUserEntity selectByEmail(@Param("email") String email);

    /**
     * 分页查询用户列表
     */
    @Select("""
        SELECT * FROM sys_user 
        WHERE del_flag = '0'
        <if test='userName != null and userName != ""'>
            AND user_name LIKE CONCAT('%', #{userName}, '%')
        </if>
        <if test='nickName != null and nickName != ""'>
            AND nick_name LIKE CONCAT('%', #{nickName}, '%')
        </if>
        <if test='status != null and status != ""'>
            AND status = #{status}
        </if>
        <if test='deptId != null'>
            AND dept_id = #{deptId}
        </if>
        ORDER BY user_id DESC
        """)
    IPage<SysUserEntity> selectUserPage(Page<SysUserEntity> page, @Param("userName") String userName,
                                   @Param("nickName") String nickName,
                                   @Param("status") String status,
                                   @Param("deptId") Long deptId);

    /**
     * 查询部门下所有用户
     */
    @Select("SELECT * FROM sys_user WHERE dept_id = #{deptId} AND del_flag = '0' ORDER BY user_id")
    List<SysUserEntity> selectByDeptId(@Param("deptId") Long deptId);

    /**
     * 查询角色下所有用户
     */
    @Select("""
        SELECT u.* FROM sys_user u
        INNER JOIN sys_user_role ur ON u.user_id = ur.user_id
        WHERE ur.role_id = #{roleId} AND u.del_flag = '0'
        ORDER BY u.user_id
        """)
    List<SysUserEntity> selectByRoleId(@Param("roleId") Long roleId);

    /**
     * 更新用户登录信息
     */
    @Update("UPDATE sys_user SET login_ip = #{loginIp}, login_date = #{loginDate} WHERE user_id = #{userId}")
    int updateLoginInfo(@Param("userId") Long userId, @Param("loginIp") String loginIp,
                        @Param("loginDate") LocalDateTime loginDate);

    /**
     * 重置用户密码
     */
    @Update("UPDATE sys_user SET password = #{password}, salt = #{salt} WHERE user_id = #{userId}")
    int resetPassword(@Param("userId") Long userId, @Param("password") String password, @Param("salt") String salt);

    /**
     * 修改用户状态
     */
    @Update("UPDATE sys_user SET status = #{status} WHERE user_id = #{userId}")
    int changeStatus(@Param("userId") Long userId, @Param("status") String status);

    /**
     * 批量删除用户（逻辑删除）
     */
    @DeleteProvider(type = SysUserSqlProvider.class, method = "deleteByIds")
    int deleteByIds(@Param("ids") List<Long> ids);

    /**
     * SQL Provider for batch delete operations
     */
    class SysUserSqlProvider {
        /**
         * 生成批量删除SQL
         * 使用参数化查询防止SQL注入
         */
        public String deleteByIds(Map<String, Object> params) {
            List<Long> ids = (List<Long>) params.get("ids");
            if (ids == null || ids.isEmpty()) {
                return "UPDATE sys_user SET del_flag = '1' WHERE 1=0";
            }
            StringBuilder sql = new StringBuilder("UPDATE sys_user SET del_flag = '1' WHERE user_id IN (");
            for (int i = 0; i < ids.size(); i++) {
                sql.append(ids.get(i));
                if (i < ids.size() - 1) {
                    sql.append(",");
                }
            }
            sql.append(")");
            return sql.toString();
        }
    }

    /**
     * 检查登录名是否存在
     */
    @Select("SELECT COUNT(1) FROM sys_user WHERE user_name = #{userName} AND del_flag = '0' AND user_id != #{excludeUserId}")
    int checkUserNameUnique(@Param("userName") String userName, @Param("excludeUserId") Long excludeUserId);

    /**
     * 检查手机号是否存在
     */
    @Select("SELECT COUNT(1) FROM sys_user WHERE phonenumber = #{phonenumber} AND del_flag = '0' AND user_id != #{excludeUserId}")
    int checkPhonenumberUnique(@Param("phonenumber") String phonenumber, @Param("excludeUserId") Long excludeUserId);

    /**
     * 检查邮箱是否存在
     */
    @Select("SELECT COUNT(1) FROM sys_user WHERE email = #{email} AND del_flag = '0' AND user_id != #{excludeUserId}")
    int checkEmailUnique(@Param("email") String email, @Param("excludeUserId") Long excludeUserId);
}
