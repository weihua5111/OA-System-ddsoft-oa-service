package org.flowengine.community.application.community.dto;

import lombok.Data;

@Data
public class PointsRecordVO {
    private Long id;
    private Long userId;
    private String bizType;
    private String bizTypeName;
    private Long refId;
    private Integer delta;
    private Integer beforePoints;
    private Integer afterPoints;
    private String remark;
    private String createTime;
}
