package org.flowengine.studio.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.studio.domain.repository.StudioCommentRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 徽章命名数据集。SQL 只在基础设施层，请求只带数据集 id，不接受裸 SQL。
 * 2026-12-05 F1 清欠：直连 Mapper 改经 domain 仓储端口（应用层不再依赖同域 infrastructure）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudioBadgeDatasetApplicationService {

    private static final Set<String> IDS = Set.of("badge_unread", "badge_pages");

    private final StudioCommentRepository commentRepository;
    private final StudioPageRepository pageRepository;

    public boolean known(String datasetId) {
        return datasetId != null && IDS.contains(datasetId);
    }

    /**
     * 查一行。未知 id 返回 null。字段固定为 cnt / label，前端按配置的字段名取。
     */
    public Map<String, Object> query(String datasetId, Long projectId) {
        if (!known(datasetId) || projectId == null) {
            return null;
        }
        try {
            Map<String, Object> row = new LinkedHashMap<>();
            if ("badge_unread".equals(datasetId)) {
                row.put("cnt", commentRepository.countUnresolvedByProject(projectId));
                row.put("label", "未读");
                return row;
            }
            row.put("cnt", pageRepository.countByProject(projectId));
            row.put("label", "页");
            return row;
        } catch (Exception error) {
            log.warn("[StudioBadge] 数据集查询失败 id={}: {}", datasetId, error.getMessage());
            return null;
        }
    }
}
