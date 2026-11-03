package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.infrastructure.persistence.FeCrmContactPO;

/**
 * 20261026-chenweihua
 * FeCrmContact 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 */
public final class FeCrmContactConverter {

    private FeCrmContactConverter() {
    }

    public static FeCrmContact toDomain(FeCrmContactPO po) {
        if (po == null) {
            return null;
        }
        FeCrmContact entity = new FeCrmContact();
        entity.setId(po.getId());
        entity.setContactNo(po.getContactNo());
        entity.setContactName(po.getContactName());
        entity.setGender(po.getGender());
        entity.setBirthday(po.getBirthday());
        entity.setPosition(po.getPosition());
        entity.setRole(po.getRole());
        entity.setLastContactTime(po.getLastContactTime());
        entity.setPhone(po.getPhone());
        entity.setWechat(po.getWechat());
        entity.setEmail(po.getEmail());
        entity.setTel(po.getTel());
        entity.setFax(po.getFax());
        entity.setQq(po.getQq());
        entity.setRegion(po.getRegion());
        entity.setAddress(po.getAddress());
        entity.setNextFollowupTime(po.getNextFollowupTime());
        entity.setCustomerId(po.getCustomerId());
        entity.setCustomerName(po.getCustomerName());
        entity.setIsKey(po.getIsKey());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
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

    public static FeCrmContactPO toPO(FeCrmContact entity) {
        if (entity == null) {
            return null;
        }
        FeCrmContactPO po = new FeCrmContactPO();
        po.setId(entity.getId());
        po.setContactNo(entity.getContactNo());
        po.setContactName(entity.getContactName());
        po.setGender(entity.getGender());
        po.setBirthday(entity.getBirthday());
        po.setPosition(entity.getPosition());
        po.setRole(entity.getRole());
        po.setLastContactTime(entity.getLastContactTime());
        po.setPhone(entity.getPhone());
        po.setWechat(entity.getWechat());
        po.setEmail(entity.getEmail());
        po.setTel(entity.getTel());
        po.setFax(entity.getFax());
        po.setQq(entity.getQq());
        po.setRegion(entity.getRegion());
        po.setAddress(entity.getAddress());
        po.setNextFollowupTime(entity.getNextFollowupTime());
        po.setCustomerId(entity.getCustomerId());
        po.setCustomerName(entity.getCustomerName());
        po.setIsKey(entity.getIsKey());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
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
