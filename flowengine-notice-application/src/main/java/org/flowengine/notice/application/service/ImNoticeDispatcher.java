package org.flowengine.notice.application.service;

/**
 * IM 通知分发端口
 * <p>
 * 20261109-chenweihua：通知域要能往 IM 侧投一条系统消息，但 IM 的
 * 领域模型（会话、消息体、推送通道）都在 IM 域里。通知域直接依赖 IM 基础设施
 * 会破坏分层，所以这里只留一个窄接口，实现放在 IM 模块。
 *
 * @author chenweihua
 */
public interface ImNoticeDispatcher {

    /**
     * 投一条 IM 系统消息给接收人。
     *
     * @param title       消息标题
     * @param content     消息正文
     * @param contentUrl  点击消息后的跳转地址（新窗口打开）；可为空
     * @param toUserId    接收人
     * @param fromUserId  发送人
     */
    void dispatch(String title, String content, String contentUrl, String toUserId, String fromUserId);
}
