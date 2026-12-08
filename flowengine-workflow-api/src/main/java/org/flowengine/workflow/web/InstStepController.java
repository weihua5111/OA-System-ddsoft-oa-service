package org.flowengine.workflow.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.OperateLogQueryDTO;
import org.flowengine.workflow.application.workflow.dto.OperateLogVO;
import org.flowengine.workflow.application.workflow.service.ProcessInfoApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessOperateLogService;
import org.flowengine.workflow.application.workflow.service.ProcessMonitorApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkflowCcService;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.web.support.CurrentUser;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.config.WorkflowUserCacheService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程实例步骤控制器 * 兼容前端 /process/inst/profile, /process/getInstStepDealInfo, /process/getInstStepDealResult 等接口 * 
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping(value = {"/workflow/process", "/process"}, consumes = {"application/json", "text/plain", "*/*"})
@Tag(name = "流程实例信息(前端适配)", description = "URL与前端保持一致")
@SaCheckLogin
public class InstStepController {

    private final ProcessInfoApplicationService processInfoApplicationService;
    private final ProcessOperateLogService processOperateLogService;
    private final ProcessMonitorApplicationService processMonitorApplicationService;
    private final WorkflowCcService workflowCcService;
    private final WorkflowUserCacheService workflowUserCacheService;
    private final org.flowengine.workflow.application.workflow.service.ProcessInstanceManagementService processInstanceManagementService;
    /** 日志列表需要把 operator（用户ID）批量翻译成姓名，避免面板上只显示 "1" */
    private final org.flowengine.workflow.application.workflow.service.TaskFrontendCompatQueryService taskFrontendCompatQueryService;
    /** 按钮点击触发步骤附加操作 */
    private final org.flowengine.workflow.application.workflow.service.SubmitPostProcessService submitPostProcessService;

    // ============================================================
    // 补全前端 detail.vue / FormDetail.vue 调用的缺失接口
    // ============================================================

    /**
     * POST /process/addInstOperateLog
     * 【对齐】前端 FormDetail.vue 的 addInstOperateLog / savePreview.vue 的 addInstOperateLog
     * 【功能】写入一条操作日志到 fe_wf_operate_log 表（如表单数据变更、提交操作等）
     */
    @PostMapping("/addInstOperateLog")
    @Operation(summary = "添加实例操作日志", description = "记录流程实例的操作日志")
    public R<Void> addInstOperateLog(@RequestBody OperateLogDTO dto) {
        try {
            // 前端 userId/userName 为 null 时从 SaToken 兜底，
            // 否则后端 operator 列会被 insertSafe 兜底成 'unknown'，日志面板显示 "unknown 提交" 不知是谁。
            String userId = dto.userId();
            String userName = dto.userName();
            if (userId == null || userId.isBlank()) {
                try {
                    userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
                } catch (Exception ignore) { /* 取不到就算了 */ }
            }
            if (userName == null || userName.isBlank()) {
                try {
                    userName = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
                } catch (Exception ignore) { /* 取不到就算了 */ }
            }
            log.info("[addInstOperateLog] 收到请求: instId={}, operateType={}, stepId={}, userId={}",
                    dto.instId(), dto.operateType(), dto.stepId(), userId);
            // 改用带明确定义的方法。参数顺序是
            // (instId, stepId, taskId, action, userId, userName, content, opinion, approvalResult, ip, extraData)，
            // 与旧的 11 参重载（…, userId, action, content, …, beforeStatus, afterStatus, ipAddress）
            // 参数个数与类型完全相同，走重载会整体错位：extraData 落进 ip_address(varchar(64)) 报 value too long。
            processOperateLogService.addInstOperateLogWithDetail(
                    dto.instId(),
                    dto.stepId(),
                    dto.taskId(),
                    dto.operateType() != null ? dto.operateType() : "CUSTOM_LOG",
                    userId,
                    userName,
                    dto.content(),
                    dto.opinion(),
                    dto.approvalResult(),
                    dto.ipAddress(),
                    dto.extraData()
            );
            log.info("[addInstOperateLog] 已写入: instId={}, operateType={}", dto.instId(), dto.operateType());
            return R.ok("success");
        } catch (Exception e) {
            log.error("[addInstOperateLog] 添加操作日志异常: instId={}, err={}", dto.instId(), e.getMessage(), e);
            return R.fail("添加操作日志失败: " + e.getMessage());
        }
    }

    /**
     * addInstOperateLog 请求参数 DTO（与 ProcessInstanceController.OperateLogDTO 同结构）
     */
    public record OperateLogDTO(
            String instId,
            String stepId,
            String taskId,
            String operateType,
            String content,
            String opinion,
            String approvalResult,
            String ipAddress,
            String userId,
            String userName,
            // 操作变更详情（JSON 序列化）
            String extraData
    ) {}

    /**
     * 按钮点击日志 DTO（流程图/日志按钮专用）
     */
    public record ButtonLogDTO(
            String instId,
            String stepId,
            String buttonType,   // PROC_IMAGE=流程图, VIEW_LOG=日志
            String content
    ) {}

    /**
     * POST /process/logButtonClick
     * 【新增】记录按钮点击日志：流程图、日志按钮。
     * 前端 detail.vue 在打开 ProcessImage 或 ProcessInstOperateLog 组件时调用。
     */
    @PostMapping("/logButtonClick")
    @Operation(summary = "记录按钮点击日志", description = "记录流程图、日志按钮的点击")
    public R<Void> logButtonClick(@RequestBody ButtonLogDTO dto) {
        try {
            String userId = null;
            String userName = null;
            try {
                userId = org.flowengine.common.satoken.utils.LoginHelper.getUserIdStr();
            } catch (Throwable t) {
                log.warn("[logButtonClick] LoginHelper.getUserId() 异常: {}", t.getMessage());
            }
            try {
                userName = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
            } catch (Throwable t) {
                log.warn("[logButtonClick] LoginHelper.getUsername() 异常: {}", t.getMessage());
            }
            log.info("[logButtonClick] 收到请求: instId={}, buttonType={}, userId={}",
                    dto.instId(), dto.buttonType(), userId);
            // 同 addInstOperateLog，旧 11 参重载会把参数整体错位一位，
            // 这里改用语义固定的方法（action=按钮类型、operator=用户ID、operatorName=姓名）。
            processOperateLogService.addInstOperateLogWithDetail(
                    dto.instId(),
                    dto.stepId(),
                    null,
                    dto.buttonType(),
                    userId,
                    userName,
                    dto.content(),
                    null, null, null, null
            );
            log.info("[logButtonClick] 已写入: instId={}, buttonType={}", dto.instId(), dto.buttonType());
            return R.ok("success");
        } catch (Exception e) {
            log.error("[logButtonClick] 按钮点击日志异常: instId={}, err={}", dto.instId(), e.getMessage(), e);
            return R.fail("记录按钮点击日志失败: " + e.getMessage());
        }
    }

    /**
     * 获取流程概况
     * 前端调用: GET /process/inst/profile
     */
    @GetMapping("/inst/profile")
    @Operation(summary = "获取流程概况", description = "获取流程实例的详情信息")
    public R<Map<String, Object>> getProcessInstProfile(
            @Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取流程概况: instId={}", instId);
        return R.ok(processInfoApplicationService.getProcessInstProfile(instId));
    }

    /**
     * 获取步骤处理信息
     * 前端调用: GET /process/getInstStepDealInfo
     */
    @GetMapping("/getInstStepDealInfo")
    @Operation(summary = "获取步骤处理信息", description = "获取流程实例各步骤的处理信息")
    public R<Map<String, Object>> getInstStepDealInfo(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        log.info("获取步骤处理信息: instId={}, stepId={}", instId, stepId);
        return R.ok(processInfoApplicationService.getInstStepDealInfo(instId, stepId));
    }

    /**
     * 获取步骤处理结果
     * 前端调用: GET /process/getInstStepDealResult
     */
    @GetMapping("/getInstStepDealResult")
    @Operation(summary = "获取步骤处理结果", description = "获取流程实例各步骤的处理结果（按步骤分组）")
    public R<Map<String, Object>> getInstStepDealResult(
            @Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取步骤处理结果: instId={}", instId);
        return R.ok(processInfoApplicationService.getInstStepDealResult(instId));
    }

    /**
     * 获取类型处理列表
     * 前端调用: GET /process/getInstTypeDealList?instId=...&type=0..7&stepId=...
     *
     * 1. 新增 type/stepId 入参（之前只有 instId，前端 tab 切换毫无效果）
     * 2. 返回扁平 data 数组，前端 NDataTable 直接消费（之前 res.data 是 Map 导致前端空表）
     * 3. 保留 hostList/agentList 兼容老调用方
     * 4. type 过滤：
     *    0=全部, 1=已办理, 2=进行中, 3=未读, 4=仅阅读, 5=已超时, 6=未开始, 7=仅阅读（按 readTime 区分）
     * 5. host/agent 派生：优先从 opinion.type 读，没有则按当前步骤上的 assignee 数判断（多人即 agent）
     */
    @GetMapping("/getInstTypeDealList")
    @Operation(summary = "获取类型处理列表", description = "获取流程实例的处理人列表（按主从分类 + type 过滤）")
    public R<Map<String, Object>> getInstTypeDealList(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "过滤类型 0=全部 1=已办理 2=进行中 3=未读 4=仅阅读 5=已超时 6=未开始 7=阅读")
            @RequestParam(required = false) Integer type,
            @Parameter(description = "步骤ID（可选）") @RequestParam(required = false) String stepId) {
        log.info("获取类型处理列表: instId={}, type={}, stepId={}", instId, type, stepId);
        return R.ok(processInfoApplicationService.getInstTypeDealList(instId, type, stepId));
    }

    /**
     * 记录当前用户第一次打开详情的时间（写入 fe_wf_step_sign_user.read_time）。
     *
     * <p>前端在详情页加载完成时调一次。接口幂等：read_time 已有值不再覆盖，
     * 用户不是该步骤办理人时影响 0 行，直接返回 false，不报错。
     */
    @PostMapping("/markStepRead")
    @Operation(summary = "标记步骤已读", description = "记录当前用户首次打开该步骤详情的时间")
    public R<Boolean> markStepRead(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        // 身份只认登录态（裸 userId，与 fe_wf_step_sign_user.user_id 口径一致）
        return R.ok(processInfoApplicationService.markStepRead(instId, stepId, CurrentUser.id()));
    }

    /**
     * 按钮点击触发该步骤配置的附加操作。
     * 前端在统一按钮分发处调用；无匹配配置时后端直接返回，不产生日志。
     */
    @PostMapping("/triggerStepAppendFun")
    @Operation(summary = "触发按钮附加操作", description = "按步骤配置执行指定按钮的附加操作")
    public R<Void> triggerStepAppendFun(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "按钮key") @RequestParam String button) {
        try {
            submitPostProcessService.triggerAppendFun(
                    instId, stepId,
                    org.flowengine.workflow.application.workflow.service.SubmitPostProcessService.APPEND_FUN_ASSIGN_BUTTON,
                    button, CurrentUser.id());
            return R.ok("success");
        } catch (Exception e) {
            log.error("[triggerStepAppendFun] 失败: instId={}, stepId={}, button={}, err={}",
                    instId, stepId, button, e.getMessage(), e);
            return R.fail("触发附加操作失败: " + e.getMessage());
        }
    }

    /**
     * 获取流程时间线
     * 前端调用: GET /process/timeline
     */
    @GetMapping("/timeline")
    @Operation(summary = "获取流程时间线", description = "获取流程实例的处理时间线")
    public R<List<Map<String, Object>>> getProcessTimeline(
            @Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取流程时间线: instId={}", instId);
        return R.ok(processInfoApplicationService.getProcessTimeline(instId));
    }

    /**
     * 获取操作日志列表（分页）
     * 前端调用: GET /process/getInstOperateLogList
     */
    @GetMapping("/getInstOperateLogList")
    @Operation(summary = "获取操作日志列表", description = "分页查询流程实例的操作日志，支持按实例ID、步骤ID、时间范围、操作类型过滤")
    public R<PageResult<OperateLogVO>> getInstOperateLogList(
            @Parameter(description = "流程实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "任务ID") @RequestParam(required = false) String taskId,
            @Parameter(description = "操作人ID") @RequestParam(required = false) String operator,
            @Parameter(description = "操作类型") @RequestParam(required = false) String operateType,
            @Parameter(description = "页码(pageNum)") @RequestParam(required = false) Integer pageNum,
            @Parameter(description = "页码(page)") @RequestParam(required = false) Integer page,
            @Parameter(description = "每页数量(pageSize)") @RequestParam(required = false) Integer pageSize,
            @Parameter(description = "每页数量(size)") @RequestParam(required = false) Integer size) {
        int resolvedPageNum = (pageNum != null && pageNum > 0) ? pageNum : ((page != null && page > 0) ? page : 1);
        int resolvedPageSize = (pageSize != null && pageSize > 0) ? pageSize : ((size != null && size > 0) ? size : 20);
        log.info("获取操作日志列表: instId={}, stepId={}, taskId={}, pageNum={}, pageSize={}", instId, stepId, taskId, resolvedPageNum, resolvedPageSize);

        OperateLogQueryDTO query = new OperateLogQueryDTO();
        query.setInstId(instId);
        query.setStepId(stepId);
        query.setTaskId(taskId);
        query.setOperator(operator);
        query.setOperateType(operateType);
        // 兼容旧新前端分页参数：同时支持 pageNum/pageSize 与 page/size。
        query.setPageNum(resolvedPageNum);
        query.setPageSize(resolvedPageSize);

        var poPage = processOperateLogService.queryPage(query);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> records = (List<Map<String, Object>>) poPage.get("data");
        Long total = (Long) poPage.get("totalCount");

        // operator 里存的是用户ID（导致面板显示 "1"），这里一次性批量翻译成姓名。
        // 用批量接口而不是逐条查询，避免一页 20 条打 20 次库。
        List<String> operatorIds = records.stream()
                .map(row -> (String) row.get("operator"))
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .toList();
        Map<String, String> operatorNames = operatorIds.isEmpty()
                ? Map.of()
                : taskFrontendCompatQueryService.findRealNames(operatorIds);

        List<OperateLogVO> list = records.stream()
                .map(row -> convertMapToOperateLogVO(row, operatorNames))
                .toList();

        return R.ok(PageResult.of(list, total, resolvedPageNum, resolvedPageSize));
    }

    /**
     * 把 queryPage 返回的 Map 完整映射成 VO。
     * <p>此前只映射了 9 个字段，extraData / comment / approvalResult / beforeStatus / afterStatus /
     * ipAddress / userAgent 全部丢失，日志面板上的"字段变更详情"因此永远不显示；
     * 操作人也只有 ID 没有姓名。</p>
     */
    private OperateLogVO convertMapToOperateLogVO(Map<String, Object> map, Map<String, String> operatorNames) {
        OperateLogVO vo = new OperateLogVO();
        // 兼容 Long / Integer 两种数值类型，避免强转失败
        Object idObj = map.get("id");
        vo.setId(idObj instanceof Number number ? number.longValue() : null);
        vo.setLogId((String) map.get("logId"));
        vo.setProcessInstanceId((String) map.get("processInstanceId"));
        vo.setStepInstanceId((String) map.get("stepInstanceId"));
        vo.setTaskId((String) map.get("taskId"));
        String operator = (String) map.get("operator");
        vo.setOperator(operator);
        // 姓名解析失败时退回原始 operator，前端至少还能看到账号/ID，不会出现空白
        vo.setOperatorName(operator == null ? null : operatorNames.getOrDefault(operator, operator));
        vo.setOperateType((String) map.get("operateType"));
        vo.setOperateContent((String) map.get("operateContent"));
        vo.setAction((String) map.get("action"));
        vo.setComment((String) map.get("comment"));
        vo.setApprovalResult((String) map.get("approvalResult"));
        vo.setBeforeStatus((String) map.get("beforeStatus"));
        vo.setAfterStatus((String) map.get("afterStatus"));
        vo.setOperateTime((java.time.LocalDateTime) map.get("operateTime"));
        vo.setIpAddress((String) map.get("ipAddress"));
        vo.setUserAgent((String) map.get("userAgent"));
        vo.setExtraData((String) map.get("extraData"));
        return vo;
    }

    private OperateLogVO convertToOperateLogVO(org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO po) {
        // 不要用 Lombok @Builder —— 当前模块运行时 OperateLogVO$OperateLogVOBuilder
        // NoClassDefFoundError（编译产物缺失嵌套 Builder 类），改用 set 字段赋值（@Data 已生成 setter）。
        OperateLogVO vo = new OperateLogVO();
        vo.setId(po.getId());
        vo.setLogId(po.getLogId());
        vo.setProcessInstanceId(po.getProcessInstanceId());
        vo.setStepInstanceId(po.getStepInstanceId());
        vo.setTaskId(po.getTaskId());
        vo.setOperator(po.getOperator());
        // DB 表里没有 operator_name 列，但前端日志面板需要展示姓名。
        // 短期方案：从 extraData 解析；长期方案：关联 sys_user 表查 nick_name（需 JOIN）。
        // 这里先做"如果 userId 是数字，把 extraData 中的 userName 提取出来"的简单 fallback。
        String cachedUserName = extractUserNameFromExtraData(po.getExtraData());
        vo.setOperatorName(cachedUserName);
        // DB 表只有 action 列没有 operate_type，operateType 实际就是 action。
        vo.setOperateType(po.getAction());
        // comment 为 null 时（历史数据丢失 content），用 action 兜底显示，
        // 否则前端日志面板整片空白（"什么也没有"）。
        String resolvedContent = po.getComment();
        if (resolvedContent == null || resolvedContent.isBlank()) {
            // 根据 action 类型给人话兜底
            resolvedContent = actionToHumanText(po.getAction());
        }
        vo.setOperateContent(resolvedContent);
        vo.setAction(po.getAction());
        vo.setComment(po.getComment());
        // DB 表没有 approval_result 列；用 extraData 中的 approvalResult 字段。
        vo.setApprovalResult(extractApprovalResultFromExtraData(po.getExtraData()));
        vo.setBeforeStatus(po.getBeforeStatus());
        vo.setAfterStatus(po.getAfterStatus());
        vo.setOperateTime(po.getOperateTime());
        vo.setIpAddress(po.getIpAddress());
        vo.setUserAgent(po.getUserAgent());
        vo.setExtraData(po.getExtraData());
        return vo;
    }

    /**
     * extraData（JSON 字符串）提取 userName 字段。
     * extraData 形如 {"userName":"xxx","userId":"xxx",...}
     */
    private static String extractUserNameFromExtraData(String extraData) {
        if (extraData == null || extraData.isBlank()) return null;
        // 简单字符串匹配（避免引入 ObjectMapper 依赖）
        // 匹配 "userName":"..." 模式
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"userName\"\\s*:\\s*\"([^\"]*)\"").matcher(extraData);
        return m.find() ? m.group(1) : null;
    }

    /**
     * extraData 提取 approvalResult 字段（数字 1=同意 2=不同意）。
     */
    private static String extractApprovalResultFromExtraData(String extraData) {
        if (extraData == null || extraData.isBlank()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"approvalResult\"\\s*:\\s*\"?([^\",}]+)\"?").matcher(extraData);
        return m.find() ? m.group(1) : null;
    }

    /**
     * 把 operateType/action 转人话兜底文案。
     * 历史数据 comment 列可能为 null（旧版本写到了不存在的 operate_content 列），
     * 这里给常见操作类型一个默认描述，避免日志面板一片空白。
     */
    private static String actionToHumanText(String action) {
        if (action == null || action.isBlank()) return "未知操作";
        java.util.Map<String, String> map = new java.util.HashMap<>();
        map.put("VIEW_PAGE", "访问流程详情页");
        map.put("VIEW_LOG", "查看操作日志");
        map.put("VIEW_INST_INFO", "查看流程信息");
        map.put("PROC_IMAGE", "查看流程图");
        map.put("PRINT", "打印流程");
        map.put("SAVE_DRAFT", "暂存草稿");
        map.put("AUTO_SAVE", "自动保存");
        map.put("SUBMIT", "提交审批");
        map.put("FREE_SUBMIT", "自由提交");
        map.put("BACK", "退回任务");
        map.put("REJECT", "驳回任务");
        map.put("COPY_TO", "抄送");
        map.put("HOLD", "挂起流程");
        map.put("RESUME", "恢复流程");
        map.put("END", "结束流程");
        map.put("WITHDRAW", "撤回流程");
        map.put("ENTRUST", "委托");
        map.put("URGE", "催办");
        map.put("ADD_SIGN_USER", "加签");
        map.put("CHANGE_URGENCY", "修改紧急程度");
        map.put("STEP_SWITCH", "切换步骤");
        map.put("VIEW_ATT", "预览附件");
        map.put("DOWNLOAD_ATT", "下载附件");
        map.put("EDIT_ATT", "编辑附件");
        map.put("VIEW_FORM", "查看关联表单");
        map.put("SUBMIT_OPINION", "提交意见");
        map.put("UPLOAD_ATT", "上传附件");
        map.put("DELETE_ATT", "删除附件");
        map.put("ADD_RELATED", "添加相关数据");
        map.put("DELETE_RELATED", "删除相关数据");
        map.put("START_PROCESS", "发起流程");
        return map.getOrDefault(action, action);
    }

    /**
     * 测试抄送阅读时间
     * 前端调用: GET /process/testCcReadTime
     */
    @GetMapping("/testCcReadTime")
    @Operation(summary = "测试抄送阅读时间", description = "测试抄送通知的阅读时间计算")
    public R<Map<String, Object>> testCcReadTime(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("测试抄送阅读时间: userId={}", userId);
        return R.ok(workflowCcService.testCcReadTime(userId));
    }

    /**
     * 更新抄送阅读时间
     * 前端调用: POST /process/updateCcReadTime
     */
    @PostMapping("/updateCcReadTime")
    @Operation(summary = "更新抄送阅读时间", description = "更新抄送记录的阅读时间")
    public R<Void> updateCcReadTime(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("更新抄送阅读时间: instId={}, userId={}", instId, userId);
        int count = workflowCcService.updateReadTimeByInstAndUser(instId, userId);
        if (count >= 0) {
            return R.ok("success");
        } else {
            return R.fail("更新失败");
        }
    }

    /**
     * 保存抄送信息
     * 前端调用: POST /process/saveInstInfoCc
     */
    @PostMapping("/saveInstInfoCc")
    @Operation(summary = "保存抄送信息", description = "保存流程抄送信息")
    public R<Map<String, Object>> saveInstInfoCc(@RequestBody Map<String, Object> data) {
        log.info("保存抄送信息: instId={}, ccUserId={}", data.get("instId"), data.get("ccUserId"));
        String ccId = workflowCcService.saveCc(data);
        Map<String, Object> result = new java.util.HashMap<>();
        result.put("ccId", ccId);
        result.put("success", true);
        return R.ok(result);
    }

    /**
     * 监控启动流程
     * 前端调用: GET /process/monitorStartProcess
     */
    @GetMapping("/monitorStartProcess")
    @Operation(summary = "监控启动流程", description = "统计流程启动情况，返回启动数量、趋势等")
    public R<Map<String, Object>> monitorStartProcess(
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId,
            @Parameter(description = "开始日期") @RequestParam(required = false) String startDate,
            @Parameter(description = "结束日期") @RequestParam(required = false) String endDate,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("监控启动流程: procId={}, startDate={}, endDate={}", procId, startDate, endDate);
        return R.ok(processMonitorApplicationService.monitorStartProcess(procId, startDate, endDate, me));
    }

    /**
     * 删除定时提交（监控口径）。
     * 说明：旧端 /process/deleteInstTimingSubmit 已由 WorkflowProcessLegacyCompatController 统一承接，
     * 这里保留监控域内部调用入口，避免与兼容控制器产生重复映射。
     * 前端调用: POST /process/monitor/deleteInstTimingSubmit
     */
    @PostMapping("/monitor/deleteInstTimingSubmit")
    @Operation(summary = "删除定时提交", description = "删除定时提交任务")
    public R<Void> deleteInstTimingSubmit(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("删除定时提交: instId={}", instId);
        // 优先使用 ProcessMonitorApplicationService 中的完善实现
        me = CurrentUser.id(me);
        boolean success = processMonitorApplicationService.deleteInstTimingSubmit(instId, me);
        if (success) {
            return R.ok("success");
        } else {
            return R.fail("删除失败");
        }
    }

    /**
     * 统计个人实例百分比
     * 前端调用: GET /process/countOneselfInstPercentage
     */
    @GetMapping("/countOneselfInstPercentage")
    @Operation(summary = "统计个人实例百分比", description = "统计个人实例占比")
    public R<Map<String, Object>> countOneselfInstPercentage(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("统计个人实例百分比: me={}", me);
        me = CurrentUser.id(me);
        return R.ok(processMonitorApplicationService.countOneselfInstPercentage(me));
    }

    /**
     * 统计步骤办理数量
     * 前端调用: GET /process/countInstStepDealNum
     */
    @GetMapping("/countInstStepDealNum")
    @Operation(summary = "统计步骤办理数量", description = "统计各步骤办理数量")
    public R<Map<String, Object>> countInstStepDealNum(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("统计步骤办理数量: instId={}", instId);
        me = CurrentUser.id(me);
        return R.ok(processInfoApplicationService.countStepDealNum(instId, me));
    }

    /**
     * 统计申请办理数量
     * 前端调用: GET /process/countApplicationDoInstNum
     */
    @GetMapping("/countApplicationDoInstNum")
    @Operation(summary = "统计申请办理数量", description = "统计申请和已办理的数量")
    public R<Map<String, Object>> countApplicationDoInstNum(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId) {
        log.info("统计申请办理数量: me={}, procId={}", me, procId);
        me = CurrentUser.id(me);
        // service 层 procId 已删除，调用同步去掉该实参
        return R.ok(processMonitorApplicationService.countApplicationDoInstNum(me));
    }
}
