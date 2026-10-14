package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.WorkflowCc;
import org.flowengine.workflow.domain.repository.WorkflowCcRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowCcMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowCcPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程抄送仓储适配器实现（DDD Infrastructure 层）
 * 通过 WorkflowCcMapper 操作 fe_wf_cc 表。
 * <p>
 * 20261013-A0-2 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code AND (del_flag = 0 OR del_flag IS NULL)} 等全部留在 Mapper 里，
 * 避免同一条过滤口径出现两份实现后各自漂移。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkflowCcRepositoryAdapter implements WorkflowCcRepository {

    private final WorkflowCcMapper workflowCcMapper;

    @Override
    public WorkflowCc save(WorkflowCc cc) {
        WorkflowCcPO po = convertToPO(cc);
        // 20261013-A0-2 按主键分流：有 id 走整条 updateById（markAsRead 的既有语义），
        // 无 id 走 insert（MP ASSIGN_ID 会把生成的主键回填到 po 上，随后转回领域模型）
        if (po.getId() != null) {
            workflowCcMapper.updateById(po);
        } else {
            workflowCcMapper.insert(po);
        }
        return convertToDomain(po);
    }

    @Override
    public Optional<WorkflowCc> findByCcId(String ccId) {
        return Optional.ofNullable(convertToDomain(workflowCcMapper.selectByCcId(ccId)));
    }

    @Override
    public List<WorkflowCc> findByCcUserId(String ccUserId) {
        return convertToDomainList(workflowCcMapper.selectByCcUserId(ccUserId));
    }

    @Override
    public List<WorkflowCc> findByInstId(String instId) {
        return convertToDomainList(workflowCcMapper.selectByInstId(instId));
    }

    @Override
    public List<WorkflowCc> findByCcUserIdAndReadStatus(String ccUserId, Integer readStatus) {
        return convertToDomainList(workflowCcMapper.selectByCcUserIdAndReadStatus(ccUserId, readStatus));
    }

    @Override
    public int markAllAsRead(String ccUserId, LocalDateTime readTime) {
        return workflowCcMapper.updateAllToReadByCcUserId(ccUserId, readTime);
    }

    @Override
    public long countUnreadByCcUserId(String ccUserId) {
        return workflowCcMapper.countUnreadByCcUserId(ccUserId);
    }

    @Override
    public long countByCcUserId(String ccUserId) {
        return workflowCcMapper.countByCcUserId(ccUserId);
    }

    @Override
    public boolean deleteByCcId(String ccId) {
        return workflowCcMapper.deleteByCcId(ccId) > 0;
    }

    @Override
    public int updateReadTime(String ccId, LocalDateTime readTime) {
        return workflowCcMapper.updateReadTime(ccId, readTime);
    }

    @Override
    public int updateReadTimeByInstAndUser(String instId, String userId, LocalDateTime readTime) {
        return workflowCcMapper.updateReadTimeByInstAndUser(instId, userId, readTime);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private WorkflowCc convertToDomain(WorkflowCcPO po) {
        if (po == null) {
            return null;
        }
        return WorkflowCc.builder()
                .id(po.getId())
                .ccId(po.getCcId())
                .instId(po.getInstId())
                .stepInstId(po.getStepInstId())
                .taskId(po.getTaskId())
                .procId(po.getProcId())
                .procName(po.getProcName())
                .stepName(po.getStepName())
                .starterId(po.getStarterId())
                .starterName(po.getStarterName())
                .startTime(po.getStartTime())
                .title(po.getTitle())
                .urgency(po.getUrgency())
                .ccUserId(po.getCcUserId())
                .ccUserName(po.getCcUserName())
                .ccTime(po.getCcTime())
                .readStatus(po.getReadStatus())
                .readTime(po.getReadTime())
                .tenantId(po.getTenantId())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private WorkflowCcPO convertToPO(WorkflowCc cc) {
        if (cc == null) {
            return null;
        }
        WorkflowCcPO po = new WorkflowCcPO();
        po.setId(cc.getId());
        po.setCcId(cc.getCcId());
        po.setInstId(cc.getInstId());
        po.setStepInstId(cc.getStepInstId());
        po.setTaskId(cc.getTaskId());
        po.setProcId(cc.getProcId());
        po.setProcName(cc.getProcName());
        po.setStepName(cc.getStepName());
        po.setStarterId(cc.getStarterId());
        po.setStarterName(cc.getStarterName());
        po.setStartTime(cc.getStartTime());
        po.setTitle(cc.getTitle());
        po.setUrgency(cc.getUrgency());
        po.setCcUserId(cc.getCcUserId());
        po.setCcUserName(cc.getCcUserName());
        po.setCcTime(cc.getCcTime());
        po.setReadStatus(cc.getReadStatus());
        po.setReadTime(cc.getReadTime());
        po.setTenantId(cc.getTenantId());
        po.setCreateTime(cc.getCreateTime());
        po.setUpdateTime(cc.getUpdateTime());
        po.setDelFlag(cc.getDelFlag());
        return po;
    }

    private List<WorkflowCc> convertToDomainList(List<WorkflowCcPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}
