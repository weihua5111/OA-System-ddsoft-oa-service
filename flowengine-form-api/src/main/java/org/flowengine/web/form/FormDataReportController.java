package org.flowengine.web.form;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.form.dto.*;
import org.flowengine.application.form.service.FormDataReportApplicationService;
import org.flowengine.application.form.service.FormExcelService;
import org.flowengine.application.form.service.FormPermissionApplicationService;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;
import org.springframework.validation.annotation.Validated;

/**
 * 20260328-陈伟华-表单数据报表 Controller
 * 迁移自 jeespring-formdesign/FormDesignController.java 中的报表相关方法
 *
 * 20260405-增加指标管理图表相关接口
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/formDataReport")
public class FormDataReportController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDataReportController.class);

    private final FormDataReportApplicationService formDataReportService;
    private final FormPermissionApplicationService formPermissionService;
    private final FormExcelService formExcelService;

    // ==================== 指标管理图表接口 ====================

    /**
     * 20260405-获取指标列表 (支持分类筛选、预警状态)
     */
    @GetMapping("/indicator/list")
    public R<Map<String, Object>> indicatorList(
            @RequestParam(required = false) String formName,
            @RequestParam(required = false) String personResponsible,
            @RequestParam(required = false) String formGroupId,
            @RequestParam(required = false) String responsibleDepartment,
            @RequestParam(required = false) Integer warningStatus,
            @RequestParam(required = false) String riskWarning,
            @RequestParam(defaultValue = "1") Integer type,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            FormDataReportRequestDTO req = FormDataReportRequestDTO.builder()
                    .formName(formName)
                    .personResponsible(personResponsible)
                    .formGroupId(formGroupId)
                    .responsibleDepartment(responsibleDepartment)
                    .riskWarning(riskWarning)
                    .type(type)
                    .pageNo(pageNo)
                    .pageSize(pageSize)
                    .build();
            var list = formDataReportService.listReports(req, userId);
            int count = formDataReportService.countReports(req, userId);
            return R.ok(Map.of("list", list, "count", count, "pageNo", pageNo, "pageSize", pageSize));
        } catch (Exception e) {
            log.error("获取指标列表失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260405-获取指标详情
     */
    @GetMapping("/indicator/{id}")
    public R<FormDesign> getIndicator(@PathVariable Integer id) {
        try {
            var indicator = formDataReportService.getIndicatorById(id);
            return R.ok(indicator);
        } catch (Exception e) {
            log.error("获取指标详情失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260405-配置指标 (预警阈值等)
     */
    @PostMapping("/indicator/config")
    public R<Void> configIndicator(@Validated @RequestBody IndicatorConfigRequestDTO config) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            formDataReportService.saveIndicatorConfig(config, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("配置指标失败", e);
            return R.fail("配置失败");
        }
    }

    /**
     * 20260405-获取预警列表
     */
    @GetMapping("/indicator/warnings")
    public R<List<FormDesignWarningDTO>> getWarningList(@RequestParam Integer formId) {
        try {
            var warnings = formDataReportService.getWarnings(formId);
            return R.ok(warnings);
        } catch (Exception e) {
            log.error("获取预警列表失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260405-关注/取消关注指标
     */
    @PostMapping("/indicator/follow/{id}")
    public R<Boolean> toggleFollow(@PathVariable Integer id) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            boolean result = formDataReportService.toggleFollow(id, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("关注指标失败", e);
            return R.fail("操作失败");
        }
    }

    /**
     * 20260405-获取指标汇总数据
     */
    @GetMapping("/indicator/overview")
    public R<IndicatorOverviewVO> getIndicatorOverview(
            @RequestParam(required = false) String formGroupId,
            @RequestParam(required = false) Integer warningStatus,
            @RequestParam(defaultValue = "1") Integer type) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            var overview = formDataReportService.getIndicatorOverview(formGroupId, warningStatus, type, userId);
            return R.ok(overview);
        } catch (Exception e) {
            log.error("获取指标汇总数据失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260405-获取指标数据报表 (图表数据)
     */
    @GetMapping("/indicator/report")
    public R<IndicatorReportVO> getIndicatorReport(
            @RequestParam Integer formId,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String deptId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        try {
            var report = formDataReportService.getIndicatorReport(formId, userId, deptId, startTime, endTime);
            return R.ok(report);
        } catch (Exception e) {
            log.error("获取指标数据报表失败", e);
            return R.fail("获取失败");
        }
    }

    // ==================== 数据报表 ====================

    /**
     * 20260328-陈伟华-表单数据权限检查
     */
    @GetMapping("/formDataAuthority")
    public R<Boolean> formDataAuthority(@RequestParam Integer formId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            boolean result = formDataReportService.checkDataAuthority(formId, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("检查表单数据权限失败", e);
            return R.fail("检查失败");
        }
    }

    /**
     * 20260328-陈伟华-导出明细按钮权限检查
     */
    @GetMapping("/formDataExportDetailsButton")
    public R<Boolean> formDataExportDetailsButton(@RequestParam Integer formId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            FormDataReportVO report = formDataReportService.getFormDataReport(formId, userId, null, null, null);
            return R.ok(report != null && Boolean.TRUE.equals(report.getHasExportDetailsButton()));
        } catch (Exception e) {
            log.error("检查导出明细按钮权限失败", e);
            return R.fail("检查失败");
        }
    }

    /**
     * 20260328-陈伟华-获取表单数据报表
     */
    @GetMapping("/formDataReport")
    public R<FormDataReportVO> formDataReport(@RequestParam Integer formId,
                                              @RequestParam(required = false) String userId,
                                              @RequestParam(required = false) String deptId,
                                              @RequestParam(required = false) String startTime,
                                              @RequestParam(required = false) String endTime) {
        try {
            FormDataReportVO result = formDataReportService.getFormDataReport(formId, userId, deptId, startTime, endTime);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取表单数据报表失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260605-陈伟华-组成分析
     * 对表单填报数据进行统计分析，按配置字段分组聚合
     */
    @GetMapping("/formDataCompositionAnalysis")
    public R<List<List<CompositionAnalysisVO>>> formDataCompositionAnalysis(
            @RequestParam Integer formId,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String deptId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        try {
            List<List<CompositionAnalysisVO>> result = formDataReportService.formDataCompositionAnalysis(
                    formId, userId, deptId, startTime, endTime);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取组成分析数据失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260328-陈伟华-趋势分析
     */
    @GetMapping("/formDataTrendAnalysis")
    public R<FormDataReportVO> formDataTrendAnalysis(@RequestParam Integer formId,
                                                    @RequestParam(required = false) String userId,
                                                    @RequestParam(required = false) String deptId) {
        try {
            FormDataReportVO result = formDataReportService.getFormDataReport(formId, userId, deptId, null, null);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取趋势分析数据失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260328-陈伟华-数据报表列表
     */
    @GetMapping("/formDataReportList")
    public R<Map<String, Object>> formDataReportList(
            @RequestParam(required = false) String formName,
            @RequestParam(required = false) String personResponsible,
            @RequestParam(required = false) String formGroupId,
            @RequestParam(required = false) String responsibleDepartment,
            @RequestParam(required = false) String riskWarning,
            @RequestParam(defaultValue = "1") Integer type,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            FormDataReportRequestDTO req = FormDataReportRequestDTO.builder()
                    .formName(formName)
                    .personResponsible(personResponsible)
                    .formGroupId(formGroupId)
                    .responsibleDepartment(responsibleDepartment)
                    .riskWarning(riskWarning)
                    .type(type)
                    .pageNo(pageNo)
                    .pageSize(pageSize)
                    .build();
            var list = formDataReportService.listReports(req, userId);
            int count = formDataReportService.countReports(req, userId);
            return R.ok(Map.of("list", list, "count", count, "pageNo", pageNo, "pageSize", pageSize));
        } catch (Exception e) {
            log.error("获取数据报表列表失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260328-陈伟华-根据表单ID查询报表列表
     */
    @GetMapping("/formDataReportListByFormId")
    public R<List<FormDesign>> formDataReportListByFormId(@RequestParam Integer formId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            var list = formDataReportService.getReportsByFormId(userId, formId);
            return R.ok(list);
        } catch (Exception e) {
            log.error("根据表单ID获取报表列表失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260605-陈伟华-指标配置明细数据
     */
    @GetMapping("/formDetailData")
    public R<FormDetailDataVO> formDetailData(
            @RequestParam Integer formId,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String deptId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        try {
            var result = formDataReportService.getFormDetailData(formId, userId, deptId, startTime, endTime);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取指标配置明细数据失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260605-陈伟华-导出表单明细数据
     */
    @GetMapping("/exportFormDetailData")
    public void exportFormDetailData(@RequestParam Integer formId,
                                     @RequestParam(required = false) String userId,
                                     @RequestParam(required = false) String deptId,
                                     @RequestParam(required = false) String startTime,
                                     @RequestParam(required = false) String endTime,
                                     jakarta.servlet.http.HttpServletResponse response) {
        try {
            String currentUserId = String.valueOf(LoginHelper.getUserId());
            formDataReportService.exportFormDetailData(formId, userId != null ? userId : currentUserId, deptId, startTime, endTime, response);
        } catch (Exception e) {
            log.error("导出明细数据失败", e);
            throw new ServiceException("导出失败");
        }
    }

    // ==================== 关注功能 ====================

    /**
     * 20260328-陈伟华-关注/取消关注表单
     */
    @PostMapping("/toggleFormFollow")
    public R<Boolean> toggleFormFollow(@RequestParam Integer formId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            boolean result = formDataReportService.toggleFollow(formId, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("关注表单失败", e);
            return R.fail("操作失败");
        }
    }

    // ==================== 预警功能 ====================

    /**
     * 20260328-陈伟华-获取预警设置
     */
    @GetMapping("/getWarnings")
    public R<List<FormDesignWarningDTO>> getWarnings(@RequestParam Integer formId) {
        try {
            var warnings = formDataReportService.getWarnings(formId);
            return R.ok(warnings);
        } catch (Exception e) {
            log.error("获取预警设置失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260328-陈伟华-保存预警设置
     */
    @PostMapping("/saveWarnings")
    public R<Void> saveWarnings(@RequestParam Integer formId,
                                 @RequestBody List<FormDesignWarningDTO> warnings) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            formDataReportService.saveWarnings(formId, warnings, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存预警设置失败", e);
            return R.fail("保存失败");
        }
    }

    // ==================== 权限管理 ====================

    /**
     * 20260328-陈伟华-获取表单权限
     */
    @GetMapping("/getPermission")
    public R<FormPermissionDTO> getPermission(@RequestParam Integer formId) {
        try {
            var permission = formPermissionService.getPermission(formId);
            return R.ok(permission);
        } catch (Exception e) {
            log.error("获取表单权限失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260328-陈伟华-保存表单权限
     */
    @PostMapping("/savePermission")
    public R<Void> savePermission(@RequestBody FormPermissionDTO dto) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            formPermissionService.savePermission(dto, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存表单权限失败", e);
            return R.fail("保存失败");
        }
    }

    /**
     * 20260328-陈伟华-检查用户是否有表单权限
     */
    @GetMapping("/checkPermission")
    public R<Boolean> checkPermission(@RequestParam Integer formId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            boolean result = formPermissionService.hasPermission(formId, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("检查表单权限失败", e);
            return R.fail("检查失败");
        }
    }

    // ==================== Excel 导入导出 ====================

    /**
     * 20260328-陈伟华-导入表单数据
     */
    @PostMapping("/importFormData")
    public R<Map<String, Object>> importFormData(@RequestParam Integer formId,
                                                 @RequestParam("file") MultipartFile file) {
        try {
            // TODO: 实现 Excel 导入功能
            return R.fail("导入功能开发中");
        } catch (Exception e) {
            log.error("导入表单数据失败", e);
            return R.fail("导入失败");
        }
    }
}
