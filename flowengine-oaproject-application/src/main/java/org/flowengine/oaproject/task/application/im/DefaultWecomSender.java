package org.flowengine.oaproject.task.application.im;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 企业微信发送器默认实现（B-P4-04，未接入企微时的空实现）
 *
 * <p>为避免影响现有功能，未配置企微应用时始终返回未启用；接入见 {@link IWecomSender} 说明。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Component
public class DefaultWecomSender implements IWecomSender {

    private static final Logger log = LoggerFactory.getLogger(DefaultWecomSender.class);

    @Override
    public boolean isEnabled() {
        return false;
    }

    @Override
    public boolean sendToUser(String userKey, String content) {
        log.info("[B-P4-04] WeCom sender not configured, skip. userKey={}", userKey);
        return false;
    }
}