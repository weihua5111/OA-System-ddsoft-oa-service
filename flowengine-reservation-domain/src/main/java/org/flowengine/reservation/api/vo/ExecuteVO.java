package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务执行页出参（服务表单 schema + 签到态 + 结果表单 schema + 已填内容）。
 * 20261007-chenweihua：P3-15 的 {@code GET /reservation/execute/detail}。
 *
 * <p><b>为什么把三段 schema 一次返回</b>：受约人在执行页上是从「填服务表单 → 打卡 → 录结果」
 * 一条线走下来的，分三次请求会让页面出现三段先后刷新的抖动，且中途网络失败会留下
 * 「表单填了但结果区是空的」这种半残页面。一次返回后前端只渲染一次。
 *
 * <p>schema 用 {@code List<Object>} 承载 form-create 的 rule 数组而不是强类型字段：
 * 表单结构由后台可视化设计器产出，字段集合随时会变，强类型意味着每加一个控件都要改 VO。
 */
@Data
@Schema(description = "服务执行页数据")
public class ExecuteVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "订单主键")
    private String orderId;

    @Schema(description = "单号")
    private String orderNo;

    @Schema(description = "状态码")
    private String status;

    @Schema(description = "服务名")
    private String serviceName;

    @Schema(description = "服务开始时间")
    private LocalDateTime startTime;

    @Schema(description = "服务结束时间")
    private LocalDateTime endTime;

    // ===== 签到 =====

    @Schema(description = "是否启用签到")
    private Boolean checkinEnabled;

    @Schema(description = "签到方式 qrcode/code/location/manual")
    private String checkinMode;

    @Schema(description = "是否已签到")
    private Boolean checkedIn;

    @Schema(description = "签到时间")
    private LocalDateTime checkinTime;

    // ===== 表单 schema =====

    @Schema(description = "服务表单 schema（form-create rule 数组）")
    private List<Object> serviceFormRules;

    @Schema(description = "结果表单 schema")
    private List<Object> resultFormRules;

    @Schema(description = "评价表单 schema")
    private List<Object> reviewFormRules;

    @Schema(description = "已填的服务表单内容快照 JSON")
    private String serviceData;

    // ===== 履约已有内容 =====

    @Schema(description = "服务记录与结果")
    private FulfillVO fulfill;
}
