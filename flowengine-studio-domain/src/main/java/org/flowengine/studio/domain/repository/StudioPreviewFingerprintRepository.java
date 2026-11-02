package org.flowengine.studio.domain.repository;

/**
 * 预览数据指纹仓储接口（DDD Domain 层）。
 * 20261028-chenweihua：预览页浏览器端缓存（IndexedDB）的保鲜判定用 ——
 * 前端每次进入预览先用几百字节的指纹比对本地缓存，一致则秒开，
 * 不一致才重拉完整 preview-bundle。
 *
 * @author chenweihua
 */
public interface StudioPreviewFingerprintRepository {

    /**
     * 聚合项目三张子表（页 / 画布 / 文件夹）的「行集 + revision + update_time」指纹。
     * <p>
     * 必须与 preview-bundle 的取数口径完全一致（活跃行过滤条件相同），
     * 否则「软删进回收站」这类不动 revision 的结构变化会漏检。
     *
     * @param projectId 项目主键
     * @return 32 位十六进制 MD5（永不为 null）
     */
    String selectTableFingerprint(Long projectId);
}
