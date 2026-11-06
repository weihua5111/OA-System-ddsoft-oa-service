package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.api.vo.CrmSmsTemplateVO;
import org.flowengine.crm.application.cmd.SmsTemplateCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsTemplate;
import org.flowengine.crm.domain.entity.FeCrmTemplateCategory;
import org.flowengine.crm.domain.enums.TemplateCategoryTypeEnum;
import org.flowengine.crm.domain.query.SmsTemplateQuery;
import org.flowengine.crm.domain.repository.FeCrmSmsTemplateRepository;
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
 * 短信模板应用服务（BP-07）。
 *
 * <p><b>只注入 Repository 端口</b>（规范 R4）。
 *
 * <p><b>模板内容 65 字上限在服务端兜</b>：原型新建面板里写了这条限制，
 * 但前端字数计数只是提示 —— 只靠前端限制，改个请求就能塞超长内容进去。
 *
 * <p><b>列表不按登录人收敛</b>（20261106-chenweihua 审计 C-2 豁免档）：短信模板是公司级素材库
 * （表里只有 template_content / category_id 与 create_by，没有任何归属列），
 * 群发时所有发起人都要从同一批模板里选；按录入人收敛只会让人重复建同一条模板。
 */
@Slf4j
@Service("crmSmsTemplateApplicationService")
@RequiredArgsConstructor
public class SmsTemplateApplicationService {

    private final FeCrmSmsTemplateRepository templateRepository;

    private final FeCrmTemplateCategoryRepository categoryRepository;

    private final SysOrgRepository sysOrgRepository;

    /** 逻辑删除标记：0 有效 */
    private static final String NOT_DELETED = "0";

    /** 分页上限 */
    private static final int PAGE_LIMIT = 200;

    /** 原型《短信模板》新建面板写明：短信模板内容不能多于 65 个字 */
    private static final int CONTENT_MAX_LENGTH = 65;

    /**
     * 模板分页。
     *
     * <p>20261102-chenweihua：直接出 VO 而不是领域实体 ——
     * 原型《短信模板》列表有一列「创建人员」，实体上只有 createBy（用户 id），
     * 姓名要去组织表查；VO 才是这一列的契约形状。
     */
    public PageResult<CrmSmsTemplateVO> page(int pageNum, int pageSize, SmsTemplateQuery query) {
        int safePage = Math.max(pageNum, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), PAGE_LIMIT);
        PageResult<FeCrmSmsTemplate> result = templateRepository.selectPage(safePage, safeSize, query);
        fillCategoryName(result.getRows());
        return PageResult.of(toVoList(result.getRows()), result.getTotal(), result.getPageNum(), result.getPageSize());
    }

    /** 模板列表（下拉选择用） */
    public List<CrmSmsTemplateVO> list(SmsTemplateQuery query) {
        List<FeCrmSmsTemplate> rows = templateRepository.selectList(query);
        fillCategoryName(rows);
        return toVoList(rows);
    }

    /**
     * 模板库选择面板用的选项列表。
     *
     * <p>20261102-chenweihua：原型《从短信模板库选择》面板有
     * 「模板内容 / 所属分类 / 操作（使用·复制）」三列，
     * 所以这里要带上分类名，不是只有一串模板内容。
     */
    public List<CrmSmsTemplateVO> options() {
        List<FeCrmSmsTemplate> rows = templateRepository.selectList(new SmsTemplateQuery());
        fillCategoryName(rows);
        return toVoList(rows);
    }

    /** 模板详情（带分类名与创建人员姓名） */
    public CrmSmsTemplateVO detail(Long id) {
        if (id == null) {
            throw new ServiceException("模板主键不能为空");
        }
        FeCrmSmsTemplate entity = templateRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException("短信模板不存在或已删除");
        }
        fillCategoryName(List.of(entity));
        return toVoList(List.of(entity)).get(0);
    }

    /** 新建模板 */
    public Long create(SmsTemplateCmd cmd) {
        validate(cmd);
        FeCrmSmsTemplate entity = new FeCrmSmsTemplate();
        entity.setTemplateContent(cmd.getTemplateContent().trim());
        entity.setCategoryId(cmd.getCategoryId());
        entity.setDelFlag(NOT_DELETED);
        entity.setVersion(0);
        entity.setCreateBy(currentUserId());
        return templateRepository.insert(entity);
    }

    /** 修改模板 */
    public void update(SmsTemplateCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("模板主键不能为空");
        }
        FeCrmSmsTemplate existing = templateRepository.selectById(cmd.getId());
        if (existing == null) {
            throw new ServiceException("短信模板不存在或已删除");
        }
        validate(cmd);
        FeCrmSmsTemplate entity = new FeCrmSmsTemplate();
        entity.setId(cmd.getId());
        entity.setTemplateContent(cmd.getTemplateContent().trim());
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
            throw new ServiceException("短信模板不存在或已删除");
        }
        templateRepository.deleteById(id);
    }

    /** 回填分类名：模板表只存分类 id，名称在分类表里（一次查回，不逐行回查） */
    private void fillCategoryName(List<FeCrmSmsTemplate> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (FeCrmSmsTemplate row : rows) {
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
        for (FeCrmSmsTemplate row : rows) {
            row.setCategoryName(nameById.get(row.getCategoryId()));
        }
    }

    /** 领域实体 → VO */
    private List<CrmSmsTemplateVO> toVoList(List<FeCrmSmsTemplate> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        Set<Long> creatorIds = new LinkedHashSet<>();
        for (FeCrmSmsTemplate row : rows) {
            if (row.getCreateBy() != null) {
                creatorIds.add(row.getCreateBy());
            }
        }
        Map<Long, String> names = creatorIds.isEmpty()
                ? Map.of()
                : sysOrgRepository.selectUserNickNames(List.copyOf(creatorIds));
        List<CrmSmsTemplateVO> result = new ArrayList<>();
        for (FeCrmSmsTemplate row : rows) {
            CrmSmsTemplateVO vo = new CrmSmsTemplateVO();
            vo.setId(row.getId());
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
    private void validate(SmsTemplateCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("短信模板参数不能为空");
        }
        if (StringUtils.isBlank(cmd.getTemplateContent())) {
            throw new ServiceException("模板内容不能为空");
        }
        int length = cmd.getTemplateContent().trim().length();
        if (length > CONTENT_MAX_LENGTH) {
            throw new ServiceException("短信模板内容不能多于 " + CONTENT_MAX_LENGTH
                    + " 个字，当前已输入 " + length + " 个字");
        }
        validateCategory(cmd.getCategoryId());
    }

    /** 分类校验：存在、且必须是短信分类 */
    private void validateCategory(Long categoryId) {
        if (categoryId == null) {
            return;
        }
        FeCrmTemplateCategory category = categoryRepository.selectById(categoryId);
        if (category == null) {
            throw new ServiceException("模板分类不存在或已删除");
        }
        if (!TemplateCategoryTypeEnum.SMS.getCode().equals(category.getCategoryType())) {
            throw new ServiceException("短信模板只能选择短信模板分类");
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
