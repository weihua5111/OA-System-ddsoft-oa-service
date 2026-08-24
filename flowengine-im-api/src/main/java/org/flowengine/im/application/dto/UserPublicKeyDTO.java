package org.flowengine.im.application.dto;

import lombok.Data;

/**
 * 用户公钥DTO
 */
@Data
public class UserPublicKeyDTO {
    private String userId;
    private String publicKey;
    private Integer keyType;
    private Boolean enabled;

    public UserPublicKeyDTO() {
    }

    public UserPublicKeyDTO(String userId, String publicKey, Integer keyType, Boolean enabled) {
        this.userId = userId;
        this.publicKey = publicKey;
        this.keyType = keyType;
        this.enabled = enabled;
    }

    public String userId() {
        return userId;
    }

    public String publicKey() {
        return publicKey;
    }

    public Integer keyType() {
        return keyType;
    }

    public Boolean enabled() {
        return enabled;
    }
}
