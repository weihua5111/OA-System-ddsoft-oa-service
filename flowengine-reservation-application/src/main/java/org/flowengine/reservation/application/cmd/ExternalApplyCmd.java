package org.flowengine.reservation.application.cmd;

import java.time.LocalDateTime;

/**
 * 外部人员（非员工）预约入参。
 * 20261007-chenweihua：P3-4。外部人员用「手机号 + 短信验证码」免登，
 * 因此必须同时带 mobile 与 code；姓名与单位在首次预约时建档，二次预约只带手机号即可。
 *
 * @param mobile      手机号，必填
 * @param code        短信验证码，必填
 * @param name        姓名，首次预约必填
 * @param company     单位，可空
 * @param serviceId   服务主键
 * @param slotId      时段主键
 * @param startTime   开始时间
 * @param endTime     结束时间
 * @param quantity    份数
 * @param applyData   申请表单内容快照
 */
public record ExternalApplyCmd(
    String mobile,
    String code,
    String name,
    String company,
    Long serviceId,
    Long slotId,
    LocalDateTime startTime,
    LocalDateTime endTime,
    Integer quantity,
    String applyData
) {
}
