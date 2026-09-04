package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.StepDefinition;

import java.util.List;

/**
 * 步骤定义仓储接口（DDD 端口）
 * 封装 fe_wf_step_definition 表查询操作
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface StepDefinitionRepository {

    /**
     * 按 model_key 查询所有未删除步骤定义
     */
    List<StepDefinition> findByModelKey(String modelKey);
}
