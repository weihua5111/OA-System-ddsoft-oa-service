package org.flowengine.form.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * 应用分类权限仓储接口
 *
 * @author 陈伟华
 */
public interface AppClassifyPermissionRepository {

    /**
     * 根据分类ID查询权限列表
     */
    List<Map<String, Object>> findPermissionsByClassifyId(String classifyId);

    /**
     * 根据分类ID删除权限
     */
    void deletePermissionsByClassifyId(String classifyId);

    /**
     * 批量插入权限
     */
    void insertPermissions(List<Map<String, Object>> permissions);
}
