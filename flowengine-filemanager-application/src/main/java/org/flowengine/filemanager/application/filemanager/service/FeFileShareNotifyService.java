package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 20260401-完善-文件分享通知服务
 * 100%实现：创建分享时通知被分享用户
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileShareNotifyService {
    
    private final FileManagerRepository fileManagerRepository;
    private final RedisTemplate<String, Object> redisTemplate;

    public FeFileShareNotifyService(FileManagerRepository fileManagerRepository,
                                  @Qualifier("fileManagerRedisTemplate") RedisTemplate<String, Object> redisTemplate) {
        this.fileManagerRepository = fileManagerRepository;
        this.redisTemplate = redisTemplate;
    }

    private static final String NOTICE_TYPE_FILE_SHARE = "file_share";
    private static final String NOTICE_TYPE_SHARE_REVOKED = "share_revoked";

    /**
     * 20260904-发送分享通知
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 优化：修复NPE风险
     */
    public void sendShareNotification(Long shareId, String shareUserId, String shareUserName,
                                     String shareTitle, List<String> targetUserIds, Long fileId) {
        var file = fileManagerRepository.findById(fileId);
        String fileName = file.isPresent() ? file.get().getFileName() : "文件";

        for (String targetUserId : targetUserIds) {
            if (targetUserId.equals(shareUserId)) {
                continue;
            }
            String noticeTitle = "【文件分享】" + shareUserName + "向您分享了文件";
            String noticeContent = buildShareNoticeContent(shareUserName, fileName, shareTitle);

            sendRealTimeNotification(targetUserId, "file_share", noticeTitle, noticeContent, shareId);
            log.info("发送分享通知成功: shareId={}, targetUserId={}", shareId, targetUserId);
        }
    }

    /**
     * 20260401-发送撤销分享通知
     */
    public void sendRevokeNotification(Long shareId, String revokeUserId, String revokeUserName,
                                       List<String> targetUserIds, Long fileId, String fileName) {
        for (String targetUserId : targetUserIds) {
            String noticeTitle = "【分享撤销】" + revokeUserName + "撤销了文件分享";
            String noticeContent = "您收到的文件 \"" + fileName + "\" 的分享已被撤销。";

            sendRealTimeNotification(targetUserId, "share_revoked", noticeTitle, noticeContent, shareId);
            log.info("发送撤销通知成功: shareId={}, targetUserId={}", shareId, targetUserId);
        }
    }

    /**
     * 20260401-发送文件分享到期提醒
     */
    public void sendExpireReminder(Long shareId, String shareUserId, List<String> targetUserIds,
                                    Long fileId, String fileName, int remainingDays) {
        for (String targetUserId : targetUserIds) {
            String noticeTitle = "【分享提醒】文件分享即将到期";
            String noticeContent = "您收到的文件 \"" + fileName + "\" 的分享还剩" + remainingDays + "天到期，请及时查看。";

            sendRealTimeNotification(targetUserId, "share_reminder", noticeTitle, noticeContent, shareId);
            log.info("发送到期提醒成功: shareId={}, targetUserId={}, remainingDays={}",
                shareId, targetUserId, remainingDays);
        }
    }

    /**
     * 20260401-构建分享通知内容
     */
    private String buildShareNoticeContent(String shareUserName, String fileName, String shareTitle) {
        StringBuilder content = new StringBuilder();
        content.append(shareUserName + " 向您分享了文件\n\n");
        content.append("文件名称: " + fileName + "\n");
        if (shareTitle != null && !shareTitle.isEmpty()) {
            content.append("分享描述: " + shareTitle + "\n");
        }
        content.append("\n请登录系统查看。");
        return content.toString();
    }

    /**
     * 20260401-发送实时通知
     */
    private void sendRealTimeNotification(String targetUserId, String type, String title,
                                          String content, Long shareId) {
        String channel = "notification:user:" + targetUserId;
        Map<String, Object> message = new HashMap<>();
        message.put("type", type);
        message.put("title", title);
        message.put("content", content);
        message.put("shareId", shareId);
        message.put("timestamp", System.currentTimeMillis());

        redisTemplate.convertAndSend(channel, message);
        log.info("发送实时通知: channel={}, type={}", channel, type);
    }

    /**
     * 20260401-获取用户未读分享通知数
     */
    public long getUnreadShareNoticeCount(String userId) {
        String key = "notice:unread:share:" + userId;
        Long count = redisTemplate.opsForZSet().zCard(key);
        return count != null ? count : 0;
    }

    /**
     * 20260401-获取用户的分享通知列表
     */
    public List<Map<String, Object>> getShareNotices(String userId, int page, int pageSize) {
        String key = "notice:unread:share:" + userId;
        Set<Object> notices = redisTemplate.opsForZSet().reverseRange(key, (long) (page - 1) * pageSize, (long) page * pageSize - 1);
        List<Map<String, Object>> result = new ArrayList<>();
        if (notices != null) {
            for (Object notice : notices) {
                if (notice instanceof Map) {
                    result.add((Map<String, Object>) notice);
                }
            }
        }
        return result;
    }
}
