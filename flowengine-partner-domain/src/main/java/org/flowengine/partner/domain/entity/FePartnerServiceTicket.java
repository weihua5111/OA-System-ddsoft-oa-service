package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务工单（契约 05 卷 §5.4 专项族 service，表 fe_partner_service_ticket）。
 * 20261116-chenweihua：SLA 计时 → 受理/反馈/解决/关闭/重开 → 满意度回访 → 知识库引用。
 *
 * <p>纯 POJO；对外字段以附录 A.100.11 为准
 * （id/ticketNo/partnerId/category/priority/title/desc/status/createdAt/assignee/respondedAt/
 * resolvedAt/closedAt/resolution/reopenNote/kbIds/satisfaction）。
 *
 * <p><b>时间戳精确到分钟</b>（yyyy-MM-dd HH:mm，demo/service.ts 头注释逐字）：
 * SLA 以小时计，日期粒度无法判定超时。createdAt/respondedAt/resolvedAt/closedAt
 * 用 String 承接（未发生为 null），PO timestamp 列，Converter 显式转换。
 *
 * <p><b>kbIds/satisfaction 落 text 列</b>（契约 00 卷 §4：JSON 一律 text），
 * 必须挂 {@link JsonTextSerializer} 输出数组/对象；satisfaction 未评价为 null。
 *
 * <p><b>派生字段不落库</b>：responseDue/resolveDue/isResponseOverdue/isResolveOverdue/
 * wasResolveOverdue/responseRemainHours/resolveRemainHours/sla 由服务层按 demo 同套
 * SLA 时限计算后填充（契约 §5.4：SLA 由后端算，前端只展示 sla）。
 * sla 的 due 窗口契约/demo 未定义，后端裁决「剩余 ≤ 对应时限窗口 25%」（§5.13）。
 *
 * <p>无归属列：服务工单流转天然跨部门，不做 owner 收敛（§5.13）。
 */
@Data
@Accessors(chain = true)
public class FePartnerServiceTicket implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 工单号 TK-{年}-{雪花 id}（demo 全局 seq 仅演示态） */
    private String ticketNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** service_ticket_category 枚举：quality/delivery/tech/finance/policy/complaint */
    private String category;

    /** service_ticket_priority 枚举：urgent/high/medium/low（驱动 SLA 时限） */
    private String priority;

    /** 工单标题 */
    private String title;

    /** 问题描述（demo 字段 desc，SQL 保留字 ⇒ 列名 ticket_desc） */
    private String desc;

    /** service_ticket_status 枚举：open/processing/pending/resolved/closed（create 强制 open） */
    private String status;

    /** 工单创建时刻 yyyy-MM-dd HH:mm（SLA 计时起点） */
    private String createdAt;

    /** 处理人（受理时必填） */
    private String assignee;

    /** 受理时刻 yyyy-MM-dd HH:mm（受理即停止响应计时） */
    private String respondedAt;

    /** 解决时刻 yyyy-MM-dd HH:mm（重开清空） */
    private String resolvedAt;

    /** 关闭时刻 yyyy-MM-dd HH:mm（重开清空） */
    private String closedAt;

    /** 解决方案（解决时必填；重开保留供追溯） */
    private String resolution;

    /** 重开原因（重开时必填） */
    private String reopenNote;

    /** 引用知识条目 id 数组 JSON（link-knowledge 去重追加） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String kbIds;

    /** 满意度回访 JSON {score,comment,at}；未评价为 null */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String satisfaction;

    // ==================== 派生字段（服务层填充，不落库） ====================

    /** 响应截止时刻 yyyy-MM-dd HH:mm = createdAt + 响应时限 */
    private String responseDue;

    /** 解决截止时刻 yyyy-MM-dd HH:mm = createdAt + 解决时限 */
    private String resolveDue;

    /** 响应超时：尚未受理且已过响应截止（历史已受理的不追溯） */
    private Boolean isResponseOverdue;

    /** 解决超时：未解决/未关闭且已过解决截止（待伙伴反馈不豁免） */
    private Boolean isResolveOverdue;

    /** 历史解决超时：已解决但解决时刻晚于截止（留痕用于 SLA 达成率统计） */
    private Boolean wasResolveOverdue;

    /** 距响应截止剩余小时（负数=已超时；已受理返回受理时点剩余，历史超时同样留痕） */
    private Long responseRemainHours;

    /** 距解决截止剩余小时（负数=已超时；已解决返回解决时点剩余） */
    private Long resolveRemainHours;

    /** SLA 状态 normal/due/overdue（due=剩余 ≤ 对应时限窗口 25%，§5.13 裁决） */
    private String sla;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}