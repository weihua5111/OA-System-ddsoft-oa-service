package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_category")
public class DcimCategoryPO extends AssetBasePO {
    private String categoryCode;
    private String categoryName;
    private Integer uDefault;
    private BigDecimal powerDefaultKw;
    private String remark;
}
