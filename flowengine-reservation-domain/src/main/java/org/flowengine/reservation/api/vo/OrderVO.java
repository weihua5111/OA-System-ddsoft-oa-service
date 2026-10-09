package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 预约单列表项出参。
 * 20261007-chenweihua：字段与前端 {@code Api.Reservation.Order} 逐项对应，
 * 两边任何一方不得单方面改名——前端取值失败是静默的（渲染成空单元格），
 * 不会报错，只会表现为「列表页有些列是空的」。
 *
 * <p>id 用 String 而不是 Long：雪花 ID 是 19 位，JS 的 Number 安全整数只有 16 位，
 * 返回数字会在 JSON 解析时被静默截断末位，表现为「点进去打开的是另一张单」。
 */
@Data
@Schema(description = "预约单列表项")
public class OrderVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "订单主键")
    private String id;

    /**
     * 受约人待办主键，接单/拒单入口（provider 页按钮调用 handle 接口）。
     * 20261009-audit 补齐：此前列表不回 taskId，前端 provider 页无法发起
     * POST /reservation/provider/{taskId}/handle，受约人承接动作走不通。
     * 仅受约人 Tab（pending_confirm 等）填充，台账等列表为 null。
     */
    @Schema(description = "受约人待办主键（受约人Tab填充）")
    private String taskId;

    @Schema(description = "单号")
    private String orderNo;

    @Schema(description = "业务形态")
    private String bizForm;

    @Schema(description = "服务主键，列表页按它拉运行时配置")
    private String serviceId;

    @Schema(description = "状态码")
    private String status;

    @Schema(description = "服务名快照")
    private String serviceName;

    @Schema(description = "申请人姓名")
    private String applicantName;

    @Schema(description = "申请人部门名")
    private String deptName;

    @Schema(description = "受约人姓名")
    private String providerUserName;

    @Schema(description = "服务开始时间")
    private LocalDateTime slotTime;

    @Schema(description = "服务结束时间")
    private LocalDateTime endTime;

    @Schema(description = "优先级")
    private String prio;

    @Schema(description = "SLA 首次响应截止")
    private LocalDateTime slaFirstResponseAt;

    @Schema(description = "SLA 解决截止")
    private LocalDateTime slaResolveAt;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
