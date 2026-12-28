package org.flowengine.studio.application.ai.generation;

import lombok.RequiredArgsConstructor;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 页面快照端口默认实现：只读调用既有 {@link StudioPageApplicationService#selectOwned}
 * （含归属校验），不修改其实现、不直连 Mapper。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 */
@Component
@RequiredArgsConstructor
public class StudioPageSnapshotAdapter implements StudioGenerationPagePort {

    private final StudioPageApplicationService studioPageApplicationService;

    @Override
    public Optional<PageSnapshot> loadPage(String tenantId, Long userId, boolean admin, Long pageId) {
        if (pageId == null) {
            return Optional.empty();
        }
        StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
        if (page == null) {
            return Optional.empty();
        }
        return Optional.of(new PageSnapshot(page.getId(), page.getProjectId(), page.getRevision(), page.getContent()));
    }
}
