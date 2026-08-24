package org.flowengine.form.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.model.aggregate.AppClassifyPermission;
import org.springframework.stereotype.Repository;
import org.flowengine.form.domain.repository.AppClassifyPermissionRepository;
import org.flowengine.form.infrastructure.mapper.AppClassifyPermissionMapper;
import org.flowengine.infrastructure.form.persistence.AppClassifyPermissionPO;
import org.flowengine.common.core.utils.SnowflakeIdUtils;

import java.util.List;
import java.util.Map;

/**
 * 应用分类权限仓储实现
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AppClassifyPermissionRepositoryImpl implements AppClassifyPermissionRepository {

    private final AppClassifyPermissionMapper appClassifyPermissionMapper;

    @Override
    public List<Map<String, Object>> findPermissionsByClassifyId(String classifyId) {
        return appClassifyPermissionMapper.selectByClassifyId(classifyId).stream()
                .map(po -> {
                    Map<String, Object> map = new java.util.HashMap<>();
                    map.put("id", po.getId());
                    map.put("targetId", po.getTargetId());
                    map.put("targetName", po.getTargetName());
                    map.put("permissionType", po.getPermissionType());
                    return map;
                })
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    public void deletePermissionsByClassifyId(String classifyId) {
        appClassifyPermissionMapper.deleteByClassifyId(classifyId);
    }

    @Override
    public void insertPermissions(List<Map<String, Object>> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            return;
        }
        List<AppClassifyPermissionPO> poList = permissions.stream()
                .map(map -> {
                    AppClassifyPermissionPO po = new AppClassifyPermissionPO();
                    po.setId(SnowflakeIdUtils.nextIdStr());
                    po.setClassifyId((String) map.get("classifyId"));
                    po.setPermissionType((String) map.get("permissionType"));
                    po.setTargetId((String) map.get("targetId"));
                    po.setTargetName((String) map.get("targetName"));
                    return po;
                })
                .collect(java.util.stream.Collectors.toList());
        appClassifyPermissionMapper.insertBatch(poList);
    }
}
