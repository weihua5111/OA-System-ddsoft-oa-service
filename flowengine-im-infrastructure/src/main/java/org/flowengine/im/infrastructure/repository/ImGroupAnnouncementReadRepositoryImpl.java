package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImGroupAnnouncementRead;
import org.flowengine.im.domain.repository.ImGroupAnnouncementReadRepository;
import org.flowengine.im.infrastructure.mapper.ImGroupAnnouncementReadMapper;
import org.flowengine.im.infrastructure.persistence.po.ImGroupAnnouncementReadCountPO;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 群公告已读记录Repository实现。
 *
 * @author 陈伟华
 * @date 2026-11-09
 */
@Repository
@RequiredArgsConstructor
public class ImGroupAnnouncementReadRepositoryImpl implements ImGroupAnnouncementReadRepository {

    private final ImGroupAnnouncementReadMapper mapper;

    @Override
    public void markRead(String announcementId, String groupId, String userId, String tenantId) {
        // 主键在这里生成，SQL 用 ON CONFLICT 兜底并发重复提交（幂等）
        mapper.insertIgnore(UUID.randomUUID().toString().replace("-", ""),
                announcementId, groupId, userId, tenantId);
    }

    @Override
    public List<String> findReadAnnouncementIds(String groupId, String userId) {
        // 只查公告ID列，避免把整行记录拉回来
        return mapper.selectList(new LambdaQueryWrapper<ImGroupAnnouncementRead>()
                        .select(ImGroupAnnouncementRead::getAnnouncementId)
                        .eq(ImGroupAnnouncementRead::getGroupId, groupId)
                        .eq(ImGroupAnnouncementRead::getUserId, userId))
                .stream()
                .map(ImGroupAnnouncementRead::getAnnouncementId)
                .toList();
    }

    @Override
    public Map<String, Long> countReadByGroupId(String groupId) {
        List<ImGroupAnnouncementReadCountPO> rows = mapper.countReadByGroupId(groupId);
        Map<String, Long> counts = new HashMap<>(rows.size());
        for (ImGroupAnnouncementReadCountPO row : rows) {
            if (row.getAnnouncementId() != null) {
                counts.put(row.getAnnouncementId(), row.getReadCount());
            }
        }
        return counts;
    }
}
