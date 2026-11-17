package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerQbrItemCmd;
import org.flowengine.partner.application.cmd.PartnerQbrPublishCmd;
import org.flowengine.partner.application.cmd.PartnerQbrReviewCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerQbrReview;
import org.flowengine.partner.domain.query.FePartnerQbrReviewQuery;

import java.util.List;

/**
 * 伙伴 QBR 季度业务评审应用服务接口（契约 01 卷资源 qbrReview，owner 档子资源）。
 * 20261116-chenweihua：create 强制 draft/items=[]；item 按 item.id upsert；
 * publish 置 published 无守卫；未闭环口径 = open|doing。
 */
public interface FePartnerQbrReviewService {

    /** 分页列表（scope 经父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerQbrReview> page(int pageNum, int pageSize, FePartnerQbrReviewQuery query);

    /** 详情，不存在抛「QBR 评审不存在或已删除」，越权抛 403 */
    FePartnerQbrReview detail(Long id);

    /** 创建 QBR 评审（强制 status=draft / items=[]），返回主键 */
    Long create(PartnerQbrReviewCmd cmd);

    /** 通用修改（乐观锁；仅枚举校验，无状态机守卫） */
    void update(PartnerQbrReviewCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);

    /** 保存改进项（POST /partner/qbrReview/item）：按 item.id upsert */
    void saveItem(PartnerQbrItemCmd cmd);

    /** 发布 QBR（POST /partner/qbrReview/publish）：置 published，无状态守卫 */
    void publish(PartnerQbrPublishCmd cmd);
}