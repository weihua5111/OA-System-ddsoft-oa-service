package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_code_seq")
public class CodeSeqPO extends AssetBasePO {

    private String scopeKey;
    private Long ruleId;
    private Long categoryId;
    private String ym;
    private Long current;
    private Long maxValue;
}
