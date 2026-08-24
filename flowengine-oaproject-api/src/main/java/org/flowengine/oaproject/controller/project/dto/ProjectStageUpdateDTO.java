package org.flowengine.oaproject.controller.project.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectStageUpdateDTO {

    private Long projectId;

    private String stageName;

    private Integer sortOrder;
}
