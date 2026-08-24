package org.flowengine.oaproject.controller.project.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectUpdateDTO {

    private Long id;

    private Long parentId;

    private String projectName;

    private String projectCode;

    private String description;

    private Integer status;

    private Integer priority;

    private String startDate;

    private String endDate;
}
