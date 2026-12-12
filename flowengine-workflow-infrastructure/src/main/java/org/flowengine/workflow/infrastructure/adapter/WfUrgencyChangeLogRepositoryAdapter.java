package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.WfUrgencyChangeLog;
import org.flowengine.workflow.domain.repository.WfUrgencyChangeLogRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgencyChangeLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgencyChangeLogPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 紧急程度变更日志仓储适配器（AD-002 第三批，UrgencyApplicationService 注入端口化）。
 *
 * <p>领域模型 {@link WfUrgencyChangeLog} 与持久化模型 {@link WfUrgencyChangeLogPO} 之间
 * 手写逐字段互转，通过 {@link WfUrgencyChangeLogMapper} 落库。不使用反射/BeanUtils，不吞异常。
 *
 * <p>薄委托约束：读方法 null 列表原样返回 null、不追加过滤、不改排序；
 * selectByInstId / selectByUserId / selectRecentByInstId 的 SQL 由 Mapper 侧 @Select 承载
 * （原存量无 statement 的隐患已修复，见端口类注释），适配器不做加工。
 */
@Component
@RequiredArgsConstructor
public class WfUrgencyChangeLogRepositoryAdapter implements WfUrgencyChangeLogRepository {

    private final WfUrgencyChangeLogMapper wfUrgencyChangeLogMapper;

    @Override
    public int insert(WfUrgencyChangeLog changeLog) {
        return wfUrgencyChangeLogMapper.insert(convertToPO(changeLog));
    }

    @Override
    public List<WfUrgencyChangeLog> findByInstId(String instId) {
        return convertToDomainList(wfUrgencyChangeLogMapper.selectByInstId(instId));
    }

    @Override
    public List<WfUrgencyChangeLog> findRecentByInstId(String instId, int limit) {
        return convertToDomainList(wfUrgencyChangeLogMapper.selectRecentByInstId(instId, limit));
    }

    /** PO 列表 → 领域列表（null 原样返回 null，薄委托不做兜底替换）。 */
    private List<WfUrgencyChangeLog> convertToDomainList(List<WfUrgencyChangeLogPO> pos) {
        if (pos == null) {
            return null;
        }
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    private WfUrgencyChangeLog convertToDomain(WfUrgencyChangeLogPO po) {
        if (po == null) {
            return null;
        }
        WfUrgencyChangeLog row = new WfUrgencyChangeLog();
        row.setId(po.getId());
        row.setLogId(po.getLogId());
        row.setInstId(po.getInstId());
        row.setProcId(po.getProcId());
        row.setProcKey(po.getProcKey());
        row.setOldUrgency(po.getOldUrgency());
        row.setOldUrgencyName(po.getOldUrgencyName());
        row.setNewUrgency(po.getNewUrgency());
        row.setNewUrgencyName(po.getNewUrgencyName());
        row.setChangeUserId(po.getChangeUserId());
        row.setChangeUserName(po.getChangeUserName());
        row.setChangeReason(po.getChangeReason());
        row.setChangeTime(po.getChangeTime());
        row.setCreateTime(po.getCreateTime());
        row.setTenantId(po.getTenantId());
        row.setDelFlag(po.getDelFlag());
        return row;
    }

    private WfUrgencyChangeLogPO convertToPO(WfUrgencyChangeLog row) {
        if (row == null) {
            return null;
        }
        WfUrgencyChangeLogPO po = new WfUrgencyChangeLogPO();
        po.setId(row.getId());
        po.setLogId(row.getLogId());
        po.setInstId(row.getInstId());
        po.setProcId(row.getProcId());
        po.setProcKey(row.getProcKey());
        po.setOldUrgency(row.getOldUrgency());
        po.setOldUrgencyName(row.getOldUrgencyName());
        po.setNewUrgency(row.getNewUrgency());
        po.setNewUrgencyName(row.getNewUrgencyName());
        po.setChangeUserId(row.getChangeUserId());
        po.setChangeUserName(row.getChangeUserName());
        po.setChangeReason(row.getChangeReason());
        po.setChangeTime(row.getChangeTime());
        po.setCreateTime(row.getCreateTime());
        po.setTenantId(row.getTenantId());
        po.setDelFlag(row.getDelFlag());
        return po;
    }
}