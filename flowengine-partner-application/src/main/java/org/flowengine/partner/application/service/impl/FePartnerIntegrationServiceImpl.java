package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.service.FePartnerIntegrationService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerIntegrationCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIntegration;
import org.flowengine.partner.domain.query.FePartnerIntegrationQuery;
import org.flowengine.partner.domain.repository.FePartnerIntegrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 外部集成应用服务实现（契约 05 卷 §5.9 专项族 integration / 附录 A.100.19，真源 demo/integration.ts）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律）。仅 list+sync（无 retryLog/toggleIntegration）。
 * status 输出经 PartnerIntegrationCalc.judgeStatus 派生（list 逐行重算；种子 nominal 列仅留痕）。
 * sync 守卫：不存在「集成接口不存在」（demo 静默 return，后端加守卫）、已暂停「{name} 已暂停，请先开启后再同步」；
 * 否则 syncCount += SYNC_BATCH(32)、lastSyncAt 当前时间（yyyy-MM-dd HH:mm），返回「{name} 同步完成：32 条成功」。
 * 无 version，update 不做乐观锁（update==0 仅防并发删除）。</p>
 */
@Slf4j
@Service("partnerIntegrationService")
@RequiredArgsConstructor
public class FePartnerIntegrationServiceImpl implements FePartnerIntegrationService {

    private final FePartnerIntegrationRepository integrationRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Override
    public PageResult<FePartnerIntegration> pageIntegration(int pageNum, int pageSize, FePartnerIntegrationQuery query) {
        PageResult<FePartnerIntegration> result = integrationRepository.selectPage(normalizePageNum(pageNum),
                normalizePageSize(pageSize), query == null ? new FePartnerIntegrationQuery() : query);
        for (FePartnerIntegration it : result.getRows()) {
            it.setStatus(PartnerIntegrationCalc.judgeStatus(it.getEnabled(), it.getSyncCount(), it.getFailCount()));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String sync(Long id) {
        FePartnerIntegration it = id == null ? null : integrationRepository.selectById(id);
        if (it == null) {
            throw new ServiceException("集成接口不存在");
        }
        if (!Boolean.TRUE.equals(it.getEnabled())) {
            throw new ServiceException(it.getName() + " 已暂停，请先开启后再同步");
        }
        long current = it.getSyncCount() == null ? 0L : it.getSyncCount();
        it.setSyncCount(current + PartnerIntegrationCalc.SYNC_BATCH);
        it.setLastSyncAt(LocalDateTime.now().format(DATETIME));
        stampUpdate(it);
        if (integrationRepository.update(it) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return it.getName() + " 同步完成：" + PartnerIntegrationCalc.SYNC_BATCH + " 条成功";
    }

    // ==================== 内部工具 ====================

    private void stampUpdate(FePartnerIntegration x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}
