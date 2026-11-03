package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 节假日清单行（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《节假日自动祝福功能设置》的「已设置节假日记录」
 * 表格行（节日名称 / 日期 / 短信祝福 / 邮件祝福 / 操作）。
 */
@Data
@Schema(description = "节假日清单")
public class CrmBlessingHolidayVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "节日名称")
    private String holidayName;

    @Schema(description = "日期类型：solar 公历 / lunar 农历")
    private String dateType;

    @Schema(description = "月：公历月 或 农历月")
    private Integer dateMonth;

    @Schema(description = "日：公历日 或 农历日")
    private Integer dateDay;

    @Schema(description = "日期展示文案")
    private String dateText;

    @Schema(description = "是否发短信祝福")
    private Boolean smsEnabled;

    @Schema(description = "短信祝福内容")
    private String smsContent;

    @Schema(description = "是否发邮件祝福")
    private Boolean emailEnabled;

    @Schema(description = "邮件祝福内容")
    private String emailContent;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
