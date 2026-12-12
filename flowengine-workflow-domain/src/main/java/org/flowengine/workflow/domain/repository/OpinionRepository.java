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
}
