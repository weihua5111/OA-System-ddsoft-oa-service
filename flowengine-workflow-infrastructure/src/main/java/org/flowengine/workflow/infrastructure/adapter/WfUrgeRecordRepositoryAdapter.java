package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.WfUrgeRecord;
import org.flowengine.workflow.domain.model.urge.UrgeRecord;
import org.flowengine.workflow.domain.repository.WfUrgeRecordRepository;
import org.flowengine.workflow.infrastructure.service.UrgeInfraService;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgeRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgeRecordPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link WfUrgeRecordRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增。
 * 通过 {@link WfUrgeRecordMapper} 操作 fe_wf_urge_record 表。
 * 与 InstUrgeRepositoryAdapter（fe_wf_inst_urge 表）刻意分立，两张表不可互换。
 *
 * <p>AD-002 第七批（UrgeApplicationService 注入端口化）扩展：催办动作薄委托
 * {@link UrgeInfraService}（Redis 限流 + 记录落库逻辑全部留在其内，零改动），
 * 记录查询把 PO 逐字段收敛为 {@link WfUrgeRecord} 领域模型。
 */
@Component
@RequiredArgsConstructor
public class WfUrgeRecordRepositoryAdapter implements WfUrgeRecordRepository {

    private final WfUrgeRecordMapper wfUrgeRecordMapper;
    private final UrgeInfraService urgeInfraService;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return wfUrgeRecordMapper.deleteByInstId(instId);
    }

    // ==================== AD-002 第七批新增（UrgeApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 十参原样转交（顺序逐字一致），结果列表不做加工。 */
    @Override
    public List<UrgeRecord> urgeAllUsers(String instId, String procId, String procKey,
                                         String stepId, String stepName, String taskId,
                                         String urgeUserId, String urgeUserName,
                                         List<String> targetUserIds, List<String> targetUserNames) {
        return urgeInfraService.urgeAllUsers(instId, procId, procKey, stepId, stepName, taskId,
                urgeUserId, urgeUserName, targetUserIds, targetUserNames);
    }

    /** {@inheritDoc} 十一参原样转交（顺序逐字一致，remark 可为 null），结果不做加工。 */
    @Override
    public UrgeRecord urgeSingleUser(String instId, String procId, String procKey,
                                     String stepId, String stepName, String taskId,
                                     String urgeUserId, String urgeUserName,
                                     String targetUserId, String targetUserName,
                                     String remark) {
        return urgeInfraService.urgeSingleUser(instId, procId, procKey, stepId, stepName, taskId,
                urgeUserId, urgeUserName, targetUserId, targetUserName, remark);
    }

    /** {@inheritDoc} 经 UrgeInfraService 转发 selectByInstId 自定义 SQL，逐行转领域模型。 */
    @Override
    public List<WfUrgeRecord> findByInstId(String instId) {
        return toDomainList(urgeInfraService.getUrgeRecords(instId));
    }

    /** {@inheritDoc} 经 UrgeInfraService 转发 selectRecentByInstId 自定义 SQL，limit 原样转交。 */
    @Override
    public List<WfUrgeRecord> findRecentByInstId(String instId, int limit) {
        return toDomainList(urgeInfraService.getRecentUrgeRecords(instId, limit));
    }

    /**
     * PO 列表转领域模型列表（null 原样透传，薄委托不做兜底替换）。
     */
    private static List<WfUrgeRecord> toDomainList(List<WfUrgeRecordPO> poList) {
        if (poList == null) {
            return null;
        }
        return poList.stream()
                .map(WfUrgeRecordRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化对象转领域模型（逐字段，禁反射/BeanUtils；21 字段全量映射，
     * PO 的 oa-jeep 兼容别名访问器不是持久化字段，不参与映射）。
     */
    private static WfUrgeRecord toDomain(WfUrgeRecordPO po) {
        if (po == null) {
            return null;
        }
        return WfUrgeRecord.builder()
                .id(po.getId())
                .recordId(po.getRecordId())
                .instId(po.getInstId())
                .procId(po.getProcId())
                .procKey(po.getProcKey())
                .stepId(po.getStepId())
                .stepName(po.getStepName())
                .taskId(po.getTaskId())
                .urgeUserId(po.getUrgeUserId())
                .urgeUserName(po.getUrgeUserName())
                .targetUserId(po.getTargetUserId())
                .targetUserName(po.getTargetUserName())
                .urgeType(po.getUrgeType())
                .urgeRemark(po.getUrgeRemark())
                .urgeTime(po.getUrgeTime())
                .resultCode(po.getResultCode())
                .resultMsg(po.getResultMsg())
                .notifyId(po.getNotifyId())
                .createTime(po.getCreateTime())
                .tenantId(po.getTenantId())
                .delFlag(po.getDelFlag())
                .build();
    }
}