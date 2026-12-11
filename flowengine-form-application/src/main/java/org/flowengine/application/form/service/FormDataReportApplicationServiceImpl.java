package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.dto.*;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 迁移自 jeespring-formdesign 中的报表相关功能
 *
 * 组成分析功能
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 安全加固：添加SQL注入防护输入验证
 * 原因：防止SQL注入攻击，缓解SEC-C3风险
 * 实现：验证表名、字段名等输入，拒绝可疑输入
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormDataReportApplicationServiceImpl implements FormDataReportApplicationService {

    private final FormDesignRepository repository;

    @Value("${spring.datasource.name:}")
    private String databaseName;

    /**
     * SQL注入检测模式
     * 开发时间：2026-09-07
     * 作者：chenweihua
     */
    private static final Pattern SQL_INJECTION_PATTERN = Pattern.compile(
        "('.+--)|(;)|(\\b(SELECT|INSERT|UPDATE|DELETE|DROP|ALTER|CREATE|TRUNCATE|EXEC|UNION|OR|AND)\\b.*\\b(WHERE|FROM|INTO|SET|VALUES)\\b)",
        Pattern.CASE_INSENSITIVE
    );

    /**
     * 表名白名单：动态表单数据表一律以 fe_frm_ 开头（建表方 FormTableManagerService 的命名规则）。
     *
     * <p>原值是 {@code ^form_data_}，那是 MySQL 年代的旧命名，库里一张这样的表都没有，
     * 于是白名单会把所有合法表名判成非法、动态查询直接放弃。
     * 白名单是「校验服务端自己算出来的表名」，仍然必须保留——
     * 表名走 ${} 拼进 SQL，没有这道闸就是注入口。
     */
    private static final Pattern TABLE_NAME_PATTERN = Pattern.compile("^fe_frm_[a-z0-9_]{1,57}$");

    /**
     * 字段名白名单模式（仅允许字母、数字、下划线）
     * 开发时间：2026-09-07
     * 作者：chenweihua
     */
    private static final Pattern FIELD_NAME_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,49}$");

    /**
     * 用户ID白名单：该值会拼进引号内的过滤条件，只允许常规ID字符
     */
    private static final Pattern USER_ID_PATTERN = Pattern.compile("^[A-Za-z0-9_\\-]{1,64}$");

    /**
     * 部门ID白名单：该值不加引号直接拼进 IN 子查询，只允许数字
     */
    private static final Pattern DEPT_ID_PATTERN = Pattern.compile("^[0-9]{1,20}$");

    /**
     * 时间字面量白名单：yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss
     */
    private static final Pattern TIME_LITERAL_PATTERN =
            Pattern.compile("^[0-9]{4}-[0-9]{2}-[0-9]{2}([ T][0-9]{2}:[0-9]{2}(:[0-9]{2})?)?$");

    /**
     * 拼进引号内的字面量取值：禁止引号、反斜杠、分号与注释符，
     * 避免取值闭合条件后追加任意 SQL 片段
     */
    private static final Pattern LITERAL_VALUE_PATTERN = Pattern.compile("^[^'\\\\;]*$");

    /**
     * 校验拼进引号内的字面量取值是否安全
     */
    private static boolean isLiteralValueSafe(String value) {
        if (value == null) {
            return false;
        }
        return LITERAL_VALUE_PATTERN.matcher(value).matches()
                && !value.contains("--")
                && !value.contains("/*");
    }

    /**
     * 02，对应第1轮 M-14）：转义 LIKE 取值中的反斜杠、%、_，
     * 使通配符按字面匹配；配合 XML 中 LIKE ... ESCAPE '\\' 使用。
     */
    private static String escapeLikeLiteral(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 验证表名是否安全
     *
     * @param tableName 表名
     * @return true表示安全，false表示包含非法字符
     */
    private boolean isTableNameSafe(String tableName) {
        if (tableName == null || tableName.trim().isEmpty()) {
            return false;
        }
        
        if (!TABLE_NAME_PATTERN.matcher(tableName).matches()) {
            log.warn("[Security] 表名不符合规范: tableName={}", tableName);
            return false;
        }
        
        if (!isSqlInjectionSafe(tableName)) {
            return false;
        }
        
        return true;
    }

    /**
     * 验证字段名是否安全
     *
     * @param fieldName 字段名
     * @return true表示安全，false表示包含非法字符
     */
    private boolean isFieldNameSafe(String fieldName) {
        if (fieldName == null || fieldName.trim().isEmpty()) {
            return false;
        }
        
        if (!FIELD_NAME_PATTERN.matcher(fieldName).matches()) {
            log.warn("[Security] 字段名不符合规范: fieldName={}", fieldName);
            return false;
        }
        
        if (!isSqlInjectionSafe(fieldName)) {
            return false;
        }
        
        return true;
    }

    /**
     * SQL注入基础检测
     *
     * @param input 待验证的输入字符串
     * @return true表示安全，false表示包含SQL注入特征
     */
    private boolean isSqlInjectionSafe(String input) {
        if (input == null || input.trim().isEmpty()) {
            return false;
        }
        
        // 检查SQL注入模式
        if (SQL_INJECTION_PATTERN.matcher(input).find()) {
            log.warn("[Security] 检测到潜在SQL注入输入: input={}", input);
            return false;
        }
        
        // 检查特殊字符
        String[] dangerousChars = {"'", ";", "--", "/*", "*/", "xp_", "sp_"};
        for (String danger : dangerousChars) {
            if (input.contains(danger)) {
                log.warn("[Security] 检测到危险字符: char={}, input={}", danger, input);
                return false;
            }
        }
        
        return true;
    }

    @Override
    public List<Map<String, Object>> listReports(FormDataReportRequestDTO request, String userId) {
        try {
            List<FormDesign> list;
            int pageNo = request.getPageNo() != null ? request.getPageNo() : 1;
            int pageSize = request.getPageSize() != null ? request.getPageSize() : 10;
            // type=2 表示查询关注的表单
            if (request.getType() != null && request.getType() == 2) {
                list = repository.formDataReportListByUser(userId, request.getFormName(),
                    request.getPersonResponsible(), request.getFormGroupId(),
                    request.getResponsibleDepartment(), request.getRiskWarning(), pageNo, pageSize);
            } else {
                list = repository.formDataReportListAll(request.getFormName(),
                    request.getPersonResponsible(), request.getFormGroupId(),
                    request.getResponsibleDepartment(), request.getRiskWarning(), pageNo, pageSize);
            }
            
            // 获取用户关注的表单ID列表
            List<String> followFormIds = repository.findFollowFormIds(userId);
            Set<String> followSet = new HashSet<>(followFormIds);
            
            return list.stream().map(form -> {
                Map<String, Object> map = new HashMap<>();
                map.put("formId", form.getFormId());
                map.put("formName", form.getFormName());
                map.put("formGroupId", form.getFormGroup());
                map.put("formGroupName", form.getFormGroupName());
                map.put("riskWarning", form.getRiskWarning());
                map.put("personResponsibleName", form.getPersonResponsibleName());
                map.put("responsibleDepartmentName", form.getResponsibleDepartmentName());
                map.put("formVersion", form.getFormVersion());
                map.put("ifFollowWithInterest", followSet.contains(String.valueOf(form.getFormId())));
                map.put("startSwitch", form.getStartSwitch());
                map.put("dataPeriod", form.getDataPeriod());
                map.put("oneUnit", form.getOneUnit());
                map.put("warningCycle", form.getWarningCycle());
                map.put("percentageComplianceValue", form.getPercentageComplianceValue());
                return map;
            }).collect(Collectors.toList());
        } catch (Exception e) {
            log.error("查询报表列表失败", e);
        return Collections.emptyList();
        }
    }

    @Override
    public int countReports(FormDataReportRequestDTO request, String userId) {
        try {
            if (request.getType() != null && request.getType() == 2) {
                return repository.formDataReportListByUserCount(userId, request.getFormName(),
                    request.getPersonResponsible(), request.getFormGroupId(),
                    request.getResponsibleDepartment(), request.getRiskWarning());
            } else {
                return repository.formDataReportListAllCount(request.getFormName(),
                    request.getPersonResponsible(), request.getFormGroupId(),
                    request.getResponsibleDepartment(), request.getRiskWarning());
            }
        } catch (Exception e) {
            log.error("统计报表数量失败", e);
        return 0;
        }
    }

    @Override
    public FormDesign getIndicatorById(Integer id) {
        return repository.findById(id).orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveIndicatorConfig(IndicatorConfigRequestDTO config, String userId) {
        // 保存指标配置（预警阈值等）
        FormDesign form = repository.findById(config.getFormId())
            .orElseThrow(() -> new IllegalArgumentException("表单不存在"));
        
        // 更新预警相关配置
        String warningCycleStr = config.getWarningCycle();
        form.setWarningCycle(warningCycleStr != null && !warningCycleStr.isEmpty() ? Long.valueOf(warningCycleStr) : null);
        form.setRiskWarning(config.getRiskWarning());
        form.setWarning(config.getWarning());
        form.setLightWarningSetting(config.getLightWarningSetting());
        form.setUpdateBy(userId);
        
        repository.save(form);
        log.info("保存指标配置成功: formId={}, userId={}", config.getFormId(), userId);
    }

    @Override
    public List<FormDesignWarningDTO> getWarnings(Integer formId) {
        // 获取预警配置
        FormDesign form = repository.findById(formId).orElse(null);
        if (form == null) {
        return Collections.emptyList();
        }
        
        List<FormDesignWarningDTO> warnings = new ArrayList<>();
        if (form.getWarning() != null) {
            String[] warningFields = form.getWarning().split(",");
            for (String field : warningFields) {
                if (field != null && !field.isEmpty()) {
                    FormDesignWarningDTO dto = new FormDesignWarningDTO();
                    dto.setFormId(formId);
                    dto.setFieldName(field.trim());
                    dto.setWarningValue("");
                    warnings.add(dto);
                }
            }
        }
        return warnings;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleFollow(Integer formId, String userId) {
        try {
            // form_id 是 varchar 类型，需要转换
            String formIdStr = String.valueOf(formId);

            // 通过领域仓储翻转关注状态，避免应用层直连 Mapper
            boolean followed = repository.isFollowWithInterest(formIdStr, userId);
            boolean result = repository.toggleFollow(formIdStr, userId, !followed);
            log.info("切换表单关注: formId={}, userId={}, followed={}", formId, userId, result);
            return result;
        } catch (Exception e) {
            log.error("关注操作失败: formId={}, userId={}", formId, userId, e);
            throw new RuntimeException("关注操作失败: " + e.getMessage());
        }
    }

    @Override
    public IndicatorOverviewVO getIndicatorOverview(String formGroupId, Integer warningStatus, Integer type, String userId) {
        try {
            // 获取关注的表单数量
            int followCount = 0;
            if (userId != null) {
                // form_id 是 varchar 类型
                List<String> followFormIds = repository.findFollowFormIds(userId);
                followCount = followFormIds.size();
            }
            
            // 获取总数
            FormDesign query = new FormDesign();
            query.setFormGroup(formGroupId);
            List<FormDesign> forms = repository.findAll(query);
            
            int totalCount = forms.size();
            int normalCount = 0;
            int warningCount = 0;
            
            for (FormDesign form : forms) {
                if (form.getRiskWarning() != null && !form.getRiskWarning().isEmpty()) {
                    warningCount++;
                } else {
                    normalCount++;
                }
            }
            
            return IndicatorOverviewVO.builder()
                    .totalCount(totalCount)
                    .normalCount(normalCount)
                    .warningCount(warningCount)
                    .followCount(followCount)
                    .build();
        } catch (Exception e) {
            log.error("获取指标概览失败", e);
        return IndicatorOverviewVO.builder()
                .totalCount(0)
                .normalCount(0)
                .warningCount(0)
                .followCount(0)
                .build();
        }
    }

    @Override
    public IndicatorReportVO getIndicatorReport(Integer formId, String userId, String deptId, String startTime, String endTime) {
        try {
            FormDesign form = repository.findById(formId).orElse(null);
            if (form == null) {
                return null;
            }
            
            IndicatorReportVO report = new IndicatorReportVO();
            report.setFormId(formId);
            report.setFormName(form.getFormName());

            // form_id 是 varchar 类型
            // 获取关注的表单ID列表
            List<String> followFormIds = repository.findFollowFormIds(userId);
            report.setIfFollowWithInterest(followFormIds.contains(String.valueOf(formId)));
            
            // 根据数据周期设置默认时间范围
            String dataPeriod = form.getDataPeriod();
            if (dataPeriod == null) {
                dataPeriod = "month";
            }
            
            return report;
        } catch (Exception e) {
            log.error("获取指标报表失败: formId={}", formId, e);
            return null;
        }
    }

    @Override
    public boolean checkDataAuthority(Integer formId, String userId) {
        try {
            FormDesign form = repository.findById(formId).orElse(null);
            if (form == null) {
                return false;
            }
            
            // 三类授权名单都没配 = 公开表单，全员可见（用户 2026-12-11 决议）。
            // 这与「配了名单就必须命中」是两种不同状态，不能混：
            // 早先这里写 return true 且不看名单，等于配了名单也照样全员可见（越权）；
            // 上一轮改成一律 return false，又把未配名单的公开表单误锁成仅管理员可见。
            // 正确口径是「未配则公开、配了则按名单」。
            boolean noUserList = isBlankList(form.getUserList());
            boolean noDeptList = isBlankList(form.getDeptList());
            boolean noRoleList = isBlankList(form.getRoleList());
            if (noUserList && noDeptList && noRoleList) {
                return true;
            }

            // 检查用户列表（与部门/角色同用整词匹配，避免 " 123" 这类带空白条目口径不一）
            if (containsToken(form.getUserList(), userId)) {
                return true;
            }
            
            // 部门维度：form_design.dept_list 存的是授权部门 ID 列表
            Long deptId = LoginHelper.getDeptId();
            if (deptId != null && containsToken(form.getDeptList(), String.valueOf(deptId))) {
                return true;
            }

            // 角色维度：form_design.role_list 存的是授权角色 ID 列表
            LoginUser loginUser = currentLoginUser();
            if (loginUser != null && loginUser.getRoles() != null) {
                for (RoleDTO role : loginUser.getRoles()) {
                    if (role != null && role.getRoleId() != null
                            && containsToken(form.getRoleList(), String.valueOf(role.getRoleId()))) {
                        return true;
                    }
                }
            }

            // 名单已配置但三类都没命中 → 拒绝。
            // 不能退回恒放行：那等于把「谁能看这张报表」的开关取消，
            // 任何登录用户传任意 formId 都能拉到全量业务数据。
            return false;
        } catch (Exception e) {
            log.error("检查数据权限失败: formId={}, userId={}", formId, userId, e);
            return false;
        }
    }

    /**
     * 名单是否视为「未配置」。
     *
     * <p>只判 null/空串不够：库里可能是 {@code " "} 或 {@code ",,"} 这类脏值，
     * 若把它们当成「已配置」，公开表单会被误锁成仅管理员可见。
     * 判据是「有没有任何一个非空条目」。
     */
    static boolean isBlankList(String csv) {
        if (csv == null || csv.isBlank()) {
            return true;
        }
        for (String token : csv.split(",")) {
            if (!token.isBlank()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 逗号分隔的授权名单整词匹配。
     *
     * <p>不能用 String.contains：role_list 存 "112,3" 时，判断 "12" 是否有权限
     * 会因为子串命中而误放行。
     */
    static boolean containsToken(String csv, String value) {
        if (csv == null || csv.isBlank() || value == null) {
            return false;
        }
        for (String token : csv.split(",")) {
            if (token.trim().equals(value.trim())) {
                return true;
            }
        }
        return false;
    }

    /** 取当前登录用户；无上下文（定时任务等）时返回 null，由调用方按未授权处理。 */
    private LoginUser currentLoginUser() {
        try {
            return LoginHelper.getLoginUser();
        } catch (Exception e) {
            log.debug("无登录上下文，跳过部门/角色维度判定");
            return null;
        }
    }

    @Override
    public FormDataReportVO getFormDataReport(Integer formId, String userId, String deptId, String startTime, String endTime) {
        try {
            FormDesign form = repository.findById(formId).orElse(null);
            if (form == null) {
                return null;
            }
            
            FormDataReportVO vo = new FormDataReportVO();
            vo.setFormId(formId);
            vo.setFormName(form.getFormName());
            vo.setFormVersion(form.getFormVersion());
            vo.setDataPeriod(form.getDataPeriod());
            vo.setOneField(form.getOneField());
            vo.setOneUnit(form.getOneUnit());
            vo.setRiskWarning(form.getRiskWarning());
            vo.setWarningCycle(form.getWarningCycle() != null ? Long.valueOf(form.getWarningCycle()) : null);
            vo.setDataCount(0L);
            vo.setHasExportDetailsButton(true);

            // form_id 是 varchar 类型
            // 获取关注的表单ID列表
            List<String> followFormIds = repository.findFollowFormIds(userId);
            vo.setIfFollowWithInterest(followFormIds.contains(String.valueOf(formId)));
            
            return vo;
        } catch (Exception e) {
            log.error("获取表单数据报表失败: formId={}", formId, e);
            return null;
        }
    }

    @Override
    public List<FormDesign> getReportsByFormId(String userId, Integer formId) {
        try {
            FormDesign form = repository.findById(formId).orElse(null);
            if (form == null) {
                return Collections.emptyList();
            }
            return Collections.singletonList(form);
        } catch (Exception e) {
            log.error("根据表单ID获取报表失败: formId={}", formId, e);
        return Collections.emptyList();
        }
    }

    @Override
    public FormDetailDataVO getFormDetailData(Integer formId, String userId, String deptId, String startTime, String endTime) {
        FormDetailDataVO result = FormDetailDataVO.builder()
                .column(new ArrayList<>())
                .data(new ArrayList<>())
                .total(0L)
                .build();

        try {
            FormDesign form = repository.findById(formId).orElse(null);
            if (form == null) {
                log.warn("表单明细数据查询失败: 表单不存在, formId={}", formId);
                return result;
            }

            // 获取明细字段配置
            String detailedDataFields = form.getDetailedDataFields();
            if (detailedDataFields == null || detailedDataFields.isEmpty()) {
                log.info("表单未配置明细字段, formId={}", formId);
                return result;
            }

            // 获取表单内容(字段定义)
            String formContent = repository.getFormContent(formId, form.getFormVersion());

            // 安全加固：以下过滤值都会拼进 SQL，先过白名单再拼接。
            // 校验失败直接返回空结果，而不是跳过过滤条件，否则反而扩大了数据可见范围
            if ((userId != null && !userId.isEmpty() && !USER_ID_PATTERN.matcher(userId).matches())
                    || (deptId != null && !deptId.isEmpty() && !DEPT_ID_PATTERN.matcher(deptId).matches())
                    || (startTime != null && !startTime.isEmpty()
                        && (!TIME_LITERAL_PATTERN.matcher(startTime).matches()
                            || endTime == null || !TIME_LITERAL_PATTERN.matcher(endTime).matches()))) {
                log.warn("[Security] 明细查询过滤参数未通过校验，拒绝查询: userId={}, deptId={}, startTime={}",
                        userId, deptId, startTime);
                return result;
            }

            // 过滤值不再拼进 SQL，改为参数化查询的入参。
            // 数据周期（year/season/month/week/day）作为 period 参数传给 Mapper。
            String period = null;
            if (startTime == null || startTime.isEmpty()) {
                String dataPeriod = form.getDataPeriod();
                if (dataPeriod != null && !dataPeriod.isEmpty()) {
                    period = switch (dataPeriod) {
                        case "year", "season", "month", "week", "day" -> dataPeriod;
                        default -> null;
                    };
                }
            }
            String userIdParam = (userId != null && !userId.isEmpty()) ? userId : null;
            String deptIdParam = (deptId != null && !deptId.isEmpty()) ? deptId : null;
            String startTimeParam = (startTime != null && !startTime.isEmpty()) ? startTime : null;
            String endTimeParam = (endTime != null && !endTime.isEmpty()) ? endTime : null;

            // 解析明细字段配置
            String[] fieldArray = detailedDataFields.replace("[", "").replace("]", "").split(",");

            // 构建列配置
            List<Map<String, Object>> columnList = new ArrayList<>();
            if (formContent != null && !formContent.isEmpty()) {
                Map<String, String> fieldLabelMap = extractFieldLabels(formContent);
                for (String field : fieldArray) {
                    String fieldName = field.replace("\"", "").trim();
                    Map<String, Object> column = new HashMap<>();
                    column.put(fieldName, fieldLabelMap.getOrDefault(fieldName, fieldName));
                    columnList.add(column);
                }
            }
            result.setColumn(columnList);

            // 构建查询字段列表
            StringBuilder selectFields = new StringBuilder();
            for (int i = 0; i < fieldArray.length; i++) {
                if (i > 0) selectFields.append(", ");
                String fieldName = fieldArray[i].replace("\"", "").trim();
                
                // 开发时间：2026-09-07
                // 作者：chenweihua
                // 安全加固：验证字段名安全性
                if (!isFieldNameSafe(fieldName)) {
                    log.warn("[Security] 字段名包含非法字符，拒绝查询: fieldName={}", fieldName);
                    return result;
                }
                
                // 标识符二次防护：字段名已过白名单校验，这里包引号避免与保留字冲突或被误解析成片段。
                // 用双引号而非 MySQL 反引号：实测 PostgreSQL 18.6 上反引号是
                // syntax error at or near "`"，双引号才是 PG 的标识符引用。
                // 注意 PG 双引号标识符大小写敏感，动态表列名由建表链路统一小写，
                // 上方 replace("\"","") 已剔除入参自带的引号，不会拼出非法标识符。
                selectFields.append("\"").append(fieldName).append("\"");
            }

            // 查询该表单对应的所有数据表。
            // 原先拼 LIKE 'form_data_%_{formId}_{version}' 去 information_schema 找表，
            // 而动态表单数据的真实落点是 fe_frm_fd_{formId}_v{version}（见登记表
            // fe_frm_physical_table 的 16 条记录），form_data_* 前缀全库 0 张表，
            // 结果就是报表永远查到 0 张表、永远返回「成功的空数据」。
            String formKey = "fd_" + formId;
            List<String> tables = repository.selectFormDataTables(formKey, form.getFormVersion());

            if (tables == null || tables.isEmpty()) {
                log.info("表单明细数据查询: 未找到已登记的表单数据表, formKey={}, version={}",
                        formKey, form.getFormVersion());
                return result;
            }

            // 开发时间：2026-09-07
            // 作者：chenweihua
            // 安全加固：验证表名安全性
            for (String tableName : tables) {
                if (!isTableNameSafe(tableName)) {
                    log.warn("[Security] 表名包含非法字符，拒绝查询: tableName={}", tableName);
                    return result;
                }
            }

            // 改为参数化查询，多表 UNION ALL 由 Mapper XML 负责，
            // 表名与字段名均已通过白名单校验，过滤值走 #{} 预编译，不再拼接 SQL 字符串。
            List<Map<String, Object>> dataList = repository.selectFormDetailData(
                    tables, selectFields.toString(), userIdParam, deptIdParam, startTimeParam, endTimeParam, period);
            result.setData(dataList);
            result.setTotal((long) dataList.size());

            log.info("表单明细数据查询完成: formId={}, 数据条数={}", formId, dataList.size());
        } catch (Exception e) {
            log.error("表单明细数据查询异常: formId={}", formId, e);
        }

        return result;
    }

    /**
     * 导出表单明细数据到Excel
     */
    @Override
    public void exportFormDetailData(Integer formId, String userId, String deptId, String startTime, String endTime, jakarta.servlet.http.HttpServletResponse response) {
        try {
            // 获取明细数据
            FormDetailDataVO detailData = getFormDetailData(formId, userId, deptId, startTime, endTime);

            if (detailData.getData() == null || detailData.getData().isEmpty()) {
                throw new RuntimeException("没有可导出的数据");
            }

            // 获取表单信息
            FormDesign form = repository.findById(formId).orElse(null);
            String formName = form != null ? form.getFormName() : "表单数据";

            // 构建Excel数据
            List<Map<String, Object>> dataList = detailData.getData();
            List<Map<String, Object>> columnList = detailData.getColumn();

            // 设置响应头
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            String fileName = java.net.URLEncoder.encode(formName + "_明细数据", "UTF-8");
            response.setHeader("Content-Disposition", "attachment;filename=" + fileName + ".xlsx");

            // 使用 FastExcel 导出
            try (java.io.OutputStream out = response.getOutputStream()) {

                // 构建表头
                List<String> headers = new ArrayList<>();
                List<String> headerKeys = new ArrayList<>();
                for (Map<String, Object> col : columnList) {
                    for (Map.Entry<String, Object> entry : col.entrySet()) {
                        headers.add(entry.getValue() != null ? entry.getValue().toString() : entry.getKey());
                        headerKeys.add(entry.getKey());
                    }
                }

                // 写入Excel
                List<List<String>> headList = headers.stream()
                        .map(h -> Collections.singletonList(h))
                        .toList();
                cn.idev.excel.FastExcel.write(out)
                        .head(headList)
                        .sheet(formName + "_明细数据")
                        .doWrite(dataList.stream().map(row -> {
                            List<Object> rowData = new ArrayList<>();
                            for (String key : headerKeys) {
                                rowData.add(row.get(key));
                            }
                            return rowData;
                        }).toList());
            }

            log.info("导出表单明细数据成功: formId={}, formName={}", formId, formName);
        } catch (Exception e) {
            log.error("导出表单明细数据失败: formId={}", formId, e);
            throw new RuntimeException("导出失败: " + e.getMessage());
        }
    }

    /**
     * 从表单内容中提取字段标签映射
     */
    private Map<String, String> extractFieldLabels(String formContent) {
        Map<String, String> result = new HashMap<>();
        try {
            // 简单解析column数组
            int columnIndex = formContent.indexOf("\"column\"");
            if (columnIndex < 0) return result;

            String columnSection = formContent.substring(columnIndex);
            int start = columnSection.indexOf("[{");
            int end = columnSection.lastIndexOf("}]");
            if (start < 0 || end < 0) return result;

            String columns = columnSection.substring(start, end + 2);

            // 解析每个字段对象
            int pos = 0;
            while ((pos = columns.indexOf("\"prop\"", pos)) >= 0) {
                int braceStart = columns.lastIndexOf("{", pos);
                int braceEnd = columns.indexOf("}", pos);
                if (braceStart >= 0 && braceEnd > braceStart) {
                    String obj = columns.substring(braceStart, braceEnd + 1);

                    // 提取 prop 和 label
                    String prop = extractJsonValue(obj, "prop");
                    String label = extractJsonValue(obj, "label");

                    if (prop != null && !prop.isEmpty()) {
                        result.put(prop, label != null ? label : prop);
                    }
                }
                pos++;
            }
        } catch (Exception e) {
            log.debug("提取字段标签失败: {}", e.getMessage());
        }
        return result;
    }

    /**
     * 从JSON字符串中提取指定键的值
     */
    private String extractJsonValue(String jsonStr, String key) {
        try {
            String keyPattern = "\"" + key + "\"";
            int keyPos = jsonStr.indexOf(keyPattern);
            if (keyPos < 0) return null;

            int valueStart = jsonStr.indexOf("\"", keyPos + keyPattern.length());
            if (valueStart < 0) return null;

            int valueEnd = jsonStr.indexOf("\"", valueStart + 1);
            if (valueEnd < 0) return null;

            return jsonStr.substring(valueStart + 1, valueEnd);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveWarnings(Integer formId, List<FormDesignWarningDTO> warnings, String userId) {
        try {
            FormDesign form = repository.findById(formId)
                .orElseThrow(() -> new IllegalArgumentException("表单不存在"));

            // 保存预警配置
            if (warnings != null && !warnings.isEmpty()) {
                StringBuilder warningFields = new StringBuilder();
                for (int i = 0; i < warnings.size(); i++) {
                    if (i > 0) warningFields.append(",");
                    warningFields.append(warnings.get(i).getFieldName());
                }
                form.setWarning(warningFields.toString());
            }

            form.setUpdateBy(userId);
            repository.save(form);
            log.info("保存预警设置成功: formId={}, count={}", formId, warnings.size());
        } catch (Exception e) {
            log.error("保存预警设置失败: formId={}", formId, e);
            throw new RuntimeException("保存预警设置失败: " + e.getMessage());
        }
    }

    /**
     * 实现表单数据组成分析
     * 根据表单配置中的compose字段定义的分组规则，对表单填报数据进行统计分析
     * 支持按数据周期(年/季/月/周/日)过滤，支持按用户/部门过滤
     *
     * 迁移自 jeespring-formdesign FormDesignService.formDataCompositionAnalysis
     */
    @Override
    public List<List<CompositionAnalysisVO>> formDataCompositionAnalysis(Integer formId, String userId, String deptId, String startTime, String endTime) {
        List<List<CompositionAnalysisVO>> result = new ArrayList<>();

        try {
            FormDesign design = repository.findById(formId).orElse(null);
            if (design == null) {
                log.warn("组成分析失败: 表单不存在, formId={}", formId);
                return result;
            }

            // 安全加固：以下过滤值都会拼进 SQL，先过白名单再拼接。
            // 校验失败直接返回空结果，而不是跳过过滤条件，否则反而扩大了数据可见范围
            if ((userId != null && !userId.isEmpty() && !USER_ID_PATTERN.matcher(userId).matches())
                    || (deptId != null && !deptId.isEmpty() && !DEPT_ID_PATTERN.matcher(deptId).matches())
                    || (startTime != null && !startTime.isEmpty()
                        && (!TIME_LITERAL_PATTERN.matcher(startTime).matches()
                            || endTime == null || !TIME_LITERAL_PATTERN.matcher(endTime).matches()))) {
                log.warn("[Security] 组成分析过滤参数未通过校验，拒绝查询: userId={}, deptId={}, startTime={}",
                        userId, deptId, startTime);
                return result;
            }

            // 过滤值改为参数化入参，不再拼接 SQL 字符串
            String period = null;
            if (startTime == null || startTime.isEmpty()) {
                String dataPeriod = design.getDataPeriod();
                if (dataPeriod != null && !dataPeriod.isEmpty()) {
                    period = switch (dataPeriod) {
                        case "year", "season", "month", "week", "day" -> dataPeriod;
                        default -> null;
                    };
                }
            }
            String userIdParam = (userId != null && !userId.isEmpty()) ? userId : null;
            String deptIdParam = (deptId != null && !deptId.isEmpty()) ? deptId : null;
            String startTimeParam = (startTime != null && !startTime.isEmpty()) ? startTime : null;
            String endTimeParam = (endTime != null && !endTime.isEmpty()) ? endTime : null;

            // 获取表单内容(字段定义)
            String formContent = repository.getFormContent(formId, design.getFormVersion());
            
            // 获取组成配置
            String compose = design.getCompose();
            if (compose == null || compose.isEmpty()) {
                log.info("组成分析: 表单未配置compose字段, formId={}", formId);
                return result;
            }

            // 解析compose配置
            List<Map<String, Object>> composeList = parseCompose(compose);
            if (composeList == null || composeList.isEmpty()) {
                return result;
            }

            // 查询该表单对应的所有数据表，同上改走登记表
            String composeFormKey = "fd_" + formId;
            List<String> tables = repository.selectFormDataTables(composeFormKey, design.getFormVersion());

            if (tables == null || tables.isEmpty()) {
                log.info("组成分析: 未找到已登记的表单数据表, formKey={}, version={}",
                        composeFormKey, design.getFormVersion());
                return result;
            }

            // 对每个compose配置项进行分析
            for (Map<String, Object> composeItem : composeList) {
                String field = (String) composeItem.get("field");
                String composeType = (String) composeItem.get("composeType");
                String specifyData = (String) composeItem.get("specifyData");
                String unit = (String) composeItem.get("unit");
                String type = (String) composeItem.get("type");
                String prompt = (String) composeItem.get("prompt");

                if (field == null || field.isEmpty()) {
                    continue;
                }
                // 安全加固：field 会拼进 SELECT 与 LIKE 条件，必须限定为合法标识符。
                // L-08/M-12）：改用 isFieldNameSafe，
                // 在标识符正则之外再叠加注入特征/危险字符校验
                if (!isFieldNameSafe(field)) {
                    log.warn("[Security] 组成分析字段非法，跳过该配置项: field={}", field);
                    continue;
                }

                // 构建指定数据筛选值（ F-02：值改为 #{} 预编译，逐项白名单校验保留）
                List<String> specifyDataList = null;
                if ("1".equals(composeType) && specifyData != null && !specifyData.isEmpty()) {
                    String[] splitData = specifyData.split(",");
                    // 安全加固：指定数据原会被拼进 LIKE '%...%'，逐项校验，
                    // 发现引号等危险字符即跳过该配置项，防止闭合条件后追加 SQL
                    boolean literalSafe = true;
                    for (String dataItem : splitData) {
                        if (!isLiteralValueSafe(dataItem.trim())) {
                            literalSafe = false;
                            break;
                        }
                    }
                    if (!literalSafe) {
                        log.warn("[Security] 组成分析指定数据包含非法字符，跳过该配置项: field={}", field);
                        continue;
                    }
                    if (splitData.length > 0) {
                        // M-14）：取值走 #{} 预编译，
                        // 并转义 %/_ 通配符，配合 XML 的 ESCAPE '\\' 按字面匹配
                        specifyDataList = Arrays.stream(splitData)
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .map(FormDataReportApplicationServiceImpl::escapeLikeLiteral)
                                .collect(Collectors.toList());
                    }
                }

                // 筛选出确实包含该字段的数据表，参数化一次查询
                List<String> fieldTables = new ArrayList<>();
                for (String tableName : tables) {
                    // 安全加固：表名会拼进 ${tableName}，虽来自 information_schema，
                    // 仍按标识符白名单再校验一次，避免上游模式变更后出现拼接面
                    if (!isTableNameSafe(tableName)) {
                        log.warn("[Security] 组成分析表名非法，跳过: tableName={}", tableName);
                        continue;
                    }
                    // 检查该表中是否存在该字段
                    List<String> columnExists = repository.selectTableColumns(tableName, field);
                    if (columnExists == null || columnExists.isEmpty()) {
                        continue;
                    }
                    fieldTables.add(tableName);
                }

                if (fieldTables.isEmpty()) {
                    continue;
                }

                // 执行查询获取分组统计结果
                List<Map<String, Object>> queryResult = repository.selectFormCompositionData(
                        fieldTables, field, userIdParam, deptIdParam, startTimeParam, endTimeParam,
                        period, specifyDataList);
                    
                    // 转换为VO并设置字段名称
                    List<CompositionAnalysisVO> itemList = new ArrayList<>();
                    for (Map<String, Object> row : queryResult) {
                        CompositionAnalysisVO vo = CompositionAnalysisVO.builder()
                            .columnName(row.get("columnName") != null ? row.get("columnName").toString() : "")
                            .num(row.get("num") != null ? ((Number) row.get("num")).intValue() : 0)
                            .unit(unit)
                            .type(type)
                            .prompt(prompt)
                            .build();
                        
                        // 根据字段类型转换列名
                        if (formContent != null && !formContent.isEmpty()) {
                            String labelName = getFieldLabel(formContent, field, type);
                            vo.setFieldName(labelName);
                        }
                        
                        itemList.add(vo);
                    }
                    result.add(itemList);
            }
            
            log.info("组成分析完成: formId={}, 分组数={}", formId, result.size());
        } catch (Exception e) {
            log.error("组成分析异常: formId={}", formId, e);
        }
        
        return result;
    }

    /**
     * 解析compose JSON配置
     */
    private List<Map<String, Object>> parseCompose(String compose) {
        try {
            // 使用简单的JSON解析
            List<Map<String, Object>> result = new ArrayList<>();
            // 移除数组括号
            String jsonStr = compose.trim();
            if (jsonStr.startsWith("[")) {
                jsonStr = jsonStr.substring(1);
            }
            if (jsonStr.endsWith("]")) {
                jsonStr = jsonStr.substring(0, jsonStr.length() - 1);
            }
            
            // 分割每个对象
            int braceCount = 0;
            int start = -1;
            for (int i = 0; i < jsonStr.length(); i++) {
                char c = jsonStr.charAt(i);
                if (c == '{') {
                    if (braceCount == 0) start = i;
                    braceCount++;
                } else if (c == '}') {
                    braceCount--;
                    if (braceCount == 0 && start >= 0) {
                        String objStr = jsonStr.substring(start, i + 1);
                        Map<String, Object> item = parseJsonObject(objStr);
                        if (item != null) {
                            result.add(item);
                        }
                        start = -1;
                    }
                }
            }
            return result;
        } catch (Exception e) {
            log.error("解析compose配置失败: {}", compose, e);
            return Collections.emptyList();
        }
    }

    /**
     * 简单JSON对象解析
     */
    private Map<String, Object> parseJsonObject(String jsonStr) {
        try {
            Map<String, Object> result = new HashMap<>();
            // 移除首尾大括号
            String content = jsonStr.trim();
            if (content.startsWith("{")) content = content.substring(1);
            if (content.endsWith("}")) content = content.substring(0, content.length() - 1);
            
            // 解析键值对
            int i = 0;
            while (i < content.length()) {
                // 找键
                while (i < content.length() && Character.isWhitespace(content.charAt(i))) i++;
                if (i >= content.length()) break;
                
                if (content.charAt(i) != '"') {
                    i++;
                    continue;
                }
                i++; // 跳过开始引号
                
                int keyStart = i;
                while (i < content.length() && content.charAt(i) != '"') i++;
                String key = content.substring(keyStart, i);
                i++; // 跳过结束引号
                
                // 跳过冒号和空格
                while (i < content.length() && (content.charAt(i) == ':' || Character.isWhitespace(content.charAt(i)))) i++;
                if (i >= content.length()) break;
                
                // 获取值
                Object value = null;
                if (content.charAt(i) == '"') {
                    i++; // 跳过开始引号
                    int valueStart = i;
                    while (i < content.length() && content.charAt(i) != '"') i++;
                    value = content.substring(valueStart, i);
                    i++; // 跳过结束引号
                } else if (content.charAt(i) == '{' || content.charAt(i) == '[') {
                    // 跳过嵌套结构
                    int braceCount = 1;
                    int nestedStart = i;
                    i++;
                    while (i < content.length() && braceCount > 0) {
                        if (content.charAt(i) == '{' || content.charAt(i) == '[') braceCount++;
                        else if (content.charAt(i) == '}' || content.charAt(i) == ']') braceCount--;
                        i++;
                    }
                    value = content.substring(nestedStart, i);
                } else {
                    int valueStart = i;
                    while (i < content.length() && content.charAt(i) != ',' && content.charAt(i) != '}') i++;
                    value = content.substring(valueStart, i).trim();
                }
                
                result.put(key, value);
                
                // 跳过逗号和空格
                while (i < content.length() && (content.charAt(i) == ',' || Character.isWhitespace(content.charAt(i)))) i++;
            }
            return result;
        } catch (Exception e) {
            log.error("解析JSON对象失败: {}", jsonStr, e);
            return null;
        }
    }

    /**
     * 根据字段名从表单内容中获取标签名称
     */
    private String getFieldLabel(String formContent, String field, String type) {
        try {
            // 简单解析column数组获取label
            int columnIndex = formContent.indexOf("\"column\"");
            if (columnIndex < 0) return field;
            
            String columnSection = formContent.substring(columnIndex);
            int start = columnSection.indexOf("[{");
            int end = columnSection.lastIndexOf("}]");
            if (start < 0 || end < 0) return field;
            
            String columns = columnSection.substring(start + 1, end + 1);
            
            // 查找对应prop的label
            int pos = 0;
            while ((pos = columns.indexOf("\"prop\"", pos)) >= 0) {
                int braceStart = columns.lastIndexOf("{", pos);
                int braceEnd = columns.indexOf("}", pos);
                if (braceStart >= 0 && braceEnd > braceStart) {
                    String obj = columns.substring(braceStart, braceEnd + 1);
                    if (obj.contains("\"" + field + "\"")) {
                        int labelPos = obj.indexOf("\"label\"");
                        if (labelPos >= 0) {
                            int labelValueStart = obj.indexOf("\"", labelPos + 7);
                            int labelValueEnd = obj.indexOf("\"", labelValueStart + 1);
                            if (labelValueStart >= 0 && labelValueEnd > labelValueStart) {
                                return obj.substring(labelValueStart + 1, labelValueEnd);
                            }
                        }
                    }
                }
                pos++;
            }
        } catch (Exception e) {
            log.debug("获取字段标签失败: field={}", field, e);
        }
        return field;
    }

}
