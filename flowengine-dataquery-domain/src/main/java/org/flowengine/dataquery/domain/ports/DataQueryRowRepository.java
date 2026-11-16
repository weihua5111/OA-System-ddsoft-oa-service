package org.flowengine.dataquery.domain.ports;

import org.flowengine.dataquery.domain.entity.DataQueryRow;

import java.util.List;

/**
 * 行数据仓储端口。
 * 20261116-chenweihua：batchInsert 由实现侧分块（单条 INSERT 塞 1 万行会让 SQL 超过
 * JDBC/驱动的最佳区间），调用方不关心分块细节。
 */
public interface DataQueryRowRepository {

    void batchInsert(List<DataQueryRow> rows);

    int deleteByQueryId(Long queryId);

    int countByQueryId(Long queryId);

    /** 按 matchKey 等值取命中行（最多 limit 条） */
    List<DataQueryRow> selectByMatchKey(Long queryId, String matchKey, int limit);

    /** 取某系统全部行（仅 vals/rowNo/id，用于查询列变更后重建 matchKey） */
    List<DataQueryRow> listByQueryId(Long queryId);
}
