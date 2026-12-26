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

/** PM 费用记录映射，供预算实际发生额汇总。 */
@Data
@TableName("pm_cost_record")
public class PmCostRecord implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;
    private LocalDate costDate;
    private String subject;
    private BigDecimal amount;
    private String remark;
    private String source;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String delFlag;
}
