package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** PM 风险登记册映射，供风险查询与应对决定落库共用。 */
@Data
@TableName("pm_risk")
public class PmRisk implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;
    private String riskCode;
    private String description;
    private String category;
    private Integer probability;
    private Integer impact;
    private Integer score;
    private String level;
    private String strategy;
    private Long ownerId;
    private String ownerName;
    private String triggerCondition;
    private Long responseTaskId;
    private String status;
    private Long issueId;
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
