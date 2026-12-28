package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.AnnouncementDTO;
import org.flowengine.application.im.service.ImGroupAnnouncementService;
import org.flowengine.application.im.service.ImGroupNotificationService;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.model.entity.ImGroupAnnouncement;
import org.flowengine.im.domain.model.value.GroupPosition;
import org.flowengine.im.domain.repository.ImGroupAnnouncementRepository;
import org.flowengine.im.domain.repository.ImGroupAnnouncementReadRepository;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 群公告服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImGroupAnnouncementServiceImpl implements ImGroupAnnouncementService {

    private final ImGroupAnnouncementRepository announcementRepository;
    private final ImGroupAnnouncementReadRepository readRepository;
    private final ImGroupMemberRepository memberRepository;
    private final ImSecurityPort securityUtil;
    private final ImGroupNotificationService notificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String publish(String groupId, String content) {
        Long userId = getCurrentUserId();
        ImGroupMember member = memberRepository.findByGroupIdAndUserId(groupId, String.valueOf(userId))
            .orElse(null);
        
        if (member == null) {
            throw new IllegalArgumentException("您不在该群中");
        }
        
        if (!GroupPosition.OWNER.equals(member.getPosition()) && 
            !GroupPosition.ADMIN.equals(member.getPosition())) {
            throw new IllegalArgumentException("只有群主或管理员可以发布公告");
        }

        ImGroupAnnouncement announcement = new ImGroupAnnouncement();
        // 20261227-chenweihua：不预置主键，仓储 save() 依 id==null 走 INSERT 并由 MP ASSIGN_UUID 回写 ID；
        // 原先预置 UUID 使 save() 误走 updateById，导致公告从未落库、发布返回 data:null。
        announcement.setGroupId(groupId);
        announcement.setContent(content);
        announcement.setPublisherId(String.valueOf(userId));
        announcement.setPublisherName(getCurrentUsername());
        announcement.setPublishTime(LocalDateTime.now());
        
        announcementRepository.save(announcement);
        // 发布者默认为已读，避免发布人自己看到「未读」且已读人数从 0 开始
        readRepository.markRead(announcement.getId(), groupId, String.valueOf(userId),
                TenantHelper.getTenantIdOrDefault());
        log.info("[Announcement] 发布成功: id={}, groupId={}", announcement.getId(), groupId);
        
        // WebSocket通知
        Map<String, Object> data = new HashMap<>();
        data.put("announcementId", announcement.getId());
        data.put("content", content);
        data.put("publisherName", getCurrentUsername());
        notificationService.notifyGroupUpdate(groupId, "announcementPublished", data);
        
        return announcement.getId();
    }

    @Override
    public List<AnnouncementDTO> list(String groupId) {
        assertMember(groupId);
        Long userId = getCurrentUserId();
        List<ImGroupAnnouncement> announcements = announcementRepository.findByGroupId(groupId);
        // 两次批量查询（当前用户已读ID + 每个公告已读人数），避免按公告逐条判断产生 N+1
        Set<String> readIds = new HashSet<>(
                readRepository.findReadAnnouncementIds(groupId, String.valueOf(userId)));
        Map<String, Long> readCounts = readRepository.countReadByGroupId(groupId);
        return announcements.stream()
                .map(a -> toDTO(a, readIds.contains(a.getId()),
                        readCounts.getOrDefault(a.getId(), 0L)))
                .collect(Collectors.toList());
    }

    @Override
    public AnnouncementDTO detail(String id) {
        ImGroupAnnouncement announcement = announcementRepository.findById(id);
        if (announcement == null || announcement.getDeleted()) {
            throw new IllegalArgumentException("公告不存在");
        }
        assertMember(announcement.getGroupId());
        Long userId = getCurrentUserId();
        boolean isRead = readRepository
                .findReadAnnouncementIds(announcement.getGroupId(), String.valueOf(userId))
                .contains(id);
        return toDTO(announcement, isRead,
                readRepository.countReadByGroupId(announcement.getGroupId()).getOrDefault(id, 0L));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(String groupId, String announcementId) {
        Long userId = getCurrentUserId();
        ImGroupAnnouncement announcement = announcementRepository.findById(announcementId);
        // 公告必须存在、未删除且属于当前群，避免传入其他群的公告ID污染记录
        if (announcement == null
                || Boolean.TRUE.equals(announcement.getDeleted())
                || !groupId.equals(announcement.getGroupId())) {
            throw new IllegalArgumentException("公告不存在");
        }
        memberRepository.findByGroupIdAndUserId(groupId, String.valueOf(userId))
                .orElseThrow(() -> new IllegalArgumentException("您不在该群中，无权查看群公告"));
        // Repository 内部用 ON CONFLICT DO NOTHING 保证幂等
        readRepository.markRead(announcementId, groupId, String.valueOf(userId),
                TenantHelper.getTenantIdOrDefault());
    }

    /**
     * 只读访问也需校验当前用户是该群成员，避免枚举 groupId/公告ID 读取他人群公告。
     */
    private void assertMember(String groupId) {
        Long userId = getCurrentUserId();
        memberRepository.findByGroupIdAndUserId(groupId, String.valueOf(userId))
            .orElseThrow(() -> new IllegalArgumentException("您不在该群中，无权查看群公告"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String id) {
        ImGroupAnnouncement announcement = announcementRepository.findById(id);
        if (announcement == null) {
            throw new IllegalArgumentException("公告不存在");
        }

        Long userId = getCurrentUserId();
        ImGroupMember member = memberRepository.findByGroupIdAndUserId(
            announcement.getGroupId(), String.valueOf(userId)).orElse(null);
        
        if (member == null) {
            throw new IllegalArgumentException("您不在该群中");
        }
        
        if (!GroupPosition.OWNER.equals(member.getPosition()) && 
            !GroupPosition.ADMIN.equals(member.getPosition())) {
            throw new IllegalArgumentException("只有群主或管理员可以删除公告");
        }

        announcementRepository.delete(id);
        log.info("[Announcement] 删除成功: id={}", id);
    }

    private Long getCurrentUserId() {
        try {
            return securityUtil.getCurrentUserId();
        } catch (Exception e) {
            throw new IllegalStateException("用户未登录");
        }
    }

    private String getCurrentUsername() {
        try {
            return securityUtil.getCurrentUsername();
        } catch (Exception e) {
            return "匿名用户";
        }
    }

    private AnnouncementDTO toDTO(ImGroupAnnouncement a, boolean isRead, long readCount) {
        return new AnnouncementDTO(
            a.getId(),
            a.getGroupId(),
            a.getContent(),
            a.getPublisherId(),
            a.getPublisherName(),
            a.getPublishTime(),
            isRead,
            readCount
        );
    }
}
