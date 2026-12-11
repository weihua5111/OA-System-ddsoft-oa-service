package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 步骤会签人员仓储适配器（AD-002 第一批，TaskSignService 注入端口化）。
 *
 * <p>领域模型 {@link StepSignUser} 与持久化模型 {@link StepSignUserPO} 之间
 * 手写逐字段互转，通过 {@link StepSignUserMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常，SQL 口径由 Mapper 既有实现逐字承载。
 *
 * <p>薄委托约束：不判空兜底（null 列表原样返回 null）、不追加过滤条件、
 * 不改排序；selectByTaskId 的 SELECT 列表不含 proc_version/model_id，
 * 转换后这两个字段自然为 null，与迁移前调用点拿到的 PO 状态一致。
 */
@Component
@RequiredArgsConstructor
public class StepSignUserRepositoryAdapter implements StepSignUserRepository {

    private final StepSignUserMapper stepSignUserMapper;

    @Override
    public StepSignUser findByTaskId(String taskId) {
        return convertToDomain(stepSignUserMapper.selectByTaskId(taskId));
    }

    @Override
    public List<StepSignUser> listByInstIdAndStepId(String instId, String stepId) {
        List<StepSignUserPO> pos = stepSignUserMapper.selectByInstIdAndStepId(instId, stepId);
        if (pos == null) {
            return null;
        }
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public int insertIgnore(StepSignUser row) {
        return stepSignUserMapper.insertIgnore(convertToPO(row));
    }

    private StepSignUser convertToDomain(StepSignUserPO po) {
        if (po == null) {
            return null;
        }
        StepSignUser row = new StepSignUser();
        row.setId(po.getId());
        row.setStepSignUserId(po.getStepSignUserId());
        row.setInstid(po.getInstid());
        row.setProcKey(po.getProcKey());
        row.setStepid(po.getStepid());
        row.setUserId(po.getUserId());
        row.setUserType(po.getUserType());
        row.setSortNo(po.getSortNo());
        row.setDealStatus(po.getDealStatus());
        row.setCreateTime(po.getCreateTime());
        row.setReadTime(po.getReadTime());
        row.setDealTime(po.getDealTime());
        row.setShowStatus(po.getShowStatus());
        row.setJumpStatus(po.getJumpStatus());
        row.setTempStatus(po.getTempStatus());
        row.setTransferStatus(po.getTransferStatus());
        row.setTaskId(po.getTaskId());
        row.setUrgeNum(po.getUrgeNum());
        row.setDelFlag(po.getDelFlag());
        row.setProcVersion(po.getProcVersion());
        row.setModelId(po.getModelId());
        return row;
    }

    private StepSignUserPO convertToPO(StepSignUser row) {
        if (row == null) {
            return null;
        }
        StepSignUserPO po = new StepSignUserPO();
        po.setId(row.getId());
        po.setStepSignUserId(row.getStepSignUserId());
        po.setInstid(row.getInstid());
        po.setProcKey(row.getProcKey());
        po.setStepid(row.getStepid());
        po.setUserId(row.getUserId());
        po.setUserType(row.getUserType());
        po.setSortNo(row.getSortNo());
        po.setDealStatus(row.getDealStatus());
        po.setCreateTime(row.getCreateTime());
        po.setReadTime(row.getReadTime());
        po.setDealTime(row.getDealTime());
        po.setShowStatus(row.getShowStatus());
        po.setJumpStatus(row.getJumpStatus());
        po.setTempStatus(row.getTempStatus());
        po.setTransferStatus(row.getTransferStatus());
        po.setTaskId(row.getTaskId());
        po.setUrgeNum(row.getUrgeNum());
        po.setDelFlag(row.getDelFlag());
        po.setProcVersion(row.getProcVersion());
        po.setModelId(row.getModelId());
        return po;
    }
}