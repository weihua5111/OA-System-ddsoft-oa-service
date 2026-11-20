package org.flowengine.system.service;

import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.domain.bo.SysUserSettingsBo;
import org.flowengine.system.domain.vo.SysUserExportVo;
import org.flowengine.system.domain.vo.SysUserSettingsVo;
import org.flowengine.system.domain.vo.SysUserVo;

import java.util.Collection;
import java.util.List;

/**
 * 用户 业务层
 *
 * @author 陈伟华
 */
public interface ISysUserService {


    /**
     * 根据条件分页查询用户列表
     *
     * @param user      用户信息
     * @param pageQuery 发呢也
     * @return 用户信息
     */
    TableDataInfo<SysUserVo> selectPageUserList(SysUserBo user, PageQuery pageQuery);

    /**
     * 导出用户列表
     *
     * @param user 用户信息
     * @return 用户信息集合信息
     */
    List<SysUserExportVo> selectUserExportList(SysUserBo user);

    /**
     * 根据条件分页查询已分配用户角色列表
     *
     * @param user      用户信息
     * @param pageQuery 分页
     * @return 用户信息集合信息
     */
    TableDataInfo<SysUserVo> selectAllocatedList(SysUserBo user, PageQuery pageQuery);

    /**
     * 根据条件分页查询未分配用户角色列表
     *
     * @param user      用户信息
     * @param pageQuery 分页
     * @return 用户信息集合信息
     */
    TableDataInfo<SysUserVo> selectUnallocatedList(SysUserBo user, PageQuery pageQuery);

    /**
     * 通过用户名查询用户
     *
     * @param userName 用户名
     * @return 用户对象信息
     */
    SysUserVo selectUserByUserName(String userName);

    /**
     * 通过手机号查询用户
     *
     * @param phonenumber 手机号
     * @return 用户对象信息
     */
    SysUserVo selectUserByPhonenumber(String phonenumber);

    /**
     * 通过用户ID查询用户
     *
     * @param userId 用户ID
     * @return 用户对象信息
     */
    SysUserVo selectUserById(Long userId);

    /**
     * 通过用户ID串查询用户
     *
     * @param userIds 用户ID串
     * @param deptId  部门id
     * @return 用户列表信息
     */
    List<SysUserVo> selectUserByIds(List<Long> userIds, Long deptId);

    /**
     * 根据用户ID查询用户所属角色组
     *
     * @param userId 用户ID
     * @return 结果
     */
    String selectUserRoleGroup(Long userId);

    /**
     * 根据用户ID查询用户所属岗位组
     *
     * @param userId 用户ID
     * @return 结果
     */
    String selectUserPostGroup(Long userId);

    /**
     * 校验用户账号是否唯一
     *
     * @param user 用户信息
     * @return 结果
     */
    boolean checkUserNameUnique(SysUserBo user);

    /**
     * 校验手机号码是否唯一
     *
     * @param user 用户信息
     * @return 结果
     */
    boolean checkPhoneUnique(SysUserBo user);

    /**
     * 校验email是否唯一
     *
     * @param user 用户信息
     * @return 结果
     */
    boolean checkEmailUnique(SysUserBo user);

    /**
     * 校验用户是否允许操作
     *
     * @param userId 用户ID
     */
    void checkUserAllowed(Long userId);

    /**
     * 校验用户是否有数据权限
     *
     * @param userId 用户id
     */
    void checkUserDataScope(Long userId);

    /**
     * 新增用户信息
     *
     * @param user 用户信息
     * @return 结果
     */
    int insertUser(SysUserBo user);

    /**
     * 注册用户信息
     *
     * @param user 用户信息
     * @return 结果
     */
    boolean registerUser(SysUserBo user, String tenantId);

    /**
     * 修改用户信息
     *
     * @param user 用户信息
     * @return 结果
     */
    int updateUser(SysUserBo user);

    /**
     * 用户授权角色
     *
     * @param userId  用户ID
     * @param roleIds 角色组
     */
    void insertUserAuth(Long userId, Long[] roleIds);

    /**
     * 修改用户状态
     *
     * @param userId 用户ID
     * @param status 账号状态
     * @return 结果
     */
    int updateUserStatus(Long userId, String status);

    /**
     * 修改用户基本信息
     *
     * @param user 用户信息
     * @return 结果
     */
    int updateUserProfile(SysUserBo user);

    /**
     * 修改用户头像
     *
     * @param userId 用户ID
     * @param avatar 头像地址
     * @return 结果
     */
    boolean updateUserAvatar(Long userId, Long avatar);

    /**
     * 重置用户密码
     *
     * @param userId   用户ID
     * @param password 密码
     * @return 结果
     */
    int resetUserPwd(Long userId, String password);

    /**
     * 通过用户ID删除用户
     *
     * @param userId 用户ID
     * @return 结果
     */
    int deleteUserById(Long userId);

    /**
     * 批量删除用户信息
     *
     * @param userIds 需要删除的用户ID
     * @return 结果
     */
    int deleteUserByIds(Long[] userIds);

    /**
     * 通过部门id查询当前部门所有用户
     *
     * @param deptId 部门id
     * @return 结果
     */
    List<SysUserVo> selectUserListByDept(Long deptId);

    /**
     * 按一批部门id查询用户（跨部门汇总场景，避免逐个部门查一次）
     *
     * <p>与 {@link #selectUserListByDept(Long)} 的差别只在于把 N 次单部门查询合并成一次
     * {@code dept_id IN (...)}，单部门调用也可直接用它替代。排序仍按 user_id 升序，
     * 保证结果稳定。</p>
     *
     * <p>开发时间：2026-10-05
     * 作者：chenweihua</p>
     *
     * @param deptIds 部门id列表；为空时返回空集合
     * @return 命中这些部门的用户列表
     */
    List<SysUserVo> selectUserListByDeptIds(Collection<Long> deptIds);

    /**
     * 根据用户ID列表批量查询用户信息（用于编辑部门等场景：负责人可能是其他部门的用户）
     *
     * @param userIds 用户ID列表
     * @return 用户列表（按输入顺序）
     */
    List<SysUserVo> listByIds(List<Long> userIds);

    /**
     * 更新用户语言和主题设置
     *
     * @param userId 目标用户 ID，由登录态决定，不接受前端传值
     * @param bo     用户个人设置(只包含locale和themeSettings)
     * @return 结果
     */
    int updateUserSettings(Long userId, SysUserSettingsBo bo);

    /**
     * 查询用户的个人设置（语言与主题）
     *
     * <p>与 updateUserSettings 对应，供 GET /system/user/settings 读取。
     * 只查 locale / themeSettings 两列，避免把整行用户数据带出。
     *
     * @param userId 目标用户 ID，由登录态决定，不接受前端传值
     * @return 个人设置；用户不存在时返回 null
     */
    SysUserSettingsVo selectUserSettings(Long userId);
}
