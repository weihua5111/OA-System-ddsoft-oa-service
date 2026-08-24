package org.flowengine.oaproject.controller.project.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectStageVO {

    private Long id;

    private Long projectId;

    private String stageName;

    private Integer sortOrder;
}
