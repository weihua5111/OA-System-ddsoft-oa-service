package org.flowengine.oaproject.project.domain.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 项目统计领域模型
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectStats {

    private Integer total;

    private Integer notStarted;

    private Integer ongoing;

    private Integer timeout;

    private Integer completed;

    private Integer paused;

    /**
     * 计算完成率
     */
    public double getCompletionRate() {
        if (total == null || total == 0) {
            return 0.0;
        }
        return (double) completed / total * 100;
    }
}
