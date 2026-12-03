package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 积分流水（domain 模型，字段严格对齐 PointsRecordPO）。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PointsRecord {
    private Long id;
    private Long userId;
    private String bizType;
    private Long refId;
    private Integer delta;
    private Integer beforePoints;
    private Integer afterPoints;
    private String remark;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
