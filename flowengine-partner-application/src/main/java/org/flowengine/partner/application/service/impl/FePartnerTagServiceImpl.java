package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerTagCmd;
import org.flowengine.partner.application.service.FePartnerTagService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTag;
import org.flowengine.partner.domain.query.FePartnerTagQuery;
import org.flowengine.partner.domain.repository.FePartnerTagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴标签应用服务（契约 01 卷资源 tag）。
 * 20261115-chenweihua：只注入 Repository 端口。
 *
 * <p><b>company 档豁免 owner 收敛</b>（契约 01 卷 §1.1/§1.6）：标签是公司级基础字典，
 * 跨部门共享用于多标签分群 —— 若按归属收敛，各分公司看不到彼此的标签，主档打标会缺项。
 * 故任何登录用户都能读能写，列表不收敛、单条不做归属守卫。
 *
 * <p>标签名未删除内唯一（部分唯一索引兜底，写库前查重翻译成中文文案）。
 */
@Slf4j
@Service("partnerTagService")
@RequiredArgsConstructor
public class FePartnerTagServiceImpl implements FePartnerTagService {

    private final FePartnerTagRepository tagRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "标签不存在或已删除";

    @Override
    public PageResult<FePartnerTag> page(int pageNum, int pageSize, FePartnerTagQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return tagRepository.selectPage(num, size, query == null ? new FePartnerTagQuery() : query);
    }

    @Override
    public FePartnerTag detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerTagCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("标签信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("标签名不能为空");
        }
        assertNameUnique(cmd.getName(), null);

        FePartnerTag entity = new FePartnerTag();
        entity.setName(cmd.getName().trim());
        entity.setColor(cmd.getColor());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return tagRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerTagCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("标签 id 不能为空");
        }
        FePartnerTag exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("标签名不能为空");
        }
        assertNameUnique(cmd.getName(), cmd.getId());

        exist.setName(cmd.getName().trim());
        exist.setColor(cmd.getColor());
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (tagRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的标签");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        tagRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartnerTag requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("标签 id 不能为空");
        }
        FePartnerTag exist = tagRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertNameUnique(String name, Long excludeId) {
        if (tagRepository.countByName(name.trim(), excludeId) > 0) {
            throw new ServiceException("标签名已存在，请检查");
        }
    }
}