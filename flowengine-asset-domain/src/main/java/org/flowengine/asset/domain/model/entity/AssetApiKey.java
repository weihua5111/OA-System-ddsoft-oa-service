package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** 开放 API 凭据；密钥只存哈希，明文仅创建时返回一次；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetApiKey extends AssetBaseEntity {

    private String accessKey;
    private String secretHash;
    private String keyName;
    private String status;
    private String scopes;
    private LocalDateTime lastUsedAt;
    private LocalDateTime expireAt;
    private String remark;
}