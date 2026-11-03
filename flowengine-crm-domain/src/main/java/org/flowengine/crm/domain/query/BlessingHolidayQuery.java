package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 节假日清单查询条件（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《节假日自动祝福功能设置》表格上方的筛选位 ——
 * 节日名称 / 日期类型 / 短信祝福开关 / 邮件祝福开关。
 */
@Data
@Accessors(chain = true)
public class BlessingHolidayQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键词：匹配节日名称 */
    private String keyword;

    /** 日期类型：solar 公历 / lunar 农历 */
    private String dateType;

    /** 是否发短信祝福：1 开 / 0 关 */
    private String smsEnabled;

    /** 是否发邮件祝福：1 开 / 0 关 */
    private String emailEnabled;
}
