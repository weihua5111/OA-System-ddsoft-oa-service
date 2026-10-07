package org.flowengine.reservation.application.cmd;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 提交预约申请入参。
 * 20261007-chenweihua：P3-1 冻结。用 record 而不是领域实体接收请求体——
 * 直接把实体绑到 @RequestBody 会让前端能传 status / version 这类不该由外部决定的字段，
 * 一旦被传进来就是越权改状态。
 *
 * @param serviceId  服务主键，必填
 * @param sceneId    场景主键，可空（由服务配置回填）
 * @param slotId     主时段主键，号源类预约可空
 * @param slotIds    占用的时段集合，跨时段与团体场景使用；为空时按 slotId 单时段处理
 * @param resourceIds 指定的受约资源集合，为空表示由派单决定
 * @param startTime  服务开始时间
 * @param endTime    服务结束时间
 * @param quantity   预约份数，默认 1
 * @param applyData  申请表单内容 JSON 字符串（form-create 的 values 快照）
 * @param applicantPhone 申请人手机号，外部人员必填
 * @param applicantName  申请人姓名，外部人员必填
 * @param externalApplicantId 外部申请人主键，外部人员二次预约时带上可免重复建档
 * @param source     来源 portal/admin/api，默认 portal
 */
public record OrderSubmitCmd(
    Long serviceId,
    Long sceneId,
    Long slotId,
    List<Long> slotIds,
    List<Long> resourceIds,
    LocalDateTime startTime,
    LocalDateTime endTime,
    Integer quantity,
    String applyData,
    String applicantPhone,
    String applicantName,
    Long externalApplicantId,
    String source
) {
}
