package org.flowengine.application.business.service;

import org.flowengine.business.domain.po.FeBusinessPortfolioPO;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioQueryDTO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioVO;
import org.flowengine.application.business.domain.vo.BusinessSpecialVO;
import org.mapstruct.*;
import org.mapstruct.MappingConstants;

/**
 * 业务组合类型转换器
 *
 * @author 陈伟华
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BusinessPortfolioConverter {

    /**
     * 查询条件转换为PO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "businessIds", ignore = true)
    @Mapping(target = "description", ignore = true)
    @Mapping(target = "configJson", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "sort", ignore = true)
    @Mapping(target = "remark", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    FeBusinessPortfolioPO toPO(BusinessPortfolioQueryDTO query);

    /**
     * 创建DTO转换为PO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "businessIds", ignore = true)
    @Mapping(target = "description", ignore = true)
    @Mapping(target = "configJson", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "sort", ignore = true)
    @Mapping(target = "remark", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    FeBusinessPortfolioPO toPO(BusinessPortfolioCreateDTO dto);

    /**
     * 更新DTO转换为PO
     */
    @Mapping(target = "businessIds", ignore = true)
    @Mapping(target = "configJson", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "sort", ignore = true)
    @Mapping(target = "remark", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    void toPO(BusinessPortfolioUpdateDTO dto, @MappingTarget FeBusinessPortfolioPO po);

    /**
     * PO转换为VO
     */
    @Mapping(target = "status", expression = "java(po.getEnabled() != null && po.getEnabled() ? 1 : 0)")
    @Mapping(target = "icon", ignore = true)
    @Mapping(target = "specialId", ignore = true)
    @Mapping(target = "specialName", ignore = true)
    @Mapping(target = "configCount", ignore = true)
    BusinessPortfolioVO toVO(FeBusinessPortfolioPO po);

    /**
     * 专题PO转换为VO
     */
    @Mapping(target = "status", expression = "java(po.getEnabled() != null && po.getEnabled() ? 1 : 0)")
    @Mapping(target = "requireLogin", expression = "java(po.getRequireLogin() != null && po.getRequireLogin() ? 1 : 0)")
    @Mapping(target = "businessConfig", ignore = true)
    @Mapping(target = "icon", ignore = true)
    @Mapping(target = "specialCode", ignore = true)
    @Mapping(target = "specialType", ignore = true)
    @Mapping(target = "portfolioCount", ignore = true)
    @Mapping(target = "coverImage", ignore = true)
    BusinessSpecialVO toSpecialVO(FeBusinessSpecialPO po);
}