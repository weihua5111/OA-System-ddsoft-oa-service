package org.flowengine.application.business.service;

import org.flowengine.business.domain.po.FeBusinessConfigCategoryPO;
import org.flowengine.business.domain.po.FeBusinessConfigPO;
import org.flowengine.application.business.domain.vo.BusinessConfigCategoryCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigCategoryUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigCategoryVO;
import org.flowengine.application.business.domain.vo.BusinessConfigCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigQueryDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessConfigVO;
import org.flowengine.application.business.domain.vo.LoginConfigVO;
import org.mapstruct.*;
import org.mapstruct.MappingConstants;

/**
 * 业务配置类型转换器
 *
 * @author 陈伟华
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BusinessConfigConverter {

    /**
     * 查询条件转换为配置PO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "configKey", ignore = true)
    @Mapping(target = "configGroup", ignore = true)
    @Mapping(target = "isSystem", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "extConfig", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    FeBusinessConfigPO toConfigPO(BusinessConfigQueryDTO query);

    /**
     * 创建DTO转换为配置PO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "configKey", ignore = true)
    @Mapping(target = "configGroup", ignore = true)
    @Mapping(target = "isSystem", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "extConfig", ignore = true)
    @Mapping(target = "exportable", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    FeBusinessConfigPO toConfigPO(BusinessConfigCreateDTO dto);

    /**
     * 更新DTO转换为配置PO
     */
    @Mapping(target = "configKey", ignore = true)
    @Mapping(target = "configGroup", ignore = true)
    @Mapping(target = "isSystem", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "extConfig", ignore = true)
    @Mapping(target = "exportable", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    void toConfigPO(BusinessConfigUpdateDTO dto, @MappingTarget FeBusinessConfigPO po);

    /**
     * 配置PO转换为VO
     */
    @Mapping(target = "status", expression = "java(po.getEnabled() != null && po.getEnabled() ? 1 : 0)")
    @Mapping(target = "categoryName", ignore = true)
    @Mapping(target = "portfolioId", ignore = true)
    @Mapping(target = "portfolioName", ignore = true)
    @Mapping(target = "description", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "exportable", ignore = true)
    BusinessConfigVO toConfigVO(FeBusinessConfigPO po);

    /**
     * 创建DTO转换为分类PO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    FeBusinessConfigCategoryPO toCategoryPO(BusinessConfigCategoryCreateDTO dto);

    /**
     * 更新DTO转换为分类PO
     */
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    void toCategoryPO(BusinessConfigCategoryUpdateDTO dto, @MappingTarget FeBusinessConfigCategoryPO po);

    /**
     * 分类PO转换为VO
     */
    @Mapping(target = "status", expression = "java(po.getEnabled() != null && po.getEnabled() ? 1 : 0)")
    @Mapping(target = "configCount", ignore = true)
    BusinessConfigCategoryVO toCategoryVO(FeBusinessConfigCategoryPO po);

    /**
     * 登录配置VO拷贝
     */
    void toLoginConfigVO(LoginConfigVO source, @MappingTarget LoginConfigVO target);
}
