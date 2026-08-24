package org.flowengine.application.business.service;

import org.flowengine.business.domain.po.FeBusinessAuditConfigPO;
import org.flowengine.application.business.domain.vo.BusinessAuditConfigCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessAuditConfigUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessAuditConfigVO;
import org.mapstruct.*;
import org.mapstruct.MappingConstants;

/**
 * 业务审核配置类型转换器
 *
 * @author 陈伟华
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BusinessAuditConverter {

    /**
     * 创建DTO转换为PO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "flowDefinitionId", ignore = true)
    @Mapping(target = "auditConfig", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    FeBusinessAuditConfigPO toPO(BusinessAuditConfigCreateDTO dto);

    /**
     * 更新DTO转换为PO
     */
    @Mapping(target = "flowDefinitionId", ignore = true)
    @Mapping(target = "auditConfig", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    void toPO(BusinessAuditConfigUpdateDTO dto, @MappingTarget FeBusinessAuditConfigPO po);

    /**
     * PO转换为VO
     */
    @Mapping(target = "status", expression = "java(po.getEnabled() != null && po.getEnabled() ? 1 : 0)")
    @Mapping(target = "flowId", ignore = true)
    @Mapping(target = "flowName", ignore = true)
    BusinessAuditConfigVO toVO(FeBusinessAuditConfigPO po);
}
