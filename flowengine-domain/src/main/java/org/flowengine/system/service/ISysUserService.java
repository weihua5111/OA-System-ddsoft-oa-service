package org.flowengine.system.service;

import org.flowengine.system.domain.vo.SysUserVo;
import java.util.List;

/**
 * 用户服务接口（领域层契约）
 * <p>
 * 定义基础设施层访问外部系统（ruoyi-system）的契约。
 * 返回 ruoyi-system 的标准 VO，与运行时实现兼容。
 *
 * @author 陈伟华
 */
public interface ISysUserService {

    SysUserVo selectUserById(Long userId);

    SysUserVo selectUserByUserName(String userName);

    List<SysUserVo> selectUserList(SysUserVo user);

    List<SysUserVo> selectAllocatedList(Long roleId);

    List<SysUserVo> selectUnallocatedList(Long roleId);

    int insertUser(SysUserVo user);

    int updateUser(SysUserVo user);

    int deleteUserById(Long userId);

    int deleteUserByIds(Long[] userIds);

    int resetPwd(SysUserVo user);

    int resetUserPwd(Long userId, String password);

    int updateUserStatus(SysUserVo user);

    int updateUserProfile(SysUserVo user);

    int updateUserAvatar(String userName, String avatar);

    int resetUserPwd(String userName, String password);

    String exportUser(List<SysUserVo> userList);

    int importUser(List<SysUserVo> userList, Boolean isUpdateSupport);

    String checkUserNameUnique(String userName);

    String checkPhoneUnique(String phonenumber);

    SysUserVo selectUserByPhonenumber(String phonenumber);

    String checkEmailUnique(String email);

    List<SysUserVo> selectUserListByDept(Long deptId);
}
