package org.flowengine.form.domain.service;

import java.util.List;
import java.util.Map;

/**
 * 20260402-应用分类服务接口
 * 定义应用分类相关的业务用例
 */
public interface AppClassifyService {

    /**
     * 查询分类列表（树形结构）
     */
    List<Map<String, Object>> findTreeList(String groupName, String parentId);

    /**
     * 根据ID列表查询分类
     */
    List<Map<String, Object>> findByIds(String groupIds);

    /**
     * 根据ID查询分类详情
     */
    Map<String, Object> findById(String id);

    /**
     * 保存分类
     */
    String save(Map<String, Object> data, String userId, String userName);

    /**
     * 删除分类
     */
    boolean delete(String id);

    /**
     * 批量删除分类
     */
    int deleteBatch(String... ids);
}
