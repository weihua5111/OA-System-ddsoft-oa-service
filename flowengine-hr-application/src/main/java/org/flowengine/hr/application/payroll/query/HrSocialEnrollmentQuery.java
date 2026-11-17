package org.flowengine.hr.application.payroll.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 参保登记列表查询条件（对齐仓储 selectPage 过滤能力，字符串 isNotBlank 精确）。
 * 20261117-chenweihua：endMonth 空串=在缴原样存取（T1 COMMENT），照 B1 isNotBlank 纪律空串不作过滤；
 * 「仅在缴」名单经服务 listActiveByUserId 承接（仓储未提供 eq '' 专用条件，T2 报告 §7.2 口径）。
 */
@Data
@Accessors(chain = true)
public class HrSocialEnrollmentQuery {

    /** 员工 id（精确） */
    private Long userId;

    /** 社保方案 id（精确） */
    private Long schemeId;

    /** 起缴月 yyyy-MM（精确；空白不过滤） */
    private String startMonth;

    /** 停缴月 yyyy-MM（精确；空白不过滤——空串=在缴不作筛选值） */
    private String endMonth;
}
