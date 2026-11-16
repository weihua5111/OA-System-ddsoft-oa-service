package org.flowengine.dataquery.infrastructure.persistence.converter;

import org.flowengine.dataquery.domain.entity.DataQueryRow;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryRowPO;
import org.flowengine.dataquery.infrastructure.persistence.support.JsonCodec;

import java.time.LocalDateTime;

/**
 * 行数据 PO ↔ 领域实体。
 */
public final class DataQueryRowConverter {

    private DataQueryRowConverter() {
    }

    public static DataQueryRow toDomain(DataQueryRowPO po) {
        if (po == null) {
            return null;
        }
        return new DataQueryRow()
                .setId(po.getId())
                .setQueryId(po.getQueryId())
                .setRowNo(po.getRowNo())
                .setVals(JsonCodec.readVals(po.getVals()))
                .setMatchKey(po.getMatchKey());
    }

    public static DataQueryRowPO toPO(DataQueryRow entity) {
        if (entity == null) {
            return null;
        }
        return new DataQueryRowPO()
                .setId(entity.getId())
                .setQueryId(entity.getQueryId())
                .setRowNo(entity.getRowNo())
                .setVals(JsonCodec.writeVals(entity.getVals()))
                .setMatchKey(entity.getMatchKey())
                .setCreateTime(LocalDateTime.now());
    }
}
