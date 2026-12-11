package org.flowengine.workflow.domain.repository;

/**
 * 信号日志清理仓储端口（fe_wf_signal_log，DDD 端口）。
 *
 * <p>AD-002 第八批（ModelApplicationService 注入端口化）新增：只承载模型彻底删除
 * 级联清理用到的「按流程定义 key 删除信号日志」这一个动作。
 * 方法集取 application 实际调用到的最小子集，实现类上未被调用的方法不进端口。
 */
public interface SignalLogRepository {

    /**
     * 按流程定义 key 删除信号日志（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code signalLogMapper.deleteByProcDefKey} 直连。
     *
     * @param procKey 流程定义 key（=modelKey）
     * @return 受影响行数
     */
    int deleteByProcDefKey(String procKey);
}