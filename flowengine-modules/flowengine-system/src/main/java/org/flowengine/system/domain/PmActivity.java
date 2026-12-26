package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** PM 活动审计映射，为状态迁移与应对决定保留字段级痕迹。 */
@Data
@TableName("pm_activity")
public class PmActivity implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;
    private String targetType;
    private Long targetId;
    private String action;
    private String fieldDiffs;
    private Long operatorId;
    private String operatorName;
    private String tenantId;
    private LocalDateTime createTime;
    private String createBy;
}
