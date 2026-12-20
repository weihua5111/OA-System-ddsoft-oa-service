package org.flowengine.asset.application.dto;

/** 开放 API 凭据；密钥只存哈希，明文仅创建时返回一次；record 只做入参，不带业务行为。 */
public record ApiKeySaveDTO(String keyName, String scopes, String expireAt, String remark) {
}
