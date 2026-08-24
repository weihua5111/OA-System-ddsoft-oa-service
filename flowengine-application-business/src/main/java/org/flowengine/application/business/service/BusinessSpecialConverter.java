package org.flowengine.application.business.service;

import org.flowengine.business.domain.po.FeBusinessPortfolioPO;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.flowengine.application.business.domain.vo.BusinessPortfolioVO;
import org.flowengine.application.business.domain.vo.BusinessSpecialCreateDTO;
import org.flowengine.application.business.domain.vo.BusinessSpecialQueryDTO;
import org.flowengine.application.business.domain.vo.BusinessSpecialUpdateDTO;
import org.flowengine.application.business.domain.vo.BusinessSpecialVO;
import org.flowengine.application.business.domain.vo.LoginConfigVO;
import org.mapstruct.*;
import org.mapstruct.MappingConstants;

/**
 * 业务专题类型转换器
 *
 * @author 陈伟华
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface BusinessSpecialConverter {

    /**
     * 查询条件转换为PO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "description", ignore = true)
    @Mapping(target = "icon", ignore = true)
    @Mapping(target = "coverImage", ignore = true)
    @Mapping(target = "businessConfig", ignore = true)
    @Mapping(target = "loginConfig", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "requireLogin", ignore = true)
    @Mapping(target = "sort", ignore = true)
    @Mapping(target = "remark", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    FeBusinessSpecialPO toPO(BusinessSpecialQueryDTO query);

    /**
     * 创建DTO转换为PO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "description", ignore = true)
    @Mapping(target = "icon", ignore = true)
    @Mapping(target = "coverImage", ignore = true)
    @Mapping(target = "businessConfig", ignore = true)
    @Mapping(target = "loginConfig", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "requireLogin", ignore = true)
    @Mapping(target = "sort", ignore = true)
    @Mapping(target = "remark", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    FeBusinessSpecialPO toPO(BusinessSpecialCreateDTO dto);

    /**
     * 更新DTO转换为PO
     */
    @Mapping(target = "specialType", ignore = true)
    @Mapping(target = "coverImage", ignore = true)
    @Mapping(target = "businessConfig", ignore = true)
    @Mapping(target = "loginConfig", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    @Mapping(target = "requireLogin", expression = "java(dto.getRequireLogin() != null && dto.getRequireLogin() == 1)")
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    void toPO(BusinessSpecialUpdateDTO dto, @MappingTarget FeBusinessSpecialPO po);

    /**
     * PO转换为VO
     */
    @Mapping(target = "status", expression = "java(po.getEnabled() != null && po.getEnabled() ? 1 : 0)")
    @Mapping(target = "requireLogin", expression = "java(po.getRequireLogin() != null && po.getRequireLogin() ? 1 : 0)")
    @Mapping(target = "businessConfig", ignore = true)
    BusinessSpecialVO toVO(FeBusinessSpecialPO po);

    /**
     * 组合PO转换为VO
     */
    @Mapping(target = "status", expression = "java(po.getEnabled() != null && po.getEnabled() ? 1 : 0)")
    BusinessPortfolioVO toPortfolioVO(FeBusinessSpecialPO po);

    /**
     * 登录配置VO拷贝
     */
    void toLoginConfigVO(LoginConfigVO source, @MappingTarget LoginConfigVO target);
}
