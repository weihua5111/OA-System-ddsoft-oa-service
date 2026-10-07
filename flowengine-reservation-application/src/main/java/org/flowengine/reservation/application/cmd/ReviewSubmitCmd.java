package org.flowengine.reservation.application.cmd;

/**
 * 提交评价入参。
 * 20261007-chenweihua：P3-18。scores/tags 用 JSON 字符串，
 * 因为评价维度随服务类型可配（会议室评「设备完好」，医生评「沟通耐心」），
 * 定死字段会让配置维度变成改表。
 *
 * @param orderId      订单主键
 * @param targetType   service 评价服务 / provider 评价受约人
 * @param targetId     受约人主键，评价服务时为空
 * @param overallScore 总星级 1-5
 * @param scores       分项评分 JSON
 * @param tags         标签 JSON
 * @param content      文字评价
 * @param anonymous    是否匿名
 */
public record ReviewSubmitCmd(
    Long orderId,
    String targetType,
    Long targetId,
    Integer overallScore,
    String scores,
    String tags,
    String content,
    Boolean anonymous
) {
}
