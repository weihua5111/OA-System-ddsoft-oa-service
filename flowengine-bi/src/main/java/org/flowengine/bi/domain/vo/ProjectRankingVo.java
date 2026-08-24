package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 项目排名VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectRankingVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private Long projectId;

    /** 项目名称 */
    private String projectName;

    /** 负责人 */
    private String leaderName;

    /** 完成率(%) */
    private BigDecimal completionRate;

    /** 延期天数 */
    private Integer delayedDays;

    /** 排名 */
    private Integer rank;
}
