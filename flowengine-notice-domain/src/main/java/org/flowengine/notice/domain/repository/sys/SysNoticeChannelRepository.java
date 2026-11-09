package org.flowengine.notice.domain.repository.sys;

import java.util.Map;

/**
 * 通知渠道开关配置仓储端口（读用户级通知设置）
 * <p>
 * 20261109-chenweihua：用户在「/svc/basic → 通知」里配置的三个渠道开关
 * （IM通知 / 短信通知 / 内部消息）落库在 {@code system_user_config} 表，
 * {@code config_type='notification'}，{@code config_content} 是 JSON：
 * <pre>{"im":true,"sms":false,"msg":true}</pre>
 * <p>
 * 这份配置此前只有前端在读写，后端发消息时完全不查 ——
 * 关掉「IM 通知」或「内部消息」，站内信与 IM 推送照发不误。
 * 本端口把这份配置暴露给发送侧，让「关了就不通知」真正生效。
 *
 * @author chenweihua
 */
public interface SysNoticeChannelRepository {

    /**
     * 读某个用户的通知渠道开关。
     *
     * @param userId 用户 ID
     * @return 渠道开关映射：{@code im} / {@code sms} / {@code msg} → 是否开启；
     *         没有配置记录时返回空 Map（调用方按「默认开启」处理）
     */
    Map<String, Boolean> findChannelSwitches(String userId);
}
