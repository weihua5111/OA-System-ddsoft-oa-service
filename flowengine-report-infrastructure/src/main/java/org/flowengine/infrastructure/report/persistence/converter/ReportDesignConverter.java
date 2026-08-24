package org.flowengine.infrastructure.report.persistence.converter;

import org.flowengine.domain.model.report.entity.ReportDesign;
import org.flowengine.infrastructure.report.persistence.po.ReportDesignPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 报表设计 PO-Domain 转换器
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ReportDesignConverter {

    ReportDesignConverter INSTANCE = Mappers.getMapper(ReportDesignConverter.class);

    /**
     * PO 转 Domain
     */
    @Mapping(target = "reportId", source = "reportId")
    @Mapping(target = "reportName", source = "reportName")
    @Mapping(target = "reportCode", source = "reportCode")
    @Mapping(target = "categoryId", source = "categoryId")
    @Mapping(target = "reportType", source = "reportType")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "content", source = "content")
    @Mapping(target = "templatePath", source = "templatePath")
    @Mapping(target = "datasourceId", source = "datasourceId")
    @Mapping(target = "datasourceType", source = "datasourceType")
    @Mapping(target = "datasourceConfig", source = "datasourceConfig")
    @Mapping(target = "coverImage", source = "coverImage")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "isPublic", source = "isPublic")
    @Mapping(target = "permissionConfig", source = "permissionConfig")
    @Mapping(target = "viewCount", source = "viewCount")
    @Mapping(target = "lastViewTime", source = "lastViewTime")
    @Mapping(target = "designerVersion", source = "designerVersion")
    @Mapping(target = "extendConfig", source = "extendConfig")
    @Mapping(target = "sortOrder", source = "sortOrder")
    @Mapping(target = "createBy", source = "createBy")
    @Mapping(target = "createTime", source = "createTime")
    @Mapping(target = "updateBy", source = "updateBy")
    @Mapping(target = "updateTime", source = "updateTime")
    @Mapping(target = "delFlag", source = "delFlag")
    @Mapping(target = "tenantId", source = "tenantId")
    ReportDesign toDomain(ReportDesignPO po);

    /**
     * Domain 转 PO
     */
    @Mapping(target = "reportId", source = "reportId")
    @Mapping(target = "reportName", source = "reportName")
    @Mapping(target = "reportCode", source = "reportCode")
    @Mapping(target = "categoryId", source = "categoryId")
    @Mapping(target = "reportType", source = "reportType")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "content", source = "content")
    @Mapping(target = "templatePath", source = "templatePath")
    @Mapping(target = "datasourceId", source = "datasourceId")
    @Mapping(target = "datasourceType", source = "datasourceType")
    @Mapping(target = "datasourceConfig", source = "datasourceConfig")
    @Mapping(target = "coverImage", source = "coverImage")
    @Mapping(target = "status", source = "status")
    @Mapping(target = "isPublic", source = "isPublic")
    @Mapping(target = "permissionConfig", source = "permissionConfig")
    @Mapping(target = "viewCount", source = "viewCount")
    @Mapping(target = "lastViewTime", source = "lastViewTime")
    @Mapping(target = "designerVersion", source = "designerVersion")
    @Mapping(target = "extendConfig", source = "extendConfig")
    @Mapping(target = "sortOrder", source = "sortOrder")
    @Mapping(target = "createBy", source = "createBy")
    @Mapping(target = "createTime", source = "createTime")
    @Mapping(target = "updateBy", source = "updateBy")
    @Mapping(target = "updateTime", source = "updateTime")
    @Mapping(target = "delFlag", source = "delFlag")
    @Mapping(target = "tenantId", source = "tenantId")
    ReportDesignPO toPO(ReportDesign domain);

    /**
     * PO列表 转 Domain列表
     */
    List<ReportDesign> toDomainList(List<ReportDesignPO> poList);
}