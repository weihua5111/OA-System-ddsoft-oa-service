package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** OKR 评分映射，区分建议分与人工定稿分并保留锁定痕迹。 */
@Data
@TableName("fe_okr_score")
public class FeOkrScore implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long cycleId;
    private Long objectiveId;
    private Long keyResultId;
    private String targetType;
    private Long ownerId;
    private Long deptId;
    private BigDecimal suggestScore;
    private BigDecimal finalScore;
    private String scoreLevel;
    private String scoreBasis;
    private String adjustReason;
    private String lockedFlag;
    private LocalDateTime lockTime;
    private Long scorerId;
    private LocalDateTime scoreTime;
    private String delFlag;
    private String tenantId;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
