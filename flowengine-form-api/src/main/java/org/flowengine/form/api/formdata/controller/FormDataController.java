package org.flowengine.form.api.formdata.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.common.security.SecurityContext;
import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.form.api.formdata.dto.MigrationStatusVO;
import org.flowengine.form.api.formdata.dto.CrossVersionQueryRequest;
import org.flowengine.form.api.formdata.dto.FieldRenameRequest;
import org.flowengine.form.api.formdata.dto.PhysicalTableInfoVO;
import org.flowengine.form.api.formdata.dto.PhysicalTableReportVO;
import org.flowengine.form.api.formdata.dto.SaveFormDataRequest;
import org.flowengine.form.api.formdata.dto.StandaloneSaveRequest;
import org.flowengine.form.application.formdata.*;
import org.flowengine.form.infrastructure.persistence.po.FrmPhysicalTablePO;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260723-表单物理业务表管理 REST 接口
 *
 * 提供：
 *   1. 前端表单数据保存/加载
 *   2. 管理员查看物理表
 *   3. 手动触发迁移
 *
 * @author 陈伟华
 */
/**
 * 20260723-表单物理业务表管理 REST 接口
 *
 * 权限设计（Sa-Token）：
 *   - /workflow/formdata/save|load             —— 仅要求登录（任何用户能保存/读取自己的表单）
 *   - /workflow/formdata/table/*               —— workflow:formTable:list（管理员）
 *   - /workflow/formdata/migrate*              —— workflow:formTable:migrate（高级管理员）
 *   - /workflow/formdata/report/*              —— workflow:formTable:report（报表管理员）
 *
 *   实际权限路由拦截由 Sa-Token 拦截器完成；
 *   注解缺失时 SaCheckLogin 兜底要求登录。
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequestMapping("/workflow/formdata")
@RequiredArgsConstructor
@SaCheckLogin
public class FormDataController {

    private final FormDataSaveService saveService;
    private final FormTableManagerService tableManager;
    private final FormDataMigrationService migrationService;
    private final FormDataRepository dataRepository;
    private final FormDataReportService reportService;
    private final FrmFieldRenameMapService renameMapService;
    private final FormDataCrossVersionQueryService crossVersionQueryService;
    private final FormDataDataScopeResolver dataScopeResolver;
    private final FormDataQueryService queryService;
    private final FormDataFieldLineageService fieldLineageService;

    /**
     * 保存表单数据（草稿/提交）
     *
     * 响应设计：
     *   - HTTP 200 + data.success = true    成功
     *   - HTTP 200 + data.success = false   业务失败（参数错误 / 推不出 formKey）
     *   - HTTP 5xx                          系统异常（catch 不到）
     */
    @PostMapping("/save")
    public R<Map<String, Object>> save(@RequestBody SaveFormDataRequest req) {
        // 20261013-chenweihua: 原为 30 处 System.out.println 逐字段调试打印。
        // 改用 log.debug —— System.out 不受日志级别/异步/脱敏管控，
        // 生产会把整份请求体（可能含敏感字段）打到控制台且不落文件。
        // 调试内容本身有价值（排查入参是什么），故保留但降级为 debug。
        log.debug("[FormDataController.save] ========== 收到请求 ==========");
        if (req == null) {
            log.debug("  req is null");
            return R.fail("req 不能为空");
        }
        log.debug("  instId          = " + req.getInstId());
        log.debug("  procId          = " + req.getProcId());
        log.debug("  procKey         = " + req.getProcKey());
        log.debug("  taskId          = " + req.getTaskId());
        log.debug("  currentStepId   = " + req.getCurrentStepId());
        log.debug("  shareStepId     = " + req.getShareStepId());
        log.debug("  formKey(入参)   = " + req.getFormKey());
        log.debug("  formVersion(入参)= " + req.getFormVersion());
        log.debug("  isDraft         = " + req.getIsDraft());
        log.debug("  operator        = " + req.getOperator());
        log.debug("  formData.size   = " + (req.getFormData() == null ? "null" : req.getFormData().size()));
        if (req.getFormData() != null && !req.getFormData().isEmpty()) {
            int n = 0;
            for (Map.Entry<String, Object> e : req.getFormData().entrySet()) {
                if (n++ >= 5) break;
                Object v = e.getValue();
                String vs = v == null ? "null" : (v instanceof String ? "\"" + v + "\"" : v.toString());
                if (vs.length() > 100) vs = vs.substring(0, 100) + "...";
                log.debug("    [" + e.getKey() + "] = " + vs);
            }
        }
        // 20260801-源处理：表单绑定到具体步骤，保存时 stepId 必传。空值直接拒绝。
        if (req.getInstId() == null) {
            return R.fail("instId 不能为空");
        }
        if (req.getFormKey() == null || req.getFormKey().isBlank()) {
            log.debug("[FormDataController.save] 拒绝: formKey 为空");
            log.warn("[FormData] save 拒绝: formKey 为空, instId={}", req.getInstId());
            return R.fail("formKey 不能为空（前端必须从 profile.formConfig.formList 解析）");
        }
        if (req.getCurrentStepId() == null || req.getCurrentStepId().isBlank()) {
            log.debug("[FormDataController.save] 拒绝: currentStepId 为空");
            log.warn("[FormData] save 拒绝: currentStepId 为空, instId={}, formKey={}", req.getInstId(), req.getFormKey());
            return R.fail("currentStepId 不能为空（表单绑定到具体步骤，必须传步骤 ID）");
        }
        // 调试日志：打印实际收到的请求体，便于排查"空字符串覆盖"问题
        log.info("[FormData] save 收到请求: instId={}, formKey={}, formVersion={}, currentStepId={}, shareStepId={}, isDraft={}, formDataKeys={}",
            req.getInstId(), req.getFormKey(), req.getFormVersion(),
            req.getCurrentStepId(), req.getShareStepId(), req.getIsDraft(),
            req.getFormData() == null ? "null" : String.join(",", req.getFormData().keySet()));
        if (req.getFormData() != null && !req.getFormData().isEmpty()) {
            // 取前 3 个字段打印值
            int i = 0;
            for (Map.Entry<String, Object> e : req.getFormData().entrySet()) {
                if (i++ >= 3) break;
                log.info("[FormData] save formData[{}] = {} ({})", e.getKey(),
                    e.getValue() == null ? "null" : (e.getValue() instanceof String ? "\"" + e.getValue() + "\"" : "[object]"),
                    e.getValue() == null ? "null" : e.getValue().getClass().getSimpleName());
            }
        }
        // 安全加固（20261113 审计 P1-06）：operator 一律取登录态，忽略请求体传入值。
        // 此前仅在 operator 为空时才回填，攻击者显式传 operator 即可冒充任意用户
        // 写入/覆盖表单数据（落库 starter/update_by 被伪造）。
        req.setOperator(SecurityContext.getCurrentUsername());
        FormDataSaveService.SaveResult result = saveService.saveFormData(
            req.getInstId(),
            req.getProcId(),
            req.getProcKey(),
            req.getTaskId(),
            req.getCurrentStepId(),
            req.getShareStepId(),
            req.getFormKey(),
            req.getFormVersion(),
            req.getFormData(),
            req.getIsDraft() == null ? true : req.getIsDraft(),
            req.getOperator()
        );
        log.debug("[FormDataController.save] ========== 返回结果 ==========");
        log.debug("  success         = " + result.success);
        log.debug("  tableName       = " + result.tableName);
        log.debug("  formKey(实际)   = " + result.formKey);
        log.debug("  formVersion(实际)= " + result.formVersion);
        log.debug("  instId          = " + result.instId);
        log.debug("  isDraft         = " + result.isDraft);
        log.debug("  effectiveStepId = " + result.effectiveStepId);
        log.debug("  sharedMode      = " + result.sharedMode);
        log.debug("  error           = " + result.error);
        Map<String, Object> data = new HashMap<>();
        data.put("success", result.success);
        data.put("tableName", result.tableName);
        data.put("formKey", result.formKey);
        data.put("formVersion", result.formVersion);
        data.put("instId", result.instId);
        data.put("isDraft", result.isDraft);
        // 20260724-新增：返回 effectiveStepId / sharedMode 让前端调试可见
        data.put("effectiveStepId", result.effectiveStepId);
        data.put("sharedMode", result.sharedMode);
        // 业务级错误 + success=false 走 R.ok（业务错也可预期），错误消息放 data.error
        if (result.error != null) {
            data.put("error", result.error);
        }
        // 业务级错误显式 fail code 更友好：
        if (result.error != null) {
            return R.ok(data);  // 保持和成功一样的 200，前端靠 success/error 判定
        }
        return R.ok(data);
    }

    /**
     * 加载表单数据（按 inst_id，从物理业务表读）
     *
     * 20260724-新增：可选 stepId 参数
     *   - 不传 → 默认 'legacy'（兼容老调用方，老物理表唯一约束用的就是 'legacy'）
     *   - 传有效值 → 按 (inst_id, step_id) 查对应步骤的数据
     *
     * 共享/独立场景：
     *   - 独立模式：传 currentStepId → 读当前步骤的数据
     *   - 共享模式：传 shareStepId（即源步骤 ID）→ 读源步骤的数据
     */
    @GetMapping("/load")
    public R<Map<String, Object>> load(
        @RequestParam String formKey,
        @RequestParam(required = false) Integer formVersion,
        @RequestParam String instId,
        @RequestParam(required = false) String stepId
    ) {
        log.debug("[FormDataController.load] formKey=" + formKey + " formVersion=" + formVersion +
            " instId=" + instId + " stepId=" + stepId);
        Map<String, Object> data = saveService.loadFormData(formKey, formVersion, instId, stepId);
        log.debug("[FormDataController.load] → 返回 " + (data == null ? "null" : data.size() + " 个字段"));
        if (data != null && !data.isEmpty()) {
            int n = 0;
            for (Map.Entry<String, Object> e : data.entrySet()) {
                if (n++ >= 5) break;
                Object v = e.getValue();
                String vs = v == null ? "null" : (v instanceof String ? "\"" + v + "\"" : v.toString());
                if (vs.length() > 100) vs = vs.substring(0, 100) + "...";
                log.debug("    [" + e.getKey() + "] = " + vs);
            }
        }
        return R.ok(data);
    }

    /**
     * 列出所有物理表（管理员）
     *
     * 性能：
     *   - checkTableExistsCached 用 5 分钟缓存，对每张表的检查 = Map lookup（O(1)）
     *   - 第一遍调时仍会触发 PG pg_tables 查询（冷启动），后续请求走缓存
     */
    @GetMapping("/table/list")
    @SaCheckPermission("workflow:formTable:list")
    public R<List<PhysicalTableInfoVO>> listTables() {
        List<FrmPhysicalTablePO> pos = tableManager.listAllPhysicalTables();
        List<PhysicalTableInfoVO> vos = pos.stream().map(po -> {
            PhysicalTableInfoVO vo = new PhysicalTableInfoVO();
            BeanUtils.copyProperties(po, vo);
            vo.setStatus(po.getStatus() == null ? null : po.getStatus().intValue());
            vo.setActivated(po.getActivated() == null ? null : po.getActivated().intValue());
            vo.setCreatedTime(po.getCreatedTime() == null ? null : po.getCreatedTime().toString());
            vo.setUpdatedTime(po.getUpdatedTime() == null ? null : po.getUpdatedTime().toString());
            String tn = po.getTableName();
            vo.setActuallyExists(tableManager.checkTableExistsCached(tn));
            return vo;
        }).collect(Collectors.toList());
        return R.ok(vos);
    }

    /**
     * 看某物理表的所有数据（管理员调试用）
     *
     * 安全：
     *   - formKey 必填且必须 sanitize（防 SQL 注入）
     *   - formVersion 必须 ≥ 1
     */
    @GetMapping("/table/data")
    @SaCheckPermission("workflow:formTable:list")
    public R<List<Map<String, Object>>> listTableData(
        @RequestParam String formKey,
        @RequestParam Integer formVersion,
        @RequestParam(defaultValue = "100") Integer limit
    ) {
        if (formKey == null || formKey.isBlank()) {
            return R.fail("formKey 不能为空");
        }
        if (formVersion == null || formVersion < 1) {
            return R.fail("formVersion 必须 ≥ 1");
        }
        // sanitize formKey（防止 formKey 已被前端恶意构造）
        String safeKey = FormTableManagerService.sanitizeFormKeyStatic(formKey);
        return R.ok(dataRepository.listAll(safeKey, formVersion, limit));
    }

    /**
     * 手动触发迁移（管理员）
     */
    @PostMapping("/migrate")
    @SaCheckPermission("workflow:formTable:migrate")
    public R<Map<String, Object>> migrate() {
        log.info("[FormData] 手动触发迁移...");
        try {
            tableManager.refreshCache();
            migrationService.ensureAllPhysicalTables();
            int drafts = migrationService.migrateDrafts();
            int vars = migrationService.migrateFlowableVariables();
            Map<String, Object> data = new HashMap<>();
            data.put("migratedDrafts", drafts);
            data.put("migratedVars", vars);
            return R.ok(data);
        } catch (Exception e) {
            log.error("[FormData] 迁移失败", e);
            return R.fail("迁移失败: " + e.getMessage());
        }
    }

    /**
     * 迁移状态（管理员）
     */
    @GetMapping("/migrate/status")
    // 20261129 P1：类注释已声明 migrate* 需 workflow:formTable:migrate，此前漏加注解。
    @SaCheckPermission("workflow:formTable:migrate")
    public R<MigrationStatusVO> migrationStatus() {
        MigrationStatusVO vo = new MigrationStatusVO();
        try {
            vo.setTotalPhysicalTables(tableManager.listAllPhysicalTables().size());
            Integer drafts = jdbcQueryForObject(
                "SELECT COUNT(*) FROM fe_frm_migration_log WHERE source = 'DRAFT' AND success = 1"
            );
            Integer ru = jdbcQueryForObject(
                "SELECT COUNT(*) FROM fe_frm_migration_log WHERE source = 'FLOWABLE_RU' AND success = 1"
            );
            Integer hi = jdbcQueryForObject(
                "SELECT COUNT(*) FROM fe_frm_migration_log WHERE source = 'FLOWABLE_HI' AND success = 1"
            );
            Integer failed = jdbcQueryForObject(
                "SELECT COUNT(*) FROM fe_frm_migration_log WHERE success = 0"
            );
            Integer total = jdbcQueryForObject(
                "SELECT COUNT(*) FROM fe_frm_migration_log"
            );
            vo.setMigratedDrafts(drafts == null ? 0 : drafts);
            vo.setMigratedRuVars(ru == null ? 0 : ru);
            vo.setMigratedHiVars(hi == null ? 0 : hi);
            vo.setFailedCount(failed == null ? 0 : failed);
            vo.setTotalMigrationLogs(total == null ? 0 : total);
        } catch (Exception e) {
            log.warn("[FormData] 读迁移状态失败: {}", e.getMessage());
        }
        return R.ok(vo);
    }

    private Integer jdbcQueryForObject(String sql) {
        try {
            return jdbcTemplate.queryForObject(sql, Integer.class);
        } catch (Exception e) {
            return null;
        }
    }

    // =================================================================
    // 20261013-chenweihua: 字段关联映射（批次 B5 / F5.4）
    // =================================================================

    /**
     * 保存字段关联映射（新建同名字段 → 历史退役字段）
     *
     * <p>语义：用户删了「备注」又新建「备注」，勾选"关联到历史字段"后调本接口，
     * 新组件就会读旧字段的列 ⇒ 历史值立即可见，<b>无需数据迁移</b>。</p>
     *
     * <p>校验失败抛 {@code ServiceException}，由全局异常处理器转成
     * {@code {code:500, msg:"具体原因"}}（业务码 500，HTTP 仍 200）。</p>
     */
    @PostMapping("/fields/rename")
    @SaCheckPermission("formdata:field:edit")
    public R<Map<String, Object>> saveFieldRename(@RequestBody FieldRenameRequest req) {
        if (req == null || req.getFormKey() == null || req.getFormKey().isBlank()) {
            return R.fail("formKey 不能为空");
        }
        if (req.getNewField() == null || req.getNewField().isBlank()) {
            return R.fail("newField 不能为空");
        }
        if (req.getOldField() == null || req.getOldField().isBlank()) {
            return R.fail("oldField 不能为空");
        }
        FrmFieldRenameMapPO po = renameMapService.saveMapping(
            req.getFormKey(), req.getNewField(), req.getOldField(),
            req.getOldVersion(), SecurityContext.getCurrentUsername());
        Map<String, Object> data = new HashMap<>();
        data.put("id", po.getId());
        data.put("formKey", po.getFormKey());
        data.put("newField", po.getNewField());
        data.put("oldField", po.getOldField());
        data.put("oldVersion", po.getOldVersion());
        data.put("oldDbColumn", po.getOldDbColumn());
        return R.ok(data);
    }

    /**
     * 删除（撤销）一条字段关联映射。
     *
     * <p>只删指定 {@code newField} 的那一条，不影响同表单下其它已关联的字段。</p>
     */
    @DeleteMapping("/fields/rename/{formKey}/{newField}")
    @SaCheckPermission("formdata:field:edit")
    public R<Map<String, Object>> deleteFieldRename(@PathVariable String formKey,
                                                     @PathVariable String newField) {
        boolean removed = renameMapService.deleteMapping(formKey, newField);
        return R.ok(Map.of("removed", removed));
    }

    /** 查某表单下全部字段关联映射（前端对话框需要列出已有关联） */
    @GetMapping("/fields/rename/{formKey}")
    @SaCheckPermission("formdata:field:edit")
    public R<Map<String, String>> listFieldRenames(@PathVariable String formKey) {
        return R.ok(renameMapService.loadRenameMappings(formKey));
    }

    // =================================================================
    // 20261013-chenweihua: 跨版本查询 / 退役字段裁剪 / 记录数刷新（批次 B7）
    // =================================================================

    /**
     * F7.1: 跨版本查询。
     *
     * <p>默认只查当前激活版本。全版本查询需显式传 {@code versions}，
     * 且带 3s/版本 的超时保护；超时返回部分结果并置 {@code partial:true}。</p>
     */
    @PostMapping("/query/cross-version")
    @SaCheckPermission("formdata:data:query")
    public R<Map<String, Object>> queryCrossVersion(@RequestBody CrossVersionQueryRequest req) {
        if (req == null || req.getFormKey() == null || req.getFormKey().isBlank()) {
            return R.fail("formKey 不能为空");
        }
        return R.ok(crossVersionQueryService.query(
            req.getFormKey(), req.getVersions(), req.getPageNum(), req.getPageSize(),
            FormDataScopeEnum.fromCode(req.getScope())));
    }

    /**
     * F7.2/F7.3: 分页查询某版本数据（自动剔除退役字段 + 注入数据权限）。
     */
    @PostMapping("/query/list")
    @SaCheckPermission("formdata:data:query")
    public R<Map<String, Object>> queryList(@RequestBody CrossVersionQueryRequest req) {
        if (req == null || req.getFormKey() == null || req.getFormKey().isBlank()) {
            return R.fail("formKey 不能为空");
        }
        if (req.getVersions() == null || req.getVersions().isEmpty()) {
            return R.fail("versions 不能为空（本接口查单版本）");
        }
        return R.ok(queryService.pageQuery(
            req.getFormKey(), req.getVersions().get(0),
            req.getPageNum(), req.getPageSize(),
            FormDataScopeEnum.fromCode(req.getScope())));
    }

    /**
     * F7.4: 跨版本字段血缘查询。
     *
     * <p>返回 {@code [{version, exists, dbColumn, rowCount, lifecycle}]}。</p>
     */
    @GetMapping("/fields/lineage")
    @SaCheckPermission("formdata:data:query")
    public R<List<Map<String, Object>>> fieldLineage(
        @RequestParam String formKey,
        @RequestParam String field) {
        return R.ok(fieldLineageService.lineage(formKey, field));
    }

    /**
     * F7.5: 手动刷新某张物理表的 record_count。
     *
     * <p>{@code fe_frm_physical_table.record_count} 长期不可信
     * （实测 fd_1 元数据为 0，实际 31 行）。本接口以实时 {@code count(*)} 为准回写。</p>
     */
    @PostMapping("/table/{formKey}/{version}/refresh-count")
    @SaCheckPermission("workflow:formTable:report")
    public R<Map<String, Object>> refreshCount(@PathVariable String formKey,
                                               @PathVariable Integer version) {
        return R.ok(queryService.refreshRecordCount(formKey, version));
    }

    /**
     * F7.5: 只查实时行数，不写库
     */
    @GetMapping("/table/{formKey}/{version}/real-count")
    @SaCheckPermission("workflow:formTable:report")
    public R<Map<String, Object>> realCount(@PathVariable String formKey,
                                            @PathVariable Integer version) {
        return R.ok(Map.of("formKey", formKey, "formVersion", version,
            "realCount", queryService.countRealRows(formKey, version)));
    }

    // =================================================================
    // 20261013-chenweihua: 脱离流程的表单数据写入（批次 B4 / F4.6）
    // =================================================================

    /**
     * 不经过任何流程直接保存表单数据。
     *
     * <p>用途：数据收集、独立填报等没有流程实例的场景。</p>
     *
     * <p>返回的 {@code data.bizKey} <b>必须保存下来</b>：独立场景没有 instId，
     * 它是后续读取/更新这一条数据的唯一依据，丢了就只能靠列表里翻。</p>
     */
    @PostMapping("/save-standalone")
    @SaCheckLogin
    public R<Map<String, Object>> saveStandalone(@RequestBody StandaloneSaveRequest req) {
        if (req == null || req.getFormKey() == null || req.getFormKey().isBlank()) {
            return R.fail("formKey 不能为空");
        }
        int version = req.getFormVersion() == null ? 1 : req.getFormVersion();
        boolean isDraft = req.getIsDraft() == null || req.getIsDraft();
        // 20261129 P1：operator 是审计字段，不能由客户端自报（否则可伪造操作人）。
        String operator = SecurityContext.getCurrentUsername();

        FormDataSaveService.SaveResult result = saveService.saveStandalone(
            req.getFormKey(), version, req.getFormData(), isDraft, operator);

        Map<String, Object> data = new HashMap<>();
        data.put("success", result.success);
        data.put("tableName", result.tableName);
        data.put("formKey", result.formKey);
        data.put("formVersion", result.formVersion);
        data.put("bizKey", result.bizKey);
        data.put("isDraft", isDraft);
        if (result.error != null) {
            data.put("error", result.error);
        }
        return R.ok(data);
    }

    /** 按 biz_key 读取独立场景写入的数据 */
    @GetMapping("/load-standalone")
    @SaCheckLogin
    public R<Map<String, Object>> loadStandalone(@RequestParam String formKey,
                                                 @RequestParam(required = false) Integer formVersion,
                                                 @RequestParam String bizKey) {
        return R.ok(saveService.loadStandalone(formKey,
            formVersion == null ? 1 : formVersion, bizKey));
    }

    /**
     * 报表：物理表数据量统计（每张表的 COUNT(*)）
     */
    @GetMapping("/report/overview")
    @SaCheckPermission("workflow:formTable:report")
    public R<Map<String, Object>> reportOverview() {
        long t0 = System.currentTimeMillis();
        Map<String, Object> data = reportService.overview();
        log.info("[FormData] 报表统计完成: tables={}, costMs={}",
            data.get("totalTables"), System.currentTimeMillis() - t0);
        return R.ok(data);
    }

    /**
     * 报表：刷新每张物理表的 record_count 缓存（异步可调用）
     */
    @PostMapping("/report/refresh-counts")
    @SaCheckPermission("workflow:formTable:report")
    public R<Map<String, Object>> refreshCounts() {
        new Thread(() -> {
            try {
                reportService.refreshAllRecordCounts();
            } catch (Exception e) {
                log.error("[FormData] 刷新 record_count 失败", e);
            }
        }, "formdata-refresh-counts").start();
        return R.ok(Map.of("status", "started"));
    }

    /**
     * 报表：导出物理表为 CSV
     *
     * 注：当前实现一次性写入 ByteArrayOutputStream，受限于 ResponseEntity<byte[]>。
     * 大表（> 50MB）请改用 StreamingResponseBody。
     */
    @GetMapping("/report/export")
    @SaCheckPermission("workflow:formTable:report")
    public ResponseEntity<byte[]> exportCsv(
        @RequestParam String formKey,
        @RequestParam Integer formVersion
    ) {
        try {
            String tableName = tableManager.getTableName(formKey, formVersion);
            if (tableName == null) {
                return ResponseEntity.status(404).body(
                    ("物理表不存在: formKey=" + formKey + " version=" + formVersion)
                        .getBytes(StandardCharsets.UTF_8));
            }

            // 流式生成 CSV，调用 ReportService 的 exportCsv（流式写入）
            ByteArrayOutputStream baos = new ByteArrayOutputStream(64 * 1024);
            reportService.exportCsv(formKey, formVersion, baos);
            byte[] body = baos.toByteArray();
            if (body.length > 50 * 1024 * 1024) {
                log.warn("[FormData] CSV 超过 50MB, formKey={} version={}, size={}", formKey, formVersion, body.length);
            }

            String filename = "formdata_" + formKey + "_v" + formVersion + ".csv";
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("text/csv;charset=UTF-8"));
            headers.setContentDispositionFormData("attachment", filename);
            headers.setContentLength(body.length);
            return new ResponseEntity<>(body, headers, 200);
        } catch (Exception e) {
            log.error("[FormData] 导出 CSV 失败 formKey={} version={}", formKey, formVersion, e);
            return ResponseEntity.status(500).body(
                ("导出失败: " + e.getMessage()).getBytes(StandardCharsets.UTF_8));
        }
    }

    private String escapeCsv(Object v) {
        if (v == null) return "";
        String s = v.toString();
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;
}