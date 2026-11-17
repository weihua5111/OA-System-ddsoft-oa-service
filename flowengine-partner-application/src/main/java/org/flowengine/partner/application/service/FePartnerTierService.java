package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerTierCmd;
import org.flowengine.partner.application.cmd.PartnerTierUpdateCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.query.FePartnerTierQuery;

import java.util.List;

/**
 * 伙伴 Kraljic 分层应用服务接口（契约 01 卷资源 partnerTier，owner 档子资源）。
 * 20261116-chenweihua：通用 CRUD + 分层调整动作（reason 必填、quadrant 触发政策字段重算）。
 */
public interface FePartnerTierService {

    /** 分页列表（scope 经父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerTier> page(int pageNum, int pageSize, FePartnerTierQuery query);

    /** 详情，不存在抛「分层记录不存在或已删除」，越权抛 403 */
    FePartnerTier detail(Long id);

    /** 新增，返回主键 */
    Long create(PartnerTierCmd cmd);

    /** 通用修改（乐观锁；quadrant 非空也重算政策字段，但不要求 reason） */
    void update(PartnerTierCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);

    /**
     * 分层调整动作（POST /partner/partnerTier/update）：reason 必填落 remark，
     * patch.quadrant 非空按 policyOf 重算 7 政策字段，updatedAt 置当日。
     *
     * @return 成功文案「{tierName}」分层已更新
     */
    String adjust(PartnerTierUpdateCmd cmd);
}