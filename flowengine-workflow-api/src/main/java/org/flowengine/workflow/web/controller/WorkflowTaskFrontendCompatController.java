package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceQueryDTO;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.dto.TaskVO;
import org.flowengine.workflow.application.workflow.dto.ProcessUrgeDTO;
import org.flowengine.workflow.application.workflow.dto.QuickOpinionDTO;
import org.flowengine.workflow.common.annotation.Idempotent;
import org.flowengine.workflow.application.workflow.service.InstCcApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.ProcessOperationService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkflowQuickOpinionService;
import org.flowengine.workflow.application.workflow.service.ProcessInstanceApplicationService;
import org.flowengine.workflow.application.workflow.service.FavoriteProcessApplicationService;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.application.workflow.service.OpinionApplicationService;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.flowengine.common.satoken.utils.LoginHelper;

import java.time.LocalDateTime;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 前端 workflow/task 路径兼容控制器
 */
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/task", "/workflow/task/compat", "/workflow/workflow/approval", "/workflow/workflow/freeflow", "/workflow/workflow/taskmini"})
@Tag(name = "流程任务(前端兼容)", description = "兼容前端 /workflow/task/* 调用")
@Slf4j
public class WorkflowTaskFrontendCompatController {

    private final TaskApplicationService taskApplicationService;
    private final ProcessInstanceApplicationService processInstanceApplicationService;
    private final InstCcApplicationService instCcApplicationService;
    private final ProcessOperationService processOperationService;
    /**
     * 20260731: submit snapshot service.
     */
    private final org.flowengine.workflow.application.workflow.service.SubmitSnapshotService submitSnapshotService;
    private final OpinionApplicationService opinionApplicationService;
    private final WorkflowQuickOpinionService quickOpinionService;
    private final FavoriteProcessApplicationService favoriteProcessApplicationService;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final InstCCMapper instCcMapper;
    private final SysUserMapper sysUserMapper;
    // 20260801-性能优化：批量计数接口依赖 stepSignUserMapper（不经过 service 直接调 mapper 省一层开销）
    private final org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper stepSignUserMapper;
    // 20260801-缓存：userId → realName（避免 N+1 查 sys_user，5 路并集场景下同一用户重复查）
    private static final java.util.concurrent.ConcurrentHashMap<String, String> USER_NAME_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    // 20260718-注入 Flowable 引擎服务用于通过 taskId 反查 instId/stepId（操作日志关联）
    private final org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService flowableEngineService;
    // 20260718-注入监控服务用于记录操作日志（转交/加签/委托/转发等）
    private final org.flowengine.workflow.application.workflow.service.ProcessMonitorApplicationService processMonitorApplicationService;

    /** 补全实例信息时的分片大小：控制单次 IN 查询的 id 个数，避免 IN 列表过长撑爆 SQL */
    private static final int INST_INFO_QUERY_BATCH = 500;

    @GetMapping("/todo")
    @Operation(summary = "获取待办任务")
    public R<Map<String, Object>> todo(@RequestParam(required = false) String userId,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) String name,
                                        @RequestParam(required = false) String sn,
                                        @RequestParam(required = false) String procId,
                                        @RequestParam(required = false) String categoryId,
                                        @RequestParam(required = false) Integer page,
                                        @RequestParam(required = false) Integer pageNum,
                                        @RequestParam(required = false) Integer size,
                                        @RequestParam(required = false) Integer pageSize) {
        List<TaskVO> tasks = taskApplicationService.getMyTasks(userId);

        String keywordValue = firstNonBlank(keyword, name);
        String snValue = firstNonBlank(sn, procId);

        // 兼容策略：task 页历史上会传 keyword/sn/categoryId 等筛选参数。
        // 这里显式做服务端过滤与分页，避免参数被静默忽略导致“看起来可筛选、实际全量返回”的假可用。
        List<TaskVO> filtered = tasks.stream().filter(task -> {
            if (keywordValue != null) {
                String title = safeText(task.getInstName());
                String definitionName = safeText(task.getProcKey());
                if (!title.contains(keywordValue) && !definitionName.contains(keywordValue)) {
                    return false;
                }
            }
            if (snValue != null) {
                String businessKey = safeText(task.getInstId());
                if (!businessKey.contains(snValue)) {
                    return false;
                }
            }
            if (categoryId != null && !categoryId.isBlank()) {
                String taskCategoryId = "";
                if (!categoryId.equals(taskCategoryId)) {
                    return false;
                }
            }
            return true;
        }).toList();

        int resolvedPageSize = pageSize != null && pageSize > 0 ? pageSize : (size != null && size > 0 ? size : 20);
        int rawPageNo = pageNum != null ? pageNum : (page != null ? page : 1);
        int resolvedPageNo = rawPageNo <= 0 ? 1 : rawPageNo;
        int fromIndex = (resolvedPageNo - 1) * resolvedPageSize;
        if (fromIndex >= filtered.size()) {
            return R.ok(Map.of("list", List.of(), "total", filtered.size(), "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
        }
        int toIndex = Math.min(fromIndex + resolvedPageSize, filtered.size());
        List<TaskVO> pageList = filtered.subList(fromIndex, toIndex);
        return R.ok(Map.of("list", pageList, "total", filtered.size(), "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
    }

    @GetMapping("/mini")
    @Operation(summary = "待办微件数据(兼容)")
    public R<Map<String, Object>> mini(@RequestParam(required = false) String userId,
                                       @RequestParam(defaultValue = "5") Integer size) {
        List<TaskVO> tasks = taskApplicationService.getMyTasks(userId);
        List<TaskVO> limited = tasks.stream().limit(size == null ? 5 : size).toList();
        return R.ok(Map.of("list", limited, "total", tasks.size(), "polling", true));
    }

    @GetMapping("/count")
    @Operation(summary = "待办微件数量(兼容)")
    public R<Map<String, Object>> miniCount(@RequestParam(required = false) String userId) {
        List<TaskVO> tasks = taskApplicationService.getMyTasks(userId);
        return R.ok(Map.of("todo", tasks.size(), "total", tasks.size()));
    }

    /**
     * 20260801-性能优化：批量统计5路任务数量（待办/已办/我的申请/抄送/我的抄送）。
     *
     * <p>背景：approval 页 onMounted 调用 updateCounts() 时，如果没传 formId，
     * 原来要拉 6 个全量列表（每个都可能几十条）只取 length，极其浪费。
     * 本接口用 COUNT(*) SQL 替代全量 SELECT *，返回 {todo, done, myApply, cc, myCc}。
     *
     * <p>20260803-新增：
     * - myApplyRunningCount：我的申请中"未完成（运行中）"的数量，用于【我的申请】tab 角标
     * - doneRunningCount：用户已处理过但流程还在运行的实例数量，用于【我已办理】tab 角标
     *
     * <p>与前端 updateCounts 的两种分支对齐：
     * - 有 formId：走 fetchGetUserTaskNum（已有独立接口，跳过）
     * - 无 formId：走本接口（5 路计数，全部单条 COUNT）
     */
    @GetMapping("/counts")
    @Operation(summary = "批量统计5路任务数量")
    public R<Map<String, Object>> batchCounts(@RequestParam(required = false) String userId) {
        // 解析 userId
        String resolvedUserId = userId;
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            try {
                resolvedUserId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                return R.ok(Map.of("todo", 0, "done", 0, "myApply", 0, "myApplyRunning", 0, "doneRunning", 0, "cc", 0, "myCc", 0));
            }
        }
        final String uid = resolvedUserId;

        // 20260804-语义变更：6 个 tab 角标字段 = "该 tab 列表里 status===1 的行数"
        // 之前 doneCount/myApplyCount/ccCount/myCcCount 是"全 status 总数"，
        // allRunningCount 是 5 路相加（含挂起 + 重复），与前端 list 显示对不上。
        // 这次用新增的"精确 status=1" mapper 方法重写。
        long todoCount = stepSignUserMapper.countTodoByUserId(uid); // 待办本身即 status=1
        long doneCount = stepSignUserMapper.countDoneByUserIdStatus1(uid); // 20260804-新增：已办中 status=1
        long myApplyCount = instInfoMapper.countTodoByStarterStatus1(uid); // 20260804-新增：我申请中 status=1
        long ccCount = instCcMapper.countCcToUserRunningStatus1(uid); // 20260804-新增：抄送我中 status=1
        long myCcCount = instCcMapper.countCcFromUserRunningStatus1(uid); // 20260804-新增：我抄送中 status=1
        // 20260804-新增：全部 tab 角标 = 5 路并集去重后 status=1 的总数（与 /task/all 列表口径严格对齐）
        long allRunningCount = instInfoMapper.countAllRunningByUserId(uid);

        // 旧字段保留（前端可能仍有引用），单独命名避免与上面 6 个 tab 角标冲突
        long myApplyRunningCount = instInfoMapper.countTodoByStarter(uid); // 历史口径：含挂起
        long doneRunningCount = instInfoMapper.countDoneRunningByUserId(uid); // 历史口径：status NOT IN 3/9/99
        long ccRunningCount = instCcMapper.countCcToUserRunning(uid); // 历史口径：含挂起
        long myCcRunningCount = instCcMapper.countCcFromUserRunning(uid); // 历史口径：含挂起

        return R.ok(Map.of(
                "todoCount", todoCount,
                "doneCount", doneCount,
                "myApplyCount", myApplyCount,
                "myApplyRunningCount", myApplyRunningCount,
                "doneRunningCount", doneRunningCount,
                "ccCount", ccCount,
                "myCcCount", myCcCount,
                "ccRunningCount", ccRunningCount,
                "myCcRunningCount", myCcRunningCount,
                // 20260804-语义变更：精确等于"全部 tab 列表里 status=1 的行数"
                "allRunningCount", allRunningCount
        ));
    }

    /**
     * 20260804-新增：formId 维度的批量计数（替代原先 `/tableData/getUserTaskNum` 的占位实现）。
     * <p>对应前端 approval 页面"按表单筛选"路径。每个字段都是流程"运行中"实例数。
     * <p>字段命名与 /counts 保持一致，前端 updateCounts 可直接共用映射逻辑。
     */
    @GetMapping("/counts/formId")
    @Operation(summary = "按表单批量统计5路任务数量（运行中）")
    public R<Map<String, Object>> batchCountsByFormId(@RequestParam(required = false) String userId,
                                                       @RequestParam String formId) {
        String resolvedUserId = userId;
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            try {
                resolvedUserId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                // 20260804-超过 Map.of 10-entry 上限，改用 HashMap
                java.util.Map<String, Object> empty = new HashMap<>();
                empty.put("todoCount", 0);
                empty.put("doneCount", 0);
                empty.put("myApplyCount", 0);
                empty.put("myApplyRunningCount", 0);
                empty.put("doneRunningCount", 0);
                empty.put("ccCount", 0);
                empty.put("myCcCount", 0);
                empty.put("ccRunningCount", 0);
                empty.put("myCcRunningCount", 0);
                empty.put("allRunningCount", 0);
                empty.put("totalNum", 0);
                return R.ok(empty);
            }
        }
        final String uid = resolvedUserId;
        final String fid = formId;
        long todoRunning = instInfoMapper.countTodoByFormIdAndUserId(fid, uid);
        long myApplyRunningCount = instInfoMapper.countMyApplyRunningByFormId(fid, uid);
        long doneRunningCount = instInfoMapper.countDoneRunningByFormIdAndUserId(fid, uid);
        long ccRunningCount = instInfoMapper.countCcToUserRunningByFormId(fid, uid);
        long myCcRunningCount = instInfoMapper.countCcFromUserRunningByFormId(fid, uid);
        long allRunningCount = todoRunning + doneRunningCount + myApplyRunningCount + ccRunningCount + myCcRunningCount;
        // 20260804-超过 Map.of 10-entry 上限（12 对 key-value 共 24 个参数），
        // 改用 Map.ofEntries 替代（Java 9+）。
        return R.ok(Map.ofEntries(
                Map.entry("todoCount", todoRunning),
                Map.entry("doneCount", doneRunningCount),
                Map.entry("myApplyCount", myApplyRunningCount),
                Map.entry("myApplyRunningCount", myApplyRunningCount),
                Map.entry("doneRunningCount", doneRunningCount),
                Map.entry("ccCount", ccRunningCount),
                Map.entry("myCcCount", myCcRunningCount),
                Map.entry("ccRunningCount", ccRunningCount),
                Map.entry("myCcRunningCount", myCcRunningCount),
                Map.entry("allRunningCount", allRunningCount),
                // 20260804-兼容旧字段：前端 updateCounts 里 .totalNum 兜底
                Map.entry("totalNum", allRunningCount)
        ));
    }

    @GetMapping("/done")
    @Operation(summary = "获取已办任务")
    public R<Map<String, Object>> done(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer pageSize) {
        // 兼容策略：同时支持 page/pageNum、size/pageSize，且统一按前端常用 1-based 页码解释，
        // 避免页码语义偏差导致“第一页丢数据”的假可用。
        int resolvedPageSize = pageSize != null && pageSize > 0 ? pageSize : (size != null && size > 0 ? size : 20);
        int rawPageNo = pageNum != null ? pageNum : (page != null ? page : 1);
        int resolvedPageNo = rawPageNo <= 0 ? 1 : rawPageNo;
        int offset = (resolvedPageNo - 1) * resolvedPageSize;

        List<TaskVO> list = taskApplicationService.getMyDoneTasks(userId, offset, resolvedPageSize);
        long total = taskApplicationService.getMyDoneTasksCount(userId);
        return R.ok(Map.of("list", list, "total", total, "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
    }

    @GetMapping("/my-apply")
    @Operation(summary = "获取我发起的任务(兼容task页)")
    public R<Map<String, Object>> myApply(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sn,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer pageSize) {
        int resolvedPageSize = pageSize != null && pageSize > 0 ? pageSize : (size != null && size > 0 ? size : 20);
        int rawPageNo = pageNum != null ? pageNum : (page != null ? page : 1);
        int resolvedPageNo = rawPageNo <= 0 ? 1 : rawPageNo;

        // 20260723-修复：前端 fetchMyApplyList 不传 userId 时不能让 starter=null 全表返回，
        // 也不能让 SQL 漏掉 starter 过滤导致出现跨用户的流程混入。当前 userId 为空 → 用 SaToken 兜底；
        // 取不到登录态 → 返回空集（与 /my-launch 行为一致）。
        String resolvedUserId = userId;
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            try {
                resolvedUserId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[我申请] 无法获取用户ID");
                return R.ok(Map.of("list", java.util.List.of(), "total", 0,
                        "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
            }
        }

        ProcessInstanceQueryDTO query = new ProcessInstanceQueryDTO();
        query.setStarter(resolvedUserId);
        query.setName(keyword);
        query.setSn(sn);
        query.setCategoryId(categoryId);
        query.setPageNum(resolvedPageNo);
        query.setPageSize(resolvedPageSize);

        List<InstInfoVO> instList = processInstanceApplicationService.queryPage(query);
        long total = processInstanceApplicationService.countByQuery(query);
        List<TaskVO> list = instList.stream().map(this::toMyApplyTask).filter(Objects::nonNull).toList();
        // 20260801-诊断：打第一条 vo 实际序列化前后的 sn/businessKey,
        //          帮用户确认"toMyApplyTask 漏设 sn"修复是否生效。
        // 同时打"同一实例"在 [/all] tab 也有的值，用于跨 tab 对账。
        if (log.isInfoEnabled() && !list.isEmpty()) {
            TaskVO first = list.get(0);
            log.info("[诊断-my-apply] userId={} listSize={} firstVo.sn='{}' firstVo.businessKey='{}' firstVo.instId='{}'",
                    resolvedUserId, list.size(), first.getSn(), first.getBusinessKey(), first.getInstId());
        }
        return R.ok(Map.of("list", list, "total", total, "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
    }

    @GetMapping("/all")
    @Operation(summary = "获取全部任务(个人视角去重并集：待办∪已办∪我的申请∪我抄送的∪抄送我的)")
    public R<Map<String, Object>> all(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sn,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer pageSize) {
        int resolvedPageSize = pageSize != null && pageSize > 0 ? pageSize : (size != null && size > 0 ? size : 20);
        int rawPageNo = pageNum != null ? pageNum : (page != null ? page : 1);
        int resolvedPageNo = rawPageNo <= 0 ? 1 : rawPageNo;

        // 解析 userId：未传时从 SaToken 兜底。无法定位用户直接返回空，避免无登录态时返回全表。
        String resolvedUserId = userId;
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            try {
                resolvedUserId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[全部] 无法获取用户ID");
                return R.ok(Map.of("list", List.of(), "total", 0,
                        "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
            }
        }
        // lambda 捕获要求 effectively final：提取一份 final 副本供后续 lambda 使用
        final String uid = resolvedUserId;

        // 20260724-修复：旧的 /all 实现走 processInstanceApplicationService.queryPage 全表查询，
        // 1) 不区分“与我有关”的流程 → 把组织里所有流程都拉了回来，加 delete_status 过滤后仍出现“少于个人 tab”假象；
        // 2) 与“个人全景”的语义完全不一致（应该是 个人五路并集 后按 instId 去重）。
        // 新实现 = 我的待办 ∪ 我的已办 ∪ 我的申请 ∪ 我抄送的 ∪ 抄送我的，按 instId 去重，
        // 再按 createTime desc 排序做服务端分页。
        int perSourceCap = 500; // 每路最大拉取条数，防止单用户实例爆炸式把 JVM 打爆
        try {
            // 1) 我的待办（fe_wf_step_sign_user，未完成）
            List<TaskVO> todoList = new java.util.ArrayList<>(taskApplicationService.getMyTasks(uid));
            capListInPlace(todoList, perSourceCap);

            // 2) 我的已办（fe_wf_step_sign_user，deal_status=1），用 page=0/size=500 取首批
            List<TaskVO> doneList = new java.util.ArrayList<>(
                    taskApplicationService.getMyDoneTasks(uid, 0, perSourceCap));
            capListInPlace(doneList, perSourceCap);

            // 3) 我的申请（fe_wf_inst_info.starter = me）
            java.util.List<InstInfoPO> myApplyPos = instInfoMapper.selectByStarterWithFilter(
                    uid, null, null, 0, perSourceCap);
            java.util.Map<String, String> applyHandlerMap = batchCurhandler(myApplyPos.stream()
                    .map(InstInfoPO::getInstId).filter(java.util.Objects::nonNull).toList());
            List<TaskVO> myApplyList = new java.util.ArrayList<>();
            for (InstInfoPO po : myApplyPos) {
                TaskVO vo = myApplyTaskFromInstPo(po, applyHandlerMap);
                if (vo != null) myApplyList.add(vo);
            }
            capListInPlace(myApplyList, perSourceCap);

            // 4) 抄送我的（fe_wf_inst_cc.cc_to_user_id = me，type=received）
            java.util.List<InstCc> receivedCc = instCcApplicationService.getByUserId(uid).stream()
                    .filter(item -> safeEquals(uid, item.getCcToUserId()))
                    .toList();
            java.util.Map<String, InstInfoPO> receivedInstMap = batchInstInfo(receivedCc.stream()
                    .map(InstCc::getInstId).filter(java.util.Objects::nonNull).toList());
            java.util.Map<String, String> receivedHandlerMap = batchCurhandler(receivedCc.stream()
                    .map(InstCc::getInstId).filter(java.util.Objects::nonNull).toList());
            List<TaskVO> receivedList = new java.util.ArrayList<>();
            for (InstCc cc : receivedCc) {
                TaskVO vo = toCcTask(cc, receivedInstMap, receivedHandlerMap);
                if (vo != null) receivedList.add(vo);
            }
            capListInPlace(receivedList, perSourceCap);

            // 5) 我抄送的（fe_wf_inst_cc.cc_form_user_id = me，type=sent）
            java.util.List<InstCc> sentCc = instCcApplicationService.getByUserId(uid).stream()
                    .filter(item -> safeEquals(uid, item.getCcFormUserId()))
                    .toList();
            java.util.Map<String, InstInfoPO> sentInstMap = batchInstInfo(sentCc.stream()
                    .map(InstCc::getInstId).filter(java.util.Objects::nonNull).toList());
            java.util.Map<String, String> sentHandlerMap = batchCurhandler(sentCc.stream()
                    .map(InstCc::getInstId).filter(java.util.Objects::nonNull).toList());
            List<TaskVO> sentList = new java.util.ArrayList<>();
            for (InstCc cc : sentCc) {
                TaskVO vo = toCcTask(cc, sentInstMap, sentHandlerMap);
                if (vo != null) sentList.add(vo);
            }
            capListInPlace(sentList, perSourceCap);

            // 6) 五路并集去重（按 instId；instId 为空则按 taskId 兜底，避免不同源同一空 key 误并）
            java.util.LinkedHashMap<String, TaskVO> union = new java.util.LinkedHashMap<>();
            addAllToUnion(union, todoList);
            addAllToUnion(union, doneList);
            addAllToUnion(union, myApplyList);
            addAllToUnion(union, receivedList);
            addAllToUnion(union, sentList);

            List<TaskVO> merged = new java.util.ArrayList<>(union.values());

            // 7) 关键词/流水号再过滤一次（前面的 service 已部分过滤，这里兜底防漏）
            final String kw = firstNonBlank(keyword);
            final String snValue = firstNonBlank(sn);
            if (kw != null || snValue != null) {
                merged = merged.stream().filter(task -> {
                    if (kw != null) {
                        String title = safeText(task.getInstName());
                        String proc = safeText(task.getProcKey());
                        if (!title.contains(kw) && !proc.contains(kw)) return false;
                    }
                    if (snValue != null) {
                        String bk = safeText(task.getInstId());
                        if (!bk.contains(snValue)) return false;
                    }
                    return true;
                }).toList();
            }

            // 8) 按 createTime desc 排序（createTime 为空时退回到 0，避免空串破坏排序）
            merged.sort((a, b) -> {
                String av = a.getCreateTime();
                String bv = b.getCreateTime();
                if (av == null) av = "";
                if (bv == null) bv = "";
                return bv.compareTo(av);
            });

            long total = merged.size();
            int fromIndex = (resolvedPageNo - 1) * resolvedPageSize;
            int toIndex = Math.min(fromIndex + resolvedPageSize, merged.size());
            List<TaskVO> pageList = fromIndex >= merged.size() ? List.of() : merged.subList(fromIndex, toIndex);

            return R.ok(Map.of("list", pageList, "total", total,
                    "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
        } catch (Exception e) {
            log.error("[全部] 失败: userId={}, err={}", resolvedUserId, e.getMessage(), e);
            return R.fail("获取全部任务失败：" + e.getMessage());
        }
    }

    /** 限制列表在指定大小内（In-place，超出截断），防御单用户实例爆炸 */
    private static <T> void capListInPlace(List<T> list, int cap) {
        if (list == null) return;
        if (list.size() > cap) {
            // 保留最近 cap 条（按列表当前顺序，符合前端一般"最新在前"的预期）
            list.subList(cap, list.size()).clear();
        }
    }

    /** 合并进并集。dedup key：instId 优先，instId 为空退到 taskId。 */
    private static void addAllToUnion(java.util.Map<String, TaskVO> union, List<TaskVO> src) {
        if (src == null) return;
        for (TaskVO vo : src) {
            if (vo == null) continue;
            String key = vo.getInstId();
            if (key == null || key.isBlank()) {
                key = vo.getTaskId();
            }
            if (key == null || key.isBlank()) continue;
            union.putIfAbsent(key, vo);
        }
    }

    /** 批量补全 instId → InstInfoPO */
    private java.util.Map<String, InstInfoPO> batchInstInfo(java.util.List<String> instIds) {
        java.util.Map<String, InstInfoPO> map = new java.util.HashMap<>();
        if (instIds == null || instIds.isEmpty()) return map;
        // 一次查回一页所需的全部实例：逐条 selectByInstId 会随列表长度线性放大查询次数
        for (int from = 0; from < instIds.size(); from += INST_INFO_QUERY_BATCH) {
            int to = Math.min(from + INST_INFO_QUERY_BATCH, instIds.size());
            java.util.List<String> part = instIds.subList(from, to);
            try {
                java.util.List<InstInfoPO> pos = instInfoMapper.selectByInstIds(part);
                if (pos != null) {
                    for (InstInfoPO po : pos) {
                        if (po.getInstId() != null) map.putIfAbsent(po.getInstId(), po);
                    }
                }
            } catch (Exception e) {
                log.warn("[全部/batchInstInfo] 批量查询实例失败: size={}, err={}", part.size(), e.getMessage());
            }
        }
        return map;
    }

    /** 批量补全 instId → curhandler */
    private java.util.Map<String, String> batchCurhandler(java.util.List<String> instIds) {
        java.util.Map<String, String> map = new java.util.HashMap<>();
        if (instIds == null || instIds.isEmpty()) return map;
        try {
            var steps = instStepMapper.selectCurrentStepsByInstIds(new java.util.ArrayList<>(instIds));
            if (steps != null) {
                for (InstStepPO step : steps) {
                    if (step.getInstId() != null && step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                        map.putIfAbsent(step.getInstId(), step.getCurhandler());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[全部/batchCurhandler] 批量查询 curhandler 失败: {}", e.getMessage());
        }
        return map;
    }

    /**
     * 我的申请路径：InstInfoPO → TaskVO（含 curhandler 兜底）。
     * 与 toMyApplyTask(InstInfoVO) 不同的是这里直接吃 PO，少一次 VO 转换。
     */
    private TaskVO myApplyTaskFromInstPo(InstInfoPO po, java.util.Map<String, String> handlerMap) {
        if (po == null) return null;
        TaskVO vo = new TaskVO();
        vo.setTaskId(po.getInstId()); // 我的申请没有单独 taskId，用 instId 顶一下
        vo.setInstId(po.getInstId());
        vo.setProcKey(po.getProcKey());
        vo.setProcId(po.getProcId());
        vo.setInstName(po.getProcessName() != null ? po.getProcessName() : po.getName());
        vo.setSn(po.getSn());
        vo.setStatus(po.getStatus());
        vo.setUrgency(po.getUrgency());
        vo.setCurrentStepName(po.getCurrentStepName());
        vo.setCurstep(po.getCurrentStepName());
        // 申请人 = inst_info.starter（join 用户表填充交给前端/userName展示）
        vo.setStarter(po.getStarter());
        vo.setUserName(po.getStarter());
        // 20260801-补：starterName = 发起人真名（前端"申请人"列显示）
        if (po.getStarter() != null && !po.getStarter().isBlank()) {
            String starterRealName = resolveUserRealName(po.getStarter());
            if (starterRealName != null && !starterRealName.isBlank()) {
                vo.setStarterName(starterRealName);
            }
        }
        vo.setStartdate(po.getStartime() != null ? po.getStartime().toString() : null);
        vo.setCreateTime(po.getStartime() != null ? po.getStartime().toString() : null);
        // 20260803-修复：isru 应根据 status 计算，false 表示"流程已结束"，true 表示"流程运行中"
        vo.setIsru(po.getStatus() == null || po.getStatus() != 3);
        vo.setIsEnd(po.getStatus() != null && po.getStatus() == 3 ? 1 : 0);
        vo.setBusinessKey(po.getBusinessKey());
        /**
         * 20260801-补：透传业务类型（fe_wf_inst_info.business_type）——
         * enrichTasks 走 selectByInstId 会设，但 myApplyTaskFromInstPo 直接吃 PO 也要设，
         * 否则"我的申请"和"全部"tab 的"业务类型"列空缺。
         */
        vo.setBusinessType(po.getBusinessType());
        vo.setHoldUpStatus(po.getHoldUpStatus());
        /**
         * 20260801-修复：流程已结束（status 3/9/99）→ 显式置 null curhandler。
         * 旧实现：handlerMap.get(...) 对已结束实例本就是 null（SQL 过滤了 deal_time IS NULL），
         * 但前端列兜底链会把 row.userName（=starter）当成"当前办理人"显示，造成流程已结束还显示"申请人"。
         * 即便后端返回 null，前端也有兜底链把 userName 顶上，所以必须前端后端一起改：
         *   - 后端：status=3/9/99 时显式 null，明确告诉前端"这流程已经没有当前办理人"
         *   - 前端：列渲染遇到 isEnd=1 || status=3/9/99 时直接显示 "—"，不做兜底
         */
        boolean instEnded = po.getStatus() != null && (po.getStatus() == 3 || po.getStatus() == 9 || po.getStatus() == 99);
        String handler = instEnded ? null : handlerMap.get(po.getInstId());
        vo.setCurhandler(handler);
        vo.setCurrentHandler(handler);
        return vo;
    }

    @GetMapping("/copy")
    @Operation(summary = "获取抄送任务(兼容task页)")
    public R<Map<String, Object>> copy(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sn,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer pageSize) {
        int resolvedPageSize = pageSize != null && pageSize > 0 ? pageSize : (size != null && size > 0 ? size : 20);
        int rawPageNo = pageNum != null ? pageNum : (page != null ? page : 1);
        int resolvedPageNo = rawPageNo <= 0 ? 1 : rawPageNo;

        List<InstCc> all = instCcApplicationService.getByUserId(userId);
        List<InstCc> filtered = all.stream().filter(item -> {
            if ("sent".equalsIgnoreCase(type) && !safeEquals(userId, item.getCcFormUserId())) {
                return false;
            }
            if ((type == null || type.isBlank() || "received".equalsIgnoreCase(type))
                    && !safeEquals(userId, item.getCcToUserId())) {
                return false;
            }
            if (keyword != null && !keyword.isBlank()) {
                String title = safeText(item.getTitle());
                if (!title.contains(keyword)) {
                    return false;
                }
            }
            if (sn != null && !sn.isBlank()) {
                String businessKey = safeText(item.getInstId());
                if (!businessKey.contains(sn)) {
                    return false;
                }
            }
            if (categoryId != null && !categoryId.isBlank()) {
                String ccCategoryId = "";
                if (!categoryId.equals(ccCategoryId)) {
                    return false;
                }
            }
            return true;
        }).toList();

        // 20260717-修复：批量查询 inst_info 补全抄送列表字段（对齐旧端 /process/instlist 的抄送返回结构）
        // 旧端返回字段：instid/name/sn/status/urgency/curstep/curhandler/userName/startdate/ccTime/readTime
        java.util.Set<String> ccInstIds = filtered.stream()
                .map(InstCc::getInstId)
                .filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        java.util.Map<String, InstInfoPO> instMap = batchInstInfo(new java.util.ArrayList<>(ccInstIds));
        java.util.Map<String, String> handlerMap = new java.util.HashMap<>();
        if (!ccInstIds.isEmpty()) {
            try {
                var steps = instStepMapper.selectCurrentStepsByInstIds(new java.util.ArrayList<>(ccInstIds));
                if (steps != null) {
                    for (InstStepPO step : steps) {
                        if (step.getInstId() != null && step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                            handlerMap.put(step.getInstId(), step.getCurhandler());
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[抄送列表] 批量查询curhandler失败: {}", e.getMessage());
            }
        }

        int fromIndex = (resolvedPageNo - 1) * resolvedPageSize;
        if (fromIndex >= filtered.size()) {
            return R.ok(java.util.Map.of("list", java.util.List.of(), "total", filtered.size(), "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
        }
        int toIndex = Math.min(fromIndex + resolvedPageSize, filtered.size());
        List<TaskVO> list = filtered.subList(fromIndex, toIndex).stream()
                .map(cc -> toCcTask(cc, instMap, handlerMap))
                .filter(Objects::nonNull)
                .toList();
        return R.ok(java.util.Map.of("list", list, "total", filtered.size(), "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
    }

    @GetMapping("/done/count")
    @Operation(summary = "获取已办数量")
    public R<Long> doneCount(@RequestParam(required = false) String userId) {
        return R.ok(taskApplicationService.getMyDoneTasksCount(userId));
    }

    // ==================== 我发起的任务（兼容前端 /workflow/task/my-launch） ====================

    /**
     * 获取我发起的任务列表 - 前端调用: GET /workflow/task/my-launch
     * 对应旧端 /process/yiBanList 或类似的发起列表接口
     */
    @GetMapping("/my-launch")
    @Operation(summary = "获取我发起的任务")
    public R<Map<String, Object>> myLaunch(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sn,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer pageSize) {
        log.info("[我发起] userId={}, keyword={}, sn={}", userId, keyword, sn);

        int resolvedPageSize = pageSize != null && pageSize > 0 ? pageSize : (size != null && size > 0 ? size : 20);
        int rawPageNo = pageNum != null ? pageNum : (page != null ? page : 1);
        int resolvedPageNo = rawPageNo <= 0 ? 1 : rawPageNo;

        // 解析 userId：优先使用参数，否则从安全上下文获取
        String resolvedUserId = userId;
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            try {
                resolvedUserId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[我发起] 无法获取用户ID");
                return R.ok(java.util.Map.of("list", java.util.List.of(), "total", 0, "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
            }
        }

        // SQL 级别分页和过滤
        try {
            int offset = (resolvedPageNo - 1) * resolvedPageSize;
            List<InstInfoPO> pageList = instInfoMapper.selectByStarterWithFilter(
                    resolvedUserId,
                    keyword,
                    sn,
                    offset,
                    resolvedPageSize
            );
            long total = instInfoMapper.countByStarterWithFilter(resolvedUserId, keyword, sn);

            // 转换为 TaskVO 列表
            List<TaskVO> voList = pageList.stream().map(inst -> {
                TaskVO vo = new TaskVO();
                vo.setInstId(inst.getInstId());
                vo.setInstName(inst.getProcessName() != null ? inst.getProcessName() : inst.getTitle());
                vo.setSn(inst.getSn());
                vo.setProcId(inst.getProcId());
                vo.setProcKey(inst.getProcKey());
                vo.setStatus(inst.getStatus());
                vo.setUrgency(inst.getUrgency());
                vo.setCurrentStepName(inst.getCurrentStepName());
                vo.setCurstep(inst.getCurrentStepName());
                vo.setStarter(inst.getStarter());
                // 20260803-修复：isru 应根据 status 计算，不是固定 false
                vo.setIsru(inst.getStatus() == null || inst.getStatus() != 3);
                vo.setIsEnd(inst.getStatus() != null && inst.getStatus() == 3 ? 1 : 0);
                vo.setHoldUpStatus(inst.getHoldUpStatus());
                vo.setStartdate(inst.getStartime() != null ? inst.getStartime().toString() : null);
                return vo;
            }).toList();

            return R.ok(java.util.Map.of("list", voList, "total", total, "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
        } catch (Exception e) {
            log.error("[我发起] 查询失败: userId={}, keyword={}, sn={}, error={}", resolvedUserId, keyword, sn, e.getMessage(), e);
            return R.fail("查询我发起的流程失败");
        }
    }

    // ==================== 快捷审批（兼容前端 /workflow/task/approve） ====================

    /**
     * 快捷审批 - 前端调用: POST /workflow/task/approve
     * 直接同意任务，无需选择下一步
     */
    @PostMapping("/approve")
    @Operation(summary = "快捷审批(直接同意)")
    // 20261015-chenweihua：补幂等并归入 wf:complete 业务域。
    // 为什么：此前该兼容入口与 /wf/task/complete、/process/submit 各自独立，
    // 前端从不同入口重复提交同一 taskId 时互不感知，会被重复处理。
    @Idempotent(key = "#data['taskId'] + ':' + #data['userId']",
                scope = "wf:complete",
                expireSeconds = 30,
                message = "任务正在提交中，请勿重复提交")
    public R<Void> approve(@RequestBody Map<String, Object> data) {
        log.info("[快捷审批] data={}", data);
        String taskId = data.get("taskId") != null ? String.valueOf(data.get("taskId")) : null;
        String opinion = data.get("opinion") != null ? String.valueOf(data.get("opinion")) : null;

        if (taskId == null || taskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }

        // 获取 userId（可选）
        String userId = data.get("userId") != null ? String.valueOf(data.get("userId")) : null;
        if (userId == null || userId.isBlank()) {
            try {
                userId = LoginHelper.getUserIdStr();
            } catch (Exception ignore) {
            }
        }

        try {
            // 快捷审批等同于同意，使用 TaskActionDTO
            TaskActionDTO dto = new TaskActionDTO();
            dto.setTaskId(taskId);
            dto.setOpinion(opinion);
            dto.setApprovalResult(1); // 1=通过
            taskApplicationService.completeTask(taskId, dto);
            return R.ok();
        } catch (Exception e) {
            log.error("[快捷审批] 失败: taskId={}, err={}", taskId, e.getMessage());
            return R.fail("审批失败: " + e.getMessage());
        }
    }

    // ==================== 退回（兼容前端 /workflow/task/return） ====================

    /**
     * 退回任务 - 前端调用: POST /workflow/task/return
     * 退回任务到发起人或指定步骤
     */
    @PostMapping("/return")
    @Operation(summary = "退回任务")
    public R<Void> returnTask(@RequestBody Map<String, Object> data) {
        log.info("[退回任务] data={}", data);
        String taskId = data.get("taskId") != null ? String.valueOf(data.get("taskId")) : null;
        String opinion = data.get("opinion") != null ? String.valueOf(data.get("opinion")) : null;
        String targetStepId = data.get("targetStepId") != null ? String.valueOf(data.get("targetStepId")) : null;

        if (taskId == null || taskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }

        String userId = data.get("userId") != null ? String.valueOf(data.get("userId")) : null;
        if (userId == null || userId.isBlank()) {
            try {
                userId = LoginHelper.getUserIdStr();
            } catch (Exception ignore) {
            }
        }

        try {
            if (targetStepId != null && !targetStepId.isBlank()) {
                // 驳回到指定步骤
                taskApplicationService.rejectTaskToStep(taskId, targetStepId, opinion, userId);
            } else {
                // 驳回到发起人
                taskApplicationService.rejectTask(taskId, opinion, userId);
            }
            return R.ok();
        } catch (Exception e) {
            log.error("[退回任务] 失败: taskId={}, err={}", taskId, e.getMessage());
            return R.fail("退回失败: " + e.getMessage());
        }
    }

    // ==================== 取消签收（兼容前端 /workflow/task/unclaim） ====================

    /**
     * 取消签收任务 - 前端调用: POST /workflow/task/{taskId}/unclaim
     * 将签收的任务释放回待签收池
     */
    @PostMapping("/{taskId}/unclaim")
    @Operation(summary = "取消签收任务")
    public R<Void> unclaimTask(@PathVariable String taskId) {
        log.info("[取消签收] taskId={}", taskId);
        if (taskId == null || taskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }
        try {
            taskApplicationService.unclaimTask(taskId);
            return R.ok();
        } catch (Exception e) {
            log.error("[取消签收] 失败: taskId={}, err={}", taskId, e.getMessage());
            return R.fail("取消签收失败: " + e.getMessage());
        }
    }

    // ==================== 抄送任务相关接口（兼容前端 /workflow/task/cc/*） ====================

    /**
     * 获取抄送任务列表（/cc 别名，对齐前端 fetchCcTaskList）
     * 前端调用: GET /workflow/task/cc?type=received
     */
    @GetMapping("/cc")
    @Operation(summary = "获取抄送任务列表(cc别名)")
    public R<Map<String, Object>> ccList(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sn,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageNum,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Integer pageSize) {
        int resolvedPageSize = pageSize != null && pageSize > 0 ? pageSize : (size != null && size > 0 ? size : 20);
        int rawPageNo = pageNum != null ? pageNum : (page != null ? page : 1);
        int resolvedPageNo = rawPageNo <= 0 ? 1 : rawPageNo;

        String typeStr = type != null ? String.valueOf(type) : null;
        List<InstCc> all = instCcApplicationService.getByUserId(userId);
        List<InstCc> filtered = all.stream().filter(item -> {
            if ("sent".equalsIgnoreCase(typeStr) || "1".equals(String.valueOf(type))) {
                if (!safeEquals(userId, item.getCcFormUserId())) return false;
            } else {
                if (!safeEquals(userId, item.getCcToUserId())) return false;
            }
            if (keyword != null && !keyword.isBlank()) {
                String title = safeText(item.getTitle());
                if (!title.contains(keyword)) return false;
            }
            if (sn != null && !sn.isBlank()) {
                String businessKey = safeText(item.getInstId());
                if (!businessKey.contains(sn)) return false;
            }
            return true;
        }).toList();

        // 批量查询 inst_info 和 curhandler
        java.util.Set<String> ccInstIds = filtered.stream()
                .map(InstCc::getInstId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        java.util.Map<String, InstInfoPO> instMap = batchInstInfo(new java.util.ArrayList<>(ccInstIds));
        java.util.Map<String, String> handlerMap = new java.util.HashMap<>();
        if (!ccInstIds.isEmpty()) {
            try {
                var steps = instStepMapper.selectCurrentStepsByInstIds(new java.util.ArrayList<>(ccInstIds));
                if (steps != null) {
                    for (InstStepPO step : steps) {
                        if (step.getInstId() != null && step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                            handlerMap.put(step.getInstId(), step.getCurhandler());
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[抄送列表/cc] 批量查询curhandler失败: {}", e.getMessage());
            }
        }

        int fromIndex = (resolvedPageNo - 1) * resolvedPageSize;
        if (fromIndex >= filtered.size()) {
            return R.ok(java.util.Map.of("list", java.util.List.of(), "total", filtered.size(), "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
        }
        int toIndex = Math.min(fromIndex + resolvedPageSize, filtered.size());
        List<TaskVO> list = filtered.subList(fromIndex, toIndex).stream()
                .map(cc -> toCcTask(cc, instMap, handlerMap))
                .filter(Objects::nonNull)
                .toList();
        return R.ok(java.util.Map.of("list", list, "total", filtered.size(), "pageNum", resolvedPageNo, "pageSize", resolvedPageSize));
    }

    /**
     * 确认抄送（标记为已读）- 前端调用: PUT /workflow/task/cc/{id}/confirm
     */
    @PutMapping("/cc/{id}/confirm")
    @Operation(summary = "确认抄送(标记已读)")
    public R<Void> confirmCc(@PathVariable String id) {
        log.info("[确认抄送] id={}", id);
        try {
            Long ccId = Long.parseLong(id);
            instCcMapper.updateReadTimeByCcId(ccId, LocalDateTime.now());
            return R.ok();
        } catch (NumberFormatException e) {
            log.warn("[确认抄送] 解析ccId失败: id={}", id);
            return R.fail("无效的抄送ID");
        }
    }

    /**
     * 删除抄送 - 前端调用: DELETE /workflow/task/cc/{id}
     */
    @DeleteMapping("/cc/{id}")
    @Operation(summary = "删除抄送")
    public R<Void> deleteCc(@PathVariable String id) {
        log.info("[删除抄送] id={}", id);
        try {
            Long ccId = Long.parseLong(id);
            int rows = instCcMapper.deleteByCcId(ccId);
            if (rows > 0) {
                return R.ok();
            } else {
                return R.fail("抄送记录不存在");
            }
        } catch (NumberFormatException e) {
            log.warn("[删除抄送] 解析ccId失败: id={}", id);
            return R.fail("无效的抄送ID");
        }
    }

    // ==================== 意见相关接口（兼容前端 /workflow/opinion/*） ====================

    /**
     * 获取意见列表 - 前端调用: GET /workflow/opinion/list 或 GET /workflow/step/opinions
     */
    @GetMapping({"/opinion/list", "/opinion", "/step/opinions"})
    @Operation(summary = "获取意见列表")
    public R<List<OpinionVO>> opinionList(
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String stepId) {
        log.info("[意见列表] instId={}, stepId={}", instId, stepId);
        if (instId == null || instId.isBlank()) {
            return R.ok(java.util.List.of());
        }
        List<OpinionVO> list;
        if (stepId != null && !stepId.isBlank()) {
            list = opinionApplicationService.getOpinionsByStepId(stepId)
                    .stream()
                    .map(po -> org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter.INSTANCE.toOpinionVO(po))
                    .toList();
        } else {
            list = opinionApplicationService.getOpinionsByInstId(instId)
                    .stream()
                    .map(po -> org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter.INSTANCE.toOpinionVO(po))
                    .toList();
        }
        return R.ok(list);
    }

    /**
     * 添加意见 - 前端调用: POST /workflow/opinion
     */
    @PostMapping("/opinion")
    @Operation(summary = "添加意见")
    public R<OpinionVO> addOpinion(@RequestBody AddOpinionRequest request) {
        log.info("[添加意见] instId={}, stepId={}, content={}", request.instId, request.stepId, request.content);
        var po = opinionApplicationService.addOpinion(
                request.instId,
                request.stepId,
                request.content,
                request.userId,
                request.userName,
                request.opinionType
        );
        return R.ok(org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter.INSTANCE.toOpinionVO(po));
    }

    @Data
    public static class AddOpinionRequest {
        private String instId;
        private String stepId;
        private String content;
        private String userId;
        private String userName;
        private String opinionType;
    }

    // ==================== 快捷意见列表（兼容前端 /workflow/task/quick-opinion） ====================

    /**
     * 获取快捷意见列表 - 前端调用: GET /workflow/task/quick-opinion
     * 返回用户配置的快捷意见（不含分组结构）
     */
    @GetMapping("/quick-opinion")
    @Operation(summary = "获取快捷意见列表")
    public R<List<QuickOpinionDTO>> quickOpinionList(@RequestParam(required = false) String userId) {
        log.info("[快捷意见列表] userId={}", userId);
        Long resolvedUserId;
        if (userId != null && !userId.isBlank()) {
            try {
                resolvedUserId = Long.parseLong(userId);
            } catch (NumberFormatException e) {
                log.warn("[快捷意见列表] userId解析失败: {}", userId);
                return R.ok(List.of());
            }
        } else {
            try {
                resolvedUserId = LoginHelper.getUserId();
            } catch (Exception e) {
                log.warn("[快捷意见列表] 获取当前用户失败");
                return R.ok(List.of());
            }
        }
        List<QuickOpinionDTO> list = quickOpinionService.list(resolvedUserId);
        return R.ok(list);
    }

    /**
     * 获取快捷意见分组列表 - 前端调用: GET /workflow/task/quick-opinion/group
     * 返回用户配置的快捷意见（包含分组结构）
     */
    @GetMapping("/quick-opinion/group")
    @Operation(summary = "获取快捷意见分组列表")
    public R<List<Map<String, Object>>> quickOpinionGroupList(@RequestParam(required = false) String userId) {
        log.info("[快捷意见分组] userId={}", userId);
        Long resolvedUserId;
        if (userId != null && !userId.isBlank()) {
            try {
                resolvedUserId = Long.parseLong(userId);
            } catch (NumberFormatException e) {
                log.warn("[快捷意见分组] userId解析失败: {}", userId);
                return R.ok(List.of());
            }
        } else {
            try {
                resolvedUserId = LoginHelper.getUserId();
            } catch (Exception e) {
                log.warn("[快捷意见分组] 获取当前用户失败");
                return R.ok(List.of());
            }
        }
        List<QuickOpinionDTO> opinions = quickOpinionService.list(resolvedUserId);
        // 按 groupId 分组
        java.util.Map<Long, List<QuickOpinionDTO>> groupMap = opinions.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        dto -> dto.getGroupId() != null ? dto.getGroupId() : 0L
                ));
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (var entry : groupMap.entrySet()) {
            Map<String, Object> groupItem = new java.util.HashMap<>();
            groupItem.put("groupId", entry.getKey());
            groupItem.put("opinions", entry.getValue());
            result.add(groupItem);
        }
        return R.ok(result);
    }

    // ==================== 收藏接口（兼容前端 /workflow/task/favorite） ====================

    /**
     * 收藏流程 - 前端调用: POST /workflow/task/favorite
     */
    @PostMapping("/favorite")
    @Operation(summary = "收藏流程")
    public R<Void> favorite(@RequestBody Map<String, Object> data) {
        log.info("[收藏流程] data={}", data);
        String procKey = data.get("procKey") != null ? String.valueOf(data.get("procKey")) : null;
        String userId = data.get("userId") != null ? String.valueOf(data.get("userId")) : null;

        if (procKey == null || procKey.isBlank()) {
            return R.fail("流程定义Key不能为空");
        }

        // 获取当前用户
        if (userId == null || userId.isBlank()) {
            try {
                userId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[收藏流程] 获取用户失败");
                return R.fail("用户未登录");
            }
        }

        try {
            favoriteProcessApplicationService.favorite(userId, procKey);
            return R.ok();
        } catch (Exception e) {
            log.error("[收藏流程] 失败: procKey={}, err={}", procKey, e.getMessage());
            return R.fail("收藏失败: " + e.getMessage());
        }
    }

    /**
     * 取消收藏流程 - 前端调用: POST /workflow/task/unfavorite 或 DELETE /workflow/task/favorite
     */
    @PostMapping("/unfavorite")
    @Operation(summary = "取消收藏流程")
    public R<Void> unfavorite(@RequestBody Map<String, Object> data) {
        log.info("[取消收藏] data={}", data);
        String procKey = data.get("procKey") != null ? String.valueOf(data.get("procKey")) : null;
        String userId = data.get("userId") != null ? String.valueOf(data.get("userId")) : null;

        // 获取当前用户
        if (userId == null || userId.isBlank()) {
            try {
                userId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[取消收藏] 获取用户失败");
                return R.fail("用户未登录");
            }
        }

        try {
            if (procKey != null && !procKey.isBlank()) {
                favoriteProcessApplicationService.cancelFavorite(userId, procKey);
            } else {
                return R.fail("流程定义Key不能为空");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("[取消收藏] 失败: procKey={}, err={}", procKey, e.getMessage());
            return R.fail("取消收藏失败: " + e.getMessage());
        }
    }

    /**
     * 获取收藏列表 - 前端调用: GET /workflow/task/favorites
     */
    @GetMapping("/favorites")
    @Operation(summary = "获取收藏列表")
    public R<Map<String, Object>> favoriteList(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        log.info("[收藏列表] userId={}, keyword={}, page={}, size={}", userId, keyword, page, size);

        // 获取当前用户
        if (userId == null || userId.isBlank()) {
            try {
                userId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[收藏列表] 获取当前用户失败");
                return R.ok(Map.of("list", List.of(), "total", 0));
            }
        }

        try {
            Map<String, Object> result = favoriteProcessApplicationService.getFavoriteList(userId, keyword, page, size);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[收藏列表] 失败: userId={}, err={}", userId, e.getMessage());
            return R.ok(Map.of("list", List.of(), "total", 0));
        }
    }

    @GetMapping("/{taskId}")
    @Operation(summary = "任务详情")
    public R<TaskVO> detail(@PathVariable String taskId) {
        return R.ok(taskApplicationService.getTaskDetail(taskId));
    }

    @GetMapping("/instance/{instId}")
    @Operation(summary = "实例任务列表")
    public R<?> tasksByInstance(@PathVariable String instId) {
        return R.ok(taskApplicationService.getTasksByInstance(instId));
    }

    @GetMapping("/{taskId}/next-steps")
    @Operation(summary = "获取下一步骤")
    public R<List<NextStepVO>> nextSteps(@PathVariable String taskId) {
        List<NextStepVO> result = taskApplicationService.getNextSteps(taskId, (Map<String, Object>) null);
        return R.ok(result);
    }

    @PostMapping("/next-steps")
    @Operation(summary = "获取下一步骤(兼容旧端POST)")
    public R<List<NextStepVO>> nextStepsByBody(@RequestBody(required = false) Map<String, Object> body,
                                               @RequestParam(required = false) String taskId) {
        // 兼容策略：旧端存在 POST 传参口径，这里必须显式承接，避免前端动作“请求成功但无数据”的假可用。
        String resolvedTaskId = taskId;
        if ((resolvedTaskId == null || resolvedTaskId.isBlank()) && body != null) {
            resolvedTaskId = stringValue(body, "taskId", "id");
        }
        if (resolvedTaskId == null || resolvedTaskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }
        return R.ok(taskApplicationService.getNextSteps(resolvedTaskId, body));
    }

    @GetMapping("/{taskId}/previous-source-step")
    @Operation(summary = "获取当前任务的上一步（退回上一步专用）")
    public R<Map<String, Object>> previousSourceStep(@PathVariable String taskId) {
        Map<String, Object> prev = taskApplicationService.getPreviousSourceStep(taskId);
        if (prev == null) {
            // 返回空数据让前端区分"没有上一步"与"异常"
            return R.ok(new HashMap<>());
        }
        return R.ok(prev);
    }

    @GetMapping("/{taskId}/all-submit-steps")
    @Operation(summary = "获取流程所有UserTask（自由提交专用）")
    public R<List<Map<String, Object>>> allSubmitSteps(@PathVariable String taskId) {
        return R.ok(taskApplicationService.getAllSubmitableSteps(taskId));
    }

    @GetMapping("/{taskId}/rejectable-steps")
    @Operation(summary = "获取可驳回步骤")
    public R<List<Map<String, Object>>> rejectableSteps(@PathVariable String taskId) {
        return R.ok(taskApplicationService.getRejectableSteps(taskId));
    }

    @PostMapping("/rejectable-steps")
    @Operation(summary = "获取可驳回步骤(兼容旧端POST)")
    public R<List<Map<String, Object>>> rejectableStepsByBody(@RequestBody(required = false) Map<String, Object> body,
                                                               @RequestParam(required = false) String taskId) {
        // 兼容策略：同一能力支持 GET/POST 双口径，避免旧脚本调用POST时被静默降级。
        String resolvedTaskId = taskId;
        if ((resolvedTaskId == null || resolvedTaskId.isBlank()) && body != null) {
            resolvedTaskId = stringValue(body, "taskId", "id");
        }
        if (resolvedTaskId == null || resolvedTaskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }
        return R.ok(taskApplicationService.getRejectableSteps(resolvedTaskId));
    }

    @GetMapping("/sign/users")
    @Operation(summary = "会签用户")
    public R<List<String>> signUsers(@RequestParam String instId, @RequestParam String stepId) {
        return R.ok(taskApplicationService.getSignUsers(instId, stepId));
    }

    @GetMapping("/sign/progress")
    @Operation(summary = "会签进度")
    public R<Map<String, Object>> signProgress(@RequestParam String instId, @RequestParam String stepId) {
        return R.ok(taskApplicationService.getSignProgress(instId, stepId));
    }

    // ==================== 删除流程实例（兼容前端 /workflow/task/instance/delete） ====================

    /**
     * 删除流程实例 - 前端调用: DELETE /workflow/task/instance/delete
     * 支持 reason 和 operatorId 参数（可选）
     */
    @DeleteMapping("/instance/delete")
    @Operation(summary = "删除流程实例(兼容)")
    public R<Void> deleteInstance(
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String operatorId) {
        if (instId == null || instId.isBlank()) {
            return R.fail("流程实例ID不能为空");
        }
        // operatorId 可选，未传时尝试从安全上下文获取
        String resolvedOperatorId = operatorId;
        if (resolvedOperatorId == null || resolvedOperatorId.isBlank()) {
            try {
                resolvedOperatorId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[删除流程] 获取用户失败");
                // 不阻断，继续执行
            }
        }
        try {
            // 调用 ProcessInstanceController 相同的服务方法
            processInstanceApplicationService.deleteProcessInst(instId, reason, resolvedOperatorId);
            return R.ok();
        } catch (Exception e) {
            log.error("[删除流程] 失败: instId={}, err={}", instId, e.getMessage());
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    @PostMapping("/urge")
    @Operation(summary = "催办流程(兼容task页)")
    public R<Void> urge(@RequestBody(required = false) Map<String, Object> body,
                        @RequestParam(required = false) String instId,
                        @RequestParam(required = false) String instanceId,
                        @RequestParam(required = false) String userId) {
        String resolvedInstId = firstNonBlank(instId, instanceId);
        if ((resolvedInstId == null || resolvedInstId.isBlank()) && body != null) {
            resolvedInstId = stringValue(body, "instId", "instanceId", "procInstId");
        }
        if (resolvedInstId == null || resolvedInstId.isBlank()) {
            return R.fail("流程实例ID不能为空");
        }

        String resolvedUserId = userId;
        if ((resolvedUserId == null || resolvedUserId.isBlank()) && body != null) {
            resolvedUserId = stringValue(body, "userId", "me", "operatorId");
        }
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            return R.fail("用户ID不能为空");
        }

        // 对齐约束：task 模块催办必须走真实落库链路，禁止“返回成功但不生成催办记录”的假可用。
        ProcessUrgeDTO dto = new ProcessUrgeDTO();
        dto.setInstId(resolvedInstId);
        dto.setStepId(body == null ? null : stringValue(body, "stepId"));
        dto.setTaskId(body == null ? null : stringValue(body, "taskId", "id"));
        dto.setFromUserId(resolvedUserId);
        dto.setToUserId(body == null ? null : stringValue(body, "targetUserId", "toUserId"));
        processOperationService.urgeProcess(dto);
        return R.ok();
    }

    @PostMapping("/claim")
    @Operation(summary = "签收/认领任务")
    public R<Void> claim(@RequestBody(required = false) Map<String, Object> body,
                         @RequestParam(required = false) String taskId,
                         @RequestParam(required = false) String userId) {
        // 兼容策略：前端历史上既有 query 传参，也有 body 传参；这里统一归一，避免“接口可调但参数形态不兼容”的假可用。
        String resolvedTaskId = taskId;
        if ((resolvedTaskId == null || resolvedTaskId.isBlank()) && body != null) {
            resolvedTaskId = stringValue(body, "taskId", "id");
        }
        if (resolvedTaskId == null || resolvedTaskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }

        String resolvedUserId = userId;
        if ((resolvedUserId == null || resolvedUserId.isBlank()) && body != null) {
            resolvedUserId = stringValue(body, "userId", "me", "operatorId");
        }
        taskApplicationService.claimTask(resolvedTaskId, resolvedUserId);
        return R.ok();
    }

    @PostMapping("/complete")
    @Operation(summary = "完成任务")
    // 20261015-chenweihua：补幂等并归入 wf:complete 业务域，与主审批入口互斥。
    @Idempotent(key = "#body.getTaskId() + ':' + #body.getUserId()",
                scope = "wf:complete",
                expireSeconds = 30,
                message = "任务正在提交中，请勿重复提交")
    public R<Void> complete(@Validated @RequestBody TaskActionDTO body) {
        taskApplicationService.completeTask(body.getTaskId(), body);
        return R.ok();
    }

    /**
     * 20260731-新增：流程数据完整性诊断接口。
     * <p>
     * 用于排查"步骤条不更新/操作日志缺失"等数据完整性问题。
     * 调用：GET /workflow/task/diagnose?instId=YOUR_INST_ID
     * </p>
     */
    @GetMapping("/diagnose")
    @Operation(summary = "流程数据完整性诊断", description = "检查流程实例关联 6 张表的数据完整性")
    public R<java.util.Map<String, Object>> diagnose(@RequestParam String instId) {
        return R.ok(taskApplicationService.diagnoseFlowData(instId));
    }

    /**
     * 20260731-新增：流程提交快照查询接口。
     * <p>
     * 用于回溯"为什么步骤条没前进"的提交历史。
     * 调用：GET /workflow/task/snapshots?instId=YOUR_INST_ID
     * </p>
     */
    @GetMapping("/snapshots")
    @Operation(summary = "流程提交快照查询", description = "返回某实例历次提交后的 6 张表状态快照")
    public R<java.util.List<org.flowengine.workflow.domain.model.instance.SubmitSnapshot>> snapshots(
            @RequestParam String instId) {
        return R.ok(submitSnapshotService.listSnapshots(instId));
    }

    @PostMapping({"/quick-submit", "/approve"})
    @Operation(summary = "快捷审批提交(兼容)")
    public R<Void> quickSubmit(@RequestBody Map<String, Object> data) {
        TaskActionDTO body = toTaskAction(data);
        if (body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.fail("任务ID不能为空");
        }
        String action = body.getActionType();
        try {
            if ("reject".equalsIgnoreCase(action) || "sendBack".equalsIgnoreCase(action)) {
                taskApplicationService.rejectTask(body.getTaskId(), body.getOpinion(), body.getUserId());
                return R.ok();
            }
            if ("transfer".equalsIgnoreCase(action)) {
                if (body.getTargetUserId() == null || body.getTargetUserId().isBlank()) {
                    return R.fail("目标用户ID不能为空");
                }
                taskApplicationService.transferTask(body.getTaskId(), body.getTargetUserId(), body.getUserId());
                return R.ok();
            }
            if ("delegate".equalsIgnoreCase(action) || "entrust".equalsIgnoreCase(action)) {
                if (body.getTargetUserId() == null || body.getTargetUserId().isBlank()) {
                    return R.fail("目标用户ID不能为空");
                }
                taskApplicationService.delegateTask(body.getTaskId(), body.getTargetUserId(), body.getUserId());
                return R.ok();
            }
            taskApplicationService.completeTask(body.getTaskId(), body);
            return R.ok();
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            return R.fail("审批提交失败");
        }
    }

    private TaskActionDTO toTaskAction(Map<String, Object> data) {
        TaskActionDTO body = new TaskActionDTO();
        body.setTaskId(stringValue(data, "taskId", "id"));
        body.setInstId(stringValue(data, "instId", "procInstId"));
        body.setStepId(stringValue(data, "stepId", "stepKey"));
        body.setUserId(stringValue(data, "userId", "me"));
        body.setOpinion(stringValue(data, "opinion", "comment"));
        body.setActionType(stringValue(data, "actionType", "action", "button", "erjiType"));
        body.setNextStepId(stringValue(data, "nextStepId", "targetStepId"));
        body.setTargetUserId(stringValue(data, "targetUserId", "nextUser", "nextAssignee"));
        Object variables = data.get("variables");
        if (variables instanceof Map<?, ?> map) {
            body.setVariables((Map<String, Object>) map);
        }
        return body;
    }

    private String stringValue(Map<String, Object> data, String... keys) {
        for (String key : keys) {
            Object value = data.get(key);
            if (value != null && !value.toString().isBlank()) {
                return value.toString();
            }
        }
        return null;
    }

    /**
     * 20260801-新增：根据 userId 查 sys_user.nickName（缓存到本地 ConcurrentHashMap）。
     * 用途：抄送 / 我的申请 路径补 starterName（前端"申请人"列显示真名，非 userId 字符串）。
     * 失败/未命中节点返回 null，调用方应保留原 userId 作为兜底。
     */
    private String resolveUserRealName(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        return USER_NAME_CACHE.computeIfAbsent(userId, uid -> {
            try {
                SysUserPO user = sysUserMapper.selectUserDetailById(uid);
                if (user != null) {
                    String realName = user.getNickName();
                    if (realName == null || realName.isBlank()) {
                        realName = user.getUserName();
                    }
                    return (realName != null && !realName.isBlank()) ? realName : null;
                }
            } catch (Throwable t) {
                log.debug("[resolveUserRealName] 查 sys_user 失败 userId={}, err={}", uid, t.getMessage());
            }
            // 二次回退：尝试按 loginName
            try {
                Long longId = Long.parseLong(uid);
                if (longId > 0) {
                    SysUserPO user = sysUserMapper.selectByLoginName(longId);
                    if (user != null) {
                        String realName = user.getNickName();
                        if (realName == null || realName.isBlank()) {
                            realName = user.getUserName();
                        }
                        return (realName != null && !realName.isBlank()) ? realName : null;
                    }
                }
            } catch (Throwable ignore) {
                // 静默降级
            }
            return null;
        });
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String safeText(String value) {
        return value == null ? "" : value;
    }

    private boolean safeEquals(String a, String b) {
        return Objects.equals(a, b);
    }

    /**
     * 20260803-修复：toMyApplyTask 缺少 status/isru/isEnd/holdUpStatus 字段，
     * 导致「我的申请」tab 显示"进行中"（前端兜底值），与「我已办理」tab 状态不一致。
     * 
     * 与 myApplyTaskFromInstPo / toCcTask 对齐，补充这些字段：
     *   - status: 来自 inst.getStatus()
     *   - isEnd: status == 3 ? 1 : 0
     *   - isru: status != 3（流程未结束）
     *   - holdUpStatus: 来自 inst.getHoldUpStatus()
     */
    private TaskVO toMyApplyTask(InstInfoVO inst) {
        if (inst == null) {
            return null;
        }
        TaskVO vo = new TaskVO();
        vo.setTaskId(inst.getTaskid());
        vo.setInstId(inst.getInstId());
        vo.setProcKey(inst.getProcId());
        vo.setInstName(inst.getProcessName() != null ? inst.getProcessName() : inst.getName());
        vo.setStepId(inst.getStepid());
        vo.setStepName(inst.getCurrentStepName());
        // 20260801-修复：申请人 = 流程发起人真名（前端"申请人"列显示）：
        //   - starterName ← 优先来自 InstInfoVO.userName（service 已 join sys_user）
        //   - 也直接调 resolveUserRealName 兜底（兼容 service 没 join 的旧路径）
        //   - starter 同 setStarter
        // 注意：不要用 inst.getName()（这是流程名）
        vo.setUserName(firstNonBlank(inst.getUserName(), inst.getStarter()));
        vo.setStarter(inst.getStarter());
        String starterRealName = resolveUserRealName(inst.getStarter());
        if (starterRealName == null || starterRealName.isBlank()) {
            starterRealName = inst.getUserName();
        }
        if (starterRealName != null && !starterRealName.isBlank()) {
            vo.setStarterName(starterRealName);
        }
        vo.setCreateTime(inst.getCreateTime() != null ? inst.getCreateTime().toString() : null);
        // 20260711-透传当前办理人（来自 fe_wf_inst_step.curhandler，多人逗号分隔）
        vo.setCurhandler(inst.getCurhandler());
        // 20260801-修复：透传流水号（sn）和业务主键（businessKey）。
        //   旧实现漏设这两个字段，导致「我的申请」tab 的"流水号"列始终显示
        //   row.instanceId.slice(0, 8)（前端兜底），与「全部」tab 显示的真实 sn
        //   （来自 fe_wf_inst_info.sn，例如 "SN1785456644490"）不一致。
        //   根因：toMyApplyTask 从 InstInfoVO 转 TaskVO 时漏读了这两个字段。
        //   修法：与 toCcTask / myApplyTaskFromInstPo 对齐，把 inst 上的 sn/businessKey 也搬过来。
        vo.setSn(inst.getSn());
        vo.setBusinessKey(inst.getBusinessKey());
        vo.setBusinessType(inst.getBusinessType());
        // 20260803-修复：补充 status/isru/isEnd/holdUpStatus，与 myApplyTaskFromInstPo 对齐
        Integer status = inst.getStatus();
        vo.setStatus(status);
        vo.setIsEnd(status != null && status == 3 ? 1 : 0);
        vo.setIsru(status == null || status != 3);
        vo.setHoldUpStatus(inst.getHoldUpStatus());
        return vo;
    }

    /**
     * 20260717-修复：抄送列表字段对齐旧端 /process/instlist。
     * 旧端返回：instid/name/sn/status/urgency/curstep/curhandler/userName/startdate/ccTime/readTime
     *
     * @param cc         抄送记录原始对象
     * @param instMap    实例ID→实例信息的映射（用于补全 name/sn/status/urgency/startdate/userName 等字段）
     * @param handlerMap 实例ID→当前办理人的映射（用于补全 curhandler 字段）
     */
    private TaskVO toCcTask(InstCc cc,
                           java.util.Map<String, InstInfoPO> instMap,
                           java.util.Map<String, String> handlerMap) {
        if (cc == null) {
            return null;
        }
        InstInfoPO inst = instMap.get(cc.getInstId());
        TaskVO vo = new TaskVO();
        vo.setTaskId(cc.getTaskId());
        vo.setInstId(cc.getInstId());
        // name / instName（标题优先，流程名兜底）
        String name = cc.getTitle();
        String procName = inst != null ? firstNonBlank(inst.getProcessName(), inst.getName()) : null;
        vo.setInstName(name != null ? name : procName);
        // sn / status / urgency / startdate（从 inst_info 补全）
        if (inst != null) {
            vo.setSn(inst.getSn());
            vo.setStatus(inst.getStatus());
            vo.setUrgency(inst.getUrgency());
            vo.setStartdate(inst.getStartime() != null ? inst.getStartime().toString() : null);
            vo.setStarter(inst.getStarter());
            vo.setFormId(inst.getFormId());
            vo.setFrmVer(inst.getFrmVer());
            // procKey = model key（唯一标识）
            vo.setProcKey(inst.getProcKey());
            vo.setProcId(inst.getProcId());
            vo.setBusinessKey(inst.getBusinessKey());
            /**
             * 20260801-补：透传业务类型（fe_wf_inst_info.business_type）。
             * 旧实现 toCcTask 没设，前端"业务类型"列空缺；与 myApplyTaskFromInstPo 一致补上。
             */
            vo.setBusinessType(inst.getBusinessType());
            vo.setHoldUpStatus(inst.getHoldUpStatus());
            vo.setTimeOutStatus(inst.getTimeOutStatus());
        }
        // stepId / stepName / curstep
        vo.setStepId(cc.getStepId());
        vo.setStepName(cc.getStepName());
        vo.setCurstep(cc.getStepName());
        vo.setCurrentStepName(cc.getStepName());
        /**
         * 20260801-修复：curhandler 也要按"流程是否已结束"判定（之前直接 handlerMap.get(...)，
         * 已结束实例该 map 里本就是 null，但走这条路径的抄送列表里也可能混入运行中流程），
         * 这里显式走 isEnd 判定：
         *   - status 3/9/99 → 流程已结束/退回/作废，curhandler 显式 null（无"当前办理人"）
         *   - 否则从 handlerMap 取最早的待办步骤经办人
         */
        boolean instEndedCc = inst != null && inst.getStatus() != null
                && (inst.getStatus() == 3 || inst.getStatus() == 9 || inst.getStatus() == 99);
        String curhandler = instEndedCc ? null : handlerMap.get(cc.getInstId());
        vo.setCurhandler(curhandler);
        vo.setCurrentHandler(curhandler);
        /**
         * 20260801-修复：申请人（发起人）原本是 userId 字符串 → 改为显示真名。
         * 旧实现：vo.setUserName(inst.getStarter())，直接把 userId 字符串赋给 userName，
         *         前端"申请人"列里就显示 "1" 这种 userId。
         * 修法：
         *   - 解析 starter（userId）→ 查 sys_user.nickName → 写入 starterName
         *   - userName 字段保留原值（部分前端"催办人"列还在用），但保持为 userId 字符串不动
         *   - 这样前端"申请人"列按 starterName → starter 兜底就能显示真名
         *
         * 注意：单挑查询 sys_user 可能 N+1，但抄送列表一次加载条数有限（5 路并集后剩十几条），
         * 性能可接受；后续如果性能成瓶颈，可改成统一在 controller 入口 batchPreloadUserNames。
         */
        if (inst != null && inst.getStarter() != null) {
            vo.setStarter(inst.getStarter());
            vo.setUserName(inst.getStarter());
            String starterRealName = resolveUserRealName(inst.getStarter());
            if (starterRealName != null && !starterRealName.isBlank()) {
                vo.setStarterName(starterRealName);
            }
        }
        // createTime / ccTime / readTime
        vo.setCreateTime(cc.getCreateTime() != null ? cc.getCreateTime().toString() : null);
        vo.setCcTime(cc.getCcTime() != null ? cc.getCcTime().toString() : null);
        vo.setReadTime(cc.getReadTime() != null ? cc.getReadTime().toString() : null);
        // 20260801-修复：isEnd / isru 按实际 inst.status 推断，不再固定 isEnd=1 / isru=false。
        // 旧实现：抄送列表所有数据都被标 isEnd=1，导致即使抄送关联的流程还在运行中，前端也走"已结束"分支，
        //         表现为"运行中流程的"当前办理人"显示 —"。
        boolean ccInstEnded = inst != null && inst.getStatus() != null
                && (inst.getStatus() == 3 || inst.getStatus() == 9 || inst.getStatus() == 99);
        vo.setIsru(!ccInstEnded);
        vo.setIsEnd(ccInstEnded ? 1 : 0);
        return vo;
    }

    @PostMapping("/reject")
    @Operation(summary = "驳回任务")
    public R<Void> reject(@RequestBody RejectBody body) {
        // 兼容约束：驳回必须明确任务与操作人，避免接口“200成功但业务未执行”的假可用。
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.fail("任务ID不能为空");
        }
        // userId 可选：未传时尝试从安全上下文获取
        String userId = body.getUserId();
        if (userId == null || userId.isBlank()) {
            try {
                userId = LoginHelper.getUserIdStr();
            } catch (Exception ignore) {
            }
        }
        taskApplicationService.rejectTask(body.getTaskId(), body.getOpinion(), userId);
        return R.ok();
    }

    @PostMapping("/reject/to-step")
    @Operation(summary = "驳回到指定步骤")
    public R<Void> rejectToStep(@RequestBody RejectToStepBody body) {
        // 兼容约束：目标步骤缺失时必须显式失败，防止被服务层空参吞掉后表现为“提交成功”。
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.fail("任务ID不能为空");
        }
        if (body.getTargetStepId() == null || body.getTargetStepId().isBlank()) {
            return R.fail("目标步骤ID不能为空");
        }
        if (body.getUserId() == null || body.getUserId().isBlank()) {
            return R.fail("用户ID不能为空");
        }
        taskApplicationService.rejectTaskToStep(body.getTaskId(), body.getTargetStepId(), body.getOpinion(), body.getUserId());
        return R.ok();
    }

    @PostMapping("/withdraw")
    @Operation(summary = "撤回流程")
    public R<Void> withdraw(@RequestBody WithdrawBody body) {
        if (body == null || body.getInstId() == null || body.getInstId().isBlank()) {
            return R.fail("流程实例ID不能为空");
        }
        // userId 可选：未传时尝试从安全上下文获取
        String userId = body.getUserId();
        if (userId == null || userId.isBlank()) {
            try {
                userId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[撤回] 获取用户失败");
                return R.fail("用户未登录");
            }
        }
        taskApplicationService.withdrawProcess(body.getInstId(), userId, body.getOpinion());
        return R.ok();
    }

    @PostMapping("/delegate")
    @Operation(summary = "委托任务")
    public R<Void> delegate(@RequestBody AssignBody body) {
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.fail("任务ID不能为空");
        }
        if (body.getTargetUserId() == null || body.getTargetUserId().isBlank()) {
            return R.fail("目标用户ID不能为空");
        }
        // userId 可选：未传时尝试从安全上下文获取
        String userId = body.getUserId();
        if (userId == null || userId.isBlank()) {
            try {
                userId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                log.warn("[委托] 获取用户失败");
                return R.fail("用户未登录");
            }
        }
        taskApplicationService.delegateTask(body.getTaskId(), body.getTargetUserId(), userId);
        return R.ok();
    }

    @PostMapping("/transfer")
    @Operation(summary = "转派任务")
    public R<Void> transfer(@RequestBody AssignBody body) {
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.fail("任务ID不能为空");
        }
        if (body.getTargetUserId() == null || body.getTargetUserId().isBlank()) {
            return R.fail("目标用户ID不能为空");
        }
        if (body.getUserId() == null || body.getUserId().isBlank()) {
            return R.fail("用户ID不能为空");
        }
        // 20260718-通过 taskId 查 instId/stepId 用于操作日志（taskId 对应 act_ru_task.id_）
        String[] instInfo = lookupInstInfoByTaskId(body.getTaskId());
        taskApplicationService.transferTask(body.getTaskId(), body.getTargetUserId(), body.getUserId());
        // 20260718-记录操作日志
        recordTaskLog(instInfo[0], instInfo[1], body.getTaskId(), body.getUserId(), "TRANSFER",
                "转派任务至用户=" + body.getTargetUserId(), "SUCCESS");
        return R.ok();
    }

    @PostMapping("/forward")
    @Operation(summary = "转发任务")
    public R<Void> forward(@RequestBody ForwardBody body) {
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.fail("任务ID不能为空");
        }
        if (body.getTargetUserId() == null || body.getTargetUserId().isBlank()) {
            return R.fail("目标用户ID不能为空");
        }
        if (body.getUserId() == null || body.getUserId().isBlank()) {
            return R.fail("用户ID不能为空");
        }
        taskApplicationService.forwardTask(body.getTaskId(), body.getTargetUserId(), body.getOpinion(), body.getUserId());
        return R.ok();
    }

    @PostMapping("/add-sign")
    @Operation(summary = "加签(支持body和query params)")
    public R<String> addSign(
            @RequestBody(required = false) AddSignBody body,
            @RequestParam(required = false) String instId,
            @RequestParam(required = false) String stepId,
            @RequestParam(required = false) String targetUserId,
            @RequestParam(required = false) String userId) {
        // 兼容旧端 body 传参口径；新端 query params 优先
        String resolvedInstId = instId;
        String resolvedStepId = stepId;
        String resolvedTargetUserId = targetUserId;
        String resolvedUserId = userId;

        if (body != null) {
            if (resolvedInstId == null || resolvedInstId.isBlank()) resolvedInstId = body.getInstId();
            if (resolvedStepId == null || resolvedStepId.isBlank()) resolvedStepId = body.getStepId();
            if (resolvedTargetUserId == null || resolvedTargetUserId.isBlank()) resolvedTargetUserId = body.getTargetUserId();
            if (resolvedUserId == null || resolvedUserId.isBlank()) resolvedUserId = body.getUserId();
        }

        if (resolvedInstId == null || resolvedInstId.isBlank()) {
            return R.<String>fail("流程实例ID不能为空");
        }
        if (resolvedStepId == null || resolvedStepId.isBlank()) {
            return R.<String>fail("步骤ID不能为空");
        }
        if (resolvedTargetUserId == null || resolvedTargetUserId.isBlank()) {
            return R.<String>fail("目标用户ID不能为空");
        }
        // userId 可选
        if (resolvedUserId == null || resolvedUserId.isBlank()) {
            try {
                resolvedUserId = LoginHelper.getUserIdStr();
            } catch (Exception e) {
                return R.<String>fail("用户ID不能为空");
            }
        }
        taskApplicationService.addSign(resolvedInstId, resolvedStepId, resolvedTargetUserId, resolvedUserId);
        // 20260718-记录操作日志
        recordTaskLog(resolvedInstId, resolvedStepId, null, resolvedUserId, "ADD_SIGN",
                "加签至用户=" + resolvedTargetUserId, "SUCCESS");
        return new R<>(R.SUCCESS_CODE, "加签成功", "加签成功");
    }

    @PostMapping("/add-sign/typed")
    @Operation(summary = "加签(指定类型)")
    public R<String> addSignTyped(@RequestBody AddSignBody body) {
        if (body == null || body.getInstId() == null || body.getInstId().isBlank()) {
            return R.<String>fail("流程实例ID不能为空");
        }
        if (body.getStepId() == null || body.getStepId().isBlank()) {
            return R.<String>fail("步骤ID不能为空");
        }
        if (body.getTargetUserId() == null || body.getTargetUserId().isBlank()) {
            return R.<String>fail("目标用户ID不能为空");
        }
        if (body.getUserId() == null || body.getUserId().isBlank()) {
            return R.<String>fail("用户ID不能为空");
        }
        String signType = body.getSignType() == null || body.getSignType().isBlank() ? "parallel" : body.getSignType();
        taskApplicationService.addSign(body.getInstId(), body.getStepId(), body.getTargetUserId(), signType, body.getUserId());
        return new R<>(R.SUCCESS_CODE, "加签成功", "加签成功");
    }

    @PostMapping("/remove-sign")
    @Operation(summary = "减签")
    public R<String> removeSign(@RequestBody RemoveSignBody body) {
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.<String>fail("任务ID不能为空");
        }
        if (body.getTargetUserId() == null || body.getTargetUserId().isBlank()) {
            return R.<String>fail("目标用户ID不能为空");
        }
        if (body.getUserId() == null || body.getUserId().isBlank()) {
            return R.<String>fail("用户ID不能为空");
        }
        taskApplicationService.removeSign(body.getTaskId(), body.getTargetUserId(), body.getUserId());
        return new R<>(R.SUCCESS_CODE, "减签成功", "减签成功");
    }

    @PostMapping("/remove-sign/typed")
    @Operation(summary = "减签(带意见)")
    public R<String> removeSignTyped(@RequestBody RemoveSignBody body) {
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.<String>fail("任务ID不能为空");
        }
        if (body.getTargetUserId() == null || body.getTargetUserId().isBlank()) {
            return R.<String>fail("目标用户ID不能为空");
        }
        if (body.getUserId() == null || body.getUserId().isBlank()) {
            return R.<String>fail("用户ID不能为空");
        }
        taskApplicationService.removeSign(body.getTaskId(), body.getTargetUserId(), body.getOpinion(), body.getUserId());
        return new R<>(R.SUCCESS_CODE, "减签成功", "减签成功");
    }

    @PostMapping("/add-temp-sign")
    @Operation(summary = "添加临时会签人")
    public R<String> addTempSign(@RequestBody TempSignBody body) {
        if (body == null) {
            return R.<String>fail("请求体不能为空");
        }
        String targetUserId = body.getTargetUserId() != null && !body.getTargetUserId().isBlank()
                ? body.getTargetUserId()
                : body.getUserId();
        if (targetUserId == null || targetUserId.isBlank()) {
            return R.<String>fail("目标用户ID不能为空");
        }
        String operatorId = body.getOperatorId() != null && !body.getOperatorId().isBlank()
                ? body.getOperatorId()
                : body.getAddUserId();
        if (operatorId == null || operatorId.isBlank()) {
            operatorId = targetUserId;
        }
        if (body.getInstId() != null && !body.getInstId().isBlank()) {
            if (body.getStepId() == null || body.getStepId().isBlank()) {
                return R.<String>fail("步骤ID不能为空");
            }
            String result = taskApplicationService.addTempSignUserByInstStep(
                    body.getInstId(), body.getStepId(), targetUserId, operatorId, body.getOpinion());
            return new R<>(R.SUCCESS_CODE, result, result);
        }
        if (body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.<String>fail("任务ID不能为空");
        }
        String result = taskApplicationService.addTempSignUser(body.getTaskId(), targetUserId, operatorId, body.getOpinion());
        return new R<>(R.SUCCESS_CODE, result, result);
    }

    @GetMapping({"/nodes", "/node-list", "/chain"})
    @Operation(summary = "自由流程可选节点(兼容)")
    public R<List<NextStepVO>> freeflowNodes(@RequestParam String taskId) {
        return R.ok(taskApplicationService.getNextSteps(taskId, (Map<String, Object>) null));
    }

    @PostMapping("/nodes")
    @Operation(summary = "自由流程按变量计算节点(兼容)")
    public R<List<NextStepVO>> freeflowNodesByVariables(@RequestBody Map<String, Object> data) {
        String taskId = stringValue(data, "taskId", "id");
        if (taskId == null || taskId.isBlank()) {
            return R.fail("任务ID不能为空");
        }
        return R.ok(taskApplicationService.getNextSteps(taskId, data));
    }

    @PostMapping("/submit")
    @Operation(summary = "自由流程提交(兼容)")
    // 20261015-chenweihua：补幂等并归入 wf:complete 业务域，与主审批入口互斥。
    @Idempotent(key = "#body.getTaskId() + ':' + #body.getUserId()",
                scope = "wf:complete",
                expireSeconds = 30,
                message = "任务正在提交中，请勿重复提交")
    public R<Void> freeflowSubmit(@RequestBody TaskActionDTO body) {
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.fail("任务ID不能为空");
        }
        taskApplicationService.completeTask(body.getTaskId(), body);
        return R.ok();
    }

    @PostMapping("/jump")
    @Operation(summary = "自由流程跳转(兼容)")
    public R<Void> freeflowJump(@RequestBody RejectToStepBody body) {
        // 自由流程跳转如果缺少关键参数会表现为“接口可调但流程未跳转”，
        // 这里前置硬校验，确保失败可见而不是伪成功。
        if (body == null || body.getTaskId() == null || body.getTaskId().isBlank()) {
            return R.fail("任务ID不能为空");
        }
        if (body.getTargetStepId() == null || body.getTargetStepId().isBlank()) {
            return R.fail("目标步骤ID不能为空");
        }
        if (body.getUserId() == null || body.getUserId().isBlank()) {
            return R.fail("用户ID不能为空");
        }
        taskApplicationService.rejectTaskToStep(body.getTaskId(), body.getTargetStepId(), body.getOpinion(), body.getUserId());
        return R.ok();
    }

    @Data
    public static class RejectBody {
        private String taskId;
        private String opinion;
        private String userId;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class RejectToStepBody extends RejectBody {
        private String targetStepId;
    }

    @Data
    public static class WithdrawBody {
        private String instId;
        private String opinion;
        private String userId;
    }

    @Data
    public static class AssignBody {
        private String taskId;
        private String targetUserId;
        private String userId;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class ForwardBody extends AssignBody {
        private String opinion;
    }

    @Data
    public static class AddSignBody {
        private String instId;
        private String stepId;
        private String targetUserId;
        private String signType;
        private String userId;
    }

    @Data
    public static class RemoveSignBody {
        private String taskId;
        private String targetUserId;
        private String opinion;
        private String userId;
    }

    @Data
    public static class TempSignBody {
        private String instId;
        private String stepId;
        private String taskId;
        private String targetUserId;
        private String userId;
        private String operatorId;
        private String addUserId;
        private String opinion;
    }

    /**
     * 20260718-新增：通过 taskId 查 instId/stepId 用于操作日志（taskId 对应 act_ru_task.id_）
     * 找不到时返回 ["", ""]，不影响主流程
     */
    private String[] lookupInstInfoByTaskId(String taskId) {
        String[] result = new String[]{"", ""};
        if (taskId == null || taskId.isBlank()) {
            return result;
        }
        try {
            // flowableEngineService.getTaskById 内部走 act_ru_task，返回 processInstanceId/taskDefinitionKey
            org.flowable.task.api.Task t = flowableEngineService.getTaskById(taskId);
            if (t != null) {
                if (t.getProcessInstanceId() != null) result[0] = t.getProcessInstanceId();
                if (t.getTaskDefinitionKey() != null) result[1] = t.getTaskDefinitionKey();
            }
        } catch (Exception e) {
            log.warn("20260718-通过 taskId 查 instId 失败: taskId={}, err={}", taskId, e.getMessage());
        }
        return result;
    }

    /**
     * 20260718-新增：统一记录任务操作日志（转交/加签/委托/转发/驳回等）
     * 日志写入失败不影响主流程，仅记录 warn
     */
    private void recordTaskLog(String instId, String stepId, String taskId, String operatorId,
                               String operateType, String content, String result) {
        try {
            if (processMonitorApplicationService == null) {
                return;
            }
            java.util.Map<String, Object> logData = new java.util.LinkedHashMap<>();
            if (instId != null && !instId.isBlank()) logData.put("instId", instId);
            if (stepId != null && !stepId.isBlank()) logData.put("stepId", stepId);
            if (taskId != null && !taskId.isBlank()) logData.put("taskId", taskId);
            if (operateType != null) logData.put("operateType", operateType);
            if (content != null) logData.put("content", content);
            if (result != null) logData.put("result", result);
            processMonitorApplicationService.addOperateLog(logData, operatorId);
        } catch (Exception e) {
            log.warn("20260718-记录任务操作日志失败: taskId={}, operateType={}, err={}", taskId, operateType, e.getMessage());
        }
    }
}
