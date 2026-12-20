package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_knowledge_base")
public class AssetKnowledgePO extends AssetBasePO {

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