package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalPO;

/**
 * 20261026-chenweihua
 * FeCrmApproval 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在 infrastructure 侧，领域实体保持纯 POJO。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 *
 * <p>jsonb 列（form_data）在两侧都是文本，原样搬运即可，
 * 序列化与反序列化由出参序列化器和持久化层的类型处理器分别负责。
 */
public final class FeCrmApprovalConverter {

    private FeCrmApprovalConverter() {
    }

    public static FeCrmApproval toDomain(FeCrmApprovalPO po) {
        if (po == null) {
            return null;
        }
        FeCrmApproval entity = new FeCrmApproval();
        entity.setId(po.getId());
        entity.setSerialNo(po.getSerialNo());
        entity.setBizType(po.getBizType());
        entity.setBizId(po.getBizId());
        entity.setBizName(po.getBizName());
        entity.setBizAmount(po.getBizAmount());
        entity.setApplicantId(po.getApplicantId());
        entity.setApplicantName(po.getApplicantName());
        entity.setDeptId(po.getDeptId());
        entity.setStatus(po.getStatus());
        entity.setCurrentApproverId(po.getCurrentApproverId());
        entity.setCurrentApproverName(po.getCurrentApproverName());
        entity.setApplyTime(po.getApplyTime());
        entity.setApproveTime(po.getApproveTime());
        entity.setApproveRemark(po.getApproveRemark());
        entity.setFormData(po.getFormData());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmApprovalPO toPO(FeCrmApproval entity) {
        if (entity == null) {
            return null;
        }
        FeCrmApprovalPO po = new FeCrmApprovalPO();
        po.setId(entity.getId());
        po.setSerialNo(entity.getSerialNo());
        po.setBizType(entity.getBizType());
        po.setBizId(entity.getBizId());
        po.setBizName(entity.getBizName());
        po.setBizAmount(entity.getBizAmount());
        po.setApplicantId(entity.getApplicantId());
        po.setApplicantName(entity.getApplicantName());
        po.setDeptId(entity.getDeptId());
        po.setStatus(entity.getStatus());
        po.setCurrentApproverId(entity.getCurrentApproverId());
        po.setCurrentApproverName(entity.getCurrentApproverName());
        po.setApplyTime(entity.getApplyTime());
        po.setApproveTime(entity.getApproveTime());
        po.setApproveRemark(entity.getApproveRemark());
        po.setFormData(entity.getFormData());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}
