package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;

import java.util.List;
import java.util.Optional;

/**
 * 流程定义版本快照仓储接口（DDD 端口）
 * 封装 fe_wf_process_definition 表的版本化快照操作
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface ProcessDefinitionVersionRepository {

    /**
     * 按主键查询
     */
    Optional<ProcessDefinitionVersion> findById(Long id);

    /**
     * 保存（新增），回填主键
     */
    ProcessDefinitionVersion save(ProcessDefinitionVersion version);

    /**
     * 查询指定 model_key 下最大 version 号
     */
    Integer findMaxVersionByKey(String modelKey);

    /**
     * 统计引用了指定 model_key + version 的运行中实例数
     */
    long countActiveInstancesByVersion(String modelKey, Integer version);

    /**
     * 查询某 model_key 下所有历史 version
     */
    List<ProcessDefinitionVersion> findAllVersionsByKey(String modelKey);

    /**
     * 按 model_key + version 精确查询
     */
    Optional<ProcessDefinitionVersion> findByKeyAndVersion(String modelKey, Integer version);
}
