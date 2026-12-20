package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_code_rule")
public class CodeRulePO extends AssetBasePO {

    private String ruleCode;
    private String ruleName;
    private String segments;
    private String status;
    private String remark;
}
