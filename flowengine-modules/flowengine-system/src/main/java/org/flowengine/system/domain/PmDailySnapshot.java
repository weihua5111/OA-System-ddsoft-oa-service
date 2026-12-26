package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** PM 每日快照映射，供经营日报与 EVM 指标读取。 */
@Data
@TableName("pm_daily_snapshot")
public class PmDailySnapshot implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;
    private LocalDate snapshotDate;
    private BigDecimal remainingHours;
    private BigDecimal totalHours;
    private BigDecimal remainingPoints;
    private BigDecimal totalPoints;
    private String statusCountsJson;
    private BigDecimal pv;
    private BigDecimal ev;
    private BigDecimal ac;
    private Integer progress;
    private String health;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
