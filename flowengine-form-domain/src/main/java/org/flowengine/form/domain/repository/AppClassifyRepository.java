package org.flowengine.form.domain.repository;

import org.flowengine.form.domain.model.aggregate.AppClassify;
import java.util.List;
import java.util.Map;

/**
 * 应用分类仓储接口
 *
 * @author 陈伟华
 */
public interface AppClassifyRepository {

    /**
     * 根据ID查询分类
     */
    AppClassify findById(String id);

    /**
     * 查询所有分类
     */
    List<AppClassify> findAll();

    /**
     * 根据父ID查询子类
     */
    List<AppClassify> findByParentId(String parentId);

    /**
     * 根据ID列表查询
     */
    List<AppClassify> findByIds(List<String> ids);

    /**
     * 查询所有分类（用于树形构建）
     */
    List<AppClassify> findAllForTree();

    /**
     * 根据父ID统计子分类数量
     */
    long countByParentId(String parentId);

    /**
     * 保存（新增或更新）
     */
    AppClassify save(AppClassify classify);

    /**
     * 根据ID删除
     */
    void deleteById(String id);

    /**
     * 根据分类ID查询权限列表
     */
    List<Map<String, Object>> findPermissionsByClassifyId(String classifyId);

    /**
     * 批量删除权限
     */
    void deletePermissionsByClassifyId(String classifyId);

    /**
     * 批量插入权限
     */
    void insertPermissions(List<Map<String, Object>> permissions);
}
