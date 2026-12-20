package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

/** 故障知识条目；引用计数与评分共同决定推荐排序；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetKnowledge extends AssetBaseEntity {

    private String code;
    private String title;
    private String faultCode;
    private String faultDesc;
    private String category;
    private String cause;
    private String solution;
    private String spareParts;
    private Integer laborMinutes;
    private BigDecimal score;
    private Integer refCount;
    private String status;
    private String sourceWoNo;
    private String remark;
}