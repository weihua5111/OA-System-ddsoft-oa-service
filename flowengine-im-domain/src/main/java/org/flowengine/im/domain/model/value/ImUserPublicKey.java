package org.flowengine.im.domain.model.value;

/**
 * 用户公钥值对象（im_user_public_key 的读视图）。
 *
 * <p>20261212 R6-7：自 ImCloudSyncService 的 PO 直连抽出，
 * 只承载应用层实际消费的三个字段；isActive 对应表列 is_active。</p>
 */
public record ImUserPublicKey(String userId, String publicKey, Boolean isActive) {
}