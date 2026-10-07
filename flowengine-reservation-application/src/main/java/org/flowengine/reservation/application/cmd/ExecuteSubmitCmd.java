package org.flowengine.reservation.application.cmd;

import java.util.List;

/**
 * 服务执行提交入参（服务表单 + 结果一次提交）。
 * 20261007-chenweihua：P3-15/16。手册 §1.4 冻结为 {@code orderId,formData,resultData,attachments[]}，
 * 即一次请求同时提交服务表单内容与结果——受约人在执行页上是「填完表单顺手录结果」一气呵成的，
 * 拆成两次请求会让「表单已提交但结果没录」成为一个常见的中间态，而系统对此没有任何提示。
 *
 * <p>{@code action} 用于区分同一接口下的三个时机（可空，默认按订单当前状态推断）：
 * <ul>
 *   <li>{@code form}   —— 仅提交服务表单（可暂存）；</li>
 *   <li>{@code start}  —— 开始服务（记实际开始时间）；</li>
 *   <li>{@code finish} —— 结束服务并录结果。</li>
 * </ul>
 * 允许推断是因为 §1.4 没有这个字段，前端只传 formData/resultData 时服务端必须能自己判断
 * 「现在该推进哪一步」——判断依据就是订单当前状态。
 *
 * @param orderId     订单主键
 * @param action      form/start/finish，可空自动推断
 * @param formData    服务表单内容 JSON 快照
 * @param resultData  服务结果 JSON 快照（含 resultType/resultSummary/costAmount 等）
 * @param attachments 附件
 */
public record ExecuteSubmitCmd(
    Long orderId,
    String action,
    String formData,
    String resultData,
    List<AttachmentCmd> attachments
) {
}
