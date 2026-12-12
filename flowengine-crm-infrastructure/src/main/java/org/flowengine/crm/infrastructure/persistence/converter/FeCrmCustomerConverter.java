package org.flowengine.crm.infrastructure.persistence.converter;

import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerPO;

/**
 * FeCrmCustomer 领域实体 ↔ 持久化对象转换器（规范 §1.1：映射落在 infrastructure 侧，领域实体保持纯 POJO）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeCrmCustomerConverter {

    private FeCrmCustomerConverter() {
    }

    public static FeCrmCustomer toDomain(FeCrmCustomerPO po) {
        if (po == null) {
            return null;
        }
        FeCrmCustomer entity = new FeCrmCustomer();
        entity.setId(po.getId());
        entity.setCustomerNo(po.getCustomerNo());
        entity.setCustomerName(po.getCustomerName());
        entity.setCustomerType(po.getCustomerType());
        entity.setSource(po.getSource());
        entity.setLevel(po.getLevel());
        entity.setStatus(po.getStatus());
        entity.setIndustry(po.getIndustry());
        entity.setScale(po.getScale());
        entity.setProvince(po.getProvince());
        entity.setCity(po.getCity());
        entity.setDistrict(po.getDistrict());
        entity.setAddress(po.getAddress());
        entity.setWebsite(po.getWebsite());
        entity.setLegalPerson(po.getLegalPerson());
        entity.setRegisterCapital(po.getRegisterCapital());
        entity.setEstablishDate(po.getEstablishDate());
        entity.setTaxNo(po.getTaxNo());
        entity.setBankName(po.getBankName());
        entity.setBankAccount(po.getBankAccount());
        entity.setOwnerId(po.getOwnerId());
        entity.setOwnerName(po.getOwnerName());
        entity.setDeptId(po.getDeptId());
        entity.setDeptName(po.getDeptName());
        entity.setTeam(po.getTeam());
        entity.setIsPublic(po.getIsPublic());
        entity.setIsKey(po.getIsKey());
        entity.setProtectFlag(po.getProtectFlag());
        entity.setProtectStartDate(po.getProtectStartDate());
        entity.setProtectExpireDate(po.getProtectExpireDate());
        entity.setIsTrash(po.getIsTrash());
        entity.setLostTime(po.getLostTime());
        entity.setFirstContactName(po.getFirstContactName());
        entity.setFirstContactPhone(po.getFirstContactPhone());
        entity.setFollowupCount(po.getFollowupCount());
        entity.setDealCount(po.getDealCount());
        entity.setTotalAmount(po.getTotalAmount());
        entity.setLastFollowupTime(po.getLastFollowupTime());
        entity.setNextFollowupTime(po.getNextFollowupTime());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantId(po.getTenantId());
        entity.setVersion(po.getVersion());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setIsTop(po.getIsTop());
        return entity;
    }

    public static FeCrmCustomerPO toPO(FeCrmCustomer entity) {
        if (entity == null) {
            return null;
        }
        FeCrmCustomerPO po = new FeCrmCustomerPO();
        po.setId(entity.getId());
        po.setCustomerNo(entity.getCustomerNo());
        po.setCustomerName(entity.getCustomerName());
        po.setCustomerType(entity.getCustomerType());
        po.setSource(entity.getSource());
        po.setLevel(entity.getLevel());
        po.setStatus(entity.getStatus());
        po.setIndustry(entity.getIndustry());
        po.setScale(entity.getScale());
        po.setProvince(entity.getProvince());
        po.setCity(entity.getCity());
        po.setDistrict(entity.getDistrict());
        po.setAddress(entity.getAddress());
        po.setWebsite(entity.getWebsite());
        po.setLegalPerson(entity.getLegalPerson());
        po.setRegisterCapital(entity.getRegisterCapital());
        po.setEstablishDate(entity.getEstablishDate());
        po.setTaxNo(entity.getTaxNo());
        po.setBankName(entity.getBankName());
        po.setBankAccount(entity.getBankAccount());
        po.setOwnerId(entity.getOwnerId());
        po.setOwnerName(entity.getOwnerName());
        po.setDeptId(entity.getDeptId());
        po.setDeptName(entity.getDeptName());
        po.setTeam(entity.getTeam());
        po.setIsPublic(entity.getIsPublic());
        po.setIsKey(entity.getIsKey());
        po.setProtectFlag(entity.getProtectFlag());
        po.setProtectStartDate(entity.getProtectStartDate());
        po.setProtectExpireDate(entity.getProtectExpireDate());
        po.setIsTrash(entity.getIsTrash());
        po.setLostTime(entity.getLostTime());
        po.setFirstContactName(entity.getFirstContactName());
        po.setFirstContactPhone(entity.getFirstContactPhone());
        po.setFollowupCount(entity.getFollowupCount());
        po.setDealCount(entity.getDealCount());
        po.setTotalAmount(entity.getTotalAmount());
        po.setLastFollowupTime(entity.getLastFollowupTime());
        po.setNextFollowupTime(entity.getNextFollowupTime());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantId(entity.getTenantId());
        po.setVersion(entity.getVersion());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setIsTop(entity.getIsTop());
        return po;
    }
}
