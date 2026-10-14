package org.flowengine.workflow.domain.repository;

import java.util.Map;

/**
 * 流程定义查询端口（读侧）
 *
 * 开发时间：2026-10-13
 * 作者：chenweihua
 * 说明：本端口只承载对 <b>fe_wf_process_definition</b> 表（已部署流程定义）的判存/计数类查询，
 * 服务于 application 层「删除分类前是否有关联流程定义」等守卫判断。
 *
 * <p><b>为什么不复用 {@link ProcessDefinitionRepository}</b>：那两个类名都叫 ProcessDefinition 但落的是两张表——
 * {@link ProcessDefinitionRepository} 的适配器走 WorkflowModelMapper，落 {@code fe_wf_workflow_model}（草稿/模型侧）；
 * 本端口落 {@code fe_wf_process_definition}（部署侧）。把两者的查询混在一个接口里会让调用方误以为是同一数据源，
 * 因此新建独立接口 + 独立适配器，避免语义混淆。
 *
 * <p>新增查询方法时，SQL 的过滤条件必须与迁移前的调用点逐字一致，不得"顺手"追加条件
 * （例如不得在 del_flag 上加 OR IS NULL），以保证行为等价。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface ProcessDefinitionQueryRepository {

    /**
     * 判断某分类下是否存在有效的流程定义（未删除）。
     *
     * @param categoryId 分类ID
     * @return 存在返回 true，不存在或查询失败返回 false
     */
    boolean existsActiveByCategory(String categoryId);

    /**
     * 按分类统计"有效且已部署"的流程定义数量。
     * <p>口径：{@code del_flag = 0 且 suspension_state = 1}，SQL 侧 GROUP BY category_id 一次取回。
     *
     * @return key=分类ID，value=数量；查询失败时返回空 map（由调用方降级）
     */
    Map<String, Long> countDeployedGroupByCategory();

    /**
     * 按分类统计"有效"的流程定义数量（不区分挂起状态）。
     * <p>口径：{@code del_flag = 0}，SQL 侧 GROUP BY category_id 一次取回。
     *
     * @return key=分类ID，value=数量；查询失败时返回空 map（由调用方降级）
     */
    Map<String, Long> countActiveGroupByCategory();
}
