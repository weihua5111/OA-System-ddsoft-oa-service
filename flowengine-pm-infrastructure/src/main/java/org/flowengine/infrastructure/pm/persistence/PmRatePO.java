package org.flowengine.infrastructure.pm.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_rate 持久化对象（M4 pm P1：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("pm_rate")
public class PmRatePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private String userName;

    private String roleCode;

    private BigDecimal rate;

    private LocalDate effectiveFrom;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
