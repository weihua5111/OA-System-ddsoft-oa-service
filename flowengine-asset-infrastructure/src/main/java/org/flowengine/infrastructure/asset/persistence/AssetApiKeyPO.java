package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_api_key")
public class AssetApiKeyPO extends AssetBasePO {

    private String accessKey;
    private String secretHash;
    private String keyName;
    private String status;
    private String scopes;
    private LocalDateTime lastUsedAt;
    private LocalDateTime expireAt;
    private String remark;
}