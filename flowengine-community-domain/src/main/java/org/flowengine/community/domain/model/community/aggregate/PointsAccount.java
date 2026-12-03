package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 积分账户（domain 模型，字段严格对齐 PointsAccountPO）。 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PointsAccount {
    private Long id;
    private Long userId;
    private String userName;
    private Integer totalPoints;
    private Integer frozenPoints;
    private Integer availablePoints;
    private Integer version;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
