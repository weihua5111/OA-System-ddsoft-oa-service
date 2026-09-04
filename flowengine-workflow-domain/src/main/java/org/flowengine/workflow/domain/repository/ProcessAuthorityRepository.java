package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcessAuthority;

import java.util.List;

/**
 * 流程权限仓储接口（DDD 端口）
 * 封装 fe_wf_process_authority 表查询操作
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface ProcessAuthorityRepository {

    /**
     * 按 model_key（或 model.id 字符串）查询所有权限规则
     */
    List<ProcessAuthority> findByModelKey(String modelKeyOrModelId);
}
