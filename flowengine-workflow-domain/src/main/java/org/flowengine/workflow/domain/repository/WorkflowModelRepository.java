package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 流程模型仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：流程模型的持久化操作，不包含业务逻辑
 */
public interface WorkflowModelRepository {

    /**
     * 根据主键ID查询（仅未删除）
     * @param id 主键ID
     * @return 流程模型，不存在时返回空
     */
    Optional<WorkflowModel> findById(Long id);

    /**
     * 根据主键ID查询（含已删除），用于删除操作判断幂等
     * @param id 主键ID
     * @return 流程模型，不存在时返回空
     */
    Optional<WorkflowModel> findByIdIncludeDeleted(Long id);

    /**
     * 根据业务键 modelKey 查询最新版本（仅未删除）
     * @param modelKey 业务键
     * @return 流程模型，不存在时返回空
     */
    Optional<WorkflowModel> findByModelKey(String modelKey);

    /**
     * 根据 modelKey 查询最新版本（含已删除）
     * @param modelKey 业务键
     * @return 流程模型，不存在时返回空
     */
    Optional<WorkflowModel> findByModelKeyIncludeDeleted(String modelKey);

    /**
     * 根据 modelKey 和 procVersion 查询
     * @param modelKey 业务键
     * @param procVersion 业务版本号
     * @return 流程模型，不存在时返回空
     */
    Optional<WorkflowModel> findByModelKeyAndVersion(String modelKey, Integer procVersion);

    /**
     * 根据最新版本标志查询指定 modelKey 的最新已部署版本
     * @param modelKey 业务键
     * @return 流程模型，不存在时返回空
     */
    Optional<WorkflowModel> findLatestByModelKey(String modelKey);

    /**
     * 按分类ID查询模型列表（仅未删除）
     * @param categoryId 分类业务ID
     * @return 模型列表
     */
    List<WorkflowModel> findByCategoryId(Long categoryId);

    /**
     * 查询所有未删除的模型，按创建时间倒序
     * @return 模型列表
     */
    List<WorkflowModel> findAll();

    /**
     * 按关键字/分类 SQL 分页查询未删除模型
     * @param keyword 名称或 key 关键字，可空
     * @param categoryId 分类业务 ID，可空
     * @param offset 偏移
     * @param limit 条数
     * @return 当前页模型
     */
    List<WorkflowModel> findPage(String keyword, Long categoryId, int offset, int limit);

    /**
     * 按关键字/分类统计未删除模型数
     * @param keyword 名称或 key 关键字，可空
     * @param categoryId 分类业务 ID，可空
     * @return 总数
     */
    long countByKeywordAndCategory(String keyword, Long categoryId);

    /**
     * 查询已删除的模型列表
     * @return 已删除的模型列表
     */
    List<WorkflowModel> findDeletedList();

    /**
     * 查询指定 modelKey 的最大业务版本号（仅已部署行）
     * @param modelKey 业务键
     * @return 最大版本号，无已部署版本时返回 0
     */
    Integer findMaxProcVersionByModelKey(String modelKey);

    /**
     * 保存流程模型（新增）
     * @param model 流程模型领域对象
     * @return 保存后的流程模型（含生成的ID）
     */
    WorkflowModel save(WorkflowModel model);

    /**
     * 更新流程模型（按主键全量更新非空字段）
     * @param model 流程模型领域对象
     * @return 更新后的流程模型
     */
    WorkflowModel update(WorkflowModel model);

    /**
     * 乐观锁更新 BPMN XML 及相关字段
     * @param id 模型ID
     * @param rev 乐观锁版本号
     * @param xml BPMN XML
     * @param hash XML 哈希值
     * @param editorJson 编辑器 JSON
     * @param svg SVG XML
     * @param updateBy 更新人
     * @return 影响行数，0 表示乐观锁失败
     */
    int updateBpmnXmlWithRev(Long id, Integer rev, String xml, String hash,
                             String editorJson, String svg, String updateBy);

    /**
     * 原子抢号插入新部署版本行，冲突时不插入
     * @param model 流程模型领域对象
     * @return 插入成功返回新行ID，冲突返回 null
     */
    Long insertNewVersionIfAbsent(WorkflowModel model);

    /**
     * 清除同 modelKey 其他版本的最新版本标志
     * @param modelKey 业务键
     * @param exceptModelId 排除的模型ID
     * @return 影响行数
     */
    int clearLatestVersion(String modelKey, Long exceptModelId);

    /**
     * 清空 BPMN XML 哈希字段
     * @param id 模型ID
     * @return 影响行数
     */
    int clearBpmnXmlHash(Long id);

    /**
     * 逻辑删除（将 del_flag 置为 1）
     * @param id 主键ID
     * @return 影响行数
     */
    int logicDeleteById(Long id);

    /**
     * 恢复已删除的模型（将 del_flag 置为 0）
     * @param id 主键ID
     * @return 影响行数
     */
    int restoreById(Long id);

    /**
     * 按主键物理删除
     * @param id 主键ID
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 原子插入新版本行并返回新行主键。
     * <p>
     * 等价替换原 {@code WorkflowModelMapper.insertReturningId}（PG {@code INSERT ... RETURNING id}），
     * SQL 口径不变。
     *
     * @param model 待插入的流程模型（id 允许为 null）
     * @return 新行主键
     */
    Long insertReturningId(WorkflowModel model);

    /**
     * 把 model 行降级为指定状态（发布链路用：旧行降级为 archived）。
     * <p>
     * 等价替换原 {@code WorkflowModelMapper.updateStatus} 自定义 SQL 原样转发。
     *
     * @param modelId    模型ID
     * @param status     目标状态
     * @param operatorId 操作者
     * @return 影响行数
     */
    int updateStatus(Long modelId, String status, String operatorId);

    /**
     * 写入发布快照行（{@code fe_wf_process_definition}）。
     * <p>
     * 等价替换原 {@code WorkflowModelMapper.insertProcessDefinition} 自定义 SQL 原样转发
     * （含 {@code step_settings_snapshot::jsonb} 强制转型与 {@code NOW()} 时间写入口径）。
     *
     * @param snapshot 快照（承载 modelId / modelKey / version / stepSettingsSnapshot / snapshotHash 等）
     * @return 影响行数
     */
    int insertProcessDefinitionSnapshot(ProcessDefinitionVersion snapshot);

    // ====================  AD-002 第四批新增（BpmnStepNameResolver 注入端口化） ====================

    /**
     * 按 modelKey 等值查询取首行（LIMIT 1，<b>无 ORDER BY</b>）。
     *
     * <p>20261212：口径逐字沿用 BpmnStepNameResolver 迁移前直拼的
     * {@code LambdaQueryWrapper.eq(modelKey).last("LIMIT 1")}（Wrapper 下沉适配器）。
     * 与 {@link #findByModelKey(String)}（自定义 SQL，按版本倒序取最新）<b>不是同一口径</b>：
     * 本方法不排序，多版本共存时取数据库自然顺序首行，仅用于步骤名解析这类
     * 「哪个版本的名称都可用」的读侧兜底，不得替换需要精确版本的调用方。
     * 删除可见性与迁移前一致，由 MyBatis-Plus 逻辑删除全局配置（delFlag）决定。
     *
     * @param modelKey 业务键
     * @return 首行模型；无命中返回空
     */
    Optional<WorkflowModel> findFirstByModelKey(String modelKey);

    // ==================== AD-002 第五批新增（ProcessDefinitionApplicationService 注入端口化） ====================

    /**
     * 统计草稿模型数量（keyword/category/excludeKeys 过滤口径由 Mapper SQL 承载）。
     *
     * <p>口径逐字沿用 {@code WorkflowModelMapper#countDraftModels}，三参原样转交。
     *
     * @param keyword     关键字（null/空白不过滤）
     * @param categoryId  分类ID（null 不过滤）
     * @param excludeKeys 需排除的已部署 modelKey 集合
     * @return 草稿数量（Mapper 返回值原样透传）
     */
    long countDraftModels(String keyword, Long categoryId, Collection<String> excludeKeys);

    /**
     * 分页查询草稿模型（SQL 侧已完成 keyword/category/excludeKeys/latest/del 过滤）。
     *
     * <p>口径逐字沿用 {@code WorkflowModelMapper#selectDraftModelsPage}，五参原样转交。
     *
     * @param keyword     关键字
     * @param categoryId  分类ID
     * @param excludeKeys 需排除的已部署 modelKey 集合
     * @param offset      偏移量
     * @param limit       条数上限
     * @return 草稿模型列表；Mapper 返回 null 时返回空列表
     */
    List<WorkflowModel> findDraftModelsPage(String keyword, Long categoryId, Collection<String> excludeKeys,
                                            int offset, int limit);

    /**
     * 按 modelKey 集合批量查询（含软删行，判优由调用方承载）。
     *
     * <p>口径逐字沿用 {@code WorkflowModelMapper#selectByModelKeyIncludeDeletedBatch}
     * （ORDER BY latest_version DESC, proc_version DESC, id DESC），本端口不做加工。
     *
     * @param modelKeys modelKey 集合
     * @return 模型列表（含软删行）；Mapper 返回 null 时返回空列表
     */
    List<WorkflowModel> findByModelKeyIncludeDeletedBatch(Collection<String> modelKeys);

    /**
     * 按主键 ID 批量查询模型（BaseMapper.selectBatchIds 口径）。
     *
     * <p>等价转发 {@code WorkflowModelMapper.selectBatchIds}，
     * 删除可见性由 MyBatis-Plus 逻辑删除全局配置决定，与迁移前直连一致。
     *
     * @param ids 主键ID集合
     * @return 模型列表；Mapper 返回 null 时返回空列表
     */
    List<WorkflowModel> findByIds(Collection<Long> ids);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 全量模型列表（selectAllModels 自定义 SQL，无 LIMIT，仅未删除）。
     * <p>第八批：等价替换 ModelApplicationService.getModels/countFlow/countFlowByType 的
     * {@code workflowModelMapper.selectAllModels()} 直连。
     * <b>与 {@link #findAll()}（selectAll，LIMIT 2000）刻意不同</b>：列集相同但行数上限不同，不可互换。
     */
    List<WorkflowModel> findAllModels();

    /**
     * 读模型应用配置 JSON（fe_wf_model.kb_set，自定义 SQL 原样转发，无配置返回 null）。
     * <p>第八批：等价替换 ModelApplicationService.getkbSet 的 getFlowKbSet 直连。
     */
    String findFlowKbSet(String modelId);

    /**
     * 整体覆盖模型应用配置 JSON（自定义 SQL 原样转发，返回影响行数）。
     * <p>第八批：等价替换 ModelApplicationService.saveModelKbSet 的 updateFlowKbSet 直连。
     */
    int updateFlowKbSet(String modelId, String kbSet);

    /**
     * 保存工作名称表达式与自动编号配置（XML SQL 原样转发，五参不做加工）。
     * <p>第八批：等价替换 ModelApplicationService.saveWorkNameExpression 的直连。
     */
    int saveWorkNameExpression(String modelId, Integer autoBeginNumber, Integer autoNumberLength,
                               String workNameExpression, int maxNumber);

    /**
     * 定向更新外部使用标识（只落 external_use + update_time 两列，自定义 SQL 原样转发）。
     * <p>第八批：等价替换 ModelApplicationService.updateModelExternalUse 的直连，
     * 与整行 updateById 刻意不同（避免冲掉并发期间其它列的改动）。
     */
    int updateModelExternalUse(Long modelId, String externalUse);
}
