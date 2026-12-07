package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.dto.FormDesignQueryDTO;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.aggregate.FormDesignContent;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.flowengine.domain.model.form.aggregate.FormFieldVersion;
import org.flowengine.domain.model.form.repository.FormDesignContentRepository;
import org.flowengine.domain.model.form.repository.FormDesignGroupRepository;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.domain.model.form.repository.FormFieldVersionRepository;
import org.flowengine.domain.model.form.repository.FormWarningRepository;
import org.flowengine.domain.model.form.vo.FormDesignWarningVO;
import org.flowengine.infrastructure.form.mapper.FormDesignMapper;
import org.flowengine.infrastructure.form.mapper.FormDataReportMapper;
import org.flowengine.infrastructure.form.mapper.FormFollowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 表单设计仓储实现（DDD 完整版）
 *
 * 按领域对象拆分：
 * - 表单设计聚合根（FormDesign）的主操作
 * - 内容、分类、字段版本、预警、关注等操作委托给对应专用仓储
 * - 报表 / 仪表盘等大数据查询委托 FormDataReportMapper
 *
 */
@Repository
@RequiredArgsConstructor
public class FormDesignRepositoryImpl implements FormDesignRepository {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDesignRepositoryImpl.class);

    private final FormDesignMapper formDesignMapper;
    private final FormFollowMapper formFollowMapper;
    private final FormDataReportMapper formDataReportMapper;

    private final FormDesignContentRepository contentRepository;
    private final FormDesignGroupRepository groupRepository;
    private final FormFieldVersionRepository fieldVersionRepository;
    private final FormWarningRepository warningRepository;

    // ==================== FormDesign 基础操作 ====================

    @Override
    public Optional<FormDesign> findById(Integer formId) {
        if (formId == null) {
            return Optional.empty();
        }
        FormDesignPO po = formDesignMapper.selectByFormId(formId);
        return Optional.ofNullable(convertToFormDesign(po));
    }

    @Override
    public List<FormDesign> findAll(FormDesign query) {
        LambdaQueryWrapper<FormDesignPO> wrapper = new LambdaQueryWrapper<>();
        if (query != null) {
            if (StringUtils.isNotBlank(query.getFormName())) {
                wrapper.like(FormDesignPO::getFormName, query.getFormName());
            }
            if (StringUtils.isNotBlank(query.getFormGroup())) {
                wrapper.eq(FormDesignPO::getFormGroup, query.getFormGroup());
            }
        }
        wrapper.eq(FormDesignPO::getDelFlag, 0);
        wrapper.orderByDesc(FormDesignPO::getCreateTime);
        List<FormDesignPO> list = formDesignMapper.selectList(wrapper);
        return list.stream().map(this::convertToFormDesign).toList();
    }

    @Override
    public Integer countByFormGroup(String formGroup) {
        return formDesignMapper.countByFormGroup(formGroup);
    }

    @Override
    public Integer countByFormGroupForUser(String formGroup, String userId) {
        return formDesignMapper.countByFormGroupForUser(formGroup, userId);
    }

    @Override
    public List<String> selectFormVersionList(Integer formId) {
        return formDesignMapper.selectFormVersionList(formId);
    }

    @Override
    public FormDesign save(FormDesign formDesign) {
        if (formDesign == null) {
            return null;
        }
        FormDesignPO po = convertToFormDesignPO(formDesign);
        if (po.getFormId() == null) {
            if (po.getCreateTime() == null) {
                po.setCreateTime(LocalDateTime.now());
            }
            if (po.getDelFlag() == null) {
                po.setDelFlag(0);
            }
            formDesignMapper.insert(po);
        } else {
            po.setUpdateTime(LocalDateTime.now());
            formDesignMapper.updateById(po);
        }
        return convertToFormDesign(po);
    }

    @Override
    public boolean deleteById(Integer formId) {
        if (formId == null) {
            return false;
        }
        return formDesignMapper.deleteById(formId) > 0;
    }

    @Override
    public boolean deleteByIds(Integer[] formIds) {
        if (formIds == null || formIds.length == 0) {
            return true;
        }
        int count = 0;
        for (Integer formId : formIds) {
            if (deleteById(formId)) {
                count++;
            }
        }
        return count == formIds.length;
    }

    @Override
    public List<FormDesign> findVersionHistory(Integer formId, Integer pageNo, Integer pageSize) {
        List<FormDesignPO> list = formDesignMapper.selectVersionHistory(formId);
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        int safePageNo = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize == null || pageSize < 1 ? 10 : pageSize;
        int offset = (safePageNo - 1) * safePageSize;
        int end = Math.min(offset + safePageSize, list.size());
        if (offset >= list.size()) {
            return List.of();
        }
        return list.subList(offset, end).stream().map(this::convertToFormDesign).toList();
    }

    @Override
    public long countVersionHistory(Integer formId) {
        List<FormDesignPO> list = formDesignMapper.selectVersionHistory(formId);
        return list == null ? 0 : list.size();
    }

    // ==================== 发布 / 下线 ====================

    @Override
    public boolean publish(Integer formId, String userId, String userName) {
        Optional<FormDesign> opt = findById(formId);
        if (opt.isEmpty()) {
            return false;
        }
        FormDesign form = opt.get();
        form.publish(userId, userName);
        save(form);
        return true;
    }

    @Override
    public boolean undeploy(Integer formId) {
        Optional<FormDesign> opt = findById(formId);
        if (opt.isEmpty()) {
            return false;
        }
        FormDesign form = opt.get();
        form.undeploy();
        save(form);
        return true;
    }

    // ==================== 分页查询 ====================

    @Override
    public List<FormDesign> findFormPage(FormDesignQueryDTO query) {
        if (query == null) {
            return List.of();
        }
        LambdaQueryWrapper<FormDesignPO> wrapper = buildQueryWrapper(query, true);
        int safePageNo = query.getPageNo() == null || query.getPageNo() < 1 ? 1 : query.getPageNo();
        int safePageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 10 : query.getPageSize();
        int offset = (safePageNo - 1) * safePageSize;
        wrapper.last("LIMIT " + safePageSize + " OFFSET " + offset);
        List<FormDesignPO> list = formDesignMapper.selectList(wrapper);
        return list.stream().map(this::convertToFormDesign).toList();
    }

    @Override
    public long countFormPage(FormDesignQueryDTO query) {
        if (query == null) {
            return 0L;
        }
        // withOrderBy=false: 避免 PostgreSQL 在 COUNT(*) 上拒绝 ORDER BY 非聚合列
        LambdaQueryWrapper<FormDesignPO> wrapper = buildQueryWrapper(query, false);
        return formDesignMapper.selectCount(wrapper);
    }

    // ==================== 关注（follow） ====================

    @Override
    public boolean toggleFollow(String formId, String userId, boolean follow) {
        if (formId == null || userId == null) {
            return false;
        }
        if (follow) {
            // 关注
            int exists = formFollowMapper.existsByFormIdAndUserId(formId, userId);
            if (exists > 0) {
                return true;
            }
            FormFollowPO po = new FormFollowPO();
            po.setFormId(formId);
            po.setUserId(userId);
            po.setCreateTime(LocalDateTime.now());
            po.setDelFlag(0);
            po.setCreateBy(userId);
            return formFollowMapper.insert(po) > 0;
        } else {
            // 取消关注
            int rows = formFollowMapper.deleteByFormIdAndUserId(formId, userId);
            return rows >= 0;
        }
    }

    @Override
    public boolean isFollowWithInterest(String formId, String userId) {
        if (formId == null || userId == null) {
            return false;
        }
        Integer count = formFollowMapper.existsByFormIdAndUserId(formId, userId);
        return count != null && count > 0;
    }

    @Override
    public List<String> findFollowFormIds(String userId) {
        if (userId == null || userId.isEmpty()) {
            return List.of();
        }
        List<String> ids = formFollowMapper.selectFormIdsByUserId(userId);
        return ids == null ? List.of() : ids;
    }

    // ==================== 内容（content） 委托给 contentRepository ====================

    @Override
    public int countContentByFormIdAndVersion(Integer formId, Integer version) {
        return contentRepository.countByFormIdAndVersion(formId, version);
    }

    @Override
    public int countContentByFormId(Integer formId) {
        return contentRepository.countByFormId(formId);
    }

    @Override
    public Optional<FormDesignContent> findContentByFormIdAndVersion(Integer formId, Integer version) {
        return contentRepository.findByFormIdAndVersion(formId, version);
    }

    @Override
    public Optional<FormDesignContent> findContentByFormId(Integer formId) {
        return contentRepository.findByFormId(formId);
    }

    @Override
    public String getFormContent(Integer formId, Integer version) {
        if (formId == null) {
            return "";
        }
        Optional<FormDesignContent> opt = (version == null)
                ? contentRepository.findByFormId(formId)
                : contentRepository.findByFormIdAndVersion(formId, version);
        return opt.map(FormDesignContent::getFormContent).orElse("");
    }

    @Override
    public FormDesignContent saveContent(FormDesignContent content) {
        if (content == null) {
            return null;
        }
        return contentRepository.save(content);
    }

    @Override
    public boolean deleteContent(Integer formId, Integer version) {
        if (formId == null || version == null) {
            return false;
        }
        return contentRepository.deleteByFormIdAndVersion(formId, version);
    }

    @Override
    public boolean deleteContentByFormId(Integer formId) {
        if (formId == null) {
            return false;
        }
        return contentRepository.deleteByFormId(formId);
    }

    // ==================== 分类（group） 委托给 groupRepository ====================

    @Override
    public Optional<FormDesignGroup> findGroupById(String id) {
        return groupRepository.findById(id);
    }

    @Override
    public FormDesignGroup saveGroup(FormDesignGroup group) {
        return groupRepository.save(group);
    }

    @Override
    public List<FormDesignGroup> findAllGroups(FormDesignGroup query) {
        // query 暂不用于过滤，直接返回全量
        return groupRepository.findAll();
    }

    @Override
    public List<FormDesignGroup> findGroupTree() {
        return groupRepository.findTree();
    }

    @Override
    public List<FormDesignGroup> findGroupTreeIndex() {
        return groupRepository.findTreeIndex();
    }

    @Override
    public List<FormDesignGroup> findGroupTreeByUserId(String userId) {
        return groupRepository.findTreeByUserId(userId);
    }

    @Override
    public List<FormDesignGroup> findAllChildrenList(String parentIds) {
        return groupRepository.findAllChildrenList(parentIds);
    }

    @Override
    public void updateChildrenParentInfo(String id, String newParentIds, String newParentNames) {
        groupRepository.updateChildrenParentInfo(id, newParentIds, newParentNames);
    }

    @Override
    public boolean deleteGroup(String... ids) {
        return groupRepository.deleteByIds(ids);
    }

    @Override
    public void deleteChildren(String parentChain) {
        groupRepository.deleteChildren(parentChain);
    }

    // ==================== 字段版本（fieldVersion） ====================

    @Override
    public FormFieldVersion saveFieldVersion(FormFieldVersion version) {
        return fieldVersionRepository.save(version);
    }

    @Override
    public List<FormFieldVersion> findFieldVersionsByFormId(String formId) {
        return fieldVersionRepository.findByFormId(formId);
    }

    @Override
    public boolean deleteFieldVersion(String id) {
        return fieldVersionRepository.deleteById(id);
    }

    // ==================== 预警（warning） ====================

    @Override
    public List<FormDesignWarningVO> findWarningsByFormId(Integer formId) {
        return warningRepository.findByFormId(formId);
    }

    @Override
    public boolean saveWarnings(Integer formId, List<FormDesignWarningVO> warnings) {
        return warningRepository.saveWarnings(formId, warnings);
    }

    @Override
    public boolean deleteWarningsByFormId(Integer formId) {
        return warningRepository.deleteByFormId(formId);
    }

    // ==================== 报表 / 仪表盘（直接走 FormDataReportMapper） ====================

    @Override
    public List<FormDesign> formDataReportListAll(String formName, String personResponsible, String formGroupId,
                                                  String responsibleDepartment, String riskWarning, int pageNo, int pageSize) {
        int offset = (Math.max(pageNo, 1) - 1) * Math.max(pageSize, 1);
        List<Map<String, Object>> rows = formDataReportMapper.formDataReportListAll(
                formName, personResponsible, formGroupId, responsibleDepartment, riskWarning, offset, pageSize);
        return rows.stream().map(this::mapRowToFormDesign).toList();
    }

    @Override
    public List<FormDesign> formDataReportListByUser(String userId, String formName, String personResponsible,
                                                    String formGroupId, String responsibleDepartment, String riskWarning,
                                                    int pageNo, int pageSize) {
        int offset = (Math.max(pageNo, 1) - 1) * Math.max(pageSize, 1);
        List<Map<String, Object>> rows = formDataReportMapper.formDataReportListByUser(
                userId, formName, personResponsible, formGroupId, responsibleDepartment, riskWarning, offset, pageSize);
        return rows.stream().map(this::mapRowToFormDesign).toList();
    }

    @Override
    public Integer formDataReportListAllCount(String formName, String personResponsible, String formGroupId,
                                              String responsibleDepartment, String riskWarning) {
        Integer c = formDataReportMapper.formDataReportListAllCount(
                formName, personResponsible, formGroupId, responsibleDepartment, riskWarning);
        return c == null ? 0 : c;
    }

    @Override
    public Integer formDataReportListByUserCount(String userId, String formName, String personResponsible,
                                                  String formGroupId, String responsibleDepartment, String riskWarning) {
        Integer c = formDataReportMapper.formDataReportListByUserCount(
                userId, formName, personResponsible, formGroupId, responsibleDepartment, riskWarning);
        return c == null ? 0 : c;
    }

    @Override
    public List<FormDesign> formDataReportListByFormId(String userId, Integer formId) {
        List<Map<String, Object>> rows = formDataReportMapper.formDataReportListByFormId(userId, formId);
        return rows.stream().map(this::mapRowToFormDesign).toList();
    }

    @Override
    public List<Map<String, Object>> findFormDetailData(Integer formId, String tableName, String userId, String deptId,
                                                        String startTime, String endTime) {
        List<Map<String, Object>> rows = formDataReportMapper.findFormDetailData(
                formId, tableName, userId, deptId, startTime, endTime);
        return rows == null ? List.of() : rows;
    }

    @Override
    public Map<String, Object> findFormFieldData(Integer formId, String tableName, String fieldName,
                                                 String userId, String deptId, String startTime, String endTime) {
        Map<String, Object> row = formDataReportMapper.findFormFieldData(
                formId, tableName, fieldName, userId, deptId, startTime, endTime);
        return row == null ? Map.of() : row;
    }

    @Override
    public List<Map<String, Object>> findDashboardData(Integer formId, String tableName, String fieldName,
                                                        String userId, String deptId, String periodType, int limit) {
        List<Map<String, Object>> rows = formDataReportMapper.findDashboardData(
                formId, tableName, fieldName, userId, deptId, periodType, limit);
        return rows == null ? List.of() : rows;
    }

    @Override
    public List<Map<String, Object>> findRelevanceData(Integer formId, String userId) {
        List<Map<String, Object>> rows = formDataReportMapper.findRelevanceData(formId, userId);
        return rows == null ? List.of() : rows;
    }

    // ==================== 私有：查询条件构造 ====================

    /**
     * 构造表单分页查询 wrapper。
     * @param withOrderBy true=带 ORDER BY（用于数据列表查询）; false=不带（用于 COUNT 查询）。
     *                   注意: PostgreSQL 严格遵循 SQL 标准, COUNT 查询里带非聚合列的 ORDER BY 会报错
     *                   ("column must appear in the GROUP BY clause or be used in an aggregate function"),
     *                   而 MySQL 默认不强制 ONLY_FULL_GROUP_BY 所以同样的 SQL 在 MySQL 上能跑过。
     *                   为兼容多数据库, COUNT 查询不要 ORDER BY。
     */
    private LambdaQueryWrapper<FormDesignPO> buildQueryWrapper(FormDesignQueryDTO query, boolean withOrderBy) {
        LambdaQueryWrapper<FormDesignPO> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(query.getFormName())) {
            wrapper.like(FormDesignPO::getFormName, query.getFormName());
        }
        if (StringUtils.isNotBlank(query.getFormGroup())) {
            wrapper.eq(FormDesignPO::getFormGroup, query.getFormGroup());
        }
        if (StringUtils.isNotBlank(query.getIndustry())) {
            wrapper.eq(FormDesignPO::getIndustry, query.getIndustry());
        }
        if (StringUtils.isNotBlank(query.getType())) {
            wrapper.eq(FormDesignPO::getType, query.getType());
        }
        // 上架市场过滤（表单市场专用）
        if (StringUtils.isNotBlank(query.getShelvesMarket())) {
            wrapper.eq(FormDesignPO::getShelvesMarket, query.getShelvesMarket());
        }
        if (StringUtils.isNotBlank(query.getMarketGroup())) {
            wrapper.eq(FormDesignPO::getMarketGroup, query.getMarketGroup());
        }
        if (StringUtils.isNotBlank(query.getPricing())) {
            wrapper.eq(FormDesignPO::getPricing, query.getPricing());
        }
        if (StringUtils.isNotBlank(query.getRecommend())) {
            wrapper.eq(FormDesignPO::getRecommend, query.getRecommend());
        }
        if (StringUtils.isNotBlank(query.getBoutique())) {
            wrapper.eq(FormDesignPO::getBoutique, query.getBoutique());
        }
        // 按创建人过滤：仅当服务端判定为「只看本人」且拿到了创建人标识时才生效。
        // 这里刻意要求两个条件同时成立——避免出现「开关开了但 createBy 为空」时
        // 退化成 eq(null) 把全部数据挡掉（表现为列表莫名空白，很难排查）。
        if (Boolean.TRUE.equals(query.getOnlyMine()) && StringUtils.isNotBlank(query.getCreateBy())) {
            wrapper.eq(FormDesignPO::getCreateBy, query.getCreateBy());
        }
        wrapper.eq(FormDesignPO::getDelFlag, 0);
        if (!withOrderBy) {
            // COUNT 查询专用短路 - 不加 ORDER BY, 避免 PostgreSQL 报错
            return wrapper;
        }
        // 排序：默认 createTime desc；如果 query 指定了 orderBy 则按其解析
        if (StringUtils.isNotBlank(query.getOrderBy())) {
            String orderBy = query.getOrderBy().trim();
            // 支持 "create_time desc" / "installnum desc" / "update_time desc" 等
            // 通过 lower case 标准化字段名
            String lower = orderBy.toLowerCase();
            boolean asc = lower.endsWith(" asc");
            String field = lower.replaceAll("\\s+(asc|desc)$", "").trim();
            boolean resolved = applyOrderBy(wrapper, field, asc);
            if (!resolved) {
                wrapper.orderByDesc(FormDesignPO::getCreateTime);
            }
        } else {
            wrapper.orderByDesc(FormDesignPO::getCreateTime);
        }
        return wrapper;
    }

    /**
     * 解析 query.orderBy 字符串，把字段映射到对应的 FormDesignPO 字段上。
     *
     * @return true 表示解析成功，false 表示字段名无法识别（调用方应回退到默认排序）。
     */
    private boolean applyOrderBy(LambdaQueryWrapper<FormDesignPO> wrapper, String field, boolean asc) {
        switch (field) {
            case "createtime":
            case "create_time":
            case "createdate":
            case "create_date":
                if (asc) wrapper.orderByAsc(FormDesignPO::getCreateTime);
                else wrapper.orderByDesc(FormDesignPO::getCreateTime);
                return true;
            case "updatetime":
            case "update_time":
            case "updatedate":
            case "update_date":
                if (asc) wrapper.orderByAsc(FormDesignPO::getUpdateTime);
                else wrapper.orderByDesc(FormDesignPO::getUpdateTime);
                return true;
            case "installnum":
            case "install_num":
            case "usecount":
            case "use_count":
                if (asc) wrapper.orderByAsc(FormDesignPO::getInstallnum);
                else wrapper.orderByDesc(FormDesignPO::getInstallnum);
                return true;
            case "formid":
            case "form_id":
                if (asc) wrapper.orderByAsc(FormDesignPO::getFormId);
                else wrapper.orderByDesc(FormDesignPO::getFormId);
                return true;
            default:
                return false;
        }
    }

    // ==================== 私有：Map 行 → FormDesign（用于报表 join 查询） ====================

    private FormDesign mapRowToFormDesign(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        FormDesign f = new FormDesign();
        if (row.get("form_id") != null) {
            f.setFormId(((Number) row.get("form_id")).intValue());
        }
        if (row.get("form_name") != null) {
            f.setFormName(String.valueOf(row.get("form_name")));
        }
        if (row.get("form_group") != null) {
            f.setFormGroup(String.valueOf(row.get("form_group")));
        }
        if (row.get("form_group_name") != null) {
            f.setFormGroupName(String.valueOf(row.get("form_group_name")));
        }
        if (row.get("person_responsible") != null) {
            f.setPersonResponsible(String.valueOf(row.get("person_responsible")));
        }
        if (row.get("person_responsible_name") != null) {
            f.setPersonResponsibleName(String.valueOf(row.get("person_responsible_name")));
        }
        if (row.get("responsible_department") != null) {
            f.setResponsibleDepartment(String.valueOf(row.get("responsible_department")));
        }
        if (row.get("responsible_department_name") != null) {
            f.setResponsibleDepartmentName(String.valueOf(row.get("responsible_department_name")));
        }
        if (row.get("risk_warning") != null) {
            f.setRiskWarning(String.valueOf(row.get("risk_warning")));
        }
        if (row.get("status") != null) {
            f.setStatus(((Number) row.get("status")).intValue());
        }
        if (row.get("create_time") != null) {
            Object t = row.get("create_time");
            if (t instanceof LocalDateTime ldt) {
                f.setCreateTime(ldt);
            }
        }
        if (row.get("update_time") != null) {
            Object t = row.get("update_time");
            if (t instanceof LocalDateTime ldt) {
                f.setUpdateTime(ldt);
            }
        }
        return f;
    }

    // ==================== 私有：PO → FormDesign / FormDesign → PO ====================

    private FormDesign convertToFormDesign(FormDesignPO po) {
        if (po == null) return null;
        return FormDesign.builder()
                .formId(po.getFormId())
                .formName(po.getFormName())
                .formGroup(po.getFormGroup())
                .formGroupName(po.getFormGroupName())
                .shelvesMarket(po.getShelvesMarket())
                .marketGroup(po.getMarketGroup())
                .pricing(po.getPricing())
                .pricingTime(po.getPricingTime())
                .canTry(po.getCanTry())
                .formVersion(po.getFormVersion())
                .industry(po.getIndustry())
                .type(po.getType())
                .preview(po.getPreview())
                .cover(po.getCover())
                .introduce(po.getIntroduce())
                .recommend(po.getRecommend())
                .boutique(po.getBoutique())
                .selected(po.getSelected())
                .useMost(po.getUseMost())
                .justIn(po.getJustIn())
                .installnum(po.getInstallnum())
                .description(po.getDescription())
                .marketId(po.getMarketId())
                .menuTypeId(po.getMenuTypeId())
                .menuId(po.getMenuId())
                .createUserName(po.getCreateUserName())
                .photo(po.getPhoto())
                .dataPeriod(po.getDataPeriod())
                .valueType(po.getValueType())
                .straight(po.getStraight())
                .oneField(po.getOneField())
                .oneUnit(po.getOneUnit())
                .warningField(po.getWarningField())
                .warning(po.getWarning())
                .trend(po.getTrend())
                .statPeriod(po.getStatPeriod())
                .compose(po.getCompose())
                .startSwitch(po.getStartSwitch())
                .composeType(po.getComposeType())
                .specifyData(po.getSpecifyData())
                .relevance(po.getRelevance())
                .personalAnalysis(po.getPersonalAnalysis())
                .deptAnalysis(po.getDeptAnalysis())
                .composeUnit(po.getComposeUnit())
                .label(po.getLabel())
                .lightWarningSetting(po.getLightWarningSetting())
                .detailedDataFields(po.getDetailedDataFields())
                .exportDetailedData(po.getExportDetailedData())
                .relatedProcess(po.getRelatedProcess())
                .userEfficiencyAnalysis(po.getUserEfficiencyAnalysis())
                .documentsAnalysis(po.getDocumentsAnalysis())
                .oneFieldName(po.getOneFieldName())
                .dashboardDataMax(po.getDashboardDataMax())
                .riskWarning(po.getRiskWarning())
                .warningCycle(po.getWarningCycle())
                .monthlyCumulative(po.getMonthlyCumulative())
                .annualCumulative(po.getAnnualCumulative())
                .selectDeptList(po.getSelectDeptList())
                .deptName(po.getDeptName())
                .userList(po.getUserList())
                .deptList(po.getDeptList())
                .roleList(po.getRoleList())
                .firstPrompt(po.getFirstPrompt())
                .warningPrompt(po.getWarningPrompt())
                .relatedPrompt(po.getRelatedPrompt())
                .personPrompt(po.getPersonPrompt())
                .unitPrompt(po.getUnitPrompt())
                .trendPrompt(po.getTrendPrompt())
                .documentsPrompt(po.getDocumentsPrompt())
                .exportUserList(po.getExportUserList())
                .exportUserName(po.getExportUserName())
                .ifFollowWithInterest(po.getIfFollowWithInterest())
                .personResponsible(po.getPersonResponsible())
                .personResponsibleName(po.getPersonResponsibleName())
                .responsibleDepartment(po.getResponsibleDepartment())
                .responsibleDepartmentName(po.getResponsibleDepartmentName())
                .complianceValue(po.getComplianceValue())
                .percentageComplianceValue(po.getPercentageComplianceValue())
                .leiJi(po.getLeiJi())
                .dangQI(po.getDangQI())
                .tongBi(po.getTongBi())
                .huanBi(po.getHuanBi())
                .hasChild(po.getHasChild())
                .onlinFromDisplayArea(po.getOnlinFromDisplayArea())
                .onlinFromUpdateArea(po.getOnlinFromUpdateArea())
                .onlinFromFixedColumnWidth(po.getOnlinFromFixedColumnWidth())
                .switchAll(po.getSwitchAll())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .status(po.getStatus())
                .publishTime(po.getPublishTime())
                .publishBy(po.getPublishBy())
                .publishByName(po.getPublishByName())
                .remark(po.getRemark())
                .build();
    }

    private FormDesignPO convertToFormDesignPO(FormDesign domain) {
        if (domain == null) return null;
        FormDesignPO po = new FormDesignPO();
        po.setFormId(domain.getFormId());
        po.setFormName(domain.getFormName());
        po.setFormGroup(domain.getFormGroup());
        po.setFormGroupName(domain.getFormGroupName());
        po.setShelvesMarket(domain.getShelvesMarket());
        po.setMarketGroup(domain.getMarketGroup());
        po.setPricing(domain.getPricing());
        po.setPricingTime(domain.getPricingTime());
        po.setCanTry(domain.getCanTry());
        po.setFormVersion(domain.getFormVersion());
        po.setIndustry(domain.getIndustry());
        po.setType(domain.getType());
        po.setPreview(domain.getPreview());
        po.setCover(domain.getCover());
        po.setIntroduce(domain.getIntroduce());
        po.setRecommend(domain.getRecommend());
        po.setBoutique(domain.getBoutique());
        po.setSelected(domain.getSelected());
        po.setUseMost(domain.getUseMost());
        po.setJustIn(domain.getJustIn());
        po.setInstallnum(domain.getInstallnum());
        po.setDescription(domain.getDescription());
        po.setMarketId(domain.getMarketId());
        po.setMenuTypeId(domain.getMenuTypeId());
        po.setMenuId(domain.getMenuId());
        po.setCreateUserName(domain.getCreateUserName());
        po.setPhoto(domain.getPhoto());
        po.setDataPeriod(domain.getDataPeriod());
        po.setValueType(domain.getValueType());
        po.setStraight(domain.getStraight());
        po.setOneField(domain.getOneField());
        po.setOneUnit(domain.getOneUnit());
        po.setWarningField(domain.getWarningField());
        po.setWarning(domain.getWarning());
        po.setTrend(domain.getTrend());
        po.setStatPeriod(domain.getStatPeriod());
        po.setCompose(domain.getCompose());
        po.setStartSwitch(domain.getStartSwitch());
        po.setComposeType(domain.getComposeType());
        po.setSpecifyData(domain.getSpecifyData());
        po.setRelevance(domain.getRelevance());
        po.setPersonalAnalysis(domain.getPersonalAnalysis());
        po.setDeptAnalysis(domain.getDeptAnalysis());
        po.setComposeUnit(domain.getComposeUnit());
        po.setLabel(domain.getLabel());
        po.setLightWarningSetting(domain.getLightWarningSetting());
        po.setDetailedDataFields(domain.getDetailedDataFields());
        po.setExportDetailedData(domain.getExportDetailedData());
        po.setRelatedProcess(domain.getRelatedProcess());
        po.setUserEfficiencyAnalysis(domain.getUserEfficiencyAnalysis());
        po.setDocumentsAnalysis(domain.getDocumentsAnalysis());
        po.setOneFieldName(domain.getOneFieldName());
        po.setDashboardDataMax(domain.getDashboardDataMax());
        po.setRiskWarning(domain.getRiskWarning());
        po.setWarningCycle(domain.getWarningCycle());
        po.setMonthlyCumulative(domain.getMonthlyCumulative());
        po.setAnnualCumulative(domain.getAnnualCumulative());
        po.setSelectDeptList(domain.getSelectDeptList());
        po.setDeptName(domain.getDeptName());
        po.setUserList(domain.getUserList());
        po.setDeptList(domain.getDeptList());
        po.setRoleList(domain.getRoleList());
        po.setFirstPrompt(domain.getFirstPrompt());
        po.setWarningPrompt(domain.getWarningPrompt());
        po.setRelatedPrompt(domain.getRelatedPrompt());
        po.setPersonPrompt(domain.getPersonPrompt());
        po.setUnitPrompt(domain.getUnitPrompt());
        po.setTrendPrompt(domain.getTrendPrompt());
        po.setDocumentsPrompt(domain.getDocumentsPrompt());
        po.setExportUserList(domain.getExportUserList());
        po.setExportUserName(domain.getExportUserName());
        po.setIfFollowWithInterest(domain.getIfFollowWithInterest());
        po.setPersonResponsible(domain.getPersonResponsible());
        po.setPersonResponsibleName(domain.getPersonResponsibleName());
        po.setResponsibleDepartment(domain.getResponsibleDepartment());
        po.setResponsibleDepartmentName(domain.getResponsibleDepartmentName());
        po.setComplianceValue(domain.getComplianceValue());
        po.setPercentageComplianceValue(domain.getPercentageComplianceValue());
        po.setLeiJi(domain.getLeiJi());
        po.setDangQI(domain.getDangQI());
        po.setTongBi(domain.getTongBi());
        po.setHuanBi(domain.getHuanBi());
        po.setHasChild(domain.getHasChild());
        po.setOnlinFromDisplayArea(domain.getOnlinFromDisplayArea());
        po.setOnlinFromUpdateArea(domain.getOnlinFromUpdateArea());
        po.setOnlinFromFixedColumnWidth(domain.getOnlinFromFixedColumnWidth());
        po.setSwitchAll(domain.getSwitchAll());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        po.setStatus(domain.getStatus());
        po.setPublishTime(domain.getPublishTime());
        po.setPublishBy(domain.getPublishBy());
        po.setPublishByName(domain.getPublishByName());
        po.setRemark(domain.getRemark());
        return po;
    }

    // ==================== 报表查询透传 ====================
    // 报表应用服务需要按白名单校验后的表名/字段名做动态查询，
    // 由仓储层持有 Mapper，应用层只面对端口。

    @Override
    public List<String> selectFormDataTables(String tableNamePattern) {
        return formDesignMapper.selectFormDataTables(tableNamePattern);
    }

    @Override
    public List<String> selectTableColumns(String tableName, String columnName) {
        return formDesignMapper.selectTableColumns(tableName, columnName);
    }

    @Override
    public List<Map<String, Object>> selectFormDetailData(List<String> tables, String selectFields, String userId,
                                                           String deptId, String startTime, String endTime, String period) {
        return formDesignMapper.selectFormDetailData(tables, selectFields, userId, deptId, startTime, endTime, period);
    }

    @Override
    public List<Map<String, Object>> selectFormCompositionData(List<String> tables, String field, String userId,
                                                                String deptId, String startTime, String endTime, String period,
                                                                List<String> specifyDataList) {
        return formDesignMapper.selectFormCompositionData(tables, field, userId, deptId, startTime, endTime, period, specifyDataList);
    }
}
