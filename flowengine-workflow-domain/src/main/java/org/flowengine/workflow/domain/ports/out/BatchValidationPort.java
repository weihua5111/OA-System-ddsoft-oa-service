package org.flowengine.workflow.domain.ports.out;

import org.flowengine.workflow.domain.service.WorkflowBusinessException;

/**
 * 批量操作验证端口
 * 
 * <p>替代原来对 flowengine-community-api.BatchValidationUtils 的直接引用。
 * 验证规则完全由 Workflow Domain 自己定义，不再依赖外部 BC。
 */
public interface BatchValidationPort {

    int MAX_BATCH_SIZE = 100;

    /**
     * 验证批量操作数量
     */
    default void validateBatchSize(int size, String operation) {
        if (size <= 0) {
            throw new WorkflowBusinessException("批量" + operation + "数量必须大于0");
        }
        if (size > MAX_BATCH_SIZE) {
            throw new WorkflowBusinessException("批量" + operation + "数量不能超过" + MAX_BATCH_SIZE);
        }
    }
}
