package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstStepBrief;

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
}
