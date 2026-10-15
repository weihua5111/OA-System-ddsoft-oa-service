package org.flowengine.workflow.domain.gateway;

import java.util.List;
import java.util.Map;

/**
 * 孤儿实例清理数据访问网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」。
 * {@code OrphanInstanceCleanupJob} 原先直接注入 {@code JdbcTemplate}，跨
 * {@code fe_wf_inst_info} / {@code fe_wf_step_sign_user} / {@code act_ru_*} 三组表裸写 SQL。
 * JdbcTemplate 属于基础设施实现细节，出现在 application 层即违反 R4。
 *
 * <p><b>为什么不复用既有仓储</b>：这里的查询本质是「跨边界一致性探测」——
 * 单条 SQL 同时问「业务主表有没有」和「引擎表有没有」，跨的是两个系统的边界，
 * 不属于 {@code InstInfoRepository} 任何单一聚合的职责。硬塞进仓储会让仓储承担
 * 编排语义；故按绞杀者模式收敛为独立端口，由 infrastructure 侧以 JdbcTemplate 落地。
 *
 * <p><b>返回 Map 而非领域模型</b>：本端口的调用方只需要 inst_id / exec_id 这类标量，
 * 实体读回来只为判空是浪费（详见 Job 内注释）。返回列名固定，由实现侧保证。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface OrphanCleanupGateway {

    /**
     * 类型 A：查「业务主表在、Flowable 无对应 execution」的实例 ID。
     *
     * <p>结果行固定含列 {@code inst_id}。
     *
     * @param statusApply       状态值「申请中」
     * @param statusRunning     状态值「执行中」
     * @param thresholdMinutes  创建时间早于该分钟数才算可疑
     * @param batchSize         单次返回上限，防止大事务
     */
    List<Map<String, Object>> selectOrphanInstIds(int statusApply, int statusRunning,
                                                  int thresholdMinutes, int batchSize);

    /**
     * 类型 A 处置：把指定实例标记为孤儿状态。
     *
     * <p>带状态前置条件（仅当仍处于申请中/执行中才更新），避免与正常流程推进竞态 ——
     * 扫描到执行的间隙里实例若已办结，此条 UPDATE 会返回 0，调用方跳过即可。
     *
     * @param statusOrphan  孤儿状态值
     * @param instId        实例 ID
     * @param statusApply   状态值「申请中」
     * @param statusRunning 状态值「执行中」
     * @return 受影响行数（0 表示状态已变，本轮跳过）
     */
    int markStatusOrphan(int statusOrphan, String instId, int statusApply, int statusRunning);

    /**
     * 类型 B：查「业务主表在、step_sign_user 为空」的实例 ID。
     *
     * <p>结果行固定含列 {@code inst_id}。
     *
     * @see #selectOrphanInstIds(int, int, int, int) 参数语义一致
     */
    List<Map<String, Object>> selectInstIdsWithoutSignUser(int statusApply, int statusRunning,
                                                           int thresholdMinutes, int batchSize);

    /**
     * 类型 C：查「Flowable 有 execution、业务主表没有」的孤立运行时记录。
     *
     * <p>结果行固定含列 {@code exec_id}（execution 主键）与 {@code inst_id}（业务键，可能为空）。
     *
     * @param batchSize 单次返回上限
     */
    List<Map<String, Object>> selectFlowableExecWithoutInstInfo(int batchSize);

    /**
     * 类型 C 处置：按 task → variable → execution 顺序清理 Flowable 运行时数据。
     *
     * <p>顺序不可颠倒：{@code act_ru_task} 与 {@code act_ru_variable} 都通过
     * {@code execution_id_} 关联到 {@code act_ru_execution}，先删父表会留下悬挂子记录。
     *
     * @param execId execution 主键
     */
    void deleteFlowableRuntimeData(String execId);
}
