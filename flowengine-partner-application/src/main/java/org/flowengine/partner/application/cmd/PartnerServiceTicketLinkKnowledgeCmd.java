package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 关联知识条目入参（契约 05 卷 §5.4 POST /partner/service/ticket/{id}/link-knowledge）。
 * 20261116-chenweihua：守卫序 工单与知识条目均存在 → 不重复引用；路径 id 由 Controller 回填。
 */
@Data
public class PartnerServiceTicketLinkKnowledgeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工单 id（路径回填） */
    private Long id;
    /** 知识条目 id（必填，须存在于知识库） */
    private Long kbId;
}