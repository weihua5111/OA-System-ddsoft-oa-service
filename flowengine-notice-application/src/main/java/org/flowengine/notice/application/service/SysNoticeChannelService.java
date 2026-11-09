package org.flowengine.notice.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.notice.application.SysNoticeApplicationService;
import org.flowengine.notice.domain.repository.sys.SysNoticeChannelRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 通知渠道分发服务（站内信 + IM）
 * <p>
 * 20261109-chenweihua：把「发消息」这件事收口到一处，按接收人在
 * 「/svc/basic → 通知」里的渠道开关决定发不发、发哪几个渠道：
 * <ul>
 *   <li>{@code msg} 关闭 → 不发站内信（内部消息中心里看不到）；</li>
 *   <li>{@code im} 关闭 → 不发 IM 即时消息；</li>
 *   <li>没配置过 → 默认都发（沿用「未配置即不过度打扰」的反面：宁可多发不要静默丢失）。</li>
 * </ul>
 * <p>
 * IM 通道的落地由 {@link ImNoticeDispatcher} 完成 —— 实现放在 IM 域，
 * 这里通过 {@link SysNoticeApplicationService} 反向依赖，避免通知域直接依赖 IM 基础设施。
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysNoticeChannelService {

    /** 渠道键：IM 即时消息 */
    public static final String CHANNEL_IM = "im";
    /** 渠道键：内部消息（站内信） */
    public static final String CHANNEL_MSG = "msg";
    /** 渠道键：短信（本服务不落地，仅保留键以兼容配置结构） */
    public static final String CHANNEL_SMS = "sms";

    private final SysNoticeChannelRepository channelRepository;
    private final SysNoticeApplicationService noticeApplicationService;

    /**
     * 读某个用户的渠道开关。
     *
     * @param userId 用户 ID
     * @return 渠道 → 是否开启；未配置的渠道不在 Map 里
     */
    public Map<String, Boolean> switchesOf(String userId) {
        return channelRepository.findChannelSwitches(userId);
    }

    /**
     * 某个渠道对某个用户是否开启。
     * <p>
     * 没配置过该渠道时返回 {@code true}（默认开启）——
     * 「没配」不等于「关了」，用户没去过设置页就收不到消息会显得像功能坏了。
     */
    public boolean isEnabled(String userId, String channel) {
        Boolean value = channelRepository.findChannelSwitches(userId).get(channel);
        return value == null || value;
    }

    /**
     * 按接收人的渠道开关发送一条业务消息。
     *
     * @param content     消息正文
     * @param contentUrl  点击消息后的跳转地址（新窗口打开）
     * @param toUserId    接收人
     * @param fromUserId  发送人
     * @param moduleCode  模块编码
     * @param functionCode 功能编码
     * @param title       消息标题（IM 侧用；站内信侧不用）
     * @return 实际发出的渠道（"msg" / "im"），都没发时返回空集合
     */
    public java.util.Set<String> send(String content, String contentUrl, String toUserId,
                                      String fromUserId, String moduleCode, String functionCode,
                                      String title) {
        java.util.Set<String> sent = new java.util.LinkedHashSet<>(2);
        if (toUserId == null || toUserId.isBlank()) {
            return sent;
        }
        Map<String, Boolean> switches = channelRepository.findChannelSwitches(toUserId);
        boolean msgOn = isOn(switches, CHANNEL_MSG);
        boolean imOn = isOn(switches, CHANNEL_IM);

        // 内部消息（站内信）
        // 20261109-chenweihua：站内信落库后由 SysNoticeApplicationService 内部同步投 IM，
        // 这里不要再单独调 imDispatcher，否则同一条消息会在 IM 里出现两次。
        if (msgOn) {
            try {
                Map<String, Object> msg = new HashMap<>(8);
                msg.put("toUserId", toUserId);
                msg.put("userId", fromUserId);
                msg.put("content", content);
                msg.put("moduleCode", moduleCode);
                msg.put("functionCode", functionCode);
                msg.put("contentUrl", contentUrl);
                // ⚠️ key 必须存在：saveAndSendNotice 用 String.valueOf(msg.get(...))，
                // 缺 key 会把字符串 "null" 写进库里，前端 window.open("null") 会打开错误页面
                msg.put("appContentUrl", "");
                msg.put("title", title);
                noticeApplicationService.saveAndSendNotice(msg, fromUserId);
                sent.add(CHANNEL_MSG);
                if (imOn) {
                    sent.add(CHANNEL_IM);
                }
            } catch (Exception e) {
                log.warn("[SysNoticeChannel] 站内信发送失败: toUserId={}, err={}", toUserId, e.getMessage());
            }
        } else if (imOn) {
            // 内部消息关了、IM 开着：只在 IM 里发一条
            try {
                noticeApplicationService.sendImNotice(title, content, contentUrl, toUserId, fromUserId);
                sent.add(CHANNEL_IM);
            } catch (Exception e) {
                log.warn("[SysNoticeChannel] IM 消息发送失败: toUserId={}, err={}", toUserId, e.getMessage());
            }
        }
        return sent;
    }

    /** 没配过该渠道时按开启处理 */
    private boolean isOn(Map<String, Boolean> switches, String channel) {
        Boolean value = switches.get(channel);
        return value == null || value;
    }
}
