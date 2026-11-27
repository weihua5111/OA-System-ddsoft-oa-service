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

/** pm_project 实体（20261127-chenweihua：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_project")
public class PmProject implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String projectCode;
    private String projectKey;
    private String name;
    private Long programId;
    private Long typeId;
    private String typeCode;
    private Integer templateVersion;
    private String configJson;
    private String status;
    private Long sponsorId;
    private String sponsorName;
    private Long managerId;
    private String managerName;
    private Long deptId;
    private String visibility;
    private String priority;
    private String health;
    private String healthManual;
    private String healthReason;
    private String description;
    private String objectives;
    private String scope;
    private String businessCase;
    private LocalDate plannedStart;
    private LocalDate plannedEnd;
    private LocalDate actualStart;
    private LocalDate actualEnd;
    private LocalDate forecastEnd;
    private Integer progress;
    private BigDecimal budgetTotal;
    private Long currentStageId;
    private Integer taskSeq;
    private Integer riskSeq;
    private Integer issueSeq;
    private Integer changeSeq;
    private String reviewNote;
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
