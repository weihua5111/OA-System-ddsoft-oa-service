package org.flowengine.im.application.dto;

import lombok.Data;

/**
 * 用户公钥DTO
 *
 * <p>20261017-chenweihua：原 keyType 字段已删除。im_user_public_key 表没有该列，
 * 该字段在全仓没有任何一处被赋值或读取（唯一构造点 ImCloudSyncService.toPublicKeyDTO
 * 只 set 了 userId/publicKey/enabled），前端也从未消费它，只是个恒为 null 的 JSON 噪声。
 * 与其加列把它变"能用"，不如删掉 —— 没有真实需求支撑的字段留着就是误导。
 * 将来真要区分密钥类型（如 RSA/Ed25519），应连同表列一起按真实需求设计。</p>
 */
@Data
public class UserPublicKeyDTO {
    private String userId;
    private String publicKey;
    private Boolean enabled;

    public UserPublicKeyDTO() {
    }

    public UserPublicKeyDTO(String userId, String publicKey, Boolean enabled) {
        this.userId = userId;
        this.publicKey = publicKey;
        this.enabled = enabled;
    }

    public String userId() {
        return userId;
    }

    public String publicKey() {
        return publicKey;
    }

    public Boolean enabled() {
        return enabled;
    }
}
