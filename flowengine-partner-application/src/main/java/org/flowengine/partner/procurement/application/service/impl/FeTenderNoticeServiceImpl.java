package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderNoticePublishCmd;
import org.flowengine.partner.procurement.application.service.FeTenderNoticeService;
import org.flowengine.partner.procurement.application.support.ProcurementAuditSupport;
import org.flowengine.partner.procurement.application.support.ProcurementCalc;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.query.FeTenderNoticeQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 招标公告应用服务实现（契约 06 卷 §6.5.1/§6.5.2/§6.5.3）。20261117-chenweihua：只注入 Repository 端口 + 审计支撑。
 * 发布：草稿 → published + publishAt=now；candidate 类 publicityUntil=now+3 日。校验失败先落 blocked 审计再抛错。
 */
@Slf4j
@Service("tenderNoticeService")
@RequiredArgsConstructor
public class FeTenderNoticeServiceImpl implements FeTenderNoticeService {

    private final FeTenderNoticeRepository noticeRepository;
    private final ProcurementAuditSupport auditSupport;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderNotice> pageNotice(int pageNum, int pageSize, FeTenderNoticeQuery query) {
        return noticeRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderNoticeQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createNotice(FeTenderNotice entity) {
        if (entity == null) {
            throw new ServiceException("公告数据不能为空");
        }
        entity.setCreateBy(PartnerAudit.username());
        entity.setCreateTime(LocalDateTime.now());
        noticeRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateNotice(FeTenderNotice entity) {
        if (entity == null || entity.getId() == null) {
            throw new ServiceException("公告数据不能为空");
        }
        entity.setUpdateBy(PartnerAudit.username());
        entity.setUpdateTime(LocalDateTime.now());
        noticeRepository.update(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteNotice(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        noticeRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FeTenderNotice publish(TenderNoticePublishCmd cmd) {
        Long noticeId = cmd == null ? null : cmd.getNoticeId();
        FeTenderNotice notice = noticeId == null ? null : noticeRepository.selectById(noticeId);
        if (notice == null) {
            throw auditSupport.blocked("buyer", "发布公告", noticeId, "公告不存在");
        }
        if (!"draft".equals(notice.getStatus())) {
            throw auditSupport.blocked("buyer", "发布公告", noticeId, "只有草稿状态的公告可以发布");
        }
        notice.setStatus("published");
        notice.setPublishAt(ProcurementTime.nowTs());
        if ("candidate".equals(notice.getType())) {
            notice.setPublicityUntil(ProcurementTime.plusDays(ProcurementCalc.PUBLICITY_MIN_DAYS));
        }
        notice.setUpdateBy(PartnerAudit.username());
        notice.setUpdateTime(LocalDateTime.now());
        noticeRepository.update(notice);
        auditSupport.record("buyer", "发布公告", String.valueOf(noticeId), "success");
        return notice;
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}