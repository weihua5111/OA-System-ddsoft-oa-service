package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * FeCrmTask 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmTaskConverter {

    private FeCrmTaskConverter() {
    }

    public static FeCrmTask toDomain(FeCrmTaskPO po) {
        if (po == null) {
            return null;
        }
        FeCrmTask entity = new FeCrmTask();
        entity.setId(po.getId());
        entity.setTaskNo(po.getTaskNo());
        entity.setTitle(po.getTitle());
        entity.setTaskType(po.getTaskType());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setBizName(po.getBizName());
        // 关联项目（20261206-chenweihua：任务与项目「关联即绑定」）
        entity.setProjectId(po.getProjectId());
        entity.setStatus(po.getStatus());
        entity.setStartTime(po.getStartTime());
        entity.setDeadline(po.getDeadline());
        entity.setFinishTime(po.getFinishTime());
        entity.setContent(po.getContent());
        entity.setResult(po.getResult());
        entity.setCreatorId(po.getCreatorId());
        entity.setCreatorName(po.getCreatorName());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setRemark(po.getRemark());
        // 紧要程度 / 参与人员 / 任务提醒 / 提醒方式（只存储展示）
        entity.setPriority(po.getPriority());
        entity.setParticipants(po.getParticipants());
        entity.setRemindType(po.getRemindType());
        entity.setRemindWay(po.getRemindWay());
        // 相关附件 jsonb 文本
        entity.setAttachments(po.getAttachments());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static List<FeCrmTask> toDomainList(List<FeCrmTaskPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(FeCrmTaskConverter::toDomain).toList();
    }

    public static FeCrmTaskPO toPO(FeCrmTask entity) {
        if (entity == null) {
            return null;
        }
        FeCrmTaskPO po = new FeCrmTaskPO();
        po.setId(entity.getId());
        po.setTaskNo(entity.getTaskNo());
        po.setTitle(entity.getTitle());
        po.setTaskType(entity.getTaskType());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setBizName(entity.getBizName());
        // 关联项目（20261206-chenweihua）
        po.setProjectId(entity.getProjectId());
        po.setStatus(entity.getStatus());
        po.setStartTime(entity.getStartTime());
        po.setDeadline(entity.getDeadline());
        po.setFinishTime(entity.getFinishTime());
        po.setContent(entity.getContent());
        po.setResult(entity.getResult());
        po.setCreatorId(entity.getCreatorId());
        po.setCreatorName(entity.getCreatorName());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setRemark(entity.getRemark());
        // 紧要程度 / 参与人员 / 任务提醒 / 提醒方式（只存储展示）
        po.setPriority(entity.getPriority());
        po.setParticipants(entity.getParticipants());
        po.setRemindType(entity.getRemindType());
        po.setRemindWay(entity.getRemindWay());
        // 相关附件 jsonb 文本
        po.setAttachments(entity.getAttachments());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    public static List<FeCrmTaskPO> toPOList(List<FeCrmTask> entityList) {
        if (entityList == null) {
            return List.of();
        }
        return entityList.stream().map(FeCrmTaskConverter::toPO).toList();
    }

    /**
     * 逻辑删除：只置 del_flag，不动其它列。
     * 删除走单列 UPDATE 而不是整行 update ——
     * 整行更新会把并发修改的字段用旧值覆盖回去。
     */
    public static FeCrmTaskPO toDeletedPO(FeCrmTask entity) {
        // 单对象口径：null→null（与 toDomain/toPO 一致；列表版 null→空列表属刻意双口径）
        if (entity == null) {
            return null;
        }
        FeCrmTaskPO po = new FeCrmTaskPO();
        po.setId(entity.getId());
        po.setDelFlag("1");
        po.setUpdateTime(LocalDateTime.now());
        return po;
    }
}
