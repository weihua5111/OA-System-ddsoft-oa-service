package org.flowengine.studio.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioCommentMapper;
import org.flowengine.infrastructure.studio.mapper.StudioPageMapper;
import org.flowengine.studio.domain.model.entity.StudioComment;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 徽章命名数据集。SQL 只写在这里，请求只带数据集 id，不接受裸 SQL。
 * 20260921-chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudioBadgeDatasetApplicationService {

    private static final Set<String> IDS = Set.of("badge_unread", "badge_pages");

    private final StudioCommentMapper commentMapper;
    private final StudioPageMapper pageMapper;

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
                long cnt = commentMapper.selectCount(new LambdaQueryWrapper<StudioComment>()
                        .eq(StudioComment::getProjectId, projectId)
                        .eq(StudioComment::getDelFlag, "0")
                        .and(wrapper -> wrapper.isNull(StudioComment::getResolved)
                                .or()
                                .ne(StudioComment::getResolved, "1")));
                row.put("cnt", cnt);
                row.put("label", "未读");
                return row;
            }
            long cnt = pageMapper.selectCount(new LambdaQueryWrapper<StudioPage>()
                    .eq(StudioPage::getProjectId, projectId)
                    .eq(StudioPage::getDelFlag, "0"));
            row.put("cnt", cnt);
            row.put("label", "页");
            return row;
        } catch (Exception error) {
            log.warn("[StudioBadge] 数据集查询失败 id={}: {}", datasetId, error.getMessage());
            return null;
        }
    }
}
