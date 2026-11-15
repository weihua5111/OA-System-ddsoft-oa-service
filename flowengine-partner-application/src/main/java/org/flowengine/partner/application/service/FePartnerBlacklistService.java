package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerBlacklistCmd;
import org.flowengine.partner.application.cmd.PartnerBlacklistReleaseCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerBlacklist;
import org.flowengine.partner.domain.query.FePartnerBlacklistQuery;

import java.util.List;

/**
 * 伙伴黑名单/灰名单应用服务接口（契约 00 卷命名）。
 * 20261115-chenweihua：owner 档子资源，归属借父伙伴推导。
 */
public interface FePartnerBlacklistService {

    /** 分页列表（按父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerBlacklist> page(int pageNum, int pageSize, FePartnerBlacklistQuery query);

    /** 详情，不存在抛「黑名单记录不存在或已删除」，父伙伴越权抛 403 */
    FePartnerBlacklist detail(Long id);

    /** 列入（契约 §1.3 动作型 POST），返回主键；副作用主档 blacklisted + 流水（原因码 blacklist） */
    Long create(PartnerBlacklistCmd cmd);

    /** 修改资料（乐观锁：version 必带；partnerId / status 不可变更） */
    void update(PartnerBlacklistCmd cmd);

    /** 批量逻辑删除（逐条校验父伙伴范围） */
    void remove(List<Long> ids);

    /** 解禁（契约 §1.3）：记录 released + 主档 blacklisted→frozen + 流水 */
    void release(PartnerBlacklistReleaseCmd cmd);
}