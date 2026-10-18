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
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 群公告服务实现
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImGroupAnnouncementServiceImpl implements ImGroupAnnouncementService {

    private final ImGroupAnnouncementRepository announcementRepository;
    private final ImGroupMemberRepository memberRepository;
    private final ImSecurityUtil securityUtil;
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
        announcement.setId(UUID.randomUUID().toString().replace("-", ""));
        announcement.setGroupId(groupId);
        announcement.setContent(content);
        announcement.setPublisherId(String.valueOf(userId));
        announcement.setPublisherName(getCurrentUsername());
        announcement.setPublishTime(LocalDateTime.now());
        
        announcementRepository.save(announcement);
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
        return announcementRepository.findByGroupId(groupId).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    @Override
    public AnnouncementDTO detail(String id) {
        ImGroupAnnouncement announcement = announcementRepository.findById(id);
        if (announcement == null || announcement.getDeleted()) {
            throw new IllegalArgumentException("公告不存在");
        }
        assertMember(announcement.getGroupId());
        return toDTO(announcement);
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

    private AnnouncementDTO toDTO(ImGroupAnnouncement a) {
        return new AnnouncementDTO(
            a.getId(),
            a.getGroupId(),
            a.getContent(),
            a.getPublisherId(),
            a.getPublisherName(),
            a.getPublishTime()
        );
    }
}
