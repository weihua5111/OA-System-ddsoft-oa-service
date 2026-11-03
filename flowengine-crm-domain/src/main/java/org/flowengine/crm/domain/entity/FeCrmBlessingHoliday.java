package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 节假日清单（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《节假日自动祝福功能设置》里的「已设置节假日记录」
 * 表格（节日名称 / 日期 / 短信祝福 / 邮件祝福 / 操作）。
 *
 * <p>此前这份清单是前端常量 {@code BLESS_HOLIDAY_PRESET} ——
 * 新增节日弹窗里填的「短信祝福 / 邮件祝福」内容被静默丢弃，
 * 因为根本没有落库的地方。
 *
 * <p><b>日期拆成 dateMonth + dateDay 两列</b>：公历是「月 / 日」，
 * 农历是「农历月 / 农历日」（正月 = 1 … 腊月 = 12），形状一致才能共用两列。
 * 展示文案另存在 dateText（原型表格里写的是「农历 正月初一」这类写法）。
 *
 * <p>本实体是纯 JavaBean，不带任何表映射注解（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmBlessingHoliday implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 节日名称 */
    private String holidayName;

    /** 日期类型：solar 公历 / lunar 农历 */
    private String dateType;

    /** 月：公历月 或 农历月（正月 = 1 … 腊月 = 12） */
    private Integer dateMonth;

    /** 日：公历日 或 农历日（初一 = 1 … 三十 = 30） */
    private Integer dateDay;

    /** 展示文案（原型表格里的「农历 正月初一」这类写法） */
    private String dateText;

    /** 是否发短信祝福：'1' 开 / '0' 关 */
    private String smsEnabled;

    /** 短信祝福内容 */
    private String smsContent;

    /** 是否发邮件祝福：'1' 开 / '0' 关 */
    private String emailEnabled;

    /** 邮件祝福内容 */
    private String emailContent;

    /** 备注 */
    private String remark;

    /** 排序号：越小越靠前 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer sortOrder;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
