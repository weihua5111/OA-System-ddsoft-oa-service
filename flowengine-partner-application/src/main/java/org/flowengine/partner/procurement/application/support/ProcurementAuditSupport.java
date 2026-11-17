package org.flowengine.partner.procurement.application.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 采购域审计留痕支撑（契约 06 卷 §6.10：成功与拦截都写，审计只增不改不删）。
 * 20261117-chenweihua：actor 从 token 派生（PartnerAudit），ip 取请求 IP（兜底 10.0.0.1），traceId 雪花生成。
 * 关键：record 用 REQUIRES_NEW 独立事务——动作校验失败抛 ServiceException 会回滚外层事务，
 * 但 blocked 审计必须落库（P2「审计表多一条 blocked」），故审计提交不受外层回滚影响。
 * rejectOverdueBid 同理独立事务：逾期递交「先落 rejected 状态再报 code500」（P4），状态与审计都须存活。
 */
@Component
@RequiredArgsConstructor
public class ProcurementAuditSupport {

    private final FeTenderAuditRepository auditRepository;
    private final FeTenderBidRepository bidRepository;

    /** 写一条审计（独立事务，外层回滚不影响） */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void record(String role, String action, String target, String result) {
        FeTenderAudit entry = new FeTenderAudit();
        entry.setAt(ProcurementTime.nowTs());
        entry.setActor(PartnerAudit.username());
        entry.setRole(role);
        entry.setAction(action);
        entry.setTarget(target);
        entry.setResult(result);
        entry.setIp(currentIp());
        entry.setTraceId("tr-" + SnowflakeIdUtils.nextIdStr());
        entry.setCreateBy(PartnerAudit.username());
        entry.setCreateTime(LocalDateTime.now());
        auditRepository.insert(entry);
    }

    /** 拦截留痕并返回业务异常：先落 blocked 审计（独立事务存活），再由调用方 throw（HTTP 200 + code 500 + msg） */
    public ServiceException blocked(String role, String action, Object target, String msg) {
        record(role, action, String.valueOf(target), "blocked");
        return new ServiceException(msg);
    }

    /** 逾期投标拒收落痕（独立事务）：投标 → rejected + 拒收原因，供「先落痕再报错」 */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void rejectOverdueBid(FeTenderBid bid, String bidDeadline) {
        bid.setStatus("rejected");
        bid.setRejectReason("已过投标截止时间（" + bidDeadline + "），系统拒收");
        bid.setUpdateBy(PartnerAudit.username());
        bid.setUpdateTime(LocalDateTime.now());
        bidRepository.update(bid);
    }

    private static String currentIp() {
        try {
            String ip = ServletUtils.getClientIP();
            return StringUtils.isNotBlank(ip) ? ip : "10.0.0.1";
        } catch (Exception e) {
            return "10.0.0.1";
        }
    }
}