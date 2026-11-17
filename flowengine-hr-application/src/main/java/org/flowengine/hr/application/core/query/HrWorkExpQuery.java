package org.flowengine.hr.application.core.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 工作经历列表查询条件（对齐仓储 selectPage 过滤能力）。
 * 20261117-chenweihua：company 模糊，userId 精确。
 */
@Data
@Accessors(chain = true)
public class HrWorkExpQuery {

    /** 员工 id */
    private Long userId;

    /** 公司名称（模糊） */
    private String company;
}