package org.flowengine.studio.application;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioViewSession;
import org.flowengine.studio.domain.repository.StudioViewSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Studio 视口会话应用服务（文档 35 §3.2.4 / §3.3.3）
 * <p>
 * 视口按 用户×项目×页面 记录一次，前端防抖后落盘；
 * 读取时无记录返回默认视口（原点、100%），由前端决定是否吸附。
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@RequiredArgsConstructor
@Service
public class StudioViewSessionApplicationService {

    private static final BigDecimal DEFAULT_ZOOM = BigDecimal.ONE;
    /** 缩放比设计值域下限（0.01 = 1%） */
    private static final BigDecimal MIN_ZOOM = new BigDecimal("0.01");
    /** 缩放比设计值域上限（100 = 10000%） */
    private static final BigDecimal MAX_ZOOM = new BigDecimal("100");
    /** 视口坐标安全上界：对齐 DB NUMERIC(12,2) 整数位（约 10 亿），超限直接拒绝避免 DB 溢出 500 */
    private static final BigDecimal MAX_COORD = new BigDecimal("1000000000");

    private final StudioViewSessionRepository studioViewSessionRepository;
    private final StudioPageApplicationService studioPageApplicationService;

    /**
     * 读取当前用户在某项目某页的视口。
     * 无历史记录时返回默认值（x=0, y=0, zoom=1）。
     */
    public StudioViewSession select(Long projectId, Long pageId) {
        if (projectId == null || pageId == null) {
            throw new ServiceException("项目ID与页面ID不能为空");
        }
        Long userId = currentUserId();
        StudioViewSession exist = studioViewSessionRepository.selectByUserProjectPage(userId, projectId, pageId);
        if (exist != null) {
            return exist;
        }
        return new StudioViewSession()
                .setUserId(userId)
                .setProjectId(projectId)
                .setPageId(pageId)
                .setViewX(BigDecimal.ZERO)
                .setViewY(BigDecimal.ZERO)
                .setViewZoom(DEFAULT_ZOOM);
    }

    /**
     * 保存视口（幂等 upsert：有记录则覆盖，无记录则新增）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void save(Long projectId, Long pageId, BigDecimal x, BigDecimal y, BigDecimal zoom) {
        if (projectId == null || pageId == null) {
            throw new ServiceException("项目ID与页面ID不能为空");
        }
        if (zoom == null || zoom.signum() <= 0) {
            throw new ServiceException("缩放比必须大于 0");
        }
        // 校验设计值域，避免越界值触发 DB NUMERIC 溢出（HTTP 500）或被四舍五入
        if (zoom.compareTo(MIN_ZOOM) < 0 || zoom.compareTo(MAX_ZOOM) > 0) {
            throw new ServiceException("缩放比必须在 " + MIN_ZOOM + " ~ " + MAX_ZOOM + " 之间");
        }
        BigDecimal safeX = x == null ? BigDecimal.ZERO : x;
        BigDecimal safeY = y == null ? BigDecimal.ZERO : y;
        if (safeX.abs().compareTo(MAX_COORD) > 0 || safeY.abs().compareTo(MAX_COORD) > 0) {
            throw new ServiceException("视口坐标超出允许范围");
        }
        StudioViewSession session = new StudioViewSession()
                .setUserId(currentUserId())
                .setProjectId(projectId)
                .setPageId(pageId)
                .setViewX(safeX)
                .setViewY(safeY)
                .setViewZoom(zoom);
        studioViewSessionRepository.upsert(session);
    }

    /** 显式身份读取视口（校验页面归属与访问权限）。 */
    public StudioViewSession getOwned(String tenantId, Long userId, boolean admin, Long projectId, Long pageId) {
        requireOwnedPage(tenantId, userId, admin, projectId, pageId);
        StudioViewSession exist = studioViewSessionRepository.selectByUserProjectPage(userId, projectId, pageId);
        if (exist != null) {
            return exist;
        }
        return new StudioViewSession()
                .setUserId(userId)
                .setProjectId(projectId)
                .setPageId(pageId)
                .setViewX(BigDecimal.ZERO)
                .setViewY(BigDecimal.ZERO)
                .setViewZoom(DEFAULT_ZOOM);
    }

    /** 显式身份保存视口（幂等 upsert，校验缩放与坐标范围）。 */
    @Transactional(rollbackFor = Exception.class)
    public StudioViewSession saveOwned(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                       BigDecimal x, BigDecimal y, BigDecimal zoom) {
        requireOwnedPage(tenantId, userId, admin, projectId, pageId);
        if (zoom == null || zoom.signum() <= 0) {
            throw new ServiceException("缩放比必须大于 0");
        }
        if (zoom.compareTo(MIN_ZOOM) < 0 || zoom.compareTo(MAX_ZOOM) > 0) {
            throw new ServiceException("缩放比必须在 " + MIN_ZOOM + " ~ " + MAX_ZOOM + " 之间");
        }
        BigDecimal safeX = x == null ? BigDecimal.ZERO : x;
        BigDecimal safeY = y == null ? BigDecimal.ZERO : y;
        if (safeX.abs().compareTo(MAX_COORD) > 0 || safeY.abs().compareTo(MAX_COORD) > 0) {
            throw new ServiceException("视口坐标超出允许范围");
        }
        StudioViewSession session = new StudioViewSession()
                .setUserId(userId)
                .setProjectId(projectId)
                .setPageId(pageId)
                .setViewX(safeX)
                .setViewY(safeY)
                .setViewZoom(zoom);
        studioViewSessionRepository.upsert(session);
        return session;
    }

    private void requireOwnedPage(String tenantId, Long userId, boolean admin, Long projectId, Long pageId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioViewSessionApplicationService");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        if (projectId == null || pageId == null) {
            throw new ServiceException("项目ID与页面ID不能为空");
        }
        StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
        if (!projectId.equals(page.getProjectId())) {
            throw new ServiceException("页面不属于指定项目");
        }
    }

    private Long currentUserId() {
        // LoginHelper.getUserId 自带登录标识兜底解析，避免把空用户 ID 写入业务表
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("未登录用户无法读写视口会话");
        }
        return userId;
    }
}