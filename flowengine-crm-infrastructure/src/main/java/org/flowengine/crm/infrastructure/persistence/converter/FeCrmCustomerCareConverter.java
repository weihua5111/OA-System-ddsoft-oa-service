package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmCustomerCare;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerCarePO;

/**
 * 20261026-chenweihua
 * FeCrmCustomerCare 领域实体 ↔ 持久化对象转换器。
 *
 * <p>规范 R1/R2：映射落在基础设施侧，领域实体保持纯 JavaBean。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 *
 * <p>转换是原样搬运：过期状态是查询期算出来的，不落库，
 * 所以持久化对象里的 status 永远是未处理/已处理/已忽略三选一。
 */
public final class FeCrmCustomerCareConverter {

    private FeCrmCustomerCareConverter() {
    }

    public static FeCrmCustomerCare toDomain(FeCrmCustomerCarePO po) {
        if (po == null) {
            return null;
        }
        FeCrmCustomerCare entity = new FeCrmCustomerCare();
        entity.setId(po.getId());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setContactId(po.getContactId());
        entity.setContactName(po.getContactName());
        entity.setOwnerId(po.getOwnerId());
        entity.setDeptId(po.getDeptId());
        entity.setBirthday(po.getBirthday());
        entity.setCareType(po.getCareType());
        entity.setStatus(po.getStatus());
        entity.setHandleTime(po.getHandleTime());
        entity.setHandleUserId(po.getHandleUserId());
        entity.setHandleUserName(po.getHandleUserName());
        entity.setWishContent(po.getWishContent());
        entity.setSendChannel(po.getSendChannel());
        entity.setReceiver(po.getReceiver());
        entity.setSendStatus(po.getSendStatus());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeCrmCustomerCarePO toPO(FeCrmCustomerCare entity) {
        if (entity == null) {
            return null;
        }
        FeCrmCustomerCarePO po = new FeCrmCustomerCarePO();
        po.setId(entity.getId());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setContactId(entity.getContactId());
        po.setContactName(entity.getContactName());
        po.setOwnerId(entity.getOwnerId());
        po.setDeptId(entity.getDeptId());
        po.setBirthday(entity.getBirthday());
        po.setCareType(entity.getCareType());
        po.setStatus(entity.getStatus());
        po.setHandleTime(entity.getHandleTime());
        po.setHandleUserId(entity.getHandleUserId());
        po.setHandleUserName(entity.getHandleUserName());
        po.setWishContent(entity.getWishContent());
        po.setSendChannel(entity.getSendChannel());
        po.setReceiver(entity.getReceiver());
        po.setSendStatus(entity.getSendStatus());
        po.setRemark(entity.getRemark());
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
