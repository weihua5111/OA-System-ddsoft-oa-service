package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerFollowCmd;
import org.flowengine.partner.application.service.FePartnerFollowService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerFollow;
import org.flowengine.partner.domain.enums.PartnerFollowTypeEnum;
import org.flowengine.partner.domain.query.FePartnerFollowQuery;
import org.flowengine.partner.domain.repository.FePartnerFollowRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 伙伴跟进记录应用服务（契约 01 卷资源 follow，owner 档子资源）。
 * 20261115-chenweihua：只注入 Repository 端口（跟进端口 + 主档端口）。
 *
 * <p><b>归属借父伙伴推导</b>：跟进表无 owner_id/dept_id 列。
 * 列表经 {@link PartnerSubResourceScope} 算出可访问伙伴 id 集合后收敛；
 * 单条操作加载父伙伴后走 {@link PartnerScopeGuard#assertScope}，越权抛 403 并留痕。
 *
 * <p><b>create 副作用</b>：新增跟进后把父伙伴 lastFollowTime 维护为本次跟进时间
 * （契约 fe_partner.last_follow_time 注释「新增跟进时系统维护」）。
 * 主档更新走乐观锁：并发冲突时仅 warn 留痕，不回滚跟进记录本身（跟进事实已发生）。
 *
 * <p><b>partnerId 不可变更</b>：修改以存量记录的 partnerId 为准；createTime 系统维护不接受入参。
 */
@Slf4j
@Service("partnerFollowService")
@RequiredArgsConstructor
public class FePartnerFollowServiceImpl implements FePartnerFollowService {

    private final FePartnerFollowRepository followRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "跟进记录不存在或已删除";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public PageResult<FePartnerFollow> page(int pageNum, int pageSize, FePartnerFollowQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerFollowQuery effective = query == null ? new FePartnerFollowQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return followRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerFollow detail(Long id) {
        FePartnerFollow exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerFollowCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("跟进信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        validateFollowType(cmd.getFollowType());
        if (StringUtils.isBlank(cmd.getContent())) {
            throw new ServiceException("请填写跟进内容");
        }
        FePartner parent = loadParentInScope(cmd.getPartnerId());

        LocalDateTime now = LocalDateTime.now();
        String nowText = now.format(DATETIME);
        FePartnerFollow entity = new FePartnerFollow();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setFollowType(cmd.getFollowType());
        entity.setContent(cmd.getContent().trim());
        entity.setNextPlan(cmd.getNextPlan());
        entity.setNextTime(cmd.getNextTime());
        entity.setFollowerName(StringUtils.isBlank(cmd.getFollowerName())
                ? PartnerAudit.nickName() : cmd.getFollowerName().trim());
        entity.setCreateTime(nowText);
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        Long id = followRepository.insert(entity);

        touchParentLastFollowTime(parent, nowText, now, operator);
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerFollowCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("跟进记录 id 不能为空");
        }
        FePartnerFollow exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        validateFollowType(cmd.getFollowType());
        if (StringUtils.isBlank(cmd.getContent())) {
            throw new ServiceException("请填写跟进内容");
        }
        assertParentScope(exist.getPartnerId());

        exist.setFollowType(cmd.getFollowType());
        exist.setContent(cmd.getContent().trim());
        exist.setNextPlan(cmd.getNextPlan());
        exist.setNextTime(cmd.getNextTime());
        if (StringUtils.isNotBlank(cmd.getFollowerName())) {
            exist.setFollowerName(cmd.getFollowerName().trim());
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (followRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的跟进记录");
        }
        for (Long id : ids) {
            FePartnerFollow exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        followRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartnerFollow requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("跟进记录 id 不能为空");
        }
        FePartnerFollow exist = followRepository.selectById(id);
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

    /**
     * 维护父伙伴最后跟进时间。乐观锁冲突（并发编辑主档）时不回滚跟进记录：
     * 跟进事实已发生，lastFollowTime 只是展示冗余，下一次跟进会再刷新。
     */
    private void touchParentLastFollowTime(FePartner parent, String followTimeText,
                                           LocalDateTime now, String operator) {
        parent.setLastFollowTime(followTimeText);
        parent.setUpdateBy(operator);
        parent.setUpdateTime(now);
        if (partnerRepository.update(parent) == 0) {
            log.warn("[伙伴·跟进] 父伙伴 lastFollowTime 维护遇版本冲突（不影响跟进记录）: partnerId={}",
                    parent.getId());
        }
    }

    private void validateFollowType(String followType) {
        if (!PartnerFollowTypeEnum.isValid(followType)) {
            throw new ServiceException("跟进方式非法");
        }
    }
}