package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.dto.*;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.infrastructure.form.mapper.FormDesignMapper;
import org.flowengine.infrastructure.form.mapper.FormFollowMapper;
import org.flowengine.infrastructure.form.persistence.FormFollowPO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 20260402-表单数据报表应用服务实现
 * 迁移自 jeespring-formdesign 中的报表相关功能
 * 
 * 20260605-实现100%功能对齐：组成分析功能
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
    private final FormDesignMapper formDesignMapper;
    private final FormFollowMapper formFollowMapper;

    // 20260605-陈伟华-数据库名称，从配置读取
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
     * 表名白名单模式（仅允许form_data_开头的表名）
     * 开发时间：2026-09-07
     * 作者：chenweihua
     */
    private static final Pattern TABLE_NAME_PATTERN = Pattern.compile("^form_data_[a-zA-Z0-9_]{1,50}$");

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
     * 验证字段列表是否安全
     * 
     * @param selectFields 字段列表（逗号分隔）
     * @return true表示安全，false表示包含非法字段
     */
    private boolean isSelectFieldsSafe(String selectFields) {
        if (selectFields == null || selectFields.trim().isEmpty()) {
            return false;
        }
        
        String[] fields = selectFields.split(",");
        for (String field : fields) {
            String trimmedField = field.trim();
            if (!isFieldNameSafe(trimmedField)) {
                log.warn("[Security] 字段列表包含非法字段: field={}", trimmedField);
                return false;
            }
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
            List<String> followFormIds = formFollowMapper.selectFormIdsByUserId(userId);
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
            // 20260605-陈伟华-数据库中 form_id 是 varchar 类型，需要转换
            String formIdStr = String.valueOf(formId);

            // 检查是否已关注
            Integer exists = formFollowMapper.existsByFormIdAndUserId(formIdStr, userId);
            if (exists != null && exists > 0) {
                // 取消关注
                formFollowMapper.deleteByFormIdAndUserId(formIdStr, userId);
                log.info("取消关注表单: formId={}, userId={}", formId, userId);
                return false;
            } else {
                // 添加关注
                FormFollowPO follow = new FormFollowPO();
                follow.setFormId(formIdStr);
                follow.setUserId(userId);
                follow.setCreateBy(userId);
                formFollowMapper.insert(follow);
                log.info("添加关注表单: formId={}, userId={}", formId, userId);
                return true;
            }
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
                // 20260605-陈伟华-数据库中 form_id 是 varchar 类型
                List<String> followFormIds = formFollowMapper.selectFormIdsByUserId(userId);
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

            // 20260605-陈伟华-数据库中 form_id 是 varchar 类型
            // 获取关注的表单ID列表
            List<String> followFormIds = formFollowMapper.selectFormIdsByUserId(userId);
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
            
            // 检查用户列表
            if (form.getUserList() != null && !form.getUserList().isEmpty()) {
                List<String> userList = Arrays.asList(form.getUserList().split(","));
                if (userList.contains(userId)) {
        return true;
                }
            }
            
            // TODO: 还需要检查部门、角色权限
            return true; // 默认有权限
        } catch (Exception e) {
            log.error("检查数据权限失败: formId={}, userId={}", formId, userId, e);
            return false;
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

            // 20260605-陈伟华-数据库中 form_id 是 varchar 类型
            // 获取关注的表单ID列表
            List<String> followFormIds = formFollowMapper.selectFormIdsByUserId(userId);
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

            // 构建用户过滤条件
            String userCondition = "";
            if (userId != null && !userId.isEmpty()) {
                userCondition = " AND BEGINUSER = '" + userId + "'";
            }

            // 构建部门过滤条件
            String deptCondition = "";
            if (deptId != null && !deptId.isEmpty()) {
                deptCondition = " AND BEGINUSER IN (SELECT user_id FROM sys_user WHERE dept_id = " + deptId + ")";
            }

            // 构建时间过滤条件
            String timeCondition = "";
            String periodCondition = "";

            if (startTime != null && !startTime.isEmpty()) {
                timeCondition = " AND BEGINTIME BETWEEN '" + startTime + "' AND '" + endTime + "'";
            } else {
                // 使用数据周期配置的默认条件
                String dataPeriod = form.getDataPeriod();
                if (dataPeriod != null && !dataPeriod.isEmpty()) {
                    switch (dataPeriod) {
                        case "year":
                            periodCondition = " AND YEAR(BEGINTIME) = YEAR(CURDATE())";
                            break;
                        case "season":
                            periodCondition = " AND QUARTER(BEGINTIME) = QUARTER(NOW()) AND YEAR(BEGINTIME) = YEAR(NOW())";
                            break;
                        case "month":
                            periodCondition = " AND MONTH(BEGINTIME) = MONTH(NOW()) AND YEAR(BEGINTIME) = YEAR(NOW())";
                            break;
                        case "week":
                            periodCondition = " AND WEEK(BEGINTIME) = WEEK(NOW()) AND YEAR(BEGINTIME) = YEAR(NOW())";
                            break;
                        case "day":
                            periodCondition = " AND DAY(BEGINTIME) = DAY(CURDATE()) AND YEAR(BEGINTIME) = YEAR(NOW())";
                            break;
                    }
                }
            }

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
                
                selectFields.append(fieldName);
            }

            // 查询该表单对应的所有数据表
            String tableNamePattern = "form_data_%_" + formId + "_" + form.getFormVersion();
            List<String> tables = formDesignMapper.selectFormDataTables(tableNamePattern);

            if (tables == null || tables.isEmpty()) {
                log.info("表单明细数据查询: 未找到表单数据表, pattern={}", tableNamePattern);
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

            // 构建SQL查询 - UNION ALL 合并所有表的数据
            StringBuilder sql = new StringBuilder();
            for (int i = 0; i < tables.size(); i++) {
                String tableName = tables.get(i);

                if (i == 0) {
                    sql.append("SELECT ").append(selectFields).append(" FROM ").append(tableName).append(" WHERE 1=1 ");
                    sql.append(userCondition).append(deptCondition);
                    if (startTime != null && !startTime.isEmpty()) {
                        sql.append(timeCondition);
                    } else {
                        sql.append(periodCondition);
                    }
                } else {
                    sql.append(" UNION ALL SELECT ").append(selectFields).append(" FROM ").append(tableName).append(" WHERE 1=1 ");
                    sql.append(userCondition).append(deptCondition);
                    if (startTime != null && !startTime.isEmpty()) {
                        sql.append(timeCondition);
                    } else {
                        sql.append(periodCondition);
                    }
                }
            }

            // 执行查询获取明细数据
            List<Map<String, Object>> dataList = executeDetailQuery(sql.toString());
            result.setData(dataList);
            result.setTotal((long) dataList.size());

            log.info("表单明细数据查询完成: formId={}, 数据条数={}", formId, dataList.size());
        } catch (Exception e) {
            log.error("表单明细数据查询异常: formId={}", formId, e);
        }

        return result;
    }

    /**
     * 20260605-陈伟华-导出表单明细数据到Excel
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
     * 20260605-陈伟华-从表单内容中提取字段标签映射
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
     * 20260605-陈伟华-从JSON字符串中提取指定键的值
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

    /**
     * 20260605-陈伟华-执行明细数据SQL查询
     * 
     * 开发时间：2026-09-07
     * 作者：chenweihua
     * 安全加固：添加SQL执行前的验证
     * 原因：防止SQL注入攻击，缓解SEC-C3风险
     */
    private List<Map<String, Object>> executeDetailQuery(String sql) {
        // 开发时间：2026-09-07
        // 作者：chenweihua
        // 安全加固：验证SQL安全性
        if (!isSqlInjectionSafe(sql)) {
            log.error("[Security] SQL包含注入特征，拒绝执行: sql={}", sql);
            return Collections.emptyList();
        }
        
        // 验证SQL只包含安全操作
        String upperSql = sql.toUpperCase();
        if (upperSql.contains("DROP ") || upperSql.contains("DELETE ") || 
            upperSql.contains("TRUNCATE ") || upperSql.contains("ALTER ") ||
            upperSql.contains("CREATE ") || upperSql.contains("INSERT ") ||
            upperSql.contains("UPDATE ") || upperSql.contains("EXEC ")) {
            log.error("[Security] SQL包含危险操作，拒绝执行: sql={}", sql);
            return Collections.emptyList();
        }
        
        try {
            return formDesignMapper.selectFormDataTablesBySql(sql);
        } catch (Exception e) {
            log.error("执行明细数据查询失败: {}", e.getMessage());
        return Collections.emptyList();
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
     * 20260605-陈伟华-实现表单数据组成分析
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

            // 构建用户过滤条件
            String userCondition = "";
            if (userId != null && !userId.isEmpty()) {
                userCondition = " AND BEGINUSER = '" + userId + "'";
            }

            // 构建部门过滤条件
            String deptCondition = "";
            if (deptId != null && !deptId.isEmpty()) {
                // 部门需要转换为该部门及子部门的用户列表
                // TODO: 需要调用用户服务获取部门下的所有用户
                // 此处简化处理，实际使用时需要完善
                deptCondition = " AND BEGINUSER IN (SELECT user_id FROM sys_user WHERE dept_id = " + deptId + ")";
            }

            // 构建时间过滤条件
            String timeCondition = "";
            String periodCondition = "";
            
            if (startTime != null && !startTime.isEmpty()) {
                // 使用指定的时间范围
                timeCondition = " AND BEGINTIME BETWEEN '" + startTime + "' AND '" + endTime + "'";
            } else {
                // 使用数据周期配置的默认条件
                String dataPeriod = design.getDataPeriod();
                if (dataPeriod != null && !dataPeriod.isEmpty()) {
                    switch (dataPeriod) {
                        case "year":
                            periodCondition = " AND YEAR(BEGINTIME) = YEAR(CURDATE())";
                            break;
                        case "season":
                            periodCondition = " AND QUARTER(BEGINTIME) = QUARTER(NOW()) AND YEAR(BEGINTIME) = YEAR(NOW())";
                            break;
                        case "month":
                            periodCondition = " AND MONTH(BEGINTIME) = MONTH(NOW()) AND YEAR(BEGINTIME) = YEAR(NOW())";
                            break;
                        case "week":
                            periodCondition = " AND WEEK(BEGINTIME) = WEEK(NOW()) AND YEAR(BEGINTIME) = YEAR(NOW())";
                            break;
                        case "day":
                            periodCondition = " AND DAY(BEGINTIME) = DAY(CURDATE()) AND YEAR(BEGINTIME) = YEAR(NOW())";
                            break;
                    }
                }
            }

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

            // 查询该表单对应的所有数据表
            String tableNamePattern = "form_data_%_" + formId + "_" + design.getFormVersion();
            List<String> tables = formDesignMapper.selectFormDataTables(tableNamePattern);
            
            if (tables == null || tables.isEmpty()) {
                log.info("组成分析: 未找到表单数据表, pattern={}", tableNamePattern);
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
                // 安全加固：field 会拼进 SELECT 与 LIKE 条件，必须限定为合法标识符
                if (!FIELD_NAME_PATTERN.matcher(field).matches()) {
                    log.warn("[Security] 组成分析字段非法，跳过该配置项: field={}", field);
                    continue;
                }

                // 构建筛选条件(如果配置了指定数据筛选)
                String specifyCondition = "";
                if ("1".equals(composeType) && specifyData != null && !specifyData.isEmpty()) {
                    String[] splitData = specifyData.split(",");
                    // 安全加固：指定数据会被拼进 LIKE '%...%'，逐项校验，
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
                        StringBuilder sb = new StringBuilder(" AND (");
                        for (int i = 0; i < splitData.length; i++) {
                            if (i > 0) sb.append(" OR ");
                            sb.append(field).append(" LIKE '%").append(splitData[i].trim()).append("%'");
                        }
                        sb.append(")");
                        specifyCondition = sb.toString();
                    }
                }

                // 构建SQL查询 - UNION ALL 合并所有表的数据
                StringBuilder sql = new StringBuilder();
                for (int i = 0; i < tables.size(); i++) {
                    String tableName = tables.get(i);
                    
                    // 检查该表中是否存在该字段
                    List<String> columnExists = formDesignMapper.selectTableColumns(tableName, field);
                    if (columnExists == null || columnExists.isEmpty()) {
                        continue;
                    }

                    if (i == 0) {
                        sql.append("SELECT a.columnName, a.columnTime FROM ( ");
                    } else {
                        sql.append(" UNION ALL ");
                    }
                    sql.append("SELECT ").append(field).append(" as columnName, BEGINTIME as columnTime FROM ").append(tableName)
                       .append(" WHERE 1=1 ")
                       .append(userCondition)
                       .append(deptCondition);
                    
                    if (startTime != null && !startTime.isEmpty()) {
                        sql.append(timeCondition);
                    } else {
                        sql.append(periodCondition);
                    }
                    sql.append(specifyCondition);
                }

                if (sql.length() > 0) {
                    sql.append(") a GROUP BY a.columnName");
                    
                    // 执行查询获取分组统计结果
                    List<Map<String, Object>> queryResult = executeCompositionQuery(sql.toString());
                    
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
            }
            
            log.info("组成分析完成: formId={}, 分组数={}", formId, result.size());
        } catch (Exception e) {
            log.error("组成分析异常: formId={}", formId, e);
        }
        
        return result;
    }

    /**
     * 20260605-陈伟华-解析compose JSON配置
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
     * 20260605-陈伟华-简单JSON对象解析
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
     * 20260605-陈伟华-根据字段名从表单内容中获取标签名称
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

    /**
     * 20260605-陈伟华-执行组成分析SQL查询
     */
    private List<Map<String, Object>> executeCompositionQuery(String sql) {
        // 安全加固：原生 SQL 入口最后一道兜底，语句分隔符与注释符一律拒绝，
        // 避免上游拼接逻辑被改动后出现多语句执行
        if (sql == null || sql.contains(";") || sql.contains("--") || sql.contains("/*")) {
            log.error("[Security] 组成分析SQL包含危险片段，拒绝执行");
            return Collections.emptyList();
        }
        try {
            // 使用原生SQL查询
            return formDesignMapper.selectFormDataTablesBySql(sql);
        } catch (Exception e) {
            log.error("执行组成分析查询失败: {}", sql, e);
            return Collections.emptyList();
        }
    }
}
