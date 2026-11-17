package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 定薪版本列表查询条件（对齐仓储 selectPage 过滤能力；版本链抽屉按 profileId 取链）。
 * 20261117-chenweihua：effectDate 入参 String（yyyy-MM-dd），服务层经 HrDates 解析，空白不过滤。
 */
@Data
@Accessors(chain = true)
public class HrSalaryProfileVersionQuery {

    /** 所属定薪档案 id（精确） */
    private Long profileId;

    /** 生效日期 yyyy-MM-dd（精确；空白不过滤） */
    private String effectDate;

    /** 来源单据标识（精确） */
    private String sourceDoc;
}
