package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.user.SysUser;

import java.util.List;

/**
 * 系统用户仓储接口（DDD 端口 / 防腐层）
 * <p>
 * workflow 域通过此端口查询 sys_user 表，避免 application 层直接依赖
 * infrastructure 的 SysUserMapper/SysUserPO。
 *
 * @update  第 6 批 新增 findByUserIds：供 ProcessInstanceQueryService
 *         批量回填发起人姓名/部门（替代其直连 SysUserMapper.selectByUserIds），避免 N+1
 */
public interface SysUserRepository {

    /**
     * 根据用户 ID 查询用户信息
     *
     * @param userId 用户 ID
     * @return 用户领域模型；不存在返回 null
     */
    SysUser findByUserId(Long userId);

    /**
     * 查询用户的角色名称列表（工作名称表达式 {R} 占位符求值用）。
     *
     * @param userId 用户ID
     * @return 角色名称列表；用户无角色或 userId 为 null 时返回空列表
     */
    List<String> findRoleNamesByUserId(Long userId);

    /**
     * 根据一组用户 ID 批量查询用户信息。
     * <p>
     * 2 第 6 批：等价替换原 ProcessInstanceQueryService 里的
     * {@code sysUserMapper.selectByUserIds} 直连——自定义 SQL 原样转发，
     * 不过滤、不去重、不排序，重复 key 的合并由调用方决定。
     *
     * @param userIds 用户 ID 列表，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 用户领域模型列表；未命中返回空列表
     */
    List<SysUser> findByUserIds(List<String> userIds);

    /**
     * 按一组部门 ID 批量查询用户。
     * <p>
     * 2 第 6 批：等价转发 {@code SysUserMapper.selectByDeptIds} 自定义 SQL。
     * <p>
     * <b>口径说明</b>：原 SQL 带 {@code ORDER BY u.dept_id, u.user_id}——单查版本
     * {@code selectByDeptId} 没有ORDER BY，批量取数必须显式排序，否则同一部门内的
     * 用户顺序会随执行计划漂移。此处原样保留该排序，不做调整。
     * <p>
     * <b>调用方契约</b>：{@code IN} 列表长度随部门数增长，一次性下发会触达驱动参数上限，
     * 因此<b>调用方必须自行分批</b>后再调用本方法（见 application 层 BatchQueryUtil）。
     *
     * @param deptIds 部门ID列表，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 用户领域模型列表；未命中返回空列表
     */
    List<SysUser> findByDeptIds(List<Long> deptIds);

    /**
     * 按登录名或昵称查询用户。
     *
     * <p>：{@code fe_wf_inst_info.starter} 列在项目里存在<b>两套口径</b>——
     * 主 UI 发起路径（{@code ProcessInstanceLifecycleService}）写的是「数字用户 ID 字符串」，
     * 而 {@code ExternalUseService} 写的是 {@code dto.getLoginName()}，为空时还写字面量 "guest"。
     * 详情页要展示发起人姓名/部门，就必须同时吃得下这两种形态：
     * 纯数字走 {@link #findByUserId(Long)}，其余走本方法按用户名查。</p>
     *
     * @param userName 登录名或昵称，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 命中的用户列表；未命中返回空列表
     */
    List<SysUser> findByUserNameOrNickName(String userName);

    // ==================== AD-002 第五批新增（ProcessDefinitionApplicationService 注入端口化） ====================

    /**
     * 查询用户岗位 ID 列表（发起权限 post 类匹配用）。
     *
     * <p>口径逐字沿用 {@code SysUserMapper#selectPostIdsByUserId}，
     * 返回值原样透传（含 null），过滤由调用方承载。
     *
     * @param userId 用户ID
     * @return 岗位ID列表；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<Long> findPostIdsByUserId(Long userId);

    /**
     * 查询用户角色 ID 列表（发起权限 role 类匹配用）。
     *
     * <p>口径逐字沿用 {@code SysRoleMapper#selectRoleIdsByUserId}
     * （角色联查与 {@link #findRoleNamesByUserId} 同走 SysRoleMapper），
     * 返回值原样透传（含 null），过滤由调用方承载。
     *
     * @param userId 用户ID
     * @return 角色ID列表；Mapper 返回 null 时原样返回 null（薄委托）
     */
    List<Long> findRoleIdsByUserId(Long userId);
}
