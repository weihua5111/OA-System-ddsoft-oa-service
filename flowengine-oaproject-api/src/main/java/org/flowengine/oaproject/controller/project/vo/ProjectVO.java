package org.flowengine.oaproject.controller.project.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectVO {

    private Long id;

    private Long parentId;

    private String projectName;

    private String projectCode;

    private String description;

    private Integer status;

    private Integer priority;

    private String startDate;

    private String endDate;

    private Long ownerId;

    private String ownerName;

    private Integer childCount;

    private Long createBy;

    private LocalDateTime createTime;
}
