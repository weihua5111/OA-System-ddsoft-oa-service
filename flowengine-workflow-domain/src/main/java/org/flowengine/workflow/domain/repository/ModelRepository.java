package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.Model;

/**
 * 流程模型仓储接口（fe_wf_model 表，历史 ModelMapper 列集，AD-002 第九批）。
 * <p>
 * 方法集取 ExternalUseService / FlowableModelEditorService 实际调用的最小子集。
 * <p>
 * 与 {@link WorkflowModelRepository} 刻意分立：同表两套 Mapper
 * （ModelMapper 18 列 / WorkflowModelMapper 52 列）列集不同源，
 * 第八批「同名第二数据源不合并」先例口径。本端口的 selectByModelId
 * 走 ModelMapper.xml 的 Long/String 路由（纯数字按主键、非数字按 model_key），
 * updateById 走 ModelMapper 的 MP 通用写法，不得换用 WorkflowModelRepository 替代。
 */
public interface ModelRepository {

    /**
     * 按模型标识查询（兼容路由：纯数字字符串按主键 id 查，非数字按 model_key 查）。
     * <p>口径逐字沿用 {@code ModelMapper#selectByModelId}（XML choose 路由），
     * 入参收敛为 String——两个调用方传入的都是字符串形态，路由行为不变。
     *
     * @param modelId 模型主键字符串或业务键
     * @return 模型；未命中返回 null
     */
    Model selectByModelId(String modelId);

    /**
     * 按主键整条更新模型（MyBatis-Plus updateById 语义：仅更新非 null 字段）。
     * <p>领域模型全 18 字段转 PO，读改写路径的非 null 字段写回口径与旧 PO 直连一致。
     *
     * @param model 待更新模型（id 必须非空）
     * @return 受影响行数
     */
    int updateById(Model model);

    /**
     * 按主键取模型业务键（单列查询，仅未删除）。
     * <p>口径逐字沿用 {@code ModelMapper#selectModelKeyById}。
     *
     * @param id 模型主键
     * @return model_key；未命中返回 null
     */
    String selectModelKeyById(long id);

    /**
     * 按业务键取「优先模型行」主键（latest_version DESC NULLS LAST → version DESC → id DESC）。
     * <p>口径逐字沿用 {@code ModelMapper#selectPreferredIdByModelKey}。
     *
     * @param modelKey 业务键
     * @return 优先行主键；未命中返回 null
     */
    Long selectPreferredIdByModelKey(String modelKey);

    /**
     * 按模型引用读外部使用开关（单列查询，纯数字按主键、否则按业务键，version DESC 取首行）。
     * <p>口径逐字沿用 {@code ModelMapper#selectExternalUseByModelRef}。
     *
     * @param modelRef 模型主键字符串或业务键
     * @return external_use 值；未命中返回 null
     */
    Integer selectExternalUseByModelRef(String modelRef);
}