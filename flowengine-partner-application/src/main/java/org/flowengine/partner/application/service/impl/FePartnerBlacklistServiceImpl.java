package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerBlacklistCmd;
import org.flowengine.partner.application.cmd.PartnerBlacklistReleaseCmd;
import org.flowengine.partner.application.service.FePartnerBlacklistService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerChangeLogs;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerBlacklist;
import org.flowengine.partner.domain.enums.PartnerBlacklistStatusEnum;
import org.flowengine.partner.domain.enums.PartnerBlacklistTypeEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.query.FePartnerBlacklistQuery;
import org.flowengine.partner.domain.repository.FePartnerBlacklistRepository;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 伙伴黑名单/灰名单应用服务（契约 01 卷资源 blacklist，owner 档子资源）。
 * 20261115-chenweihua：只注入 Repository 端口（黑名单端口 + 主档端口 + 流水端口）。
 *
 * <p><b>归属借父伙伴推导</b>：黑名单表无 owner_id/dept_id 列。
 * 列表经 {@link PartnerSubResourceScope} 收敛；单条加载父伙伴走 {@link PartnerScopeGuard#assertScope}。
 *
 * <p><b>列入副作用</b>（契约 §1.3）：主档状态置 blacklisted + 写状态流转流水（原因码 blacklist）。
 * 同一伙伴已有 active 记录时拒绝（部分唯一索引兜底，服务层先查重翻译中文文案）。
 *
 * <p><b>解禁副作用</b>：记录 released + 主档 blacklisted→<b>frozen</b>
 * （不直接回 qualified，需重新准入审核 —— 契约 §1.3 与验收要点 §1.7.6）。
 *
 * <p><b>status 是状态机</b>：通用 update 不碰 status；解禁走 POST /partner/blacklist/release。
 */
@Slf4j
@Service("partnerBlacklistService")
@RequiredArgsConstructor
public class FePartnerBlacklistServiceImpl implements FePartnerBlacklistService {

    private final FePartnerBlacklistRepository blacklistRepository;
    private final FePartnerRepository partnerRepository;
    private final FePartnerChangeLogRepository changeLogRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "黑名单记录不存在或已删除";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartnerBlacklist> page(int pageNum, int pageSize, FePartnerBlacklistQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerBlacklistQuery effective = query == null ? new FePartnerBlacklistQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return blacklistRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerBlacklist detail(Long id) {
        FePartnerBlacklist exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerBlacklistCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("黑名单信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写列入原因");
        }
        String type = StringUtils.isBlank(cmd.getType())
                ? PartnerBlacklistTypeEnum.BLACK.getCode() : cmd.getType();
        if (!PartnerBlacklistTypeEnum.isValid(type)) {
            throw new ServiceException("黑名单类型非法");
        }
        FePartner parent = loadParentInScope(cmd.getPartnerId());
        FePartnerBlacklist active = blacklistRepository.selectActiveByPartnerId(cmd.getPartnerId());
        if (active != null) {
            throw new ServiceException("伙伴「" + parent.getName() + "」已在黑名单中");
        }

        LocalDateTime now = LocalDateTime.now();
        String oldStatus = parent.getStatus();
        FePartnerBlacklist entity = new FePartnerBlacklist();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setPartnerName(StringUtils.isBlank(cmd.getPartnerName())
                ? parent.getName() : cmd.getPartnerName().trim());
        entity.setType(type);
        entity.setReason(cmd.getReason().trim());
        entity.setEffectiveDate(StringUtils.isBlank(cmd.getEffectiveDate())
                ? LocalDate.now().format(DATE) : cmd.getEffectiveDate());
        entity.setStatus(PartnerBlacklistStatusEnum.ACTIVE.getCode());
        entity.setScope(cmd.getScope());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        Long id = blacklistRepository.insert(entity);

        // 副作用：主档置 blacklisted + 状态流转流水（原因码 blacklist，契约 N10）
        parent.setStatus(PartnerStatusEnum.BLACKLISTED.getCode());
        parent.setUpdateBy(operator);
        parent.setUpdateTime(now);
        if (partnerRepository.update(parent) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        changeLogRepository.insert(PartnerChangeLogs.of(cmd.getPartnerId(), "风险", "黑名单",
                oldStatus, PartnerStatusEnum.BLACKLISTED.getCode(), "blacklist"));
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerBlacklistCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("黑名单记录 id 不能为空");
        }
        FePartnerBlacklist exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        assertParentScope(exist.getPartnerId());
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写列入原因");
        }
        if (StringUtils.isNotBlank(cmd.getType()) && !PartnerBlacklistTypeEnum.isValid(cmd.getType())) {
            throw new ServiceException("黑名单类型非法");
        }

        // 只改资料：不碰 status（状态机）/ partnerId（不可迁移）/ 解禁留痕列
        exist.setReason(cmd.getReason().trim());
        if (StringUtils.isNotBlank(cmd.getType())) {
            exist.setType(cmd.getType());
        }
        if (StringUtils.isNotBlank(cmd.getEffectiveDate())) {
            exist.setEffectiveDate(cmd.getEffectiveDate());
        }
        if (cmd.getScope() != null) {
            exist.setScope(cmd.getScope());
        }
        if (StringUtils.isNotBlank(cmd.getPartnerName())) {
            exist.setPartnerName(cmd.getPartnerName().trim());
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (blacklistRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的黑名单记录");
        }
        for (Long id : ids) {
            FePartnerBlacklist exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        blacklistRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(PartnerBlacklistReleaseCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("黑名单记录 id 不能为空");
        }
        FePartnerBlacklist exist = requireExists(cmd.getId());
        assertParentScope(exist.getPartnerId());
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写解禁原因");
        }
        if (!PartnerBlacklistStatusEnum.ACTIVE.getCode().equals(exist.getStatus())) {
            throw new ServiceException("该黑名单记录已解禁，无需重复操作");
        }

        LocalDateTime now = LocalDateTime.now();
        String operator = PartnerAudit.username();
        exist.setStatus(PartnerBlacklistStatusEnum.RELEASED.getCode());
        exist.setReleaseReason(cmd.getReason().trim());
        exist.setReleaseBy(PartnerAudit.nickName());
        exist.setReleaseTime(now);
        exist.setUpdateBy(operator);
        exist.setUpdateTime(now);
        if (blacklistRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }

        // 副作用：主档 blacklisted → frozen（不是 qualified，需重新准入审核）+ 流水
        FePartner parent = partnerRepository.selectById(exist.getPartnerId());
        if (parent != null && PartnerStatusEnum.BLACKLISTED.getCode().equals(parent.getStatus())) {
            String oldStatus = parent.getStatus();
            parent.setStatus(PartnerStatusEnum.FROZEN.getCode());
            parent.setUpdateBy(operator);
            parent.setUpdateTime(now);
            if (partnerRepository.update(parent) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            changeLogRepository.insert(PartnerChangeLogs.of(exist.getPartnerId(), "风险", "黑名单解禁",
                    oldStatus, PartnerStatusEnum.FROZEN.getCode(), "manual"));
        }
    }

    // ==================== 内部工具 ====================

    private FePartnerBlacklist requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("黑名单记录 id 不能为空");
        }
        FePartnerBlacklist exist = blacklistRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        loadParentInScope(partnerId);
    }

    private FePartner loadParentInScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
        return parent;
    }
}