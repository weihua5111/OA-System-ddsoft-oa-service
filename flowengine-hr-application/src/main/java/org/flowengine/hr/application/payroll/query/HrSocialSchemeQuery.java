package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 社保公积金方案列表查询条件（对齐仓储 selectPage 过滤能力：city 模糊/year 精确）。
 * 20261117-chenweihua。
 */
@Data
@Accessors(chain = true)
public class HrSocialSchemeQuery {

    /** 参保城市（模糊） */
    private String city;

    /** 生效年度（精确） */
    private Integer year;
}
