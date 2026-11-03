package org.flowengine.crm.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 节假日清单入参（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《新增节假日》弹窗
 * （节日名称 / 选择日期 / 短信祝福 / 邮件祝福）。
 *
 * <p><b>dateText 不接受前端传值</b>：展示文案（原型写的是「农历 正月初一」这类）
 * 由服务端按 dateType + dateMonth + dateDay 生成 ——
 * 让前端传的话，日期改了而文案没改，表格里就会显示「农历 正月初一」配着「公历 10月01日」。
 */
@Data
@Accessors(chain = true)
public class BlessingHolidayCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改时必填） */
    private Long id;

    /** 节日名称 */
    private String holidayName;

    /** 日期类型：solar 公历 / lunar 农历 */
    private String dateType;

    /** 月：公历月 或 农历月（正月 = 1 … 腊月 = 12） */
    private Integer dateMonth;

    /** 日：公历日 或 农历日（初一 = 1 … 三十 = 30） */
    private Integer dateDay;

    /** 是否发短信祝福 */
    private Boolean smsEnabled;

    /** 短信祝福内容 */
    private String smsContent;

    /** 是否发邮件祝福 */
    private Boolean emailEnabled;

    /** 邮件祝福内容 */
    private String emailContent;

    /** 备注 */
    private String remark;

    /** 排序号：越小越靠前，留空则排在最后 */
    private Integer sortOrder;
}
