package org.flowengine.oaproject.controller.project.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 项目查询 DTO
 *
 * @author 陈伟华
 */
@Data
@NoArgsConstructor
public class ProjectQueryDTO {

    private String projectName;

    private String status;

    private Long parentId;

    private Integer priority;

    private String startDateFrom;

    private String startDateTo;

    private String endDateFrom;

    private String endDateTo;

    public ProjectQueryDTO(String projectName, String status) {
        this.projectName = projectName;
        this.status = status;
    }

    public ProjectQueryDTO(Long parentId) {
        this.parentId = parentId;
    }

    public ProjectQueryDTO(String projectName, String status, Long parentId, Integer priority) {
        this.projectName = projectName;
        this.status = status;
        this.parentId = parentId;
        this.priority = priority;
    }

    public ProjectQueryDTO(String projectName, String status, Long parentId, Integer priority,
                          String startDateFrom, String startDateTo, String endDateFrom, String endDateTo) {
        this.projectName = projectName;
        this.status = status;
        this.parentId = parentId;
        this.priority = priority;
        this.startDateFrom = startDateFrom;
        this.startDateTo = startDateTo;
        this.endDateFrom = endDateFrom;
        this.endDateTo = endDateTo;
    }
}
