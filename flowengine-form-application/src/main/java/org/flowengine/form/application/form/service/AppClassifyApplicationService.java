package org.flowengine.form.application.form.service;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.service.AppClassifyService;
import org.flowengine.form.domain.model.aggregate.AppClassify;
import org.flowengine.form.domain.model.aggregate.AppClassifyPermission;
import org.flowengine.form.domain.repository.AppClassifyPermissionRepository;
import org.flowengine.form.domain.repository.AppClassifyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 应用分类应用服务
 * 封装应用分类相关的业务用例
 *
 */
@Slf4j
@Service("formAppClassifyService")
@RequiredArgsConstructor
public class AppClassifyApplicationService implements AppClassifyService {

    private final AppClassifyRepository appClassifyRepository;
    private final AppClassifyPermissionRepository appClassifyPermissionRepository;

    private static final String DEL_FLAG_NORMAL = "0";
    private static final String DEL_FLAG_DELETE = "1";

    /**
     * 查询分类列表（树形结构）
     */
    public List<Map<String, Object>> findTreeList(String groupName, String parentId) {
        List<AppClassify> allClassify = appClassifyRepository.findAll();

        List<AppClassify> result;
        if (StrUtil.isNotBlank(parentId) && !"0".equals(parentId)) {
            result = allClassify.stream()
                    .filter(c -> parentId.equals(c.getParentId()))
                    .collect(Collectors.toList());
        } else {
            result = allClassify.stream()
                    .filter(AppClassify::isRoot)
                    .collect(Collectors.toList());
        }

        // 构建树形结构
        return buildTree(result, allClassify);
    }

    /**
     * 构建树形结构
     */
    private List<Map<String, Object>> buildTree(List<AppClassify> roots, List<AppClassify> all) {
        List<Map<String, Object>> tree = new ArrayList<>();
        for (AppClassify classify : roots) {
            Map<String, Object> node = convertToMap(classify);
            List<AppClassify> children = all.stream()
                    .filter(c -> Objects.equals(classify.getId(), c.getParentId()))
                    .collect(Collectors.toList());
            if (CollUtil.isNotEmpty(children)) {
                node.put("children", buildTree(children, all));
            }
            tree.add(node);
        }
        return tree;
    }

    /**
     * 根据ID列表查询分类
     */
    public List<Map<String, Object>> findByIds(String groupIds) {
        if (StrUtil.isBlank(groupIds)) {
            return new ArrayList<>();
        }
        List<String> ids = Arrays.asList(groupIds.split(","));
        List<AppClassify> list = appClassifyRepository.findByIds(ids);
        return list.stream().map(this::convertToMap).collect(Collectors.toList());
    }

    /**
     * 根据ID查询分类详情
     */
    public Map<String, Object> findById(String id) {
        if (StrUtil.isBlank(id)) {
            return new HashMap<>();
        }
        AppClassify classify = appClassifyRepository.findById(id);
        if (classify == null) {
            return new HashMap<>();
        }
        Map<String, Object> result = convertToMap(classify);

        // 查询权限信息
        List<Map<String, Object>> permissions = appClassifyPermissionRepository.findPermissionsByClassifyId(id);
        if (CollUtil.isNotEmpty(permissions)) {
            List<Map<String, Object>> userList = new ArrayList<>();
            List<Map<String, Object>> officeList = new ArrayList<>();
            List<Map<String, Object>> roleList = new ArrayList<>();
            for (Map<String, Object> perm : permissions) {
                Map<String, Object> permMap = new HashMap<>();
                permMap.put("id", perm.get("id"));
                permMap.put("targetId", perm.get("targetId"));
                permMap.put("targetName", perm.get("targetName"));
                String permissionType = (String) perm.get("permissionType");
                switch (permissionType) {
                    case AppClassifyPermission.TYPE_USER:
                        userList.add(permMap);
                        break;
                    case AppClassifyPermission.TYPE_OFFICE:
                        officeList.add(permMap);
                        break;
                    case AppClassifyPermission.TYPE_ROLE:
                        roleList.add(permMap);
                        break;
                }
            }
            result.put("useUserList", userList);
            result.put("useOfficeList", officeList);
            result.put("useRoleList", roleList);
        }
        return result;
    }

    /**
     * 保存分类
     */
    @Transactional
    public String save(Map<String, Object> data, String userId, String userName) {
        String id = (String) data.get("id");
        String parentId = (String) data.get("parentId");
        String groupName = (String) data.get("groupName");

        AppClassify classify;
        boolean isNew = StrUtil.isBlank(id);

        if (isNew) {
            classify = new AppClassify();
            classify.setId(java.util.UUID.randomUUID().toString());
            classify.setCreateBy(userName);
            classify.setCreateTime(LocalDateTime.now());
        } else {
            classify = appClassifyRepository.findById(id);
            if (classify == null) {
                return "分类不存在";
            }
            classify.setUpdateBy(userName);
            classify.setUpdateTime(LocalDateTime.now());
        }

        // 设置字段
        classify.setParentId(StrUtil.isNotBlank(parentId) ? parentId : "0");
        classify.setGroupName(groupName);
        classify.setIcon((String) data.get("icon"));
        classify.setAppIcon((String) data.get("appIcon"));
        classify.setDisplayDiagram((String) data.get("displayDiagram"));
        classify.setBackgroundImage((String) data.get("backgroundImage"));

        Object sortObj = data.get("sort");
        classify.setSort(sortObj != null ? ((Number) sortObj).intValue() : 0);

        Object toppingObj = data.get("topping");
        classify.setTopping(toppingObj != null ? ((Number) toppingObj).intValue() : 0);

        classify.setListStyle((String) data.get("listStyle"));
        classify.setPcShow((String) data.getOrDefault("pcShow", "1"));
        classify.setAppShow((String) data.getOrDefault("appShow", "1"));
        classify.setBriefIntroduction((String) data.get("briefIntroduction"));
        classify.setTitleColour((String) data.get("titleColour"));
        classify.setBriefIntroductionColour((String) data.get("briefIntroductionColour"));
        classify.setAgencyWork((String) data.get("agencyWork"));
        classify.setWorkDone((String) data.get("workDone"));
        classify.setGroupParameter((String) data.get("groupParameter"));
        classify.setTitle((String) data.get("title"));
        classify.setRemark((String) data.get("remark"));

        // 保存分类
        appClassifyRepository.save(classify);

        // 处理权限
        appClassifyPermissionRepository.deletePermissionsByClassifyId(classify.getId());

        List<Map<String, Object>> permissionsToInsert = new ArrayList<>();

        // 保存用户权限
        Object useUserListObj = data.get("useUserList");
        if (useUserListObj instanceof List) {
            List<Map<String, Object>> userList = (List<Map<String, Object>>) useUserListObj;
            for (Map<String, Object> user : userList) {
                Map<String, Object> permMap = new HashMap<>();
                permMap.put("classifyId", classify.getId());
                permMap.put("permissionType", AppClassifyPermission.TYPE_USER);
                permMap.put("targetId", String.valueOf(user.get("id")));
                permMap.put("targetName", (String) user.get("name"));
                permissionsToInsert.add(permMap);
            }
        }

        // 保存部门权限
        Object useOfficeListObj = data.get("useOfficeList");
        if (useOfficeListObj instanceof List) {
            List<Map<String, Object>> officeList = (List<Map<String, Object>>) useOfficeListObj;
            for (Map<String, Object> office : officeList) {
                Map<String, Object> permMap = new HashMap<>();
                permMap.put("classifyId", classify.getId());
                permMap.put("permissionType", AppClassifyPermission.TYPE_OFFICE);
                permMap.put("targetId", String.valueOf(office.get("id")));
                permMap.put("targetName", (String) office.get("title"));
                permissionsToInsert.add(permMap);
            }
        }

        // 保存角色权限
        Object useRoleListObj = data.get("useRoleList");
        if (useRoleListObj instanceof List) {
            List<Map<String, Object>> roleList = (List<Map<String, Object>>) useRoleListObj;
            for (Map<String, Object> role : roleList) {
                Map<String, Object> permMap = new HashMap<>();
                permMap.put("classifyId", classify.getId());
                permMap.put("permissionType", AppClassifyPermission.TYPE_ROLE);
                permMap.put("targetId", String.valueOf(role.get("id")));
                permMap.put("targetName", (String) role.get("name"));
                permissionsToInsert.add(permMap);
            }
        }

        // 批量插入权限
        appClassifyPermissionRepository.insertPermissions(permissionsToInsert);

        return null;
    }

    /**
     * 删除分类
     */
    @Transactional
    public boolean delete(String id) {
        if (StrUtil.isBlank(id)) {
            return false;
        }
        // 检查是否有子分类
        long childCount = appClassifyRepository.countByParentId(id);
        if (childCount > 0) {
            log.warn("删除分类失败: 存在子分类, id={}", id);
            return false;
        }

        // 逻辑删除
        appClassifyRepository.deleteById(id);

        // 删除权限
        appClassifyPermissionRepository.deletePermissionsByClassifyId(id);
        return true;
    }

    /**
     * 批量删除分类
     */
    @Transactional
    public int deleteBatch(String... ids) {
        int count = 0;
        for (String id : ids) {
            if (delete(id)) {
                count++;
            }
        }
        return count;
    }

    /**
     * PO转Map
     */
    private Map<String, Object> convertToMap(AppClassify classify) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", classify.getId());
        map.put("groupName", classify.getGroupName());
        map.put("parentId", classify.getParentId());
        map.put("icon", classify.getIcon());
        map.put("appIcon", classify.getAppIcon());
        map.put("displayDiagram", classify.getDisplayDiagram());
        map.put("backgroundImage", classify.getBackgroundImage());
        map.put("sort", classify.getSort());
        map.put("topping", classify.getTopping());
        map.put("listStyle", classify.getListStyle());
        map.put("pcShow", classify.getPcShow());
        map.put("appShow", classify.getAppShow());
        map.put("briefIntroduction", classify.getBriefIntroduction());
        map.put("titleColour", classify.getTitleColour());
        map.put("briefIntroductionColour", classify.getBriefIntroductionColour());
        map.put("agencyWork", classify.getAgencyWork());
        map.put("workDone", classify.getWorkDone());
        map.put("groupParameter", classify.getGroupParameter());
        map.put("title", classify.getTitle());
        map.put("createBy", classify.getCreateBy());
        map.put("createTime", classify.getCreateTime());
        map.put("updateBy", classify.getUpdateBy());
        map.put("updateTime", classify.getUpdateTime());
        map.put("remark", classify.getRemark());
        return map;
    }
}
