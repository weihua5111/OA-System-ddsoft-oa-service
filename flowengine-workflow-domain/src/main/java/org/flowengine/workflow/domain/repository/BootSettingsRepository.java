package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.BootSettings;
import java.util.Optional;

/**
 * 引导配置仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：引导配置的持久化操作，不包含业务逻辑
 */
public interface BootSettingsRepository {

    /**
     * 根据流程定义ID查询引导配置
     * @param definitionId 流程定义ID
     * @return 引导配置，不存在时返回空
     */
    Optional<BootSettings> findByDefinitionId(String definitionId);

    /**
     * 保存引导配置
     * @param bootSettings 引导配置领域对象
     * @return 保存后的引导配置
     */
    BootSettings save(BootSettings bootSettings);

    /**
     * 更新引导配置
     * @param bootSettings 引导配置领域对象
     * @return 更新后的引导配置
     */
    BootSettings update(BootSettings bootSettings);

    /**
     * 根据ID删除引导配置
     * @param id 配置ID
     */
    void deleteById(Long id);
}