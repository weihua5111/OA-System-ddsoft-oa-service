package org.flowengine.admin.web.personnel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 合同倒计时计算响应 VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "合同倒计时计算响应")
public class ContractCountdownVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "剩余天数")
    private Integer daysRemaining = 0;

    @Schema(description = "剩余小时数")
    private Integer hoursRemaining = 0;

    @Schema(description = "是否已过期")
    private Boolean isExpired = false;

    @Schema(description = "是否即将过期（默认30天内）")
    private Boolean isWarning = false;

    @Schema(description = "预警天数（默认30天）")
    private Integer warningDays = 30;

    @Schema(description = "距离过期天数（负数表示已过期）")
    private Integer distanceDays = 0;

    @Schema(description = "过期月份（YYYY-MM）")
    private String expireMonth;

    @Schema(description = "倒计时描述")
    private String countdownText;

    public void calculateFromEndDate(java.time.LocalDate endDate) {
        if (endDate == null) {
            this.isExpired = true;
            this.isWarning = false;
            this.daysRemaining = 0;
            this.countdownText = "无合同到期日期";
            return;
        }

        java.time.LocalDate today = java.time.LocalDate.now();
        this.distanceDays = (int) java.time.temporal.ChronoUnit.DAYS.between(today, endDate);
        this.daysRemaining = Math.max(0, this.distanceDays);
        this.hoursRemaining = (int) (this.distanceDays * 24);

        this.isExpired = this.distanceDays < 0;
        this.isWarning = !this.isExpired && this.distanceDays <= this.warningDays;

        this.expireMonth = endDate.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));

        if (this.isExpired) {
            this.countdownText = String.format("已过期 %d 天", Math.abs(this.distanceDays));
        } else if (this.distanceDays == 0) {
            this.countdownText = "今天到期";
        } else if (this.isWarning) {
            this.countdownText = String.format("即将到期，还剩 %d 天", this.daysRemaining);
        } else {
            this.countdownText = String.format("还剩 %d 天", this.daysRemaining);
        }
    }
}
