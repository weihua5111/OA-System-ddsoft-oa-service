package org.flowengine.infrastructure.report.persistence.converter;

import org.flowengine.domain.model.report.entity.ReportCategory;
import org.flowengine.infrastructure.report.persistence.po.ReportCategoryPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 报表分类 PO-Domain 转换器
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ReportCategoryConverter {

    ReportCategoryConverter INSTANCE = Mappers.getMapper(ReportCategoryConverter.class);

    /**
     * PO 转 Domain
     */
    @Mapping(target = "categoryId", source = "categoryId")
    @Mapping(target = "categoryName", source = "categoryName")
    @Mapping(target = "categoryCode", source = "categoryCode")
    @Mapping(target = "parentId", source = "parentId")
    @Mapping(target = "icon", source = "icon")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "sortOrder", source = "sortOrder")
    @Mapping(target = "level", source = "level")
    @Mapping(target = "treePath", source = "treePath")
    @Mapping(target = "isLeaf", source = "isLeaf")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "reportCount", source = "reportCount")
    @Mapping(target = "createBy", source = "createBy")
    @Mapping(target = "createTime", source = "createTime")
    @Mapping(target = "updateBy", source = "updateBy")
    @Mapping(target = "updateTime", source = "updateTime")
    @Mapping(target = "delFlag", source = "delFlag")
    @Mapping(target = "tenantId", source = "tenantId")
    ReportCategory toDomain(ReportCategoryPO po);

    /**
     * Domain 转 PO
     */
    @Mapping(target = "categoryId", source = "categoryId")
    @Mapping(target = "categoryName", source = "categoryName")
    @Mapping(target = "categoryCode", source = "categoryCode")
    @Mapping(target = "parentId", source = "parentId")
    @Mapping(target = "icon", source = "icon")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "sortOrder", source = "sortOrder")
    @Mapping(target = "level", source = "level")
    @Mapping(target = "treePath", source = "treePath")
    @Mapping(target = "isLeaf", source = "isLeaf")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "reportCount", source = "reportCount")
    @Mapping(target = "createBy", source = "createBy")
    @Mapping(target = "createTime", source = "createTime")
    @Mapping(target = "updateBy", source = "updateBy")
    @Mapping(target = "updateTime", source = "updateTime")
    @Mapping(target = "delFlag", source = "delFlag")
    @Mapping(target = "tenantId", source = "tenantId")
    ReportCategoryPO toPO(ReportCategory domain);

    /**
     * PO列表 转 Domain列表
     */
    List<ReportCategory> toDomainList(List<ReportCategoryPO> poList);
}