package org.flowengine.community.application.oa.dto;

import lombok.Data;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合同评价DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ContractEvaluateDTO {

    private Long id;

    @NotNull(message = "合同ID不能为空")
    private Long contractId;

    @DecimalMin(value = "1.0", message = "评分不能小于1")
    @DecimalMax(value = "5.0", message = "评分不能大于5")
    private BigDecimal score;

    @DecimalMin(value = "1.0", message = "质量评分不能小于1")
    @DecimalMax(value = "5.0", message = "质量评分不能大于5")
    private BigDecimal scoreQuality;

    @DecimalMin(value = "1.0", message = "服务评分不能小于1")
    @DecimalMax(value = "5.0", message = "服务评分不能大于5")
    private BigDecimal scoreService;

    @DecimalMin(value = "1.0", message = "时效评分不能小于1")
    @DecimalMax(value = "5.0", message = "时效评分不能大于5")
    private BigDecimal scoreTimeliness;

    @Size(max = 2000, message = "评价内容不能超过2000字")
    private String content;

    private Long evaluatorId;

    private String evaluatorName;

    private String evaluateType;

    private String replyContent;

    private LocalDateTime replyTime;

    private String replyBy;

    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
