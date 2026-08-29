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
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * sa-token 权限管理实现类
 *
 * @author 陈伟华
 */
public class SaPermissionImpl implements StpInterface {

    /**
     * 获取菜单权限列表
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Object loginUser = LoginHelper.getLoginUser();
        if (ObjectUtil.isNull(loginUser) || !getLoginId(loginUser).equals(loginId)) {
            PermissionService permissionService = getPermissionService();
            if (ObjectUtil.isNotNull(permissionService)) {
                List<String> list = Arrays.stream(loginId.toString().split(":"))
                    .filter(s -> !s.isEmpty()).collect(Collectors.toList());
                return new ArrayList<>(permissionService.getMenuPermission(Long.parseLong(list.get(1))));
            } else {
                throw new ServiceException("PermissionService 实现类不存在");
            }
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
        return new ArrayList<>();
    }

    /**
     * 获取角色权限列表
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Object loginUser = LoginHelper.getLoginUser();
        if (ObjectUtil.isNull(loginUser) || !getLoginId(loginUser).equals(loginId)) {
            PermissionService permissionService = getPermissionService();
            if (ObjectUtil.isNotNull(permissionService)) {
                List<String> list = Arrays.stream(loginId.toString().split(":"))
                    .filter(s -> !s.isEmpty()).collect(Collectors.toList());
                return new ArrayList<>(permissionService.getRolePermission(Long.parseLong(list.get(1))));
            } else {
                throw new ServiceException("PermissionService 实现类不存在");
            }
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
        return new ArrayList<>();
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
