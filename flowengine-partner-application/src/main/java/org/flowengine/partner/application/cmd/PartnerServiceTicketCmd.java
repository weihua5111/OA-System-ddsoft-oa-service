package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 新建服务工单入参（契约 05 卷 §5.4 POST /partner/service/ticket）。
 *
 * <p>20261116-chenweihua：issues 收集序＝伙伴存在 → 分类枚举 → 优先级枚举 → 标题 → 描述，
 * 外壳「工单创建被拦截：{逐条原因.join('；')}」（demo checkTicket 三条逐字 +
 * 分类/优先级防御性枚举校验为后端补充，§5.13）。
 * 新建强制 status=open、createdAt=当前分钟、kbIds=[]、ticketNo=TK-{年}-{雪花 id}。</p>
 */
@Data
public class PartnerServiceTicketCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 伙伴主档 id（必填，须存在于主档） */
    private Long partnerId;
    /** 工单分类（必填，service_ticket_category 枚举） */
    private String category;
    /** 优先级（必填，service_ticket_priority 枚举，驱动 SLA 时限） */
    private String priority;
    /** 工单标题（必填） */
    private String title;
    /** 问题描述（必填，demo 字段 desc） */
    private String desc;
}