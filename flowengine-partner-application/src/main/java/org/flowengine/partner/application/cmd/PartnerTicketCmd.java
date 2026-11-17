package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 工单快照新增/修改入参（契约 05 卷 §5.1 桥接 ticket / 附录 A.29，owner 档）。
 * 20261116-chenweihua：partner 是伙伴名称文本；priority 缺省 medium，status 缺省 open，
 * assignee 缺省空串。
 */
@Data
public class PartnerTicketCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴名称（必填） */
    private String partner;

    /** 工单类型（必填，自由文本） */
    private String type;

    /** 工单标题（必填） */
    private String title;

    /** 优先级：high/medium/low，缺省 medium */
    private String priority;

    /** 状态：open/assigned/resolved，缺省 open */
    private String status;

    /** 处理人姓名文本（缺省空串） */
    private String assignee;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}