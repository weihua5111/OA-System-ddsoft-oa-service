package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerChannelNodeCmd;
import org.flowengine.partner.application.service.FePartnerChannelNodeService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChannelNode;
import org.flowengine.partner.domain.query.FePartnerChannelNodeQuery;
import org.flowengine.partner.domain.repository.FePartnerChannelNodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 渠道结构节点应用服务实现（契约 03 卷通用资源 channelTree / 附录 A.33，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；树形资源口径——
 * 分页只分根节点（total=根数），子孙由 selectAllByOwner 一次取回后按 parentId 组装；
 * 子节点归属继承父节点；修改时 parentId 不可变更；删除级联逻辑删子孙（BFS 收集）。
 *
 * <p>必填口径按 DDL NN 列（name/level/region），金额缺省 0；修改部分更新 + version 乐观锁。</p>
 */
@Slf4j
@Service("partnerChannelNodeService")
@RequiredArgsConstructor
public class FePartnerChannelNodeServiceImpl implements FePartnerChannelNodeService {

    private final FePartnerChannelNodeRepository channelNodeRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "渠道节点不存在或已删除";
    private static final String SCOPE_LABEL = "渠道节点";

    @Override
    public PageResult<FePartnerChannelNode> page(int pageNum, int pageSize, FePartnerChannelNodeQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerChannelNodeQuery q = query == null ? new FePartnerChannelNodeQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        PageResult<FePartnerChannelNode> result = channelNodeRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getKeyword(), q.getLevel(), q.getSort(), q.getOrderDirection());
        assembleChildren(result.getRows(), q.getOwnerId(), q.getDeptId());
        return result;
    }

    @Override
    public FePartnerChannelNode detail(Long id) {
        FePartnerChannelNode entity = requireExists(id);
        assembleChildren(List.of(entity), entity.getOwnerId(), entity.getDeptId());
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerChannelNodeCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("渠道节点信息不能为空");
        }
        requireText(cmd.getName(), "节点名称为必填项");
        requireText(cmd.getLevel(), "层级为必填项");
        requireText(cmd.getRegion(), "区域为必填项");

        FePartnerChannelNode entity = new FePartnerChannelNode();
        entity.setParentId(cmd.getParentId());
        entity.setName(cmd.getName().trim());
        entity.setLevel(cmd.getLevel().trim());
        entity.setRegion(cmd.getRegion().trim());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        if (cmd.getParentId() != null) {
            FePartnerChannelNode parent = channelNodeRepository.selectById(cmd.getParentId());
            if (parent == null) {
                throw new ServiceException("父节点不存在或已删除");
            }
            PartnerDocScopeGuard.assertScope(parent.getId(), parent.getOwnerId(), parent.getDeptId(), SCOPE_LABEL);
            // 子节点归属继承父节点
            entity.setOwnerId(parent.getOwnerId());
            entity.setOwnerName(parent.getOwnerName());
            entity.setDeptId(parent.getDeptId());
            entity.setDeptName(parent.getDeptName());
        } else {
            fillOwnerFromLogin(entity);
        }
        entity.setVersion(1);
        stampCreate(entity);
        return channelNodeRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerChannelNodeCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("渠道节点 id 不能为空");
        }
        FePartnerChannelNode entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        // parentId 不可变更，以存量为准
        if (cmd.getName() != null) {
            requireText(cmd.getName(), "节点名称为必填项");
            entity.setName(cmd.getName().trim());
        }
        if (cmd.getLevel() != null) {
            requireText(cmd.getLevel(), "层级为必填项");
            entity.setLevel(cmd.getLevel().trim());
        }
        if (cmd.getRegion() != null) {
            requireText(cmd.getRegion(), "区域为必填项");
            entity.setRegion(cmd.getRegion().trim());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        stampUpdate(entity);
        if (channelNodeRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的渠道节点");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        // 级联收集子孙后一并逻辑删
        LinkedHashSet<Long> all = new LinkedHashSet<>(ids);
        Deque<Long> queue = new ArrayDeque<>(ids);
        while (!queue.isEmpty()) {
            Long parentId = queue.poll();
            for (FePartnerChannelNode child : channelNodeRepository.selectByParentId(parentId)) {
                if (all.add(child.getId())) {
                    queue.add(child.getId());
                }
            }
        }
        channelNodeRepository.deleteByIds(all);
    }

    // ==================== 私有辅助 ====================

    /** 一次取回归属范围内全部节点，按 parentId 分组后自根递归组装 children */
    private void assembleChildren(List<FePartnerChannelNode> roots, Long ownerId, Long deptId) {
        if (roots == null || roots.isEmpty()) {
            return;
        }
        Map<Long, List<FePartnerChannelNode>> byParent = channelNodeRepository.selectAllByOwner(ownerId, deptId)
                .stream()
                .filter(n -> n.getParentId() != null)
                .collect(Collectors.groupingBy(FePartnerChannelNode::getParentId));
        for (FePartnerChannelNode root : roots) {
            attach(root, byParent);
        }
    }

    private void attach(FePartnerChannelNode node, Map<Long, List<FePartnerChannelNode>> byParent) {
        List<FePartnerChannelNode> children = byParent.getOrDefault(node.getId(), new ArrayList<>());
        node.setChildren(children);
        for (FePartnerChannelNode child : children) {
            attach(child, byParent);
        }
    }

    private FePartnerChannelNode requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("渠道节点 id 不能为空");
        }
        FePartnerChannelNode entity = channelNodeRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireText(String value, String message) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(message);
        }
    }

    private void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private void fillOwnerFromLogin(FePartnerChannelNode e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerChannelNode e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerChannelNode e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}