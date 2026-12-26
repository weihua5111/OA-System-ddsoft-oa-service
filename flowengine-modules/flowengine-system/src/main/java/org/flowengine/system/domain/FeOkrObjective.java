package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** OKR 目标映射，供查询、草稿与对齐关系校验。 */
@Data
@TableName("fe_okr_objective")
public class FeOkrObjective implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long cycleId;
    private Long parentId;
    private String objectiveNo;
    private String title;
    private String description;
    private Integer level;
    private Long ownerId;
    private Long deptId;
    private BigDecimal weight;
    private Integer progress;
    private String status;
    private String objectiveType;
    private Long projectId;
    private String projectNo;
    private String isPublic;
    private String abandonReason;
    private Integer sortOrder;
    private String delFlag;
    private String tenantId;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String visibility;
}
