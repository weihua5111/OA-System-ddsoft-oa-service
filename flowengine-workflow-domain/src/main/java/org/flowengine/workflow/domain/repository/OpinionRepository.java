package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.opinion.Opinion;

import java.util.List;

/**
 * 审批意见仓储接口（domain 端口）。
 *
 * <p> 第 6 批新增：把 OpinionApplicationService 对
 * infrastructure OpinionPO/OpinionMapper 的依赖收敛为领域语义，
 * 出参用领域模型 {@link Opinion}。只放当前真正被调用的方法。
 *
 */
public interface OpinionRepository {

    /** 新增审批意见，返回落库后的领域对象。 */
    Opinion save(Opinion opinion);

    /** 更新审批意见（按 opinionId 更新）。 */
    void update(Opinion opinion);

    /** 根据意见ID查询。 */
    Opinion findByOpinionId(String opinionId);

    /** 根据主键ID查询。 */
    Opinion findById(Long id);

    /** 查询某实例下的意见列表。 */
    List<Opinion> findByInstId(String instId);

    /** 查询某步骤下的意见列表。 */
    List<Opinion> findByStepId(String stepId);

    /**
     * 按「实例 + 步骤」组合查询意见列表。
     *
     * <p> 第 7 批新增：ExternalUseLegacyController 的旧端 /use/getComments
     * 支持只传 instId（查全实例）或同时传 instId+stepId（查单步骤）两种口径，
     * 后者原先直连 {@code OpinionMapper.selectByInstIdAndStepId}。SQL 为逐字平移，
     * 不在此处做排序或过滤加工。
     */
    List<Opinion> findByInstIdAndStepId(String instId, String stepId);

    /**
     * 取某人在某实例+步骤的第一条意见主键ID。
     *
     * <p>用于「首次提交意见」附加操作的并发安全判定；无意见返回 null。
     */
    Long findFirstIdByInstIdAndStepIdAndLoginName(String instId, String stepId, String loginName);

    /** 更新意见评分，返回影响行数。 */
    int updateScore(String opinionId, Integer score, String scoreUserId);

    /**
     * 定时提交审批意见写入（BaseMapper.insert 通道，六字段最小子集）。
     *
     * <p>AD-002 第十批新增：等价替换 TimingSubmitApplicationService.saveOpinion 的
     * {@code OpinionMapper.insert(OpinionPO)} 直连。<b>与 {@link #save} 刻意分立</b>：
     * save 走 insertOpinion 自定义 SQL 且全字段转换会触发 opinionId 兜底 setter；
     * 本方法只设置投影携带的六个字段（opinionId 保持 null 不参与插入），
     * opinionTypeCode 经 PO 的 setOpinionTypeStr 转换（null/未知代码→0），
     * 与迁移前调用点逐字等价。
     *
     * @param opinion 定时提交意见投影
     * @return 受影响行数
     */
    int insertForTimingSubmit(org.flowengine.workflow.domain.model.opinion.TimingSubmitOpinion opinion);

    /**
     * 任务操作意见写入（BaseMapper.insert 通道，null 列省略）。
     *
     * <p>AD-002 第十五批（意见写入链路端口化）新增：等价替换 TaskSignService/
     * TaskForwardService/TaskExecutionService/BatchDelegateTaskApplicationService/
     * CollaborationGateService 各调用点的 {@code OpinionMapper.insert(OpinionPO)} 直连。
     * 适配器按 {@link org.flowengine.workflow.domain.model.opinion.OpinionWrite} 上
     * 「被调用过的 setter」逐字重建 PO 后转交 BaseMapper.insert：
     * <ul>
     *   <li>opinionId 仅在调用点执行过 setOpinionId 时携带（域模型侧已按 PO 口径
     *       做 null/空串→UUID 兜底），未执行则该列保持 null、不进 INSERT；</li>
     *   <li>opinion_type 仅在调用点执行过 setOpinionTypeStr 时经 PO setter 转码
     *       （null/未知→0），未执行则该列 null 省略；</li>
     *   <li>id 由 MP ASSIGN_ID 生成，与迁移前一致。</li>
     * </ul>
     * 与 {@link #insertFullColumns}（insertOpinion 显式全列集）刻意分立，不可互换。
     *
     * @param opinion 意见写入投影
     * @return 受影响行数（Mapper 返回值原样透传）
     */
    int insertSelective(org.flowengine.workflow.domain.model.opinion.OpinionWrite opinion);

    /**
     * 任务操作意见写入（insertOpinion 自定义 SQL 通道，显式全列集）。
     *
     * <p>AD-002 第十五批新增：等价替换 TaskSignService.addTempSignUser 与
     * TaskExecutionService handle* 四分支的 {@code OpinionMapper.insertOpinion(OpinionPO)}
     * 直连。SQL 列清单逐字沿用 Mapper 既有实现：投影未赋值的列以 NULL 显式写入
     * （与 {@link #insertSelective} 的「null 列省略」是两套列集，不可合并）。
     * 与 {@link #save} 的区别：save 走 {@link org.flowengine.workflow.domain.model.opinion.Opinion}
     * 全字段转换（含 attachments/score/businessKey 等本链路不使用的列），
     * 本方法只重建调用点 setter 集对应的 PO 状态。
     *
     * @param opinion 意见写入投影
     * @return 受影响行数（Mapper 返回值原样透传）
     */
    int insertFullColumns(org.flowengine.workflow.domain.model.opinion.OpinionWrite opinion);
}
