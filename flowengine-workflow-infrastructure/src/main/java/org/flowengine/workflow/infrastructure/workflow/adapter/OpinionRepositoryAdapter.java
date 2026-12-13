package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 审批意见仓储适配器实现。
 *
 * <p> 第 6 批新增：领域模型 {@link Opinion} 与持久化模型
 * {@link OpinionPO} 之间手写逐字段互转，通过 {@link OpinionMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常。
 *
 */
@Component
@RequiredArgsConstructor
public class OpinionRepositoryAdapter implements OpinionRepository {

    private final OpinionMapper opinionMapper;

    @Override
    public Opinion save(Opinion opinion) {
        OpinionPO po = convertToPO(opinion);
        opinionMapper.insertOpinion(po);
        return convertToDomain(po);
    }

    @Override
    public void update(Opinion opinion) {
        opinionMapper.updateOpinionByOpinionId(convertToPO(opinion));
    }

    @Override
    public Opinion findByOpinionId(String opinionId) {
        return convertToDomain(opinionMapper.selectByOpinionId(opinionId));
    }

    @Override
    public Opinion findById(Long id) {
        return convertToDomain(opinionMapper.selectById(id));
    }

    @Override
    public List<Opinion> findByInstId(String instId) {
        return convertToDomainList(opinionMapper.selectByInstId(instId));
    }

    @Override
    public List<Opinion> findByStepId(String stepId) {
        return convertToDomainList(opinionMapper.selectByStepId(stepId));
    }

    /**
     * 按「实例 + 步骤」组合查询，SQL 逐字沿用 Mapper 的自定义实现。
     */
    @Override
    public List<Opinion> findByInstIdAndStepId(String instId, String stepId) {
        return convertToDomainList(opinionMapper.selectByInstIdAndStepId(instId, stepId));
    }

    @Override
    public Long findFirstIdByInstIdAndStepIdAndLoginName(String instId, String stepId, String loginName) {
        return opinionMapper.selectFirstIdByInstIdAndStepIdAndLoginName(instId, stepId, loginName);
    }

    @Override
    public int updateScore(String opinionId, Integer score, String scoreUserId) {
        return opinionMapper.updateScore(opinionId, score, scoreUserId);
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第十批：只设置迁移前 saveOpinion 调用点实际设置的六个字段，
     * 逐字搬移 setter 集——opinionTypeCode 经 PO 的 setOpinionTypeStr 转换
     * （null/未知代码→0），<b>不调用 setOpinionId</b>（不触发 null→UUID 兜底，
     * opinionId 保持 null 不参与插入），走 BaseMapper.insert 而非 insertOpinion。
     */
    @Override
    public int insertForTimingSubmit(org.flowengine.workflow.domain.model.opinion.TimingSubmitOpinion opinion) {
        OpinionPO po = new OpinionPO();
        po.setInstId(opinion.instId());
        po.setStepId(opinion.stepId());
        po.setUserId(opinion.userId());
        po.setContent(opinion.content());
        po.setOpinionTypeStr(opinion.opinionTypeCode());
        po.setCreateTime(opinion.createTime());
        return opinionMapper.insert(po);
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第十五批：按写入投影逐字重建 PO 后转交 BaseMapper.insert
     * （null 列省略、id 由 ASSIGN_ID 生成），与迁移前各调用点
     * {@code new OpinionPO() + setter 集 + opinionMapper.insert} 等价。
     */
    @Override
    public int insertSelective(org.flowengine.workflow.domain.model.opinion.OpinionWrite opinion) {
        return opinionMapper.insert(toWritePO(opinion));
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第十五批：按写入投影逐字重建 PO 后转交 insertOpinion 自定义 SQL
     * （显式列集，未赋值列以 NULL 落库），与迁移前
     * {@code new OpinionPO() + setter 集（含 fillOpinionOperator）+ opinionMapper.insertOpinion} 等价。
     */
    @Override
    public int insertFullColumns(org.flowengine.workflow.domain.model.opinion.OpinionWrite opinion) {
        return opinionMapper.insertOpinion(toWritePO(opinion));
    }

    /**
     * 写入投影 → PO 逐字重建（AD-002 第十五批）。
     *
     * <p>两处 setter 语义与迁移前调用点对齐：
     * setOpinionTypeStr 仅在投影「被调用过」时执行（传 null 也执行→落 0；
     * 未调用则整列保持 null）；setOpinionId 仅在投影已携带非 null 值时转交
     * （域模型侧已按 PO 口径完成 null/空串→UUID 兜底，此处不会再触发二次兜底）。
     * 其余均为无副作用的普通 setter，null 入参与「不调用」终态一致。
     */
    private static OpinionPO toWritePO(org.flowengine.workflow.domain.model.opinion.OpinionWrite w) {
        OpinionPO po = new OpinionPO();
        if (w.isOpinionTypeStrInvoked()) {
            po.setOpinionTypeStr(w.getOpinionTypeCode());
        }
        if (w.getOpinionId() != null) {
            po.setOpinionId(w.getOpinionId());
        }
        po.setInstId(w.getInstId());
        po.setStepId(w.getStepId());
        po.setUserId(w.getUserId());
        po.setContent(w.getContent());
        po.setCreateTime(w.getCreateTime());
        po.setLoginName(w.getLoginName());
        po.setUserName(w.getUserName());
        po.setDepartment(w.getDepartment());
        po.setStartTime(w.getStartTime());
        po.setPostTime(w.getPostTime());
        po.setProgress(w.getProgress());
        po.setEfficiency(w.getEfficiency());
        po.setForceStatus(w.getForceStatus());
        po.setApprovalResult(w.getApprovalResult());
        po.setDelFlag(w.getDelFlag());
        po.setApprover(w.getApprover());
        po.setApproverName(w.getApproverName());
        po.setType(w.getType());
        return po;
    }

    private List<Opinion> convertToDomainList(List<OpinionPO> pos) {
        if (pos == null) {
            return List.of();
        }
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    private Opinion convertToDomain(OpinionPO po) {
        if (po == null) {
            return null;
        }
        Opinion o = new Opinion();
        o.setId(po.getId());
        o.setOpinionId(po.getOpinionId());
        o.setInstId(po.getInstId());
        o.setStepId(po.getStepId());
        o.setContent(po.getContent());
        o.setOpinionType(po.getOpinionType());
        o.setUserId(po.getUserId());
        o.setLoginName(po.getLoginName());
        o.setUserName(po.getUserName());
        o.setDepartment(po.getDepartment());
        o.setStartTime(po.getStartTime());
        o.setPostTime(po.getPostTime());
        o.setCreateTime(po.getCreateTime());
        o.setProgress(po.getProgress());
        o.setEfficiency(po.getEfficiency());
        o.setForceStatus(po.getForceStatus());
        o.setApprovalResult(po.getApprovalResult());
        o.setDelFlag(po.getDelFlag());
        o.setAttachments(po.getAttachments());
        o.setScore(po.getScore());
        o.setScoreUserId(po.getScoreUserId());
        o.setScoreTime(po.getScoreTime());
        o.setTaskId(po.getTaskId());
        o.setStepName(po.getStepName());
        o.setApprover(po.getApprover());
        o.setApproverName(po.getApproverName());
        o.setType(po.getType());
        o.setOpinion(po.getOpinion());
        o.setResult(po.getResult());
        o.setApproveTime(po.getApproveTime());
        o.setNodeType(po.getNodeType());
        o.setTaskType(po.getTaskType());
        o.setBusinessKey(po.getBusinessKey());
        o.setBusinessType(po.getBusinessType());
        o.setTenantId(po.getTenantId());
        return o;
    }

    private OpinionPO convertToPO(Opinion o) {
        if (o == null) {
            return null;
        }
        OpinionPO po = new OpinionPO();
        po.setId(o.getId());
        po.setOpinionId(o.getOpinionId());
        po.setInstId(o.getInstId());
        po.setStepId(o.getStepId());
        po.setContent(o.getContent());
        po.setOpinionType(o.getOpinionType());
        po.setUserId(o.getUserId());
        po.setLoginName(o.getLoginName());
        po.setUserName(o.getUserName());
        po.setDepartment(o.getDepartment());
        po.setStartTime(o.getStartTime());
        po.setPostTime(o.getPostTime());
        po.setCreateTime(o.getCreateTime());
        po.setProgress(o.getProgress());
        po.setEfficiency(o.getEfficiency());
        po.setForceStatus(o.getForceStatus());
        po.setApprovalResult(o.getApprovalResult());
        po.setDelFlag(o.getDelFlag());
        po.setAttachments(o.getAttachments());
        po.setScore(o.getScore());
        po.setScoreUserId(o.getScoreUserId());
        po.setScoreTime(o.getScoreTime());
        po.setTaskId(o.getTaskId());
        po.setStepName(o.getStepName());
        po.setApprover(o.getApprover());
        po.setApproverName(o.getApproverName());
        po.setType(o.getType());
        po.setOpinion(o.getOpinion());
        po.setResult(o.getResult());
        po.setApproveTime(o.getApproveTime());
        po.setNodeType(o.getNodeType());
        po.setTaskType(o.getTaskType());
        po.setBusinessKey(o.getBusinessKey());
        po.setBusinessType(o.getBusinessType());
        po.setTenantId(o.getTenantId());
        return po;
    }
}
