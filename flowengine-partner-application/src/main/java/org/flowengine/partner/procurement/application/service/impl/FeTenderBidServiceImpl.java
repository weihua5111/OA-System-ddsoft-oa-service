package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderBidSubmitCmd;
import org.flowengine.partner.procurement.application.cmd.TenderBidWithdrawCmd;
import org.flowengine.partner.procurement.application.service.FeTenderBidService;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.query.FeTenderBidQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 投标应用服务实现（契约 06 卷 §6.5.1/§6.5.2）。20261117-chenweihua：只注入 Repository 端口 + 审计支撑。
 * 逾期递交：rejectOverdueBid（独立事务落 rejected + 原因）+ blocked 审计，再抛 code500（P4 先落痕再报错）。
 * version 由 @Version updateById 自增，服务层同步返回值 oldVersion+1；撤回同样经乐观锁更新。
 * update 返回 0（陈旧版本冲突）⇒ 落 blocked 审计 + 报「数据已被其他会话修改，请刷新后重试」，不递增版本、不落 success。
 */
@Slf4j
@Service("tenderBidService")
@RequiredArgsConstructor
public class FeTenderBidServiceImpl implements FeTenderBidService {

    private final FeTenderBidRepository bidRepository;
    private final FeTenderLotRepository lotRepository;
    private final ProcurementAuditSupport auditSupport;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Override
    public PageResult<FeTenderBid> pageBid(int pageNum, int pageSize, FeTenderBidQuery query) {
        return bidRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderBidQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderBid submit(TenderBidSubmitCmd cmd) {
        Long bidId = cmd == null ? null : cmd.getBidId();
        FeTenderBid bid = bidId == null ? null : bidRepository.selectById(bidId);
        if (bid == null) {
            throw auditSupport.blocked("supplier", "递交投标", bidId, "投标记录不存在");
        }
        FeTenderLot lot = lotRepository.selectById(bid.getLotId());
        if (lot == null) {
            throw auditSupport.blocked("supplier", "递交投标", bidId, "标段数据不完整");
        }
        if (ProcurementTime.isPast(lot.getBidDeadline())) {
            // 先落 rejected 状态 + 拒收原因（独立事务存活）+ blocked 审计，再报 code500
            auditSupport.rejectOverdueBid(bid, lot.getBidDeadline());
            auditSupport.record("supplier", "递交投标", String.valueOf(bidId), "blocked");
            throw new ServiceException("已过投标截止时间，递交被拒收");
        }
        if ("withdrawn".equals(bid.getStatus()) || "rejected".equals(bid.getStatus())) {
            throw auditSupport.blocked("supplier", "递交投标", bidId, "当前投标状态不允许递交");
        }
        int oldVersion = bid.getVersion() == null ? 0 : bid.getVersion();
        String now = ProcurementTime.nowTs();
        bid.setTechFile(cmd.getTechFile());
        bid.setBizFile(cmd.getBizFile());
        bid.setQuoteAmount(ProcurementCalc.round2(cmd.getQuoteAmount()));
        bid.setEncryptedAt(now);
        bid.setSubmittedAt(now);
        bid.setStatus("submitted");
        bid.setUpdateBy(PartnerAudit.username());
        bid.setUpdateTime(LocalDateTime.now());
        if (bidRepository.update(bid) == 0) {
            throw auditSupport.blocked("supplier", "递交投标", bidId, CONFLICT_MSG);
        }
        bid.setVersion(oldVersion + 1);
        auditSupport.record("supplier", "递交投标", String.valueOf(bidId), "success");
        return bid;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderBid withdraw(TenderBidWithdrawCmd cmd) {
        Long bidId = cmd == null ? null : cmd.getBidId();
        FeTenderBid bid = bidId == null ? null : bidRepository.selectById(bidId);
        if (bid == null) {
            throw auditSupport.blocked("supplier", "撤回投标", bidId, "投标记录不存在");
        }
        FeTenderLot lot = lotRepository.selectById(bid.getLotId());
        if (lot == null) {
            throw auditSupport.blocked("supplier", "撤回投标", bidId, "标段数据不完整");
        }
        if (ProcurementTime.isPast(lot.getBidDeadline())) {
            throw auditSupport.blocked("supplier", "撤回投标", bidId, "已过投标截止时间，不能撤回");
        }
        int oldVersion = bid.getVersion() == null ? 0 : bid.getVersion();
        bid.setStatus("withdrawn");
        bid.setUpdateBy(PartnerAudit.username());
        bid.setUpdateTime(LocalDateTime.now());
        if (bidRepository.update(bid) == 0) {
            throw auditSupport.blocked("supplier", "撤回投标", bidId, CONFLICT_MSG);
        }
        bid.setVersion(oldVersion + 1);
        auditSupport.record("supplier", "撤回投标", String.valueOf(bidId), "success");
        return bid;
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}