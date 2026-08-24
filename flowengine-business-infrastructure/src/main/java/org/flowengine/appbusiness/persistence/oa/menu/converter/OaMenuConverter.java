package org.flowengine.appbusiness.persistence.oa.menu.converter;

import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.appbusiness.persistence.oa.menu.po.OaMenuPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

/**
 * OA菜单对象转换器
 * 已从 flowengine-application 迁移至 flowengine-business-infrastructure
 *
 * @author ChenWeihua
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface OaMenuConverter {

    /**
     * PO转DO
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "childIds", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "deleted", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    @Mapping(target = "create_time", ignore = true)
    @Mapping(target = "update_time", ignore = true)
    OaMenu toDomain(OaMenuPO po);

    /**
     * DO转PO
     */
    @Mapping(target = "menuId", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    @Mapping(target = "createBy", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateBy", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    OaMenuPO toPo(OaMenu domain);

    /**
     * PO列表转DO列表
     */
    List<OaMenu> toDomainList(List<OaMenuPO> pos);

    /**
     * DO列表转PO列表
     */
    List<OaMenuPO> toPoList(List<OaMenu> domains);
}
