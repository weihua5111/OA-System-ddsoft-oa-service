package org.flowengine.application.oaproject.project.vo;

import lombok.Data;
import java.io.Serial;
import java.io.Serializable;

/**
 * 项目统计VO
 *
 * @author 陈伟华
 */
@Data
public class ProjectStatsVO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 总项目数 */
    private Long totalCount;

    /** 进行中项目数 */
    private Long ongoingCount;

    /** 已完成项目数 */
    private Long completedCount;

    /** 逾期项目数 */
    private Long overdueCount;
}
