package org.flowengine.application.im.service;

/**
 * IM 消息举报应用服务。
 * 20261206-chenweihua
 */
public interface ImMessageReportService {

    /**
     * 提交举报。
     *
     * @param msgId       被举报消息ID
     * @param reason      举报原因码
     * @param description 补充说明（可空）
     */
    void submit(String msgId, String reason, String description);
}
