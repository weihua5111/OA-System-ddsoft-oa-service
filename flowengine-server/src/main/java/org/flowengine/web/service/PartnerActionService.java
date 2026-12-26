package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.partner.application.cmd.PartnerAdmissionReviewCmd;
import org.flowengine.partner.application.cmd.PartnerStatusCmd;
import org.flowengine.partner.application.service.FePartnerAdmissionService;
import org.flowengine.partner.application.service.FePartnerInfoService;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.domain.query.FePartnerAdmissionQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.system.service.impl.PartnerActionSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 伙伴域 Action 的领域服务统一入口：
 * 委派既有确定性应用服务（FePartnerInfoService / FePartnerAdmissionService），
 * 不复制业务规则、不改状态机、不直写业务表。
 *
 * <p>写操作在事务内委派领域服务并写 Outbox 标准事件；
 * 读操作返回 {@code {items:[...], count:N}} 结构，数据范围由领域服务的 scope 收敛。
 */
@Service
@RequiredArgsConstructor
public class PartnerActionService implements PartnerActionPort {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;

    private final FePartnerInfoService partnerInfoService;
    private final FePartnerAdmissionService partnerAdmissionService;
    private final PartnerActionSupport support;

    @Override
    public Map<String, Object> listPartners(String keyword, String status, String role, String grade,
                                            String scope, Long ownerId, Long deptId,
                                            String sort, String orderDirection,
                                            Integer pageNum, Integer pageSize) {
        support.requirePermission("partner:info:list");
        int num = normalizePageNum(pageNum);
        int size = normalizePageSize(pageSize);
        FePartnerQuery query = new FePartnerQuery()
                .setKeyword(blankToNull(keyword))
                .setStatus(blankToNull(status))
                .setRole(blankToNull(role))
                .setGrade(blankToNull(grade))
                .setScope(blankToNull(scope))
                .setOwnerId(ownerId)
                .setDeptId(deptId)
                .setSort(blankToNull(sort))
                .setOrderDirection(blankToNull(orderDirection));
        PageResult<FePartner> page = partnerInfoService.page(num, size, query);
        return pageResult(page.getRows(), page.getTotal(), num, size);
    }

    @Override
    public Map<String, Object> getPartnerDetail(Long id) {
        support.requirePermission("partner:info:query");
        if (id == null) {
            throw new ServiceException("[PARTNER_PARAM_REQUIRED] 缺少必填参数: id");
        }
        return toMap(partnerInfoService.detail(id));
    }

    @Override
    public Map<String, Object> getPartnerStats(String scope) {
        support.requirePermission("partner:info:list");
        return toMap(partnerInfoService.stats(blankToNull(scope)));
    }

    @Override
    public Map<String, Object> listAdmissions(Long partnerId, String keyword, String status,
                                              String roleType, String source, String scope,
                                              String sort, String orderDirection,
                                              Integer pageNum, Integer pageSize) {
        support.requirePermission("partner:admission:list");
        int num = normalizePageNum(pageNum);
        int size = normalizePageSize(pageSize);
        FePartnerAdmissionQuery query = new FePartnerAdmissionQuery()
                .setPartnerId(partnerId)
                .setKeyword(blankToNull(keyword))
                .setStatus(blankToNull(status))
                .setRoleType(blankToNull(roleType))
                .setSource(blankToNull(source))
                .setScope(blankToNull(scope))
                .setSort(blankToNull(sort))
                .setOrderDirection(blankToNull(orderDirection));
        PageResult<FePartnerAdmission> page = partnerAdmissionService.page(num, size, query);
        return pageResult(page.getRows(), page.getTotal(), num, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> reviewAdmission(Long id, Boolean approved, String opinion, String requestKey) {
        String tenantId = support.requirePermission("partner:admission:review");
        if (id == null) {
            throw new ServiceException("[PARTNER_PARAM_REQUIRED] 缺少必填参数: id");
        }
        String key = support.requireRequestKey(requestKey);
        PartnerAdmissionReviewCmd cmd = new PartnerAdmissionReviewCmd();
        cmd.setId(id);
        cmd.setApproved(approved);
        cmd.setOpinion(opinion);

        boolean replay = support.alreadyExecuted("partner.admission.review", tenantId, key);
        if (!replay) {
            partnerAdmissionService.review(cmd);
            support.appendEvent("PartnerAdmissionReviewed", "FePartnerAdmission", String.valueOf(id),
                    tenantId, key, Map.of(
                            "approved", Boolean.TRUE.equals(approved),
                            "opinion", opinion == null ? "" : opinion,
                            "decision", Boolean.TRUE.equals(approved) ? "approved" : "rejected"));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("approved", approved);
        out.put("decision", Boolean.TRUE.equals(approved) ? "approved" : "rejected");
        out.put("requestKey", key);
        out.put("idempotent", replay);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transitPartnerStatus(Long id, String status, String reason, String reasonCode,
                                                    String requestKey) {
        String tenantId = support.requirePermission("partner:info:status");
        if (id == null) {
            throw new ServiceException("[PARTNER_PARAM_REQUIRED] 缺少必填参数: id");
        }
        String key = support.requireRequestKey(requestKey);
        PartnerStatusCmd cmd = new PartnerStatusCmd();
        cmd.setId(id);
        cmd.setStatus(status);
        cmd.setReason(reason);
        cmd.setReasonCode(reasonCode);

        boolean replay = support.alreadyExecuted("partner.info.status.transit", tenantId, key);
        if (!replay) {
            partnerInfoService.transitionStatus(cmd);
            support.appendEvent("PartnerStatusTransited", "FePartner", String.valueOf(id),
                    tenantId, key, Map.of(
                            "status", status == null ? "" : status,
                            "reason", reason == null ? "" : reason,
                            "reasonCode", reasonCode == null ? "" : reasonCode));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("status", status);
        out.put("reason", reason);
        out.put("reasonCode", reasonCode);
        out.put("requestKey", key);
        out.put("idempotent", replay);
        return out;
    }

    // ==================== 内部工具 ====================

    private static int normalizePageNum(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    private static int normalizePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static Map<String, Object> pageResult(List<?> rows, long total, int pageNum, int pageSize) {
        List<?> safeRows = rows == null ? List.of() : rows;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", safeRows);
        out.put("count", total);
        out.put("pageNum", pageNum);
        out.put("pageSize", pageSize);
        return out;
    }

    /** 领域对象 → 普通 Map，供网关统一序列化；不改变字段名与取值。 */
    private static Map<String, Object> toMap(Object value) {
        if (value == null) {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("items", List.of());
            empty.put("count", 0);
            return empty;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        if (value instanceof FePartner partner) {
            out.put("partner", partner);
        } else if (value instanceof FePartnerAdmission admission) {
            out.put("admission", admission);
        } else {
            out.put("data", value);
        }
        return out;
    }
}
