package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.opinion.ProcOpinion;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcOpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcOpinionPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link ProcOpinionRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增。
 * 通过 {@link ProcOpinionMapper} 操作 fe_wf_opinion 表（ProcOpinion 列集）。
 * 与 OpinionRepositoryAdapter（OpinionMapper 列集）刻意分立，两者 SQL 绑定不可互换。
 */
@Component
@RequiredArgsConstructor
public class ProcOpinionRepositoryAdapter implements ProcOpinionRepository {

    private final ProcOpinionMapper procOpinionMapper;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return procOpinionMapper.deleteByInstId(instId);
    }

    // ==================== AD-002 第六批新增（ProcessInfoApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 全字段转 PO 后原样转交 MP insert，影响行数不做加工。 */
    @Override
    public int insert(ProcOpinion opinion) {
        return procOpinionMapper.insert(toPO(opinion));
    }

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：Wrapper 逐字搬移迁移前 getFlowableInfo 的月度退回统计——
     * result 等值 + create_time ge/lt（左闭右开），三条件均无条件追加。
     */
    @Override
    public long countByResultAndCreateTimeRange(String result, LocalDateTime from, LocalDateTime to) {
        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProcOpinionPO::getResult, result)
                .ge(ProcOpinionPO::getCreateTime, from)
                .lt(ProcOpinionPO::getCreateTime, to);
        return procOpinionMapper.selectCount(wrapper);
    }

    /**
     * {@inheritDoc}
     * <p>Wrapper 逐字搬移迁移前 getTitle 的最新意见查询：
     * instId/stepId 非空白才追加等值，create_time 倒序 + last("LIMIT 1")，selectOne 语义。
     */
    @Override
    public ProcOpinion findLatestByInstIdAndStepId(String instId, String stepId) {
        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcOpinionPO::getInstId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcOpinionPO::getStepId, stepId);
        }
        wrapper.orderByDesc(ProcOpinionPO::getCreateTime);
        return toDomain(procOpinionMapper.selectOne(wrapper.last("LIMIT 1")));
    }

    /**
     * {@inheritDoc}
     * <p>Wrapper 逐字搬移迁移前时间线/处理结果/兜底时间线的意见查询：
     * inst_id 恒定等值，stepId 非空白才追加，create_time 升序。
     */
    @Override
    public List<ProcOpinion> listByInstIdAndStepIdOrderByCreateTimeAsc(String instId, String stepId) {
        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProcOpinionPO::getInstId, instId);
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcOpinionPO::getStepId, stepId);
        }
        wrapper.orderByAsc(ProcOpinionPO::getCreateTime);
        return toDomainList(procOpinionMapper.selectList(wrapper));
    }

    /** {@inheritDoc} inst_id 等值 + create_time 倒序，逐字搬移迁移前 getProcessHandler。 */
    @Override
    public List<ProcOpinion> listByInstIdOrderByCreateTimeDesc(String instId) {
        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProcOpinionPO::getInstId, instId).orderByDesc(ProcOpinionPO::getCreateTime);
        return toDomainList(procOpinionMapper.selectList(wrapper));
    }

    /** {@inheritDoc} inst_id + step_id 双等值 + create_time 倒序，逐字搬移迁移前 getStepHandler。 */
    @Override
    public List<ProcOpinion> listByInstIdAndStepIdOrderByCreateTimeDesc(String instId, String stepId) {
        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProcOpinionPO::getInstId, instId)
                .eq(ProcOpinionPO::getStepId, stepId)
                .orderByDesc(ProcOpinionPO::getCreateTime);
        return toDomainList(procOpinionMapper.selectList(wrapper));
    }

    /** {@inheritDoc} inst_id 等值、无排序，逐字搬移迁移前 countInstStepDealNum。 */
    @Override
    public List<ProcOpinion> listByInstId(String instId) {
        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProcOpinionPO::getInstId, instId);
        return toDomainList(procOpinionMapper.selectList(wrapper));
    }

    private List<ProcOpinion> toDomainList(List<ProcOpinionPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(ProcOpinionRepositoryAdapter::toDomain).collect(Collectors.toList());
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     * <p>字段集与 {@link ProcOpinionPO} 逐字一致（含 exist=false 的内存字段 userId，
     * 读侧恒 null，与迁移前 PO 直读口径一致）。
     */
    private static ProcOpinion toDomain(ProcOpinionPO po) {
        if (po == null) {
            return null;
        }
        ProcOpinion domain = new ProcOpinion();
        domain.setId(po.getId());
        domain.setInstId(po.getInstId());
        domain.setTaskId(po.getTaskId());
        domain.setStepId(po.getStepId());
        domain.setStepName(po.getStepName());
        domain.setApprover(po.getApprover());
        domain.setApproverName(po.getApproverName());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setType(po.getType());
        domain.setOpinion(po.getOpinion());
        domain.setResult(po.getResult());
        domain.setAttachments(po.getAttachments());
        domain.setApproveTime(po.getApproveTime());
        domain.setNodeType(po.getNodeType());
        domain.setTaskType(po.getTaskType());
        domain.setBusinessKey(po.getBusinessKey());
        domain.setBusinessType(po.getBusinessType());
        domain.setTenantId(po.getTenantId());
        domain.setCreateTime(po.getCreateTime());
        return domain;
    }

    /**
     * 领域模型转 PO（手写逐字段，与 {@link #toDomain} 严格对称）。
     * <p>userId 在 PO 侧 exist=false，MP insert 不落列，保持迁移前口径。
     */
    private static ProcOpinionPO toPO(ProcOpinion domain) {
        if (domain == null) {
            return null;
        }
        ProcOpinionPO po = new ProcOpinionPO();
        po.setId(domain.getId());
        po.setInstId(domain.getInstId());
        po.setTaskId(domain.getTaskId());
        po.setStepId(domain.getStepId());
        po.setStepName(domain.getStepName());
        po.setApprover(domain.getApprover());
        po.setApproverName(domain.getApproverName());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setType(domain.getType());
        po.setOpinion(domain.getOpinion());
        po.setResult(domain.getResult());
        po.setAttachments(domain.getAttachments());
        po.setApproveTime(domain.getApproveTime());
        po.setNodeType(domain.getNodeType());
        po.setTaskType(domain.getTaskType());
        po.setBusinessKey(domain.getBusinessKey());
        po.setBusinessType(domain.getBusinessType());
        po.setTenantId(domain.getTenantId());
        po.setCreateTime(domain.getCreateTime());
        return po;
    }
}