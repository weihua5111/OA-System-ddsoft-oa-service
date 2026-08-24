package org.flowengine.community.application.oa.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 合同评价查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ContractEvaluateQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long contractId;

    private Integer evaluateType;

    private String status;

    private Long evaluatorId;

    private String startDate;

    private String endDate;

    private Integer pageNo = 1;

    private Integer pageSize = 20;
}
