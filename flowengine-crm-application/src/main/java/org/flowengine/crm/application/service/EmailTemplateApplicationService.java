package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.api.vo.CrmEmailTemplateVO;
import org.flowengine.crm.application.cmd.EmailTemplateCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmEmailTemplate;
import org.flowengine.crm.domain.entity.FeCrmTemplateCategory;
import org.flowengine.crm.domain.enums.TemplateCategoryTypeEnum;
import org.flowengine.crm.domain.query.EmailTemplateQuery;
import org.flowengine.crm.domain.repository.FeCrmEmailTemplateRepository;
import org.flowengine.crm.domain.repository.FeCrmTemplateCategoryRepository;
import org.flowengine.crm.domain.repository.SysOrgRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261102-chenweihua
 * 邮件模板应用服务（BP-07）。
 *
 * <p><b>只注入 Repository 端口</b>（规范 R4）。
 *
 * <p><b>标题 20 字上限在服务端兜</b>（原型：「请填写邮件标题，不能超过20个字」）。
 *
 * <p><b>列表不按登录人收敛</b>（20261106-chenweihua 审计 C-2 豁免档）：邮件模板是公司级素材库，
 * 群发时要让所有发起人挑同一批模板；表里只有 create_by（录入人）而没有归属人 / 部门列，
 * 按录入人过滤等于让后来的人看不到已有素材。
 */
@Slf4j
@Service("crmEmailTemplateApplicationService")
@RequiredArgsConstructor
public class EmailTemplateApplicationService {

    private final FeCrmEmailTemplateRepository templateRepository;

    private final FeCrmTemplateCategoryRepository categoryRepository;

    private final SysOrgRepository sysOrgRepository;

    /** 逻辑删除标记：0 有效 */
    private static final String NOT_DELETED = "0";

    /** 分页上限 */
    private static final int PAGE_LIMIT = 200;

    /** 原型《邮件模板》新建面板写明：邮件标题不能超过 20 个字 */
    private static final int TITLE_MAX_LENGTH = 20;

    /**
     * 模板分页。
     *
     * <p>20261102-chenweihua：直接出 VO 而不是领域实体 ——
     * 原型《邮件模板》列表有一列「创建人员」，实体上只有 createBy（用户 id），
     * 姓名要去组织表查；VO 才是这一列的契约形状。
     */
    public PageResult<CrmEmailTemplateVO> page(int pageNum, int pageSize, EmailTemplateQuery query) {
        int safePage = Math.max(pageNum, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), PAGE_LIMIT);
        PageResult<FeCrmEmailTemplate> result = templateRepository.selectPage(safePage, safeSize, query);
        fillCategoryName(result.getRows());
        return PageResult.of(toVoList(result.getRows()), result.getTotal(), result.getPageNum(), result.getPageSize());
    }

    /** 模板列表（下拉选择用） */
    public List<CrmEmailTemplateVO> list(EmailTemplateQuery query) {
        List<FeCrmEmailTemplate> rows = templateRepository.selectList(query);
        fillCategoryName(rows);
        return toVoList(rows);
    }

    /** 模板库选择面板用的选项列表（带所属分类列） */
    public List<CrmEmailTemplateVO> options() {
        List<FeCrmEmailTemplate> rows = templateRepository.selectList(new EmailTemplateQuery());
        fillCategoryName(rows);
        return toVoList(rows);
    }

    /** 模板详情（带分类名与创建人员姓名） */
    public CrmEmailTemplateVO detail(Long id) {
        if (id == null) {
            throw new ServiceException("模板主键不能为空");
        }
        FeCrmEmailTemplate entity = templateRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException("邮件模板不存在或已删除");
        }
        fillCategoryName(List.of(entity));
        return toVoList(List.of(entity)).get(0);
    }

    /** 新建模板 */
    public Long create(EmailTemplateCmd cmd) {
        validate(cmd);
        FeCrmEmailTemplate entity = new FeCrmEmailTemplate();
        entity.setTemplateTitle(cmd.getTemplateTitle().trim());
        entity.setTemplateContent(cmd.getTemplateContent());
        entity.setCategoryId(cmd.getCategoryId());
        entity.setDelFlag(NOT_DELETED);
        entity.setVersion(0);
        entity.setCreateBy(currentUserId());
        return templateRepository.insert(entity);
    }

    /** 修改模板 */
    public void update(EmailTemplateCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("模板主键不能为空");
        }
        FeCrmEmailTemplate existing = templateRepository.selectById(cmd.getId());
        if (existing == null) {
            throw new ServiceException("邮件模板不存在或已删除");
        }
        validate(cmd);
        FeCrmEmailTemplate entity = new FeCrmEmailTemplate();
        entity.setId(cmd.getId());
        entity.setTemplateTitle(cmd.getTemplateTitle().trim());
        entity.setTemplateContent(cmd.getTemplateContent());
        entity.setCategoryId(cmd.getCategoryId());
        entity.setUpdateBy(currentUserId());
        templateRepository.update(entity);
    }

    /** 删除模板（逻辑删除） */
    public void remove(Long id) {
        if (id == null) {
            throw new ServiceException("模板主键不能为空");
        }
        if (templateRepository.selectById(id) == null) {
            throw new ServiceException("邮件模板不存在或已删除");
        }
        templateRepository.deleteById(id);
    }

    /** 回填分类名：模板表只存分类 id，名称在分类表里（一次查回，不逐行回查） */
    private void fillCategoryName(List<FeCrmEmailTemplate> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (FeCrmEmailTemplate row : rows) {
            if (row.getCategoryId() != null) {
                categoryIds.add(row.getCategoryId());
            }
        }
        if (categoryIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameById = new LinkedHashMap<>();
        for (FeCrmTemplateCategory category : categoryRepository.selectByIds(List.copyOf(categoryIds))) {
            nameById.put(category.getId(), category.getCategoryName());
        }
        for (FeCrmEmailTemplate row : rows) {
            row.setCategoryName(nameById.get(row.getCategoryId()));
        }
    }

    /** 领域实体 → VO */
    private List<CrmEmailTemplateVO> toVoList(List<FeCrmEmailTemplate> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> creatorIds = new LinkedHashSet<>();
        for (FeCrmEmailTemplate row : rows) {
            if (row.getCreateBy() != null) {
                creatorIds.add(row.getCreateBy());
            }
        }
        Map<Long, String> names = creatorIds.isEmpty()
                ? Map.of()
                : sysOrgRepository.selectUserNickNames(List.copyOf(creatorIds));
        List<CrmEmailTemplateVO> result = new ArrayList<>();
        for (FeCrmEmailTemplate row : rows) {
            CrmEmailTemplateVO vo = new CrmEmailTemplateVO();
            vo.setId(row.getId());
            vo.setTemplateTitle(row.getTemplateTitle());
            vo.setTemplateContent(row.getTemplateContent());
            vo.setCategoryId(row.getCategoryId());
            vo.setCategoryName(row.getCategoryName());
            vo.setCreateBy(row.getCreateBy());
            vo.setCreateByName(names.get(row.getCreateBy()));
            vo.setCreateTime(row.getCreateTime());
            vo.setUpdateTime(row.getUpdateTime());
            result.add(vo);
        }
        return result;
    }

    /** 必填与长度校验 */
    private void validate(EmailTemplateCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("邮件模板参数不能为空");
        }
        if (StringUtils.isBlank(cmd.getTemplateTitle())) {
            throw new ServiceException("模板标题不能为空");
        }
        int length = cmd.getTemplateTitle().trim().length();
        if (length > TITLE_MAX_LENGTH) {
            throw new ServiceException("邮件标题不能多于 " + TITLE_MAX_LENGTH
                    + " 个字，当前已输入 " + length + " 个字");
        }
        if (StringUtils.isBlank(cmd.getTemplateContent())) {
            throw new ServiceException("模板正文不能为空");
        }
        validateCategory(cmd.getCategoryId());
    }

    /** 分类校验：存在、且必须是邮件分类 */
    private void validateCategory(Long categoryId) {
        if (categoryId == null) {
            return;
        }
        FeCrmTemplateCategory category = categoryRepository.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("模板分类不存在或已删除");
        }
        if (!TemplateCategoryTypeEnum.EMAIL.getCode().equals(category.getCategoryType())) {
            throw new ServiceException("邮件模板只能选择邮件模板分类");
        }
    }

    /** 当前登录人，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
