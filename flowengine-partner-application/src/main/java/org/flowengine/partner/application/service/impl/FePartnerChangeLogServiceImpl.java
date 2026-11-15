package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerChangeLogCmd;
import org.flowengine.partner.application.service.FePartnerChangeLogService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 伙伴变更流水应用服务（契约 01 卷资源 changelog，owner 档子资源）。
 * 20261115-chenweihua：只注入 Repository 端口（流水端口 + 主档端口）。
 *
 * <p><b>只写不改</b>（契约 01 卷 §1.6）：本服务不提供 update / remove，
 * 控制器也不暴露 PUT / DELETE —— 旧记录不可改是验收要点（§1.7.3）。
 *
 * <p><b>归属借父伙伴推导</b>：流水表无 owner_id/dept_id 列。
 * 列表经 {@link PartnerSubResourceScope} 收敛；单条加载父伙伴走 {@link PartnerScopeGuard#assertScope}。
 */
@Slf4j
@Service("partnerChangeLogService")
@RequiredArgsConstructor
public class FePartnerChangeLogServiceImpl implements FePartnerChangeLogService {

    private final FePartnerChangeLogRepository changeLogRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String NOT_FOUND = "变更流水不存在或已删除";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public PageResult<FePartnerChangeLog> page(int pageNum, int pageSize, FePartnerChangeLogQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerChangeLogQuery effective = query == null ? new FePartnerChangeLogQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return changeLogRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerChangeLog detail(Long id) {
        FePartnerChangeLog exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerChangeLogCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("变更流水信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        assertParentScope(cmd.getPartnerId());

        LocalDateTime now = LocalDateTime.now();
        FePartnerChangeLog entity = new FePartnerChangeLog();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setChangeType(cmd.getChangeType());
        entity.setFieldName(cmd.getFieldName());
        entity.setOldValue(cmd.getOldValue());
        entity.setNewValue(cmd.getNewValue());
        entity.setOperator(StringUtils.isBlank(cmd.getOperator())
                ? PartnerAudit.nickName() : cmd.getOperator().trim());
        entity.setCreateTime(now.format(DATETIME));
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return changeLogRepository.insert(entity);
    }

    // ==================== 内部工具 ====================

    private FePartnerChangeLog requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("变更流水 id 不能为空");
        }
        FePartnerChangeLog exist = changeLogRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }
}