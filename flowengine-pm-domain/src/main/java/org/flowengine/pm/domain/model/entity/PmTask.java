package org.flowengine.pm.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_task 实体（20261127-chenweihua：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_task")
public class PmTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long projectId;
    private Integer taskNo;
    private String taskCode;
    private String title;
    private String itemType;
    private Long parentId;
    private String path;
    private Integer level;
    private Integer sortNo;
    private String rank;
    private String status;
    private String statusCategory;
    private String priority;
    private Long assigneeId;
    private String assigneeName;
    private Long creatorId;
    private String creatorName;
    private LocalDate plannedStart;
    private LocalDate plannedEnd;
    private LocalDate baselineStart;
    private LocalDate baselineEnd;
    private LocalDateTime actualStart;
    private LocalDateTime actualEnd;
    private BigDecimal estimatedHours;
    private BigDecimal remainingHours;
    private BigDecimal consumedHours;
    private BigDecimal storyPoints;
    private Integer durationDays;
    private Integer progress;
    private String isMilestone;
    private Long iterationId;
    private String constraintType;
    private LocalDate constraintDate;
    private Integer totalFloat;
    private String securityRole;
    private String extraJson;
    private String tags;
    private String changeFreeze;
    private String externalId;
    private String description;
    private Integer version;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;
}
