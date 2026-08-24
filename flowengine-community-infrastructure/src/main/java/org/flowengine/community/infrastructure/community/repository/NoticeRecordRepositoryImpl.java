package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.NoticeRecordRepository;
import org.flowengine.community.infrastructure.community.persistence.NoticeRecordPO;
import org.flowengine.community.infrastructure.community.mapper.NoticeRecordMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 通知记录仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class NoticeRecordRepositoryImpl implements NoticeRecordRepository {

    private final NoticeRecordMapper noticeRecordMapper;

    @Override
    public Optional<Map<String, Object>> findById(Long id) {
        NoticeRecordPO po = noticeRecordMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toMap);
    }

    @Override
    public Map<String, Object> save(Map<String, Object> record) {
        NoticeRecordPO po = toPO(record);
        if (po.getId() == null) {
            noticeRecordMapper.insert(po);
        } else {
            noticeRecordMapper.updateById(po);
        }
        return toMap(po);
    }

    @Override
    public List<Map<String, Object>> findByNoticeId(Long noticeId) {
        return noticeRecordMapper.selectByNoticeId(noticeId);
    }

    @Override
    public List<Map<String, Object>> findByUserId(String userId, int offset, int limit) {
        return noticeRecordMapper.selectByUserId(userId, offset, limit);
    }

    @Override
    public int markAsRead(Long id) {
        return noticeRecordMapper.markAsRead(id, LocalDateTime.now());
    }

    @Override
    public int batchMarkAsRead(List<Long> ids) {
        return noticeRecordMapper.batchMarkAsRead(ids, LocalDateTime.now());
    }

    @Override
    public int deleteById(Long id) {
        return noticeRecordMapper.deleteById(id);
    }

    private Map<String, Object> toMap(NoticeRecordPO po) {
        return Map.ofEntries(
            Map.entry("id", po.getId() != null ? po.getId() : 0L),
            Map.entry("noticeId", po.getNoticeId() != null ? po.getNoticeId() : 0L),
            Map.entry("userId", po.getUserId() != null ? po.getUserId() : ""),
            Map.entry("isRead", po.getIsRead() != null ? po.getIsRead() : "0"),
            Map.entry("readTime", po.getReadTime() != null ? po.getReadTime() : null),
            Map.entry("createTime", po.getCreateTime() != null ? po.getCreateTime() : LocalDateTime.now())
        );
    }

    private NoticeRecordPO toPO(Map<String, Object> record) {
        NoticeRecordPO po = new NoticeRecordPO();
        if (record.get("id") != null) {
            po.setId(Long.valueOf(String.valueOf(record.get("id"))));
        }
        if (record.get("noticeId") != null) {
            po.setNoticeId(Long.valueOf(String.valueOf(record.get("noticeId"))));
        }
        po.setUserId(String.valueOf(record.getOrDefault("userId", "")));
        po.setIsRead(String.valueOf(record.getOrDefault("isRead", "0")));
        return po;
    }
}
