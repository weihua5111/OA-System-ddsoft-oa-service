package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 考核评分持久化对象（ind_assess_score）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_assess_score")
public class IndAssessScorePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String unitId;

    private String unitName;

    private BigDecimal eff;

    private BigDecimal qual;

    private BigDecimal coef;

    private BigDecimal leaderScore;

    private String leaderRemark;

    private Integer statYear;

    private String tenantId;

    private Long updateBy;

    private LocalDateTime updateTime;
}
