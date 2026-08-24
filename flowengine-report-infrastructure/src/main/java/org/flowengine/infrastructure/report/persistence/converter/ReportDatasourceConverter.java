package org.flowengine.infrastructure.report.persistence.converter;

import org.flowengine.domain.model.report.entity.ReportDatasource;
import org.flowengine.infrastructure.report.persistence.po.ReportDatasourcePO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.factory.Mappers;

import java.util.List;

/**
 * 报表数据源 PO-Domain 转换器
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface ReportDatasourceConverter {

    ReportDatasourceConverter INSTANCE = Mappers.getMapper(ReportDatasourceConverter.class);

    /**
     * PO 转 Domain
     */
    @Mapping(target = "datasourceId", source = "datasourceId")
    @Mapping(target = "datasourceName", source = "datasourceName")
    @Mapping(target = "datasourceCode", source = "datasourceCode")
    @Mapping(target = "datasourceType", source = "datasourceType")
    @Mapping(target = "connectionConfig", source = "connectionConfig")
    @Mapping(target = "poolConfig", source = "poolConfig")
    @Mapping(target = "enabled", source = "enabled")
    @Mapping(target = "testResult", source = "testResult")
    @Mapping(target = "lastTestTime", source = "lastTestTime")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "reportCount", source = "reportCount")
    @Mapping(target = "createBy", source = "createBy")
    @Mapping(target = "createTime", source = "createTime")
    @Mapping(target = "updateBy", source = "updateBy")
    @Mapping(target = "updateTime", source = "updateTime")
    @Mapping(target = "delFlag", source = "delFlag")
    @Mapping(target = "tenantId", source = "tenantId")
    ReportDatasource toDomain(ReportDatasourcePO po);

    /**
     * Domain 转 PO
     */
    @Mapping(target = "datasourceId", source = "datasourceId")
    @Mapping(target = "datasourceName", source = "datasourceName")
    @Mapping(target = "datasourceCode", source = "datasourceCode")
    @Mapping(target = "datasourceType", source = "datasourceType")
    @Mapping(target = "connectionConfig", source = "connectionConfig")
    @Mapping(target = "poolConfig", source = "poolConfig")
    @Mapping(target = "enabled", source = "enabled")
    @Mapping(target = "testResult", source = "testResult")
    @Mapping(target = "lastTestTime", source = "lastTestTime")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "reportCount", source = "reportCount")
    @Mapping(target = "createBy", source = "createBy")
    @Mapping(target = "createTime", source = "createTime")
    @Mapping(target = "updateBy", source = "updateBy")
    @Mapping(target = "updateTime", source = "updateTime")
    @Mapping(target = "delFlag", source = "delFlag")
    @Mapping(target = "tenantId", source = "tenantId")
    ReportDatasourcePO toPO(ReportDatasource domain);

    /**
     * PO列表 转 Domain列表
     */
    List<ReportDatasource> toDomainList(List<ReportDatasourcePO> poList);
}