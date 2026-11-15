package org.flowengine.indicator.domain.support;

import org.flowengine.indicator.domain.model.IndNotifyChannel;

import java.util.List;

/**
 * 20261115-chenweihua
 * 可用通知渠道目录（契约 NotifyChannel）。放 domain 纯 Java 静态目录：
 * 读端点（notifyChannels）与写校验（routeSave 渠道必须 available=true）共用同一份事实，
 * 避免两处各维护一份导致「读说可用、写说不可用」。
 * 未接通渠道（邮件/短信/企业微信/第三方流程引擎）由后端判定不可用，前端据此置灰。
 */
public final class IndNotifyChannels {

    private static final List<IndNotifyChannel> ALL = List.of(
        channel("inbox", "站内消息", true, "写入待办中心与消息中心"),
        channel("todo", "待办中心", true, "生成待办事项，走四步流转"),
        channel("email", "邮件", false, "需后端配置 SMTP，未接通"),
        channel("sms", "短信", false, "需后端对接短信网关，未接通"),
        channel("wechat", "企业微信", false, "需后端配置应用凭证，未接通"),
        channel("webhook", "Webhook", true, "推送到外部系统（流程引擎等）"),
        channel("flow", "第三方流程引擎", false, "需后端对接流程平台，未接通")
    );

    private IndNotifyChannels() {
    }

    public static List<IndNotifyChannel> all() {
        return ALL;
    }

    /** 渠道是否可用；未知渠道一律不可用 */
    public static boolean available(String key) {
        if (key == null) {
            return false;
        }
        return ALL.stream().anyMatch(c -> key.equals(c.getKey()) && Boolean.TRUE.equals(c.getAvailable()));
    }

    private static IndNotifyChannel channel(String key, String name, boolean available, String desc) {
        IndNotifyChannel c = new IndNotifyChannel();
        c.setKey(key);
        c.setName(name);
        c.setAvailable(available);
        c.setDesc(desc);
        return c;
    }
}