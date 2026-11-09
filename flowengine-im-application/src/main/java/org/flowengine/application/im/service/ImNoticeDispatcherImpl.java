package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.notice.application.service.ImNoticeDispatcher;
import org.springframework.stereotype.Service;

/**
 * 20261109-chenweihua：通知域 → IM 域的适配实现。
 * <p>
 * 通知域只认 {@link ImNoticeDispatcher} 这个窄接口，具体怎么落到 IM 的
 * 系统消息表、怎么实时推给用户，都由 IM 域自己决定，
 * 这样通知域不需要依赖 IM 的仓储/推送基础设施（分层不破）。
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImNoticeDispatcherImpl implements ImNoticeDispatcher {

    /** 系统消息的内容类型 */
    private static final String CONTENT_TYPE_SYSTEM = "SYSTEM";

    private final ImSysMessageApplicationService sysMessageApplicationService;

    @Override
    public void dispatch(String title, String content, String contentUrl, String toUserId, String fromUserId) {
        if (toUserId == null || toUserId.isBlank()) {
            return;
        }
        String safeTitle = title == null || title.isBlank() ? "系统通知" : title;
        sysMessageApplicationService.sendSysMessageAndPush(
                fromUserId, toUserId, safeTitle, content, CONTENT_TYPE_SYSTEM, contentUrl);
        log.debug("[ImNotice] IM 系统消息已投递: toUserId={}, title={}", toUserId, safeTitle);
    }
}
