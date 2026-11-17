package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerReviewCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerReviewPlanCmd;
import org.flowengine.partner.application.service.FePartnerReviewPlanService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerChangeLogs;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.enums.PartnerQualificationStatusEnum;
import org.flowengine.partner.domain.enums.PartnerReviewStatusEnum;
import org.flowengine.partner.domain.query.FePartnerReviewPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerQualificationRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 伙伴复审计划应用服务（契约 01 卷资源 reviewPlan，owner 档子资源）。
 * 20261116-chenweihua：只注入 Repository 端口（复审端口 + 主档端口 + 资质端口 + 流水端口）。
 *
 * <p><b>通用 PUT 仅枚举校验、无状态机守卫</b>（02 卷通用约定）：pending→in_progress 无专用端点，
 * 只能走通用 PUT。完成走 complete 动作：仅 in_progress 可完成、notes 必填、score 0~100，
 * done + lastReviewDate=当日 + nextReviewDate=当日+30（demo completeReview 逐字）。
 *
 * <p><b>资质失效联动（核心价值）</b>：expiredQualificationIds / revokedQualificationIds
 * 为契约先行补充的可选入参，逐个校验归属同一伙伴 + scope 后置状态并各写一条资质流水；缺省不联动。
 */
@Slf4j
@Service("partnerReviewPlanService")
@RequiredArgsConstructor
public class FePartnerReviewPlanServiceImpl implements FePartnerReviewPlanService {

    private final FePartnerReviewPlanRepository reviewPlanRepository;
    private final FePartnerRepository partnerRepository;
    private final FePartnerQualificationRepository qualificationRepository;
    private final FePartnerChangeLogRepository changeLogRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "复审计划不存在或已删除";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 复审类型（demo reviewTypeLabel 键集，契约 §1.5 未单列枚举，取值在此收敛） */
    private static final Set<String> REVIEW_TYPES = Set.of("annual", "quarterly", "qualification", "risk", "kyb");

    /** 复审结论（demo ReviewResult 取值） */
    private static final Set<String> REVIEW_RESULTS = Set.of("pass", "conditional", "fail");

    @Override
    public PageResult<FePartnerReviewPlan> page(int pageNum, int pageSize, FePartnerReviewPlanQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerReviewPlanQuery effective = query == null ? new FePartnerReviewPlanQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return reviewPlanRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerReviewPlan detail(Long id) {
        FePartnerReviewPlan exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerReviewPlanCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("复审计划信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getReviewType())) {
            throw new ServiceException("复审类型不能为空");
        }
        validateReviewType(cmd.getReviewType());
        String status = StringUtils.isBlank(cmd.getStatus())
                ? PartnerReviewStatusEnum.PENDING.getCode() : cmd.getStatus();
        validateStatus(status);
        validateResult(cmd.getResult());
        validateScore(cmd.getScore());
        validateDate(cmd.getLastReviewDate(), "上次复审日期");
        validateDate(cmd.getNextReviewDate(), "下次复审日期");
        assertParentScope(cmd.getPartnerId());

        FePartnerReviewPlan entity = new FePartnerReviewPlan();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setReviewType(cmd.getReviewType());
        entity.setLastReviewDate(cmd.getLastReviewDate());
        entity.setNextReviewDate(cmd.getNextReviewDate());
        entity.setReviewer(cmd.getReviewer());
        entity.setStatus(status);
        entity.setResult(cmd.getResult());
        entity.setScore(cmd.getScore());
        entity.setNotes(cmd.getNotes());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return reviewPlanRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerReviewPlanCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("复审计划 id 不能为空");
        }
        FePartnerReviewPlan exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        assertParentScope(exist.getPartnerId());
        // 仅枚举校验、无状态机守卫（pending→in_progress 只能走这里）
        validateReviewType(cmd.getReviewType());
        validateStatus(cmd.getStatus());
        validateResult(cmd.getResult());
        validateScore(cmd.getScore());
        validateDate(cmd.getLastReviewDate(), "上次复审日期");
        validateDate(cmd.getNextReviewDate(), "下次复审日期");

        // 只改资料：partnerId 不可迁移
        if (StringUtils.isNotBlank(cmd.getReviewType())) {
            exist.setReviewType(cmd.getReviewType());
        }
        if (cmd.getLastReviewDate() != null) {
            exist.setLastReviewDate(cmd.getLastReviewDate());
        }
        if (cmd.getNextReviewDate() != null) {
            exist.setNextReviewDate(cmd.getNextReviewDate());
        }
        if (cmd.getReviewer() != null) {
            exist.setReviewer(cmd.getReviewer());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            exist.setStatus(cmd.getStatus());
        }
        if (cmd.getResult() != null) {
            exist.setResult(cmd.getResult());
        }
        if (cmd.getScore() != null) {
            exist.setScore(cmd.getScore());
        }
        if (cmd.getNotes() != null) {
            exist.setNotes(cmd.getNotes());
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (reviewPlanRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的复审计划");
        }
        for (Long id : ids) {
            FePartnerReviewPlan exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        reviewPlanRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(PartnerReviewCompleteCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("复审计划 id 不能为空");
        }
        FePartnerReviewPlan exist = requireExists(cmd.getId());
        assertParentScope(exist.getPartnerId());
        if (!PartnerReviewStatusEnum.IN_PROGRESS.getCode().equals(exist.getStatus())) {
            throw new ServiceException("只有复审中的计划可以完成");
        }
        if (StringUtils.isBlank(cmd.getNotes())) {
            throw new ServiceException("请填写复审结论");
        }
        if (cmd.getScore() == null || cmd.getScore().compareTo(BigDecimal.ZERO) < 0
                || cmd.getScore().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ServiceException("得分必须在 0 ~ 100 之间");
        }
        validateResult(cmd.getResult());

        LocalDate today = LocalDate.now();
        exist.setStatus(PartnerReviewStatusEnum.DONE.getCode());
        exist.setResult(cmd.getResult());
        exist.setScore(cmd.getScore());
        exist.setNotes(cmd.getNotes().trim());
        exist.setLastReviewDate(today.format(DATE));
        exist.setNextReviewDate(today.plusDays(30).format(DATE));
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (reviewPlanRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }

        // 资质失效联动（契约先行补充入参；缺省不联动，兼容 demo 现行载荷）
        linkQualifications(exist.getPartnerId(), cmd.getExpiredQualificationIds(),
                PartnerQualificationStatusEnum.EXPIRED.getCode());
        linkQualifications(exist.getPartnerId(), cmd.getRevokedQualificationIds(),
                PartnerQualificationStatusEnum.REVOKED.getCode());
    }

    // ==================== 内部工具 ====================

    private FePartnerReviewPlan requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("复审计划 id 不能为空");
        }
        FePartnerReviewPlan exist = reviewPlanRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    /** 资质联动：逐个校验存在 + 归属同一伙伴 + scope，置状态并各写一条资质流水 */
    private void linkQualifications(Long partnerId, List<Long> qualificationIds, String targetStatus) {
        if (qualificationIds == null || qualificationIds.isEmpty()) {
            return;
        }
        for (Long qualificationId : new LinkedHashSet<>(qualificationIds)) {
            if (qualificationId == null) {
                continue;
            }
            FePartnerQualification qual = qualificationRepository.selectById(qualificationId);
            if (qual == null) {
                throw new ServiceException("资质不存在或已删除");
            }
            if (!partnerId.equals(qual.getPartnerId())) {
                throw new ServiceException("资质不属于该伙伴，无法联动");
            }
            assertParentScope(qual.getPartnerId());
            String oldStatus = qual.getStatus();
            qual.setStatus(targetStatus);
            qual.setUpdateBy(PartnerAudit.username());
            qual.setUpdateTime(LocalDateTime.now());
            if (qualificationRepository.update(qual) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            changeLogRepository.insert(PartnerChangeLogs.of(partnerId, "资质", "资质状态",
                    oldStatus, targetStatus, null));
        }
    }

    private void validateReviewType(String reviewType) {
        if (StringUtils.isNotBlank(reviewType) && !REVIEW_TYPES.contains(reviewType)) {
            throw new ServiceException("复审类型取值非法：" + reviewType);
        }
    }

    private void validateStatus(String status) {
        if (StringUtils.isNotBlank(status) && !PartnerReviewStatusEnum.isValid(status)) {
            throw new ServiceException("复审状态取值非法：" + status);
        }
    }

    private void validateResult(String result) {
        if (StringUtils.isNotBlank(result) && !REVIEW_RESULTS.contains(result)) {
            throw new ServiceException("复审结论取值非法：" + result);
        }
    }

    private void validateScore(BigDecimal score) {
        if (score != null && (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new ServiceException("得分必须在 0 ~ 100 之间");
        }
    }

    private void validateDate(String value, String label) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        try {
            LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }
}