package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.NoticeRepository;
import org.flowengine.community.domain.model.community.aggregate.Notice;
import org.flowengine.community.infrastructure.community.mapper.CommunityNoticeMapper;
import org.flowengine.community.infrastructure.community.persistence.CommunityNoticePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 通知仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class NoticeRepositoryImpl implements NoticeRepository {

    private final CommunityNoticeMapper noticeMapper;

    @Override
    public Optional<Notice> findById(Long id) {
        CommunityNoticePO po = noticeMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Notice save(Notice notice) {
        CommunityNoticePO po = toPO(notice);
        if (notice.getId() == null) {
            noticeMapper.insert(po);
        } else {
            noticeMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public List<Notice> findByUserId(String userId, String isRead, int offset, int limit) {
        return noticeMapper.selectNoticeListByUser(userId, isRead, offset, limit)
            .stream().map(this::mapToDomain).toList();
    }

    @Override
    public int countByUserId(String userId, String isRead) {
        return noticeMapper.selectNoticeListCountByUser(userId, isRead);
    }

    @Override
    public int countUnreadByUserId(String userId) {
        return noticeMapper.selectUnreadCountByUser(userId);
    }

    @Override
    public int batchMarkAsRead(List<Long> ids) {
        return noticeMapper.batchMarkAsRead(ids);
    }

    @Override
    public int deleteById(Long id) {
        return noticeMapper.deleteById(id);
    }

    private Notice toDomain(CommunityNoticePO po) {
        if (po == null) return null;
        Notice notice = new Notice();
        notice.setId(po.getId());
        notice.setType(po.getType());
        notice.setTitle(po.getTitle());
        notice.setContent(po.getContent());
        notice.setSourceType(po.getSourceType());
        notice.setSourceId(po.getSourceId());
        notice.setSourceUserId(po.getSourceUserId());
        notice.setSourceUserName(po.getSourceUserName());
        notice.setTargetUserId(po.getTargetUserId());
        notice.setUrl(po.getUrl());
        notice.setIsRead(po.getIsRead());
        notice.setReadTime(po.getReadTime());
        notice.setCreateBy(po.getCreateBy());
        notice.setCreateTime(po.getCreateTime());
        notice.setUpdateBy(po.getUpdateBy());
        notice.setUpdateTime(po.getUpdateTime());
        notice.setDelFlag(po.getDelFlag());
        notice.setTenantCode(po.getTenantCode());
        return notice;
    }

    private CommunityNoticePO toPO(Notice notice) {
        if (notice == null) return null;
        CommunityNoticePO po = new CommunityNoticePO();
        po.setId(notice.getId());
        po.setType(notice.getType());
        po.setTitle(notice.getTitle());
        po.setContent(notice.getContent());
        po.setSourceType(notice.getSourceType());
        po.setSourceId(notice.getSourceId());
        po.setSourceUserId(notice.getSourceUserId());
        po.setSourceUserName(notice.getSourceUserName());
        po.setTargetUserId(notice.getTargetUserId());
        po.setUrl(notice.getUrl());
        po.setIsRead(notice.getIsRead());
        po.setReadTime(notice.getReadTime());
        po.setCreateBy(notice.getCreateBy());
        po.setCreateTime(notice.getCreateTime());
        po.setUpdateBy(notice.getUpdateBy());
        po.setUpdateTime(notice.getUpdateTime());
        po.setDelFlag(notice.getDelFlag());
        po.setTenantCode(notice.getTenantCode());
        return po;
    }

    private Notice mapToDomain(java.util.Map<String, Object> map) {
        if (map == null) return null;
        Notice notice = new Notice();
        Object idVal = map.get("id");
        notice.setId(idVal != null ? Long.valueOf(String.valueOf(idVal)) : null);
        notice.setType(String.valueOf(map.getOrDefault("type", "")));
        notice.setTitle(String.valueOf(map.getOrDefault("title", "")));
        notice.setContent(String.valueOf(map.getOrDefault("content", "")));
        notice.setSourceType(String.valueOf(map.getOrDefault("sourceType", "")));
        notice.setSourceId(String.valueOf(map.getOrDefault("sourceId", "")));
        notice.setSourceUserId(String.valueOf(map.getOrDefault("sourceUserId", "")));
        notice.setSourceUserName(String.valueOf(map.getOrDefault("sourceUserName", "")));
        notice.setTargetUserId(String.valueOf(map.getOrDefault("targetUserId", "")));
        notice.setUrl(String.valueOf(map.getOrDefault("url", "")));
        notice.setIsRead(String.valueOf(map.getOrDefault("isRead", "0")));
        Object readTime = map.get("readTime");
        if (readTime != null) {
            notice.setReadTime(readTime instanceof java.time.LocalDateTime ? (java.time.LocalDateTime) readTime : java.time.LocalDateTime.parse(String.valueOf(readTime)));
        }
        notice.setCreateBy(String.valueOf(map.getOrDefault("createBy", "")));
        Object createTime = map.get("createTime");
        if (createTime instanceof java.time.LocalDateTime) {
            notice.setCreateTime((java.time.LocalDateTime) createTime);
        } else if (createTime != null) {
            notice.setCreateTime(java.time.LocalDateTime.now());
        }
        return notice;
    }
}