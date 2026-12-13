package org.flowengine.infrastructure.pm.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_daily_snapshot 持久化对象（M4 pm P2：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致；实体无 delFlag，列集不变）。 */
@Data
@Accessors(chain = true)
@TableName("pm_daily_snapshot")
public class PmDailySnapshotPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;

    private LocalDate snapshotDate;

    private Long iterationId;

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
