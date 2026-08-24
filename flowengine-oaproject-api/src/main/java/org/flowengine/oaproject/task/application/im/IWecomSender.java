package org.flowengine.oaproject.task.application.im;

/**
 * 企业微信/IM 消息发送器扩展点（B-P4-04）
 *
 * <p>默认不启用。接入真实企微 SDK 时，实现本接口并用 {@code @Primary} 或限定名注入替换默认实现，
 * {@link #isEnabled()} 返回 true 即生效，消息即可送达；此时通知链路 {@code syncToIm} 亦会联动投递。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IWecomSender {

    /**
     * 是否已配置启用。
     */
    boolean isEnabled();

    /**
     * 向指定用户发送一条消息。
     *
     * @return 是否投递成功
     */
    boolean sendToUser(String userKey, String content);
}