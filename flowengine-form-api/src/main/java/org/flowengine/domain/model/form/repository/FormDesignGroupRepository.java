package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.aggregate.FormDesignGroup;

import java.util.List;
import java.util.Optional;

/**
 * 20260328-陈伟华-表单设计分组仓储接口
 * 按领域对象拆分，单一职责
 */
public interface FormDesignGroupRepository {

    /**
     * 根据ID查询
     */
    Optional<FormDesignGroup> findById(String id);

    /**
     * 查询所有分组
     */
    List<FormDesignGroup> findAll();

    /**
     * 查询分组树
     */
    List<FormDesignGroup> findTree();

    /**
     * 查询分组树(索引)
     */
    List<FormDesignGroup> findTreeIndex();

    /**
     * 根据用户ID查询关注的分组树
     */
    List<FormDesignGroup> findTreeByUserId(String userId);

    /**
     * 查询所有子节点
     */
    List<FormDesignGroup> findAllChildrenList(String parentIds);

    /**
     * 更新子节点的父信息
     */
    void updateChildrenParentInfo(String id, String newParentIds, String newParentNames);

    /**
     * 删除子节点
     */
    void deleteChildren(String parentIds);

    /**
     * 保存分组
     */
    FormDesignGroup save(FormDesignGroup group);

    /**
     * 批量删除分组
     */
    boolean deleteByIds(String... ids);
}
