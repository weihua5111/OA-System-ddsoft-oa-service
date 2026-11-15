package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerCategoryCmd;
import org.flowengine.partner.application.service.FePartnerCategoryService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCategory;
import org.flowengine.partner.domain.enums.PartnerCategoryTypeEnum;
import org.flowengine.partner.domain.query.FePartnerCategoryQuery;
import org.flowengine.partner.domain.repository.FePartnerCategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴分类应用服务（契约 01 卷资源 category）。
 * 20261115-chenweihua：编排领域动作与事务边界，只注入 Repository 端口。
 *
 * <p><b>company 档豁免 owner 收敛</b>（契约 01 卷 §1.1/§1.6）：分类是公司级基础字典，
 * 采购品类 / 渠道类型双树跨部门共享 —— 若按归属收敛，各分公司将看不到彼此维护的分类，
 * 主档打标也会缺项。故任何登录用户都能读能写，列表不收敛、单条不做归属守卫。
 *
 * <p>同类型编码唯一（部分唯一索引兜底，写库前查重翻译成中文文案）；父分类必须存在且不能是自身。
 */
@Slf4j
@Service("partnerCategoryService")
@RequiredArgsConstructor
public class FePartnerCategoryServiceImpl implements FePartnerCategoryService {

    private final FePartnerCategoryRepository categoryRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "分类不存在或已删除";

    @Override
    public PageResult<FePartnerCategory> page(int pageNum, int pageSize, FePartnerCategoryQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerCategoryQuery effective = query == null ? new FePartnerCategoryQuery() : query;
        if (StringUtils.isNotBlank(effective.getType()) && !PartnerCategoryTypeEnum.isValid(effective.getType())) {
            throw new ServiceException("分类类型取值非法：" + effective.getType());
        }
        return categoryRepository.selectPage(num, size, effective);
    }

    @Override
    public FePartnerCategory detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerCategoryCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("分类信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("分类名称不能为空");
        }
        String type = StringUtils.isBlank(cmd.getType())
                ? PartnerCategoryTypeEnum.PURCHASE.getCode() : cmd.getType().trim();
        if (!PartnerCategoryTypeEnum.isValid(type)) {
            throw new ServiceException("分类类型取值非法：" + type);
        }
        assertCodeUnique(type, cmd.getCode(), null);
        assertParentExists(cmd.getParentId());

        FePartnerCategory entity = new FePartnerCategory();
        entity.setParentId(cmd.getParentId());
        entity.setName(cmd.getName().trim());
        entity.setCode(StringUtils.isBlank(cmd.getCode()) ? null : cmd.getCode().trim());
        entity.setType(type);
        entity.setSort(cmd.getSort() == null ? 0 : cmd.getSort());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return categoryRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerCategoryCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("分类 id 不能为空");
        }
        FePartnerCategory exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("分类名称不能为空");
        }
        String type = StringUtils.isBlank(cmd.getType()) ? exist.getType() : cmd.getType().trim();
        if (!PartnerCategoryTypeEnum.isValid(type)) {
            throw new ServiceException("分类类型取值非法：" + type);
        }
        assertCodeUnique(type, cmd.getCode(), cmd.getId());
        if (cmd.getParentId() != null) {
            if (cmd.getParentId().equals(cmd.getId())) {
                throw new ServiceException("父分类不能是自身");
            }
            assertParentExists(cmd.getParentId());
        }

        exist.setParentId(cmd.getParentId());
        exist.setName(cmd.getName().trim());
        exist.setCode(StringUtils.isBlank(cmd.getCode()) ? null : cmd.getCode().trim());
        exist.setType(type);
        if (cmd.getSort() != null) {
            exist.setSort(cmd.getSort());
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (categoryRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的分类");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        categoryRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartnerCategory requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("分类 id 不能为空");
        }
        FePartnerCategory exist = categoryRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentExists(Long parentId) {
        if (parentId != null && categoryRepository.selectById(parentId) == null) {
            throw new ServiceException("父分类不存在或已删除");
        }
    }

    /** 同类型编码查重（空编码不参与唯一约束，直接放行） */
    private void assertCodeUnique(String type, String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return;
        }
        if (categoryRepository.countByCode(type, code.trim(), excludeId) > 0) {
            throw new ServiceException("分类编码已存在，请检查");
        }
    }
}