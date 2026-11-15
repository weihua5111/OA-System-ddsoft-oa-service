package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.flowengine.indicator.domain.model.IndSupervision;
import org.flowengine.indicator.domain.model.IndTicket;

import java.util.List;

/**
 * 20261115-chenweihua
 * 工单与督办仓储端口。
 */
public interface IndTicketRepository {

    /** 工单：按 type/status 过滤 + 分页（含流转步骤） */
    IndPage<IndTicket> findTickets(IndQuery query);

    /** 全部工单（供待办计数，不分页） */
    List<IndTicket> findAllTickets();

    /** 督办任务全量 */
    List<IndSupervision> findSupervisions();

    /** 按 id 查工单（含流转步骤）；不存在返回 null */
    IndTicket findTicketById(String id);

    /** 未删除工单数（后端发号用） */
    int countTickets();

    /** 新建工单（含流转步骤） */
    void insertTicket(IndTicket ticket);

    /** 更新工单主表＋全量覆盖流转步骤 */
    void updateTicket(IndTicket ticket);

    /** 按 id 查督办任务；不存在返回 null */
    IndSupervision findSupervisionById(String id);

    /** 更新督办任务 */
    void updateSupervision(IndSupervision supervision);
}
