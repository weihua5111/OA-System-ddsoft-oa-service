package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.api.vo.CrmTemplateCategoryVO;
import org.flowengine.crm.application.cmd.TemplateCategoryCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTemplateCategory;
import org.flowengine.crm.domain.enums.TemplateCategoryTypeEnum;
import org.flowengine.crm.domain.query.TemplateCategoryQuery;
import org.flowengine.crm.domain.repository.FeCrmEmailTemplateRepository;
import org.flowengine.crm.domain.repository.FeCrmSmsTemplateRepository;
import org.flowengine.crm.domain.repository.FeCrmTemplateCategoryRepository;
import org.flowengine.crm.domain.repository.SysOrgRepository;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261102-chenweihua
 * 模板分类应用服务（BP-07）。
 *
 * <p><b>只注入 Repository 端口</b>（规范 R4）：出现任何持久化实现字段即违规。
 *
 * <p><b>短信与邮件的分类在同一张表里</b>，靠 {@code categoryType} 区分 ——
 * 所以「同一渠道内分类名不允许重复」这条校验必须带上渠道条件，
 * 否则邮件侧建一个「祝福短信」会被短信侧同名分类顶掉。
 */
@Slf4j
@Service("crmTemplateCategoryApplicationService")
@RequiredArgsConstructor
public class TemplateCategoryApplicationService {

    private final FeCrmTemplateCategoryRepository categoryRepository;

    private final FeCrmSmsTemplateRepository smsTemplateRepository;

    private final FeCrmEmailTemplateRepository emailTemplateRepository;

    private final SysOrgRepository sysOrgRepository;

    /** 逻辑删除标记：0 有效 */
    private static final String NOT_DELETED = "0";

    /** 默认启用 */
    private static final String ENABLED = "1";

    /** 默认分类类型：短信 */
    private static final TemplateCategoryTypeEnum DEFAULT_TYPE = TemplateCategoryTypeEnum.SMS;

    /** 分页每页条数上限：分类是主数据，条数有限；加上限挡住误查 */
    private static final int PAGE_LIMIT = 200;

    /** 分类列表（分类管理面板用） */
    public List<CrmTemplateCategoryVO> list(TemplateCategoryQuery query) {
        List<FeCrmTemplateCategory> rows = categoryRepository.selectList(query);
        return toVoList(rows);
    }

    /**
     * 分类分页。
     *
     * <p>20261104-chenweihua：契约 §4.9.2 约定了这个端点，此前没实现 ——
     * 前端 createCrudApi 展开出来的 page 指向的是一个不存在的路径，
     * 属于「契约写了、后端漏实现」的缺口。
     *
     * <p>{@code categoryType} 必传：短信与邮件的分类在同一张表里，
     * 不带渠道过滤的分页会把两个渠道的分类混在一起（契约同节明确要求）。
     */
    public PageResult<CrmTemplateCategoryVO> page(int pageNum, int pageSize, TemplateCategoryQuery query) {
        if (query == null || StringUtils.isBlank(query.getCategoryType())) {
            throw new ServiceException("分类类型不能为空（短信分类传 sms，邮件分类传 email）");
        }
        int safePage = Math.max(pageNum, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), PAGE_LIMIT);
        PageResult<FeCrmTemplateCategory> result = categoryRepository.selectPage(safePage, safeSize, query);
        return PageResult.of(toVoList(result.getRows()), result.getTotal(), result.getPageNum(), result.getPageSize());
    }

    /** 分类详情（带模板数量与创建人员姓名） */
    public CrmTemplateCategoryVO detail(Long id) {
        FeCrmTemplateCategory existing = categoryRepository.selectById(id);
        if (existing == null) {
            throw new ServiceException("模板分类不存在或已删除");
        }
        Map<Long, Long> counts = countTemplates(List.of(existing), List.of(id));
        Map<Long, String> names = existing.getCreateBy() == null
                ? Map.of()
                : sysOrgRepository.selectUserNickNames(List.of(existing.getCreateBy()));
        return toVo(existing, counts, names);
    }

    /** 新建分类 */
    public Long create(TemplateCategoryCmd cmd) {
        validate(cmd);
        FeCrmTemplateCategory existing = categoryRepository.selectByName(
                cmd.getCategoryName(), resolveType(cmd.getCategoryType()).getCode());
        if (existing != null) {
            throw new ServiceException("该分类已存在");
        }
        FeCrmTemplateCategory entity = new FeCrmTemplateCategory();
        entity.setCategoryName(cmd.getCategoryName());
        entity.setCategoryType(resolveType(cmd.getCategoryType()).getCode());
        entity.setEnabled(normalizeEnabled(cmd.getEnabled()));
        entity.setRemark(cmd.getRemark());
        entity.setSortOrder(cmd.getSortOrder() == null ? 0 : cmd.getSortOrder());
        entity.setDelFlag(NOT_DELETED);
        entity.setVersion(0);
        entity.setCreateBy(currentUserId());
        return categoryRepository.insert(entity);
    }

    /** 修改分类（表单是整份覆盖：名称 / 备注 / 启用三列都提交） */
    public void update(TemplateCategoryCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("分类主键不能为空");
        }
        FeCrmTemplateCategory existing = categoryRepository.selectById(cmd.getId());
        if (existing == null) {
            throw new ServiceException("模板分类不存在或已删除");
        }
        validate(cmd);
        String type = resolveType(cmd.getCategoryType() == null ? existing.getCategoryType() : cmd.getCategoryType()).getCode();
        FeCrmTemplateCategory sameName = categoryRepository.selectByName(cmd.getCategoryName(), type);
        if (sameName != null && !sameName.getId().equals(cmd.getId())) {
            throw new ServiceException("该分类已存在");
        }
        FeCrmTemplateCategory entity = new FeCrmTemplateCategory();
        entity.setId(cmd.getId());
        entity.setCategoryName(cmd.getCategoryName());
        entity.setCategoryType(type);
        entity.setEnabled(normalizeEnabled(cmd.getEnabled()));
        entity.setRemark(cmd.getRemark());
        entity.setSortOrder(cmd.getSortOrder() == null ? existing.getSortOrder() : cmd.getSortOrder());
        entity.setUpdateBy(currentUserId());
        categoryRepository.update(entity);
    }

    /**
     * 删除分类。
     *
     * <p>20261102-chenweihua：分类下还挂着模板时不能删 ——
     * 删了之后那些模板就成了没有分类的孤儿，而原型《新建模板》面板里
     * 模板是要挂分类的。
     */
    public void remove(Long id) {
        if (id == null) {
            throw new ServiceException("分类主键不能为空");
        }
        FeCrmTemplateCategory existing = categoryRepository.selectById(id);
        if (existing == null) {
            throw new ServiceException("模板分类不存在或已删除");
        }
        long count = countTemplates(List.of(existing), List.of(id)).getOrDefault(id, 0L);
        if (count > 0) {
            throw new ServiceException("该分类下还有 " + count + " 个模板，不能删除");
        }
        categoryRepository.deleteById(id);
    }

    /** 领域实体 → VO，并回填模板数量与创建人员姓名 */
    private List<CrmTemplateCategoryVO> toVoList(List<FeCrmTemplateCategory> rows) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        Set<Long> creatorIds = new LinkedHashSet<>();
        for (FeCrmTemplateCategory row : rows) {
            ids.add(row.getId());
            if (row.getCreateBy() != null) {
                creatorIds.add(row.getCreateBy());
            }
        }
        Map<Long, Long> counts = countTemplates(rows, ids);
        Map<Long, String> names = creatorIds.isEmpty()
                ? Map.of()
                : sysOrgRepository.selectUserNickNames(List.copyOf(creatorIds));
        List<CrmTemplateCategoryVO> result = new ArrayList<>();
        for (FeCrmTemplateCategory row : rows) {
            result.add(toVo(row, counts, names));
        }
        return result;
    }

    /**
     * 单行 → VO。
     *
     * <p>20261104-chenweihua：从 toVoList 里拆出来 —— 详情端点只有一行，
     * 但模板数量与创建人员姓名这两列的回填口径必须和列表完全一致，
     * 拆成两个地方写迟早会对不上。
     */
    private CrmTemplateCategoryVO toVo(FeCrmTemplateCategory row, Map<Long, Long> counts, Map<Long, String> names) {
        CrmTemplateCategoryVO vo = new CrmTemplateCategoryVO();
        vo.setId(row.getId());
        vo.setCategoryName(row.getCategoryName());
        vo.setCategoryType(row.getCategoryType());
        TemplateCategoryTypeEnum type = TemplateCategoryTypeEnum.ofCode(row.getCategoryType());
        vo.setCategoryTypeLabel(type == null ? null : type.getLabel());
        vo.setEnabled(CrmFlagSupport.isOn(row.getEnabled()));
        vo.setRemark(row.getRemark());
        vo.setSortOrder(row.getSortOrder());
        vo.setTemplateCount(counts.getOrDefault(row.getId(), 0L));
        vo.setCreateBy(row.getCreateBy());
        vo.setCreateByName(names.get(row.getCreateBy()));
        vo.setCreateTime(row.getCreateTime());
        vo.setUpdateTime(row.getUpdateTime());
        return vo;
    }

    /**
     * 按渠道分别统计模板数。
     *
     * <p>同一个分类名在短信库与邮件库里是两条分类，模板数也不同 ——
     * 所以不能拿「这个分类 id 下的模板总数」当 SMS 与 EMAIL 两种类型的模板数。
     */
    private Map<Long, Long> countTemplates(List<FeCrmTemplateCategory> rows, List<Long> ids) {
        Map<Long, Long> result = new java.util.LinkedHashMap<>();
        List<Long> smsIds = new ArrayList<>();
        List<Long> emailIds = new ArrayList<>();
        for (FeCrmTemplateCategory row : rows) {
            if (TemplateCategoryTypeEnum.SMS.getCode().equals(row.getCategoryType())) {
                smsIds.add(row.getId());
            } else {
                emailIds.add(row.getId());
            }
        }
        if (!smsIds.isEmpty()) {
            result.putAll(smsTemplateRepository.countByCategoryIds(smsIds));
        }
        if (!emailIds.isEmpty()) {
            result.putAll(emailTemplateRepository.countByCategoryIds(emailIds));
        }
        return result;
    }

    /**
     * 启用标志归一。
     *
     * <p><b>20261102-chenweihua：这里原来是把入参原样写库</b>，
     * 而库里是 {@code char(1)} 的 '0' / '1'。前端传 {@code true}（JS 侧最自然的写法）时，
     * Jackson 会把 boolean 强转成字符串 {@code "true"} —— 四个字符塞进 char(1)，
     * PG 直接抛 {@code value too long for type character varying(1)}，
     * 用户看到的是「数据访问异常，请稍后重试」这种毫无线索的 500。
     *
     * <p>现在两种写法都收：{@code '1' / 'true'} ⇒ '1'，{@code '0' / 'false'} ⇒ '0'；
     * 其余取值报一条说人话的错。
     *
     * @param value 入参（可为 null）
     * @return '1' / '0'
     */
    private String normalizeEnabled(String value) {
        if (StringUtils.isBlank(value)) {
            return ENABLED;
        }
        String text = value.trim();
        if (CrmFlagSupport.FLAG_ON.equals(text) || "true".equalsIgnoreCase(text)) {
            return CrmFlagSupport.FLAG_ON;
        }
        if (CrmFlagSupport.FLAG_OFF.equals(text) || "false".equalsIgnoreCase(text)) {
            return CrmFlagSupport.FLAG_OFF;
        }
        throw new ServiceException("启用分类标志取值非法：" + value + "（应为 1 / 0 或 true / false）");
    }

    /** 分类类型取值：非法值直接报错，不静默兜底 */
    private TemplateCategoryTypeEnum resolveType(String value) {
        if (StringUtils.isBlank(value)) {
            return DEFAULT_TYPE;
        }
        TemplateCategoryTypeEnum type = TemplateCategoryTypeEnum.ofCode(value);
        if (type == null) {
            throw new ServiceException("模板分类类型取值非法：" + value);
        }
        return type;
    }

    /** 必填校验 */
    private void validate(TemplateCategoryCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("模板分类参数不能为空");
        }
        if (StringUtils.isBlank(cmd.getCategoryName())) {
            throw new ServiceException("分类名称不能为空");
        }
        if (cmd.getCategoryName().trim().length() > 50) {
            throw new ServiceException("分类名称不能多于50个字");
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
