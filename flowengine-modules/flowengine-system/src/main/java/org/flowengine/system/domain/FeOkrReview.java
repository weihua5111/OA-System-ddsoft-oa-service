package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** OKR 检查复盘映射，供复盘与评分风险记录查询。 */
@Data
@TableName("fe_okr_review")
public class FeOkrReview implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long cycleId;
    private Long objectiveId;
    private Long deptId;
    private String title;
    private String summary;
    private String goodPoints;
    private String badPoints;
    private String learnings;
    private String nextActions;
    private Long ownerId;
    private String status;
    private String isShared;
    private String delFlag;
    private String tenantId;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
