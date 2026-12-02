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

    /**
     * 批量查询多个部门下的用户。
     *
     * 意图：构建部门用户树时每个部门都查一次 {@link #selectByDeptId} 会形成 N+1，
     * 这里一次取回后由调用方按 dept_id 分组。过滤条件与单查版本一致以保证结果等价。
     * 单查版本没有 ORDER BY，顺序由数据库自行决定；批量取数必须显式排序，
     * 否则同一部门内的用户顺序会随执行计划漂移。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    @Select("<script>SELECT u.user_id AS userId, u.dept_id AS deptId, u.user_name AS userName, "
            + "u.nick_name AS nickName, u.avatar, "
            + "u.email, u.phonenumber, u.sex, u.post_id AS postId, u.post_name AS postName, "
            + "u.department_name AS departmentName, u.del_flag AS delFlag "
            + "FROM sys_user u "
            + "WHERE u.dept_id IN <foreach collection='deptIds' item='id' open='(' separator=',' close=')'>"
            + "#{id}</foreach> AND (u.del_flag = '0' OR u.del_flag IS NULL) "
            + "ORDER BY u.dept_id, u.user_id</script>")
    List<SysUserPO> selectByDeptIds(@Param("deptIds") List<Long> deptIds);

    /**
     * 批量按用户 ID 查询用户（用于列表页「创建人」等姓名列的批量回填，避免 N+1）。
     *
     * <p>：原写法在 {@code @Select} 注解 SQL 里直接使用了 {@code <foreach>} 标签，
     * 但 MyBatis 的注解 SQL 默认按「纯文本 SQL」解析，<b>不会</b>识别 XML 动态标签；
     * 只有把整条 SQL 用 {@code <script>} 包裹，MyBatis 才会走 XMLScriptBuilder 展开 {@code <foreach>}。
     * 之前未包裹导致下发的 SQL 里带有字面量
     * {@code IN <foreach collection='userIds' ...>#{id}</foreach>}，PostgreSQL 直接语法报错，
     * 调用方（ProcessDefinitionApplicationService#fillCreatorNames）catch 成 WARN 后静默降级，
     * 表现为流程定义列表「创建人」列永远为空。
     *
     * <p>userIds 元素形如 "1"、"2"（由上游把 fe_wf_model.create_by 的 {@code sys_user:1} 归一化得到）。
     * <p>：{@code sys_user.user_id} 是 bigint，而参数经 MyBatis 绑定后是 varchar，
     * PostgreSQL <b>不会</b>在 {@code bigint = varchar} 上做隐式转换，会直接报
     * {@code operator does not exist: bigint = character varying}（列表「创建人」依旧为空）。
     * 因此显式写成 {@code CAST(#{id} AS bigint)}：既让比较可解析，又能继续命中 user_id 索引。
     * 调用方已保证传入的元素全为数字，非数字值（如 "system"）不会进入本查询。
     */
    @Select("<script>SELECT u.user_id AS userId, u.dept_id AS deptId, u.user_name AS userName, "
            + "u.nick_name AS nickName, u.avatar, "
            + "u.email, u.phonenumber, u.sex, u.post_id AS postId, u.post_name AS postName, "
            + "u.department_name AS departmentName, u.del_flag AS delFlag "
            + "FROM sys_user u "
            + "WHERE u.user_id IN <foreach collection='userIds' item='id' open='(' separator=',' close=')'>"
            + "CAST(#{id} AS bigint)</foreach> AND (u.del_flag = '0' OR u.del_flag IS NULL)</script>")
    List<SysUserPO> selectByUserIds(@Param("userIds") List<String> userIds);

    @Select("SELECT u.user_id AS userId, u.dept_id AS deptId, u.user_name AS userName, "
            + "u.nick_name AS nickName, u.avatar, "
            + "u.email, u.phonenumber, u.sex, u.post_id AS postId, u.post_name AS postName, "
            + "u.department_name AS departmentName, u.del_flag AS delFlag "
            + "FROM sys_user u "
            + "WHERE u.user_id = #{userId} AND (u.del_flag = '0' OR u.del_flag IS NULL) LIMIT 1")
    SysUserPO selectByLoginName(@Param("userId") Long userId);

    // 20261201-chenweihua：原 OR/AND 无括号，del_flag 只约束 nickname 分支，删除用户会被精确登录名命中；
    // 调用方只取第一条， LIMIT 1 避免前导通配扫出全表后全部回传。
    @Select("SELECT user_id AS userId, dept_id AS deptId, user_name AS userName, "
            + "nick_name AS nickName, avatar, "
            + "email, phonenumber, sex, post_id AS postId, post_name AS postName, "
            + "department_name AS departmentName, del_flag AS delFlag "
            + "FROM sys_user "
            + "WHERE (user_name = #{userName} OR nick_name LIKE CONCAT('%', #{userName}, '%')) "
            + "AND (del_flag = '0' OR del_flag IS NULL) LIMIT 1")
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
