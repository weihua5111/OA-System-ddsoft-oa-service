package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.value.ImUserPublicKey;

import java.util.List;

/**
 * IM 用户公钥仓储端口（im_user_public_key）。
 *
 * <p>20261212 R6-7：自 ImCloudSyncService 的 Mapper 直连抽出，
 * 方法集取应用层实际调用最小子集；租户口径与 upsert 语义原样平移至基础设施适配器。</p>
 */
public interface ImUserPublicKeyRepository {

    /**
     * upsert 公钥：同一租户下同一 userId 命中已有行就原地更新，否则插入。
     *
     * @param userId 用户 ID
     * @param publicKey 公钥
     * @param enabled 启用标记；null 时更新保留原值、插入由 preInsert 兜底 true
     */
    void upsertPublicKey(String userId, String publicKey, Boolean enabled);

    /**
     * 按用户 ID 查询公钥（当前租户口径）。
     *
     * @param userId 用户 ID
     * @return 不存在时返回 null
     */
    ImUserPublicKey findByUserId(String userId);

    /**
     * 按用户 ID 批量查询公钥（当前租户口径）。
     *
     * @param userIds 用户 ID 列表（调用方保证非空）
     * @return 命中的公钥列表
     */
    List<ImUserPublicKey> findByUserIds(List<String> userIds);
}