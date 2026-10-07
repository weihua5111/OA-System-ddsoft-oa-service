package org.flowengine.reservation.application.cmd;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务开始 / 结束入参。
 * 20261007-chenweihua：P3-15。action 取 start / finish 两个值，
 * 而不是拆成两个接口——两者字段完全相同，拆开只会让前端多写一份表单与校验。
 *
 * @param orderId    订单主键
 * @param action     start 服务开始 / finish 服务结束
 * @param place      服务地点
 * @param participants 参与人
 * @param processNote 过程记录
 * @param abnormalReason 异常说明，填写后该单标记 abnormal
 * @param attachments 附件
 */
public record ExecuteCmd(
    Long orderId,
    String action,
    String place,
    String participants,
    String processNote,
    String abnormalReason,
    List<AttachmentCmd> attachments
) {
}
