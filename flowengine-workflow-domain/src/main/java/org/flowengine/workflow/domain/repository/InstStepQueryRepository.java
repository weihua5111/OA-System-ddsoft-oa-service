package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.model.instance.InstStepDetail;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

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
 */
public interface InstStepQueryRepository {

    /**
     * 按一组 instId 批量查询当前待办步骤摘要。
     * <p>
     * 2 第 6 批：等价替换原 ProcessInstanceQueryService 里的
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
     * 2 第 6 批：等价替换原 ProcessInstanceDisplayService.getTimeline 里的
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
     * 2 第 6 批：等价替换原 ProcessMonitorDataService.getTimeline 里的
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
     * 2 第 6 批：等价替换原 ProcessMonitorApplicationService.getInstStepDealInfo 里的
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
     * 2 第 6 批：等价转发 {@code InstStepMapper.countTodoByDealUser} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param dealUser 办理人
     * @return 待办步骤数
     */
    long countTodoByDealUser(String dealUser);

    /**
     * 统计某办理人的已办步骤数。
     * <p>
     * 2 第 6 批：等价转发 {@code InstStepMapper.countDoneByDealUser} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param dealUser 办理人
     * @return 已办步骤数
     */
    long countDoneByDealUser(String dealUser);

    /**
     * 按状态统计步骤数。
     * <p>
     * 2 第 6 批：等价转发 {@code InstStepMapper.countByStatus} 自定义 SQL，
     * 原样保留其内部口径。
     *
     * @param status 步骤状态
     * @return 步骤数
     */
    long countByStatus(Integer status);

    /**
     * 按实例ID + 步骤ID查询单条步骤（含 form_data，自定义 SQL）。
     * <p>
     * 2 第 6 批：等价转发 {@code InstStepMapper.selectByInstIdAndStepId}——
     * 该自定义 SQL 显式列出 {@code form_data} 列并带 {@code del_flag} 可见性过滤与
     * {@code ORDER BY sort_no ASC}，命中多条时由 MyBatis 抛 TooManyResults，与旧代码行为一致。
     * <p>
     * 与 {@link #findByInstIdAndStepId(String, String)}（List 版，走 Wrapper、不带 del_flag 过滤、
     * 不取 form_data）不是同一口径，故分立方法。
     * <p>
     * 出参用全字段领域模型 {@link InstStep}：调用方要读写 {@code formData}。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 步骤；无记录返回 null
     */
    InstStep findOneByInstIdAndStepIdWithFormData(String instId, String stepId);

    /**
     * 按实例ID查询全部步骤（自定义 SQL，全字段模型）。
     * <p>
     * 2 第 6 批：等价转发 {@code InstStepMapper.selectByInstId}，
     * {@code WHERE inst_id = ? ORDER BY sort_no ASC} 逐字保留，不追加 del_flag 过滤。
     * <p>
     * 与 {@link #findByInstId(String)}（返回 {@link InstStepDetail} 只读子集）不是同一返回类型，
     * 故另起方法名。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 Mapper 的 SQL 列清单里没有 {@code form_data}，
     * 因此出参的 {@code formData} 恒为 null。原调用点依赖这一点（无 stepId 时的兜底分支读到的
     * 就是空表单数据），此处原样转发以保持行为等价。
     *
     * @param instId 流程实例ID
     * @return 步骤列表；未命中返回空列表
     */
    List<InstStep> findStepsByInstId(String instId);

    /**
     * 按主键更新步骤（MyBatis-Plus updateById 语义：仅更新非 null 字段，WHERE id = 主键）。
     * <p>
     * 2 第 6 批：等价替换原 WorkflowFormRuntimeApplicationService 里的
     * {@code instStepMapper.updateById(targetStep)} 直连——用于把表单运行态数据里的
     * {@code formData} 写回步骤行。注意 {@code formData} 在 PO 上是
     * {@code @TableField(exist = false)} 的内存字段，MP 的 updateById 不会把它落库，
     * 行为与迁移前完全一致。
     *
     * @param step 待更新的步骤（id 必须非空）
     * @return 受影响行数
     */
    int updateById(InstStep step);

    /**
     * 新增：批量取每个实例的「最后办理时间」（= 审核结束时间）。
     *
     * <p>用途：日历视图要把流程实例画成一条有起止的时间条，起点是实例新建时间，
     * 止点是审核结束时间。实例表没有 end_time 列，update_time 又只在改 status 时才刷新
     * （退回/挂起路径下并不代表办结），唯一可信的止点口径是步骤表的 deal_time ——
     * 最后一步被审掉的那一瞬间。
     *
     * <p>实现侧对应 {@code InstStepMapper.selectLatestDealTimesByInstIds}：
     * {@code MAX(deal_time)} 分组，排除 deal_time 为空与软删除的步骤。
     *
     * @param instIds 实例ID列表，允许为 null 或空（此时返回空 Map，不下发 SQL）
     * @return instId → 最后办理时间；没有已办理步骤的实例不会出现在结果里
     */
    Map<String, LocalDateTime> findLatestDealTimes(List<String> instIds);

    /**
     * 插入步骤流转记录，遇并发重复直接跳过而不抛异常（ON CONFLICT DO NOTHING）。
     *
     * <p>AD-002 第二批（TaskExecutionService 注入端口化）新增：完成任务后
     * inst_step 缺少该步骤记录时主动补插，口径逐字沿用
     * {@code InstStepMapper#insertIfAbsent}：显式列集（step_instance_id / inst_id /
     * proc_id / step_id / step_name / sort_no / receive_time / deal_time / deal_user，
     * del_flag 恒落 0），ON CONFLICT (step_instance_id) DO NOTHING。
     * 返回 0 表示该步骤记录已存在（并发重复），属预期结果。
     *
     * @param step 待插入的步骤行
     * @return 影响行数（0 或 1）
     */
    int insertIfAbsent(InstStep step);

    /**
     * 按实例+步骤取单行步骤记录（del_flag 正常 + ORDER BY sort_no，未命中返回 null）。
     *
     * <p>AD-002 第二批（TaskExecutionService 注入端口化）新增：口径逐字沿用
     * {@code InstStepMapper#selectByInstIdAndStepId}，调用方以「返回 null」判断
     * inst_step 是否缺少该步骤记录（缺行补插的存在性检查）。
     * <b>与 {@link #findOneByInstIdAndStepIdWithFormData} 底层同一条 SQL</b>：
     * 后者原转换无 null 防护、未命中抛 NPE（存量缺陷），现已补齐等价 null 防护，
     * 两方法未命中均返回 null；分立仅因出参口径与历史命名，调用方按需择一即可。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 步骤行；未命中返回 null
     */
    InstStep findOneByInstIdAndStepId(String instId, String stepId);

    // ==================== AD-002 第六批新增（SubmitPostProcess/StartStep/ProcessInfo 注入端口化） ====================

    /**
     * 插入一条步骤记录（MyBatis-Plus BaseMapper.insert 语义）。
     *
     * <p>口径逐字沿用迁移前 SubmitPostProcessService.initSignUserForStep /
     * WorkflowStartStepApplicationService.doInitStartStep 的 {@code instStepMapper.insert}：
     * 全字段转 PO 后原样转交，id 由存储端生成，仅插入非 null 列，不追加任何默认值加工。
     * 与 {@link #insertIfAbsent}（ON CONFLICT DO NOTHING 自定义 SQL）刻意分立：
     * 本方法遇唯一冲突按 MP 语义原样上抛，由调用方决定回滚/兜底。
     *
     * @param step 待插入的步骤行
     * @return 影响行数
     */
    int insert(InstStep step);

    /**
     * 按实例查全部步骤行（仅 inst_id 等值，无 del_flag 过滤、无排序）。
     *
     * <p>口径逐字沿用迁移前 ProcessInfoApplicationService.buildProcessStepsTimeline 的
     * Wrapper：{@code inst_id = ?}（无条件追加），selectList 语义。
     * <b>与 {@link #findTimelineByInstId}（del_flag=0 + sort_no/receive_time 升序）和
     * {@link #findStepsByInstId}（selectByInstId 自定义 SQL 列集）刻意不同</b>，
     * 三者列集/过滤/排序各不相同，不可互换。
     *
     * @param instId 流程实例ID
     * @return 步骤行列表；Mapper 返回 null 时返回空列表
     */
    List<InstStep> listByInstId(String instId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按实例 ID 删除全部步骤行（自定义 SQL 原样转发，无守卫，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code instStepMapper.deleteByInstId} 直连。
     * <b>与 StepInstanceRepository.deleteByProcessInstanceId（带空白守卫）刻意分立</b>：
     * 本方法不加任何守卫，入参原样下发。
     */
    int deleteByInstId(String instId);
}
