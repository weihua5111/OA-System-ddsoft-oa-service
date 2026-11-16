package org.flowengine.dataquery.infrastructure.persistence.converter;

import org.flowengine.dataquery.domain.entity.DataQueryConfig;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryPO;
import org.flowengine.dataquery.infrastructure.persistence.support.JsonCodec;

/**
 * 配置 PO ↔ 领域实体。
 */
public final class DataQueryConverter {

    private DataQueryConverter() {
    }

    public static DataQueryConfig toDomain(DataQueryPO po) {
        if (po == null) {
            return null;
        }
        return new DataQueryConfig()
                .setId(po.getId())
                .setSysName(po.getSysName())
                .setLogoUrl(po.getLogoUrl())
                .setPromptText(po.getPromptText())
                .setHeaderRow(po.getHeaderRow())
                .setStartRow(po.getStartRow())
                .setResultColumns(JsonCodec.readColumns(po.getResultColumns()))
                .setQueryColumns(JsonCodec.readColumns(po.getQueryColumns()))
                .setColumnNames(JsonCodec.readColumns(po.getColumnNames()))
                .setQueryLimit(po.getQueryLimit())
                .setDeadline(po.getDeadline())
                .setAnonymousFlag(po.getAnonymousFlag())
                .setStatus(po.getStatus())
                .setAccessCode(po.getAccessCode())
                .setFileName(po.getFileName())
                .setDataRowCount(po.getDataRowCount())
                .setDelFlag(po.getDelFlag())
                .setTenantId(po.getTenantId())
                .setVersion(po.getVersion())
                .setRemark(po.getRemark())
                .setCreateBy(po.getCreateBy())
                .setCreateTime(po.getCreateTime())
                .setUpdateBy(po.getUpdateBy())
                .setUpdateTime(po.getUpdateTime());
    }

    public static DataQueryPO toPO(DataQueryConfig entity) {
        if (entity == null) {
            return null;
        }
        return new DataQueryPO()
                .setId(entity.getId())
                .setSysName(entity.getSysName())
                .setLogoUrl(entity.getLogoUrl())
                .setPromptText(entity.getPromptText())
                .setHeaderRow(entity.getHeaderRow())
                .setStartRow(entity.getStartRow())
                .setResultColumns(JsonCodec.writeColumns(entity.getResultColumns()))
                .setQueryColumns(JsonCodec.writeColumns(entity.getQueryColumns()))
                .setColumnNames(JsonCodec.writeColumns(entity.getColumnNames()))
                .setQueryLimit(entity.getQueryLimit())
                .setDeadline(entity.getDeadline())
                .setAnonymousFlag(entity.getAnonymousFlag())
                .setStatus(entity.getStatus())
                .setAccessCode(entity.getAccessCode())
                .setFileName(entity.getFileName())
                .setDataRowCount(entity.getDataRowCount())
                .setDelFlag(entity.getDelFlag())
                .setTenantId(entity.getTenantId())
                .setVersion(entity.getVersion())
                .setRemark(entity.getRemark())
                .setCreateBy(entity.getCreateBy())
                .setCreateTime(entity.getCreateTime())
                .setUpdateBy(entity.getUpdateBy())
                .setUpdateTime(entity.getUpdateTime());
    }
}
