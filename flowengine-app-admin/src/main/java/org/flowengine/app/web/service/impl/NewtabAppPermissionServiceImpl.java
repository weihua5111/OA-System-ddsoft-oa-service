package org.flowengine.app.web.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.app.web.domain.entity.NewtabAppPermission;
import org.flowengine.app.web.domain.vo.NewtabAppVo;
import org.flowengine.app.web.mapper.NewtabAppPermissionMapper;
import org.flowengine.app.web.mapper.SysUserMapper;
import org.flowengine.app.web.service.INewtabAppPermissionService;
import org.flowengine.common.system.domain.SysUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 应用权限Service实现
 * 20260515-陈伟华-应用权限管理业务逻辑实现
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewtabAppPermissionServiceImpl implements INewtabAppPermissionService {

    private final NewtabAppPermissionMapper permissionMapper;
    private final SysUserMapper userMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean savePermissions(Long appId, List<Long> userIds, List<Long> deptIds, List<Long> roleIds) {
        // 20260515-陈伟华-先删除旧权限
        deletePermissions(appId);

        // 20260515-陈伟华-保存用户权限
        if (CollUtil.isNotEmpty(userIds)) {
            for (Long userId : userIds) {
                NewtabAppPermission permission = new NewtabAppPermission();
                permission.setAppId(appId);
                permission.setPermissionType("user");
                permission.setPermissionId(userId);
                permissionMapper.insert(permission);
            }
        }

        // 20260515-陈伟华-保存部门权限
        if (CollUtil.isNotEmpty(deptIds)) {
            for (Long deptId : deptIds) {
                NewtabAppPermission permission = new NewtabAppPermission();
                permission.setAppId(appId);
                permission.setPermissionType("dept");
                permission.setPermissionId(deptId);
                permissionMapper.insert(permission);
            }
        }

        // 20260515-陈伟华-保存角色权限
        if (CollUtil.isNotEmpty(roleIds)) {
            for (Long roleId : roleIds) {
                NewtabAppPermission permission = new NewtabAppPermission();
                permission.setAppId(appId);
                permission.setPermissionType("role");
                permission.setPermissionId(roleId);
                permissionMapper.insert(permission);
            }
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePermissions(Long appId) {
        // 20260515-陈伟华-删除应用的所有权限配置
        LambdaQueryWrapper<NewtabAppPermission> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabAppPermission::getAppId, appId);
        return permissionMapper.delete(wrapper) >= 0;
    }

    @Override
    public PermissionConfig getPermissions(Long appId) {
        // 20260515-陈伟华-查询应用的所有权限配置
        LambdaQueryWrapper<NewtabAppPermission> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabAppPermission::getAppId, appId);
        List<NewtabAppPermission> permissions = permissionMapper.selectList(wrapper);

        // 20260515-陈伟华-按类型分组
        List<Long> userIds = new ArrayList<>();
        List<Long> deptIds = new ArrayList<>();
        List<Long> roleIds = new ArrayList<>();

        for (NewtabAppPermission permission : permissions) {
            switch (permission.getPermissionType()) {
                case "user" -> userIds.add(permission.getPermissionId());
                case "dept" -> deptIds.add(permission.getPermissionId());
                case "role" -> roleIds.add(permission.getPermissionId());
            }
        }

        return new PermissionConfig(userIds, deptIds, roleIds);
    }

    @Override
    public boolean hasPermission(Long appId) {
        // 20260515-陈伟华-获取当前用户信息
        Long userId = LoginHelper.getUserId();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            return false;
        }

        // 20260515-陈伟华-查询应用权限配置
        LambdaQueryWrapper<NewtabAppPermission> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabAppPermission::getAppId, appId);
        List<NewtabAppPermission> permissions = permissionMapper.selectList(wrapper);

        // 20260515-陈伟华-如果没有配置权限，则所有人都可以访问
        if (CollUtil.isEmpty(permissions)) {
            return true;
        }

        // 20260515-陈伟华-检查用户权限
        for (NewtabAppPermission permission : permissions) {
            if ("user".equals(permission.getPermissionType())) {
                if (userId.equals(permission.getPermissionId())) {
                    return true;
                }
            }
            // 20260515-陈伟华-部门和角色权限检查待实现
            // TODO: 需要完善SysUser实体类，添加deptId和roles字段
        }

        return false;
    }

    @Override
    public List<NewtabAppVo> filterByPermission(List<NewtabAppVo> apps) {
        if (CollUtil.isEmpty(apps)) {
            return new ArrayList<>();
        }

        // 20260515-陈伟华-获取当前用户信息
        Long userId = LoginHelper.getUserId();
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            return new ArrayList<>();
        }

        // 20260515-陈伟华-获取所有应用ID
        List<Long> appIds = apps.stream()
                .map(NewtabAppVo::getId)
                .collect(Collectors.toList());

        // 20260515-陈伟华-查询所有应用的权限配置
        LambdaQueryWrapper<NewtabAppPermission> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(NewtabAppPermission::getAppId, appIds);
        List<NewtabAppPermission> permissions = permissionMapper.selectList(wrapper);

        // 20260515-陈伟华-按应用ID分组
        Map<Long, List<NewtabAppPermission>> permissionMap = permissions.stream()
                .collect(Collectors.groupingBy(NewtabAppPermission::getAppId));

        // 20260515-陈伟华-过滤有权限的应用
        return apps.stream()
                .filter(app -> hasPermissionForApp(app.getId(), permissionMap.get(app.getId()), user))
                .collect(Collectors.toList());
    }

    /**
     * 检查用户是否有应用权限
     * 20260515-陈伟华-根据权限配置判断用户是否有权限
     *
     * @param appId 应用ID
     * @param permissions 权限配置列表
     * @param user 用户信息
     * @return 是否有权限
     */
    private boolean hasPermissionForApp(Long appId, List<NewtabAppPermission> permissions, SysUser user) {
        // 20260515-陈伟华-如果没有配置权限，则所有人都可以访问
        if (CollUtil.isEmpty(permissions)) {
            return true;
        }

        // 20260515-陈伟华-检查用户权限
        for (NewtabAppPermission permission : permissions) {
            if ("user".equals(permission.getPermissionType())) {
                if (user.getUserId().equals(permission.getPermissionId())) {
                    return true;
                }
            }
            // 20260515-陈伟华-部门和角色权限检查待实现
            // TODO: 需要完善SysUser实体类，添加deptId和roles字段
        }

        return false;
    }
}
