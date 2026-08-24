package org.flowengine.appbusiness.persistence.oa.menu.converter;

import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;
import org.flowengine.appbusiness.persistence.oa.menu.po.OaMenuTypePO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

/**
 * OA菜单类型对象转换器
 * 已从 flowengine-application 迁移至 flowengine-business-infrastructure
 * @author ChenWeihua
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface OaMenuTypeConverter {

    /**
     * PO转DO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    @Mapping(target = "uncommittedEvents", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    OaMenuType toDomain(OaMenuTypePO po);

    /**
     * DO转PO
     */
    @Mapping(target = "delFlag", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "typeId", ignore = true)
    OaMenuTypePO toPo(OaMenuType domain);

    /**
     * PO列表转DO列表
     */
    List<OaMenuType> toDomainList(List<OaMenuTypePO> pos);
}
