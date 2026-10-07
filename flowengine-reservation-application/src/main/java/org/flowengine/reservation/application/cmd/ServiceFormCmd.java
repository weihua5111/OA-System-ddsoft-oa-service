package org.flowengine.reservation.application.cmd;

import java.util.List;

/**
 * 提交服务表单入参。
 * 20261007-chenweihua：P3-14。服务表单由受约人填写，可暂存（status=draft）也可提交。
 *
 * @param orderId     订单主键
 * @param serviceData 服务表单内容 JSON 快照
 * @param attachments 附件
 */
public record ServiceFormCmd(Long orderId, String serviceData, List<AttachmentCmd> attachments) {
}
