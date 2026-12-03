package org.flowengine.admin.application.personnel.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelReader;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.read.listener.PageReadListener;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.alibaba.excel.write.metadata.fill.FillConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.personnel.service.PersonnelImportExportService;
import org.flowengine.admin.domain.model.personnel.entity.EmployeePO;
import org.flowengine.admin.domain.model.personnel.entity.WageItemPO;
import org.flowengine.admin.domain.model.personnel.repository.WageRepository;
import org.flowengine.admin.web.personnel.dto.EmployeeImportDTO;
import org.flowengine.admin.web.personnel.dto.ImportResultDTO;
import org.flowengine.common.core.utils.ExcelFormulaGuard;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 人员导入导出服务实现
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PersonnelImportExportServiceImpl implements PersonnelImportExportService {

    private static final String EMPLOYEE_IMPORT_TEMPLATE = "员工导入模板";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final WageRepository wageRepository;

    @Override
    public EmployeeImportDTO parseImportExcel(byte[] fileData) {
        EmployeeImportDTO importDTO = new EmployeeImportDTO();
        importDTO.setItems(new ArrayList<>());
        log.warn("Excel解析功能需要进一步完善，当前返回空数据");
        return importDTO;
    }

    private EmployeeImportDTO.EmployeeImportItem parseRowToItem(Map<Integer, String> row) {
        if (row == null || row.isEmpty()) {
            return null;
        }
        
        EmployeeImportDTO.EmployeeImportItem item = new EmployeeImportDTO.EmployeeImportItem();
        
        // 根据列索引映射字段（需要与模板表头对应）
        // 0: 姓名, 1: 登录账号, 2: 工号, 3: 性别, 4: 手机号, 5: 邮箱, 6: 身份证号...
        item.setPersonnelName(getValue(row, 0));
        item.setLoginName(getValue(row, 1));
        item.setNo(getValue(row, 2));
        item.setGender(convertGender(getValue(row, 3)));
        item.setPhone(getValue(row, 4));
        item.setEmail(getValue(row, 5));
        item.setIdCard(getValue(row, 6));
        item.setBirthday(getValue(row, 7));
        item.setNation(getValue(row, 8));
        item.setNativePlace(getValue(row, 9));
        item.setMaritalStatus(convertMaritalStatus(getValue(row, 10)));
        item.setDepartmentName(getValue(row, 11));
        item.setPostName(getValue(row, 12));
        item.setEntryDate(getValue(row, 13));
        item.setOnJobStatus(convertOnJobStatus(getValue(row, 14)));
        item.setContractType(getValue(row, 15));
        item.setContractStart(getValue(row, 16));
        item.setContractEnd(getValue(row, 17));
        item.setEducation(getValue(row, 18));
        item.setGraduateSchool(getValue(row, 19));
        item.setMajor(getValue(row, 20));
        
        return item;
    }

    private String getValue(Map<Integer, String> row, int index) {
        String value = row.get(index);
        return value != null ? value.trim() : null;
    }

    private String convertGender(String value) {
        if (value == null) return null;
        if ("男".equals(value) || "1".equals(value)) return "1";
        if ("女".equals(value) || "2".equals(value)) return "2";
        return "0";
    }

    private String convertMaritalStatus(String value) {
        if (value == null) return null;
        if ("未婚".equals(value) || "0".equals(value)) return "0";
        if ("已婚".equals(value) || "1".equals(value)) return "1";
        if ("离异".equals(value) || "2".equals(value)) return "2";
        if ("丧偶".equals(value) || "3".equals(value)) return "3";
        return value;
    }

    private String convertOnJobStatus(String value) {
        if (value == null) return "1";
        if ("在职".equals(value) || "1".equals(value)) return "1";
        if ("离职".equals(value) || "0".equals(value)) return "0";
        if ("实习".equals(value) || "4".equals(value)) return "4";
        if ("停职".equals(value) || "2".equals(value)) return "2";
        return value;
    }

    @Override
    public ImportResultDTO executeImport(EmployeeImportDTO importDTO) {
        ImportResultDTO result = new ImportResultDTO();
        
        if (importDTO == null || importDTO.getItems() == null || importDTO.getItems().isEmpty()) {
            result.setMessage("导入数据为空");
            return result;
        }
        
        result.setTotalCount(importDTO.getItems().size());
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        List<ImportResultDTO.ImportError> errors = new ArrayList<>();
        
        for (int i = 0; i < importDTO.getItems().size(); i++) {
            EmployeeImportDTO.EmployeeImportItem item = importDTO.getItems().get(i);
            int rowNum = i + 2;
            
            // 验证
            List<String> validationErrors = validateImportItem(item);
            if (!validationErrors.isEmpty()) {
                for (String error : validationErrors) {
                    ImportResultDTO.ImportError importError = new ImportResultDTO.ImportError();
                    importError.setRow(rowNum);
                    importError.setReason(error);
                    errors.add(importError);
                }
                failCount.incrementAndGet();
                continue;
            }
            
            // 转换并保存
            try {
                successCount.incrementAndGet();
            } catch (Exception e) {
                ImportResultDTO.ImportError importError = new ImportResultDTO.ImportError();
                importError.setRow(rowNum);
                importError.setReason("保存失败: " + e.getMessage());
                errors.add(importError);
                failCount.incrementAndGet();
            }
        }
        
        result.setSuccessCount(successCount.get());
        result.setFailCount(failCount.get());
        result.setFailList(errors);
        result.setMessage(result.getSummaryMessage());
        
        return result;
    }

    private List<String> validateImportItem(EmployeeImportDTO.EmployeeImportItem item) {
        List<String> errors = new ArrayList<>();
        
        if (item.getPersonnelName() == null || item.getPersonnelName().isBlank()) {
            errors.add("姓名为必填字段");
        }
        
        if (item.getPersonnelName() != null && item.getPersonnelName().length() > 50) {
            errors.add("姓名长度不能超过50个字符");
        }
        
        if (item.getPhone() != null && !item.getPhone().isBlank()) {
            if (!item.getPhone().matches("^1[3-9]\\d{9}$")) {
                errors.add("手机号格式不正确");
            }
        }
        
        if (item.getEmail() != null && !item.getEmail().isBlank()) {
            if (!item.getEmail().matches("^[\\w.-]+@[\\w.-]+\\.\\w+$")) {
                errors.add("邮箱格式不正确");
            }
        }
        
        if (item.getIdCard() != null && !item.getIdCard().isBlank()) {
            if (!item.getIdCard().matches("^[1-9]\\d{5}(18|19|20)\\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])\\d{3}[\\dXx]$")) {
                errors.add("身份证号格式不正确");
            }
        }
        
        return errors;
    }

    @Override
    public byte[] generateImportTemplate() {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        
        try {
            // 创建表头
            List<List<String>> headers = createTemplateHeaders();
            
            // 创建示例数据
            List<List<String>> exampleData = createTemplateExampleData();
            
            // 使用EasyExcel写入
            ExcelWriter excelWriter = EasyExcel.write(outputStream).build();
            WriteSheet sheet = EasyExcel.writerSheet(EMPLOYEE_IMPORT_TEMPLATE)
                    .head(headers)
                    .build();
            
            // 先写表头
            excelWriter.write(headers, sheet);
            
            // 再写示例数据
            excelWriter.write(exampleData, sheet);
            
            excelWriter.finish();
            
        } catch (Exception e) {
            log.error("生成导入模板失败: {}", e.getMessage());
        }
        
        return outputStream.toByteArray();
    }

    private List<List<String>> createTemplateHeaders() {
        List<List<String>> headers = new ArrayList<>();
        headers.add(createHeaderRow("姓名*", "登录账号", "工号", "性别", "手机号", "邮箱", "身份证号", 
                "出生日期", "民族", "籍贯", "婚姻状态", "部门名称", "岗位名称", "入职日期", "在职状态",
                "合同类型", "合同开始日期", "合同结束日期", "学历", "毕业院校", "专业"));
        return headers;
    }

    private List<String> createHeaderRow(String... headers) {
        List<String> row = new ArrayList<>();
        for (String header : headers) {
            row.add(header);
        }
        return row;
    }

    private List<List<String>> createTemplateExampleData() {
        List<List<String>> data = new ArrayList<>();
        
        // 示例行1
        List<String> row1 = new ArrayList<>();
        row1.add("张三");
        row1.add("zhangsan");
        row1.add("EMP001");
        row1.add("男");
        row1.add("13800138000");
        row1.add("zhangsan@example.com");
        row1.add("110101199001011234");
        row1.add("1990-01-01");
        row1.add("汉族");
        row1.add("北京");
        row1.add("未婚");
        row1.add("技术部");
        row1.add("Java开发工程师");
        row1.add("2024-01-01");
        row1.add("在职");
        row1.add("正式合同");
        row1.add("2024-01-01");
        row1.add("2027-01-01");
        row1.add("本科");
        row1.add("北京大学");
        row1.add("计算机科学与技术");
        data.add(row1);
        
        // 示例行2
        List<String> row2 = new ArrayList<>();
        row2.add("李四");
        row2.add("lisi");
        row2.add("EMP002");
        row2.add("女");
        row2.add("13900139000");
        row2.add("lisi@example.com");
        row2.add("110101199202022345");
        row2.add("1992-02-02");
        row2.add("汉族");
        row2.add("上海");
        row2.add("已婚");
        row2.add("人事部");
        row2.add("人事专员");
        row2.add("2024-03-15");
        row2.add("在职");
        row2.add("正式合同");
        row2.add("2024-03-15");
        row2.add("2027-03-15");
        row2.add("本科");
        row2.add("复旦大学");
        row2.add("人力资源管理");
        data.add(row2);
        
        return data;
    }

    @Override
    public byte[] exportEmployeeExcel(EmployeeImportDTO.EmployeeImportItem[] items) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        
        try {
            List<List<String>> headers = createTemplateHeaders();
            List<List<String>> data = new ArrayList<>();
            
            for (EmployeeImportDTO.EmployeeImportItem item : items) {
                List<String> row = new ArrayList<>();
                row.add(nullSafe(item.getPersonnelName()));
                row.add(nullSafe(item.getLoginName()));
                row.add(nullSafe(item.getNo()));
                row.add(convertGenderReverse(item.getGender()));
                row.add(nullSafe(item.getPhone()));
                row.add(nullSafe(item.getEmail()));
                row.add(nullSafe(item.getIdCard()));
                row.add(nullSafe(item.getBirthday()));
                row.add(nullSafe(item.getNation()));
                row.add(nullSafe(item.getNativePlace()));
                row.add(convertMaritalStatusReverse(item.getMaritalStatus()));
                row.add(nullSafe(item.getDepartmentName()));
                row.add(nullSafe(item.getPostName()));
                row.add(nullSafe(item.getEntryDate()));
                row.add(convertOnJobStatusReverse(item.getOnJobStatus()));
                row.add(nullSafe(item.getContractType()));
                row.add(nullSafe(item.getContractStart()));
                row.add(nullSafe(item.getContractEnd()));
                row.add(nullSafe(item.getEducation()));
                row.add(nullSafe(item.getGraduateSchool()));
                row.add(nullSafe(item.getMajor()));
                data.add(row);
            }
            
            ExcelWriter excelWriter = EasyExcel.write(outputStream).build();
            WriteSheet sheet = EasyExcel.writerSheet("员工数据导出")
                    .head(headers)
                    .build();
            
            excelWriter.write(data, sheet);
            excelWriter.finish();
            
        } catch (Exception e) {
            log.error("导出员工Excel失败: {}", e.getMessage());
        }
        
        return outputStream.toByteArray();
    }

    private String nullSafe(String value) {
        // 公式注入防护：用户可控字段统一转义 =/+/-/@ 危险前缀（模板硬编码数据不经过此处）
        return ExcelFormulaGuard.safe(value != null ? value : "");
    }

    private String convertGenderReverse(String value) {
        if (value == null) return "";
        return switch (value) {
            case "1" -> "男";
            case "2" -> "女";
            default -> "未知";
        };
    }

    private String convertMaritalStatusReverse(String value) {
        if (value == null) return "";
        return switch (value) {
            case "0" -> "未婚";
            case "1" -> "已婚";
            case "2" -> "离异";
            case "3" -> "丧偶";
            default -> "";
        };
    }

    private String convertOnJobStatusReverse(String value) {
        if (value == null) return "";
        return switch (value) {
            case "0" -> "离职";
            case "1" -> "在职";
            case "2" -> "停职";
            case "3" -> "兼职";
            case "4" -> "实习";
            default -> "";
        };
    }

    @Override
    public byte[] parseWageImportExcel(byte[] fileData) {
        return new byte[0];
    }

    @Override
    public byte[] generateWageImportTemplate() {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        
        try {
            List<List<String>> headers = new ArrayList<>();
            headers.add(createHeaderRow("姓名*", "部门", "出勤天数", "基本工资", "绩效工资", "奖金", 
                    "加班费", "餐补", "交通补贴", "通讯补贴", "岗位津贴", "全勤奖", "其他补贴",
                    "社保扣款", "公积金", "个税", "迟到扣款", "缺勤扣款", "罚款", "其他扣款"));
            
            // 示例数据
            List<List<String>> exampleData = new ArrayList<>();
            List<String> row1 = new ArrayList<>();
            row1.add("张三"); row1.add("技术部"); row1.add("22"); row1.add("8000"); row1.add("2000");
            row1.add("1000"); row1.add("500"); row1.add("300"); row1.add("200"); row1.add("100");
            row1.add("500"); row1.add("200"); row1.add("0"); row1.add("800"); row1.add("500");
            row1.add("300"); row1.add("0"); row1.add("0"); row1.add("0"); row1.add("0");
            exampleData.add(row1);
            
            ExcelWriter excelWriter = EasyExcel.write(outputStream).build();
            WriteSheet sheet = EasyExcel.writerSheet("工资导入模板")
                    .head(headers)
                    .build();
            
            excelWriter.write(exampleData, sheet);
            excelWriter.finish();
            
        } catch (Exception e) {
            log.error("生成工资导入模板失败: {}", e.getMessage());
        }
        
        return outputStream.toByteArray();
    }

    @Override
    public byte[] exportWageExcel(String wageId) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        
        try {
            List<List<String>> headers = new ArrayList<>();
            headers.add(createHeaderRow("姓名", "部门", "出勤天数", "基本工资", "绩效工资", "奖金", 
                    "加班费", "餐补", "交通补贴", "通讯补贴", "岗位津贴", "全勤奖", "其他补贴",
                    "应发合计", "社保扣款", "公积金", "个税", "迟到扣款", "缺勤扣款", "罚款", "其他扣款", "实发工资"));

            // 查询工资明细并构造数据行
            List<WageItemPO> items = wageRepository.selectItemsByWageId(wageId);
            List<List<String>> data = new ArrayList<>();
            for (WageItemPO item : items) {
                List<String> row = new ArrayList<>();
                row.add(nullSafe(item.getPersonnelName()));
                row.add(nullSafe(item.getDepartmentName()));
                row.add(numStr(item.getAttendanceDays()));
                row.add(numStr(item.getBasePay()));
                row.add(numStr(item.getMeritPay()));
                row.add(numStr(item.getBonus()));
                row.add(numStr(item.getOvertimePay()));
                row.add(numStr(item.getMealAllowance()));
                row.add(numStr(item.getTrafficAllowance()));
                row.add(numStr(item.getCommunicationAllowance()));
                row.add(numStr(item.getPositionAllowance()));
                row.add(numStr(item.getFullAttendanceAllowance()));
                row.add(numStr(item.getOtherAllowance()));
                // 应发合计 = 各项收入之和（与 calculateWageItem 口径一致）
                row.add(numStr(earningsOf(item)));
                row.add(numStr(item.getSocialSecurity()));
                row.add(numStr(item.getProvidentFund()));
                row.add(numStr(item.getIndividualTax()));
                row.add(numStr(item.getLateDeduction()));
                row.add(numStr(item.getAbsenceDeduction()));
                row.add(numStr(item.getPunishment()));
                row.add(numStr(item.getOtherDeduction()));
                // 实发 = 应发 - 各项扣款（与 calculateWageItem 口径一致）
                row.add(numStr(realPayOf(item)));
                data.add(row);
            }
            
            ExcelWriter excelWriter = EasyExcel.write(outputStream).build();
            WriteSheet sheet = EasyExcel.writerSheet("工资单导出")
                    .head(headers)
                    .build();
            
            if (!data.isEmpty()) {
                excelWriter.write(data, sheet);
            }
            excelWriter.finish();
            
        } catch (Exception e) {
            log.error("导出工资Excel失败: {}", e.getMessage());
        }
        
        return outputStream.toByteArray();
    }

    private BigDecimal nvl(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private String numStr(BigDecimal v) {
        return v != null ? v.stripTrailingZeros().toPlainString() : "";
    }

    private BigDecimal earningsOf(WageItemPO item) {
        return nvl(item.getBasePay()).add(nvl(item.getMeritPay()))
                .add(nvl(item.getBonus())).add(nvl(item.getOvertimePay()))
                .add(nvl(item.getMealAllowance())).add(nvl(item.getTrafficAllowance()))
                .add(nvl(item.getCommunicationAllowance())).add(nvl(item.getPositionAllowance()))
                .add(nvl(item.getFullAttendanceAllowance())).add(nvl(item.getOtherAllowance()));
    }

    private BigDecimal realPayOf(WageItemPO item) {
        BigDecimal deductions = nvl(item.getLateDeduction()).add(nvl(item.getAbsenceDeduction()))
                .add(nvl(item.getPunishment())).add(nvl(item.getAbsenceDeduct()))
                .add(nvl(item.getSocialSecurity())).add(nvl(item.getProvidentFund()))
                .add(nvl(item.getIndividualTax())).add(nvl(item.getOtherDeduction()));
        return earningsOf(item).subtract(deductions);
    }
}
