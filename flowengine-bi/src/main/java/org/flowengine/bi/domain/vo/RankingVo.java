package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 排名数据VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class RankingVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目排名 */
    private List<ProjectRankingVo> projectRanking;

    /** 任务排名 */
    private List<TaskRankingVo> taskRanking;

    /** 流程排名 */
    private List<WorkflowRankingVo> workflowRanking;
}
