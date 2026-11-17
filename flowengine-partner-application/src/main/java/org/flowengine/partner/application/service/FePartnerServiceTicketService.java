package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerServiceTicketCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketLinkKnowledgeCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketRateCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketReopenCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketResolveCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketRespondCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;

/**
 * 服务工单应用服务（契约 05 卷 §5.4 专项族 service，穷尽 10 端点）。
 * 20261116-chenweihua：create 回新 id；动作回成功文案（demo pushToast 逐字）；
 * 业务失败一律 ServiceException（HTTP 200 + code=500 + 中文 msg 原样弹用户）。
 * SLA 派生字段由 page 出参填充（ServiceCalc），前端只展示不自行判定。
 */
public interface FePartnerServiceTicketService {

    /** 工单分页（无筛选参数，无归属收敛；派生 SLA 字段随出参填充） */
    PageResult<FePartnerServiceTicket> page(int pageNum, int pageSize);

    /** 新建工单：issues 收集外壳拦截；缺省 open/createdAt=当前分钟/kbIds=[] */
    Long create(PartnerServiceTicketCmd cmd);

    /** 受理：open → processing，处理人必填，respondedAt=当前分钟 */
    String respond(PartnerServiceTicketRespondCmd cmd);

    /** 转待伙伴反馈：processing → pending（解决计时不暂停） */
    String feedback(Long id);

    /** 恢复处理：pending → processing */
    String resume(Long id);

    /** 标记解决：processing/pending → resolved，解决方案必填，resolvedAt=当前分钟 */
    String resolve(PartnerServiceTicketResolveCmd cmd);

    /** 关闭：resolved → closed，closedAt=当前分钟 */
    String close(Long id);

    /** 重开：closed → processing，原因必填；清空 resolvedAt/closedAt，保留 resolution */
    String reopen(PartnerServiceTicketReopenCmd cmd);

    /** 回访评价：resolved/closed 且未评价；1–5 整数，低分（≤3）原因必填 */
    String rate(PartnerServiceTicketRateCmd cmd);

    /** 关联知识条目：去重追加 kbIds，引用关系是知识库维护优先级的依据 */
    String linkKnowledge(PartnerServiceTicketLinkKnowledgeCmd cmd);
}