package org.flowengine.oaproject.controller.project.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectStatsVO {

    private Long totalCount;

    private Long activeCount;

    private Long completedCount;

    private Long overdueCount;
}
