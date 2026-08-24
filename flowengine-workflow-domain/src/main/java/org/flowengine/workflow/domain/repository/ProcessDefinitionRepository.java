package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import java.util.List;
import java.util.Optional;

/**
 * 流程定义仓储接口
 */
public interface ProcessDefinitionRepository {

    /**
     * 根据Key查找流程定义
     */
    Optional<ProcessDefinition> findByKey(String key);

    /**
     * 根据Key和版本查找流程定义
     */
    Optional<ProcessDefinition> findByKeyAndVersion(String key, Integer version);

    /**
     * 根据ID查找流程定义
     */
    Optional<ProcessDefinition> findById(String id);

    /**
     * 保存流程定义
     */
    ProcessDefinition save(ProcessDefinition definition);

    /**
     * 更新流程定义
     */
    ProcessDefinition update(ProcessDefinition definition);

    /**
     * 根据分类查询流程定义列表
     */
    List<ProcessDefinition> findByCategory(String categoryId);

    /**
     * 获取最新版本的流程定义
     */
    Optional<ProcessDefinition> findLatestByKey(String key);

    /**
     * 检查流程定义是否存在
     */
    boolean existsByKey(String key);
}
