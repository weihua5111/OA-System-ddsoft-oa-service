package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 分享访问日志视图（B-P3-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskShareLogVO(
        Long id,
        Long shareId,
        String visitorName,
        String visitorIp,
        String visitorUa,
        String action,
        LocalDateTime accessTime
) {
}