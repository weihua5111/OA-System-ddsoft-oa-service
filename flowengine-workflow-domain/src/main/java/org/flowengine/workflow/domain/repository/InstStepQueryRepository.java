package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.model.instance.InstStepDetail;

import java.util.List;

/**
 * 流程实例步骤查询端口（读侧，DDD 端口）。
 *
 * <p><b>为什么独立建端口而不复用 {@link StepInstanceRepository}</b>：{@code StepInstanceRepository}
 * 面向 fe_wf_inst_step 的写侧/通用查询（save/update/findByAssignee），其适配器落点与语义
 * 都不同；本端口只承载「按一批 instId 查当前待办步骤摘要」这一个读动作，
 * 服务于 ProcessInstanceQueryService 的监控列表与当前办理人回填。
 *
 * <p><b>为什么不复用 InstInfoRepository</b>：本端口落 fe_wf_inst_step 表，与 fe_wf_inst_info
 * 是两张表，混在一个接口里会让调用方误以为同一数据源（参照 ProcessDefinitionQueryRepository
 * 的拆分先例）。
 *
 * <p>新增查询方法时，SQL 的过滤条件必须与迁移前的调用点逐字一致，不得"顺手"追加条件，
 * 以保证行为等价。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface InstStepQueryRepository {

    /**
     * 按一组 instId 批量查询当前待办步骤摘要。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessInstanceQueryService 里的
     * {@code instStepMapper.selectCurrentStepsByInstIds} 直连——自定义 SQL 原样转发
     * （每个 inst_id 取 sort_no 最早的未办步骤，排除软删除，JOIN inst_info 过滤已结束实例）。
     *
     * @param instIds 实例 ID 列表，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 步骤摘要列表；未命中返回空列表
     */
    List<InstStepBrief> findCurrentStepsByInstIds(List<String> instIds);

    /**
     * 按 instId 查询该实例的全部步骤（按 sort_no 升序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessInstanceDisplayService.getTimeline 里的
     * {@code instStepMapper.selectByInstId} 直连——自定义 SQL 原样转发
     * （{@code WHERE inst_id = ? ORDER BY sort_no ASC}），端口不追加任何额外过滤
     * （不排除软删除，与迁移前一致）。
     *
     * @param instId 实例 ID
     * @return 步骤明细列表；未命中返回空列表
     */
    List<InstStepDetail> findByInstId(String instId);

    /**
     * 按实例ID查询时间线步骤（全字段，按 sort_no / receive_time 升序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessMonitorDataService.getTimeline 里的
     * {@code LambdaQueryWrapper + selectList} 直连——条件逐条保留：
     * {@code inst_id = ? AND del_flag = 0}，排序 {@code sort_no ASC, receive_time ASC}。
     * 与 {@link #findByInstId(String)}（走自定义 SQL、不带 del_flag 过滤）不是同一口径，故分立方法。
     * <p>
     * 出参用全字段领域模型 {@link InstStep}：原调用点会把整份列表塞进
     * {@code result.put("steps", steps)} 由 Controller 直接序列化给前端，
     * {@code curhandler / formData / deleteStatus} 三个内存字段也在 JSON 契约内。
     *
     * @param instId 流程实例ID
     * @return 步骤列表；未命中返回空列表
     */
    List<InstStep> findTimelineByInstId(String instId);

    /**
     * 按实例ID + 步骤ID查询步骤（全字段，不排序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessMonitorApplicationService.getInstStepDealInfo 里的
     * {@code LambdaQueryWrapper + selectList} 直连——instId / stepId 均为「非空白才追加」的
     * 可选等值条件，两个都为空时等价于无条件下发（原代码亦如此），不加排序、不加 del_flag 过滤。
     *
     * @param instId 流程实例ID（可空）
     * @param stepId 步骤ID（可空）
     * @return 步骤列表；未命中返回空列表
     */
    List<InstStep> findByInstIdAndStepId(String instId, String stepId);

    /**
     * 统计某办理人的待办步骤数。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstStepMapper.countTodoByDealUser} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param dealUser 办理人
     * @return 待办步骤数
     */
    long countTodoByDealUser(String dealUser);

    /**
     * 统计某办理人的已办步骤数。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstStepMapper.countDoneByDealUser} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param dealUser 办理人
     * @return 已办步骤数
     */
    long countDoneByDealUser(String dealUser);

    /**
     * 按状态统计步骤数。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code InstStepMapper.countByStatus} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param status 步骤状态
     * @return 步骤数
     */
    long countByStatus(Integer status);
}
