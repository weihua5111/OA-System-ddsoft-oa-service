package org.flowengine.common.satoken.core.service;

import cn.dev33.satoken.stp.StpInterface;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import org.flowengine.common.core.enums.UserType;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.PermissionService;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * sa-token 权限管理实现类
 *
 * @author 陈伟华
 */
public class SaPermissionImpl implements StpInterface {

    /**
     * 获取菜单权限列表
     * <p>
     * 20261002-chenweihua：修复 superadmin 稳定 403。原逻辑在「会话对象存在但
     * menuPermission 为 null/空」时直接返回空列表，sa-token 判定为无权限；
     * 现在这种残缺会话（历史上部分登录路径写入的 LoginUser 未带权限）改为
     * 按 loginId 回源数据库，与「会话缺失」分支同口径，权限以服务端数据为准。
     * 会话数据健康时行为不变，仍零额外查询。
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Object loginUser = LoginHelper.getLoginUser();
        // 20261002-chenweihua：getLoginId 反射失败返回 null，先判空再比较，消除原写法对 null 的隐式依赖
        Object sessionLoginId = loginUser == null ? null : getLoginId(loginUser);
        if (sessionLoginId == null || !sessionLoginId.equals(loginId)) {
            return loadMenuPermissionFromDb(loginId);
        }
        UserType userType = UserType.getUserType(getUserType(loginUser));
        if (userType == UserType.APP_USER) {
            // 其他端 自行根据业务编写
        }
        Object menuPermission = getMenuPermission(loginUser);
        if (menuPermission instanceof Collection) {
            Collection<?> coll = (Collection<?>) menuPermission;
            if (!coll.isEmpty()) {
                List<String> result = new ArrayList<>();
                for (Object item : coll) {
                    if (item != null) {
                        result.add(item.toString());
                    }
                }
                return result;
            }
        }
        // 20261002-chenweihua：会话存在但权限集合缺失/为空（残缺会话），回源数据库而非返回空权限
        return loadMenuPermissionFromDb(loginId);
    }

    /**
     * 按 loginId 回源数据库菜单权限
     * 20261002-chenweihua：从 getPermissionList 抽出，供「会话缺失」与「权限缺失」两处共用
     */
    private List<String> loadMenuPermissionFromDb(Object loginId) {
        PermissionService permissionService = getPermissionService();
        if (ObjectUtil.isNotNull(permissionService)) {
            return new ArrayList<>(permissionService.getMenuPermission(parseUserId(loginId)));
        } else {
            throw new ServiceException("PermissionService 实现类不存在");
        }
    }

    /**
     * 获取角色权限列表
     * 20261002-chenweihua：与菜单权限同口径修复——残缺会话（rolePermission 为 null/空）
     * 不再返回空列表，改按 loginId 回源数据库，@SaCheckRole 的判定行为随之恢复正确。
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Object loginUser = LoginHelper.getLoginUser();
        Object sessionLoginId = loginUser == null ? null : getLoginId(loginUser);
        if (sessionLoginId == null || !sessionLoginId.equals(loginId)) {
            return loadRolePermissionFromDb(loginId);
        }
        UserType userType = UserType.getUserType(getUserType(loginUser));
        if (userType == UserType.APP_USER) {
            // 其他端 自行根据业务编写
        }
        Object rolePermission = getRolePermission(loginUser);
        if (rolePermission instanceof Collection) {
            Collection<?> coll = (Collection<?>) rolePermission;
            if (!coll.isEmpty()) {
                List<String> result = new ArrayList<>();
                for (Object item : coll) {
                    if (item != null) {
                        result.add(item.toString());
                    }
                }
                return result;
            }
        }
        // 20261002-chenweihua：会话存在但角色集合缺失/为空（残缺会话），回源数据库
        return loadRolePermissionFromDb(loginId);
    }

    /**
     * 按 loginId 回源数据库角色权限
     * 20261002-chenweihua：从 getRoleList 抽出，供「会话缺失」与「权限缺失」两处共用
     */
    private List<String> loadRolePermissionFromDb(Object loginId) {
        PermissionService permissionService = getPermissionService();
        if (ObjectUtil.isNotNull(permissionService)) {
            return new ArrayList<>(permissionService.getRolePermission(parseUserId(loginId)));
        } else {
            throw new ServiceException("PermissionService 实现类不存在");
        }
    }

    /**
     * 解析 loginId（userType:userId）中的用户ID
     * 20261002-chenweihua：格式非法时抛出明确异常，替代原先按索引取值的隐式越界风险
     */
    private long parseUserId(Object loginId) {
        String id = String.valueOf(loginId);
        int index = id.lastIndexOf(':');
        String numeric = index >= 0 ? id.substring(index + 1) : id;
        try {
            return Long.parseLong(numeric.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("loginId 格式非法: " + loginId);
        }
    }

    private PermissionService getPermissionService() {
        try {
            return SpringUtils.getBean(PermissionService.class);
        } catch (Exception e) {
            return null;
        }
    }

    private Object getLoginId(Object loginUser) {
        try {
            return loginUser.getClass().getMethod("getLoginId").invoke(loginUser);
        } catch (Exception e) {
            return null;
        }
    }

    private String getUserType(Object loginUser) {
        try {
            return (String) loginUser.getClass().getMethod("getUserType").invoke(loginUser);
        } catch (Exception e) {
            return null;
        }
    }

    private Object getMenuPermission(Object loginUser) {
        try {
            return loginUser.getClass().getMethod("getMenuPermission").invoke(loginUser);
        } catch (Exception e) {
            return null;
        }
    }

    private Object getRolePermission(Object loginUser) {
        try {
            return loginUser.getClass().getMethod("getRolePermission").invoke(loginUser);
        } catch (Exception e) {
            return null;
        }
    }

}
