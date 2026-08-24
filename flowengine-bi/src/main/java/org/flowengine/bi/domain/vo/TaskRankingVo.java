package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 任务排名VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskRankingVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 完成任务数 */
    private Long completedCount;

    /** 超期任务数 */
    private Long overdueCount;

    /** 效率评分 */
    private BigDecimal efficiencyScore;

    /** 排名 */
    private Integer rank;
}
