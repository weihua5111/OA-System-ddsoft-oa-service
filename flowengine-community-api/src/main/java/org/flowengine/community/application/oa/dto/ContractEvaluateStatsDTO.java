package org.flowengine.community.application.oa.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 合同评价统计DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ContractEvaluateStatsDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long contractId;

    private Long totalCount;

    private BigDecimal avgScore;

    private BigDecimal avgQuality;

    private BigDecimal avgService;

    private BigDecimal avgTimeliness;

    private Long excellentCount;

    private Long goodCount;

    private Long badCount;
}
