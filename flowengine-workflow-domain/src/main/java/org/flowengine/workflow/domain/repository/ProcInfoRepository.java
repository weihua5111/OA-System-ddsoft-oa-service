package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcInfo;

import java.util.List;

/**
 * 流程定义信息仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_proc_info 表的持久化操作，
 * 应用层通过此接口完成部署、级联删除和恢复，不直接依赖 Mapper/PO。
 *
 * @update  新增 searchByKeyword：把原 GlobalSearchApplicationService 里的
 *         LambdaQueryWrapper 条件收进 infrastructure，application 层不再出现 MP 的 Wrapper 类型
 */
public interface ProcInfoRepository {

    /**
     * 插入一条流程定义记录
     *
     * @param procInfo 流程定义领域模型
     * @return 受影响行数
     */
    int insert(ProcInfo procInfo);

    /**
     * 清除指定 modelKey 下所有版本的 latest 标志（置 0）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int clearLatest(String modelKey);

    /**
     * 按模型键软删除所有版本（del_flag = 1）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int logicDeleteByModelKey(String modelKey);

    /**
     * 按模型键恢复软删除的记录（del_flag = 0）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int restoreByModelKey(String modelKey);

    /**
     * 按模型键物理删除所有版本的记录
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int deleteByModelKey(String modelKey);

    /**
     * 按关键词模糊搜索流程定义（全局搜索用）
     * <p>
     * 2：等价替换原 application 层的 Wrapper 条件——
     * {@code del_flag = 0 AND (name LIKE ? OR proc_key LIKE ?)}，按 {@code id DESC} 排序，取前 limit 条。
     * 具体 SQL 口径由 infrastructure 侧实现，端口只描述"要什么"。
     *
     * @param keyword 搜索关键词（已 trim，不做模糊符包装）
     * @param limit   返回条数上限
     * @return 命中的流程定义列表
     */
    List<ProcInfo> searchByKeyword(String keyword, int limit);

    /**
     * 查询所有未删除的流程定义（按 id 倒序）。
     * <p>
     * 2 第 6 批：等价替换原 ProcessCategoryTreeService 里的
     * {@code procInfoMapper.selectAllActive()} 直连——自定义 SQL 原样转发
     * （{@code WHERE del_flag = 0 ORDER BY id DESC}），端口不追加任何额外过滤。
     *
     * @return 流程定义列表，未命中时返回空列表
     */
    List<ProcInfo> findAllActive();

    // ==================== AD-002 第五批新增（ProcessDefinitionApplicationService 注入端口化） ====================

    /**
     * 按分类查询未删除的流程定义（按 id 倒序）。
     *
     * <p>口径逐字沿用 {@code ProcInfoMapper#selectByCateid}
     * （WHERE cateid = ? AND del_flag = 0 ORDER BY id DESC），本端口不做加工。
     *
     * @param cateid 分类ID
     * @return 流程定义列表；Mapper 返回 null 时返回空列表
     */
    List<ProcInfo> findByCateid(Long cateid);

    /**
     * 按 procId 查询单条流程定义。
     *
     * <p>口径逐字沿用 {@code ProcInfoMapper#selectByProcId}
     * （WHERE proc_id = ? AND del_flag = 0 LIMIT 1）。
     *
     * @param procId 流程定义ID
     * @return 流程定义；未命中返回 null（调用方按 null 抛业务异常）
     */
    ProcInfo findByProcId(String procId);

    /**
     * 按 key 查询最新版本流程定义。
     *
     * <p>口径逐字沿用 {@code ProcInfoMapper#selectLatestByKey}
     * （WHERE key = ? AND del_flag = 0 ORDER BY version DESC LIMIT 1）。
     *
     * @param key 流程Key
     * @return 最新版本流程定义；未命中返回 null
     */
    ProcInfo findLatestByKey(String key);

    /**
     * 按 key 查询全部版本流程定义（按 version 倒序，不过滤删除标记）。
     *
     * <p>口径逐字沿用 {@code ProcInfoMapper#selectByKey}
     * （WHERE key = ? ORDER BY version DESC，<b>无 del_flag 过滤</b>，
     * 与 {@link #findLatestByKey(String)} 刻意不同口径）。
     *
     * @param key 流程Key
     * @return 版本列表；Mapper 返回 null 时返回空列表
     */
    List<ProcInfo> findByKey(String key);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按 modelKey 查全部部署记录（selectAllByModelKey 自定义 SQL 原样转发，逐字段转领域模型）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的直连，
     * 调用方消费 procId / deployid 两字段。
     */
    java.util.List<org.flowengine.workflow.domain.model.definition.ProcInfo> findAllByModelKey(String modelKey);

    /**
     * 更新流程实例配置（XML SQL 原样转发，八参不做加工，返回影响行数）。
     * <p>第八批：等价替换 ModelApplicationService.updateProcInstConfig 的直连。
     */
    int updateProcInstConfig(String procId, Integer startFlowAppButton, Integer isDisplay,
                             String flowAppButton, String customButton, String headPosition,
                             String upAndDownSpacing, String originalAngle);

    // ==================== AD-002 第九批新增（ExternalUse/FlowableModelEditor 注入端口化，薄委托） ====================

    /**
     * 按 modelid 查询最新版本流程定义。
     * <p>口径逐字沿用 {@code ProcInfoMapper#selectLatestByModelId}
     * （WHERE modelid = ? AND del_flag = 0 ORDER BY version DESC LIMIT 1）。
     * <p>第九批：等价替换 ExternalUseService.resolveProcInfo 第二级兜底的直连。
     *
     * @param modelId 模型ID（modelid 列）
     * @return 最新版本流程定义；未命中返回 null
     */
    ProcInfo findLatestByModelId(String modelId);

    /**
     * 按主键整条更新流程定义（MyBatis-Plus updateById 语义：仅更新非 null 字段）。
     * <p>第九批：等价替换 FlowableModelEditorService.syncVersionAfterDeploy 的
     * {@code procInfoMapper.updateById(整行读改写)} 直连。领域模型已补齐
     * ProcInfoPO 全 25 字段（含 7 个界面配置列），读改写路径的非 null 字段
     * 写回口径与旧 PO 直连一致。
     *
     * @param procInfo 待更新流程定义（id 必须非空）
     * @return 受影响行数
     */
    int updateById(ProcInfo procInfo);
}
