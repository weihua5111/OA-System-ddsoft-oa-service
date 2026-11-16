package org.flowengine.dataquery.domain.ports;

import org.flowengine.dataquery.domain.common.PageResult;
import org.flowengine.dataquery.domain.entity.DataQueryLog;

/**
 * 查询日志仓储端口。
 */
public interface DataQueryLogRepository {

    void insert(DataQueryLog log);

    PageResult<DataQueryLog> selectPage(Long queryId, int pageNum, int pageSize);
}
