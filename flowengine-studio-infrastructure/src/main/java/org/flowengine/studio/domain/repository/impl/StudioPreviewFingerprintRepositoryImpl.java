package org.flowengine.studio.domain.repository.impl;

import org.flowengine.infrastructure.studio.mapper.StudioPreviewFingerprintMapper;
import org.flowengine.studio.domain.repository.StudioPreviewFingerprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/**
 * 预览数据指纹仓储实现（DDD Infrastructure 层）。
 * 20261028-chenweihua
 *
 * <p>【实时聚合、刻意不加服务端缓存】：指纹是「数据是否已变」的权威判定，
 * 一旦被缓存，缓存窗口内的编辑保存就会让前端误判「没变」而继续渲染旧快照 ——
 * 恰好违反本机制要保证的「保证数据是新的」。查询本身是三表按 project_id 的点聚合，
 * 毫秒级，直连数据库不构成压力面。</p>
 *
 * <p>【降级即失效】：数据库聚合万一返回 null（理论上 COALESCE 已兜底），
 * 这里再兜一层「当前时间戳散列」——指纹必然与任何历史值不同，
 * 前端因此走全量重拉。宁可多拉一次，不可错用旧缓存。</p>
 *
 * @author chenweihua
 */
@Repository
@RequiredArgsConstructor
public class StudioPreviewFingerprintRepositoryImpl implements StudioPreviewFingerprintRepository {

    private final StudioPreviewFingerprintMapper studioPreviewFingerprintMapper;

    @Override
    public String selectTableFingerprint(Long projectId) {
        String aggregated = studioPreviewFingerprintMapper.selectTableFingerprint(projectId);
        if (aggregated == null || aggregated.isBlank()) {
            // 兜底指纹：含时间戳，每次不同 ⇒ 前端必然重拉（见类注释「降级即失效」）
            return md5("fallback:" + projectId + ":" + System.nanoTime());
        }
        return aggregated;
    }

    /** JDK 自带的 MD5（PostgreSQL md5() 同为 RFC 1321，两端结果等价） */
    private static String md5(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // JDK 不可能没有 MD5；出现即编码环境异常，用 hashCode 保证接口仍返回「每次不同」的值
            return Integer.toHexString(raw.hashCode());
        }
    }
}
