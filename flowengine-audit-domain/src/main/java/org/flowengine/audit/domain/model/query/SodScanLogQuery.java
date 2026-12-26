package org.flowengine.audit.domain.model.query;

import lombok.Data;

/** SoD 扫描日志分页查询条件。 */
@Data
public class SodScanLogQuery {

    private int pageNum = 1;

    private int pageSize = 20;
}
