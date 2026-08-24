package org.flowengine.community.application.community.dto;

import lombok.Data;

@Data
public class PointsAccountVO {
    private Long id;
    private Long userId;
    private String userName;
    private Integer totalPoints;
    private Integer frozenPoints;
    private Integer availablePoints;
    private String updateTime;
}
