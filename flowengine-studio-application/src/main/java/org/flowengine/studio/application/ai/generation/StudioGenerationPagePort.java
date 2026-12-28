package org.flowengine.studio.application.ai.generation;

import java.util.Optional;

/**
 * 页面只读快照窄端口（Diff 阶段对比现有节点；不写页面）。
 * 默认实现 {@link StudioPageSnapshotAdapter} 复用既有 StudioPageApplicationService#selectOwned。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
public interface StudioGenerationPagePort {

    record PageSnapshot(Long pageId, Long projectId, Integer revision, String content) {
    }

    Optional<PageSnapshot> loadPage(String tenantId, Long userId, boolean admin, Long pageId);
}
