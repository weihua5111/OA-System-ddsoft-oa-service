package org.flowengine.workflow.domain.repository;

/**
 * 流程任务清理仓储端口（fe_wf_task，DDD 端口）。
 *
 * <p>AD-002 第八批（ModelApplicationService 注入端口化）新增：只承载模型彻底删除
 * 级联清理用到的「按流程定义 key 物理删除任务行」这一个动作。
 *
 * <p><b>为什么独立建端口而不复用 {@link TaskRepository}</b>：TaskRepository 的适配器
 * 落 {@code TaskMapper}（TaskPO 列集），本端口落 {@code ProcTaskMapper}（ProcTaskPO 列集），
 * 两者虽同表但列集/映射不同源，按第五批「列集不同源刻意分立」的先例分开，
 * 避免调用方误以为同一数据源。
 */
public interface ProcTaskRepository {

    /**
     * 按流程定义 key 物理删除任务行（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code procTaskMapper.deleteByProcKey} 直连。
     *
     * @param procKey 流程定义 key（=modelKey）
     * @return 受影响行数
     */
    int deleteByProcKey(String procKey);
}