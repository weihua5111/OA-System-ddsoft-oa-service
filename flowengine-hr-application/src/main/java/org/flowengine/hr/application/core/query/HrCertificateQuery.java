package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 证照列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：userId/type/certNo 均精确。
 */
@Data
@Accessors(chain = true)
public class HrCertificateQuery {

    /** 员工 id */
    private Long userId;

    /** 证照类型（精确） */
    private String type;

    /** 证书编号（精确） */
    private String certNo;
}