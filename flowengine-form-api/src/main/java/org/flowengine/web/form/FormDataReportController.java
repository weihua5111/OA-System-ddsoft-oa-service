package org.flowengine.web.form;

import cn.dev33.satoken.annotation.SaCheckPermission;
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
            String userId = LoginHelper.getUserIdStr();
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
    // R2-F-02：指标配置属表单管理写操作，复用同模块已注册权限点 form:design:edit（服务层归属校验由 FX-1 批次补充）
    @SaCheckPermission("form:design:edit")
    @PostMapping("/indicator/config")
    public R<Void> configIndicator(@RequestBody IndicatorConfigRequestDTO config) {
        try {
            String userId = LoginHelper.getUserIdStr();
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
            String userId = LoginHelper.getUserIdStr();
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
            String userId = LoginHelper.getUserIdStr();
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
            // R2-F-01：不信任前端 userId/deptId，普通用户强制按本人过滤，管理员可看全部
            boolean admin = LoginHelper.isAdmin();
            String effectiveUserId = admin ? userId : LoginHelper.getUserIdStr();
            String effectiveDeptId = admin ? deptId : null;
            if (!admin && !formDataReportService.checkDataAuthority(formId, LoginHelper.getUserIdStr())) {
                return R.fail("无权查看该表单数据");
            }
            var report = formDataReportService.getIndicatorReport(formId, effectiveUserId, effectiveDeptId, startTime, endTime);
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
            String userId = LoginHelper.getUserIdStr();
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
            String userId = LoginHelper.getUserIdStr();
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
            // R2-F-01：不信任前端 userId/deptId，普通用户强制按本人过滤，管理员可看全部
            boolean admin = LoginHelper.isAdmin();
            String effectiveUserId = admin ? userId : LoginHelper.getUserIdStr();
            String effectiveDeptId = admin ? deptId : null;
            if (!admin && !formDataReportService.checkDataAuthority(formId, LoginHelper.getUserIdStr())) {
                return R.fail("无权查看该表单数据");
            }
            FormDataReportVO result = formDataReportService.getFormDataReport(formId, effectiveUserId, effectiveDeptId, startTime, endTime);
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
            // R2-F-01：不信任前端 userId/deptId，普通用户强制按本人过滤，管理员可看全部
            boolean admin = LoginHelper.isAdmin();
            String effectiveUserId = admin ? userId : LoginHelper.getUserIdStr();
            String effectiveDeptId = admin ? deptId : null;
            if (!admin && !formDataReportService.checkDataAuthority(formId, LoginHelper.getUserIdStr())) {
                return R.fail("无权查看该表单数据");
            }
            List<List<CompositionAnalysisVO>> result = formDataReportService.formDataCompositionAnalysis(
                    formId, effectiveUserId, effectiveDeptId, startTime, endTime);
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
            // R2-F-01：不信任前端 userId/deptId，普通用户强制按本人过滤，管理员可看全部
            boolean admin = LoginHelper.isAdmin();
            String effectiveUserId = admin ? userId : LoginHelper.getUserIdStr();
            String effectiveDeptId = admin ? deptId : null;
            if (!admin && !formDataReportService.checkDataAuthority(formId, LoginHelper.getUserIdStr())) {
                return R.fail("无权查看该表单数据");
            }
            FormDataReportVO result = formDataReportService.getFormDataReport(formId, effectiveUserId, effectiveDeptId, null, null);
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
            String userId = LoginHelper.getUserIdStr();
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
            String userId = LoginHelper.getUserIdStr();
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
            // R2-F-01：不信任前端 userId/deptId，普通用户强制按本人过滤，管理员可看全部
            boolean admin = LoginHelper.isAdmin();
            String effectiveUserId = admin ? userId : LoginHelper.getUserIdStr();
            String effectiveDeptId = admin ? deptId : null;
            if (!admin && !formDataReportService.checkDataAuthority(formId, LoginHelper.getUserIdStr())) {
                return R.fail("无权查看该表单数据");
            }
            var result = formDataReportService.getFormDetailData(formId, effectiveUserId, effectiveDeptId, startTime, endTime);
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
            // R2-F-01：导出同样强制本人范围；普通用户忽略前端 userId/deptId，管理员可看全部
            String currentUserId = LoginHelper.getUserIdStr();
            boolean admin = LoginHelper.isAdmin();
            if (!admin && !formDataReportService.checkDataAuthority(formId, currentUserId)) {
                throw new ServiceException("无权导出该表单数据");
            }
            String effectiveUserId = admin ? userId : currentUserId;
            String effectiveDeptId = admin ? deptId : null;
            formDataReportService.exportFormDetailData(formId, effectiveUserId, effectiveDeptId, startTime, endTime, response);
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
            String userId = LoginHelper.getUserIdStr();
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
    // R2-F-02：预警设置属表单管理写操作，复用同模块已注册权限点 form:design:edit
    @SaCheckPermission("form:design:edit")
    @PostMapping("/saveWarnings")
    public R<Void> saveWarnings(@RequestParam Integer formId,
                                 @RequestBody List<FormDesignWarningDTO> warnings) {
        try {
            String userId = LoginHelper.getUserIdStr();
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
    // R2-F-02：改写表单用户/部门/角色授权名单属高敏写操作，复用同模块已注册权限点 form:design:edit
    @SaCheckPermission("form:design:edit")
    @PostMapping("/savePermission")
    public R<Void> savePermission(@RequestBody FormPermissionDTO dto) {
        try {
            String userId = LoginHelper.getUserIdStr();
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
            String userId = LoginHelper.getUserIdStr();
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
