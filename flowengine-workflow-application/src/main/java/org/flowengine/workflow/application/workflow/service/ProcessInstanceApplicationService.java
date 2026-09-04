package org.flowengine.workflow.application.workflow.service;
import org.flowengine.workflow.domain.model.definition.StepSetting;

import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.application.workflow.event.InstanceStartedEvent;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.FormDesignRepository;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.service.WorkflowErrorCode;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.Process;
import org.flowable.bpmn.model.SequenceFlow;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.UserTask;
import org.flowable.common.engine.api.FlowableException;
import org.flowable.common.engine.api.io.InputStreamProvider;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.Process;
import org.flowable.bpmn.model.SequenceFlow;
import org.flowable.bpmn.model.StartEvent;
import org.flowable.bpmn.model.UserTask;
import org.flowable.common.engine.api.FlowableException;
import org.flowable.common.engine.api.io.InputStreamProvider;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程实例应用服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ProcessInstanceApplicationService {

    /**
     * 20260711-共享 ObjectMapper（避免每次解析 JSON 都创建实例）
     */
    private static final ObjectMapper SHARED_OBJECT_MAPPER = new ObjectMapper();

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessInstanceApplicationService.class);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final InstInfoMapper instInfoMapper;
    private final InstFavoriteRepository instFavoriteRepository;
    private final ProcessInstanceRepository processInstanceRepository;
    private final ProcInfoMapper procInfoMapper;
    private final WorkflowModelMapper workflowModelMapper;
    private final CategoryMapper categoryMapper;
    private final FlowableEngineService flowableEngineService;
    private final ProcessEngine processEngine;
    private final FormDesignRepository formDesignRepository;
    private final FlowMetrics flowMetrics;
    private final TraceContext traceContext;
    private final SerialNumberApplicationService serialNumberApplicationService;
    private final org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper instStepMapper;
    // 20260711-新增：用于关联查询发起人姓名/部门
    // 注意：使用 workflow 模块内部的 SysUserMapper（infrastructure.sys），
    // 不依赖 admin 模块，遵循单向依赖原则。
    private final org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper workflowSysUserMapper;
    // 20260711-新增：用于 getProfile 读取流程定义的步骤展示配置
    // PR #5: v3 表已废弃，改为注入 StepSettingRepository（fe_wf_step_setting）
    private final org.flowengine.workflow.domain.repository.StepSettingRepository stepSettingLegacyRepository;
    // 20260716-新增：用于读取按钮配置（fe_wf_button_config 表）
    private final org.flowengine.workflow.infrastructure.workflow.mapper.FlowButtonConfigMapper flowButtonConfigMapper;
    /**
     * 20260729-版本化重构：写入 inst_info 的 step_setting 快照时使用 Jackson 序列化。
     */
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    // 20260717-新增：用于流程启动后生成第一个步骤的待办记录
    // 设计原因：原 ProcessInstanceApplicationService.start 只调了 flowableEngineService.startProcessInstance，
    // 写完 fe_wf_inst_info 就返回，导致 fe_wf_inst_step / fe_wf_step_sign_user 全是空的，
    // "待我审批" Tab 永远为空。把步骤初始化逻辑收敛到独立 service，便于复用与单测。
    private final WorkflowStartStepApplicationService workflowStartStepApplicationService;
    // 20260801-简化：JdbcTemplate 仅用于 form_design_content 查表（fe_wf_form_design 已彻底清理）
    // 注意：spring-boot-starter-jdbc 已由 ruoyi-admin 顶层引入，workflow-application 无需额外依赖。
    private final JdbcTemplate jdbcTemplate;
    // 20260724-新增：用于发布 InstanceStartedEvent，让通知 / 抄送 / WebSocket 推送等副作用
    // 在主事务 commit 之后异步执行（@TransactionalEventListener 配合），避免副作用失败污染主事务。
    private final ApplicationEventPublisher applicationEventPublisher;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 分页查询流程实例
     */
    public List<InstInfoVO> queryPage(ProcessInstanceQueryDTO query) {
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("workflow:instance:query_page");
        traceContext.setUserId(query.getStarter());

        try {
            log.info("请求流程实例列表: procKey={}, starter={}, status={}",
                    query.getProcKey(), query.getStarter(), query.getStatus());

            var wrapper = buildQueryWrapper(query);
            wrapper.orderByDesc(InstInfoPO::getStartime);

            int offset = (query.getPageNum() - 1) * query.getPageSize();
            List<InstInfoPO> poList = instInfoMapper.selectPage(
                    new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(offset / query.getPageSize() + 1, query.getPageSize()),
                    wrapper
            ).getRecords();
            List<InstInfoVO> voList = WorkflowPOConverter.INSTANCE.toInstInfoVOList(poList);
            // 20260711-后置填充：发起人姓名/部门（避免 N+1：对 starter 列表做去重后批量查询）
            fillStarterInfo(voList);
            // 20260711-后置填充：当前办理人（按 instId 批量查 inst_step 表）
            fillCurrentHandler(voList);
            return voList;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            flowMetrics.recordQueryDuration("instance_query_page", duration);
            log.debug("请求流程实例完成: duration={}ms", duration);
        }
    }

    /**
     * 20260711-为流程实例列表批量补齐发起人姓名、部门等信息，避免 N+1 查询
     */
    private void fillStarterInfo(List<InstInfoVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Set<String> starterSet = list.stream()
                .map(InstInfoVO::getStarter)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toSet());
        if (starterSet.isEmpty()) {
            return;
        }
        for (InstInfoVO vo : list) {
            String starter = vo.getStarter();
            if (starter == null || starter.isBlank()) {
                continue;
            }
            try {
                Long starterUserId = Long.parseLong(starter);
                org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO user = workflowSysUserMapper.selectByLoginName(starterUserId);
                if (user != null) {
                    String realName = user.getNickName();
                    if (realName == null || realName.isBlank()) realName = user.getUserName();
                    vo.setUserId(user.getUserId());
                    vo.setUserName(realName);
                    vo.setDeptName(user.getDepartmentName());
                }
            } catch (Exception e) {
                log.warn("[实例列表] 补齐发起人信息失败, starter={}, err={}", starter, e.getMessage());
            }
        }
    }

    /**
     * 20260711-批量补齐实例的当前办理人（来自 fe_wf_inst_step.curhandler），多人用逗号分隔
     */
    private void fillCurrentHandler(List<InstInfoVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<String> instIds = list.stream()
                .map(InstInfoVO::getInstId)
                .filter(s -> s != null && !s.isBlank())
                .toList();
        if (instIds.isEmpty()) {
            return;
        }
        Map<String, String> handlerMap = new HashMap<>();
        try {
            List<org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO> steps =
                    instStepMapper.selectCurrentStepsByInstIds(instIds);
            if (steps != null) {
                for (var step : steps) {
                    if (step.getInstId() != null && step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                        handlerMap.put(step.getInstId(), step.getCurhandler());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[实例列表] 批量查询curhandler失败: {}", e.getMessage());
        }
        for (InstInfoVO vo : list) {
            vo.setCurhandler(handlerMap.get(vo.getInstId()));
        }
    }

    /**
     * 统计流程实例总数（按query条件）
     */
    public long countByQuery(ProcessInstanceQueryDTO query) {
        var wrapper = buildQueryWrapper(query);
        return instInfoMapper.selectCount(wrapper);
    }

    private com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO> buildQueryWrapper(ProcessInstanceQueryDTO query) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();

        if (query.getInstId() != null && !query.getInstId().isBlank()) {
            wrapper.eq(InstInfoPO::getInstId, query.getInstId());
        }
        if (query.getProcKey() != null && !query.getProcKey().isBlank()) {
            wrapper.eq(InstInfoPO::getProcKey, query.getProcKey());
        }
        if (query.getCategoryId() != null && !query.getCategoryId().isBlank()) {
            wrapper.eq(InstInfoPO::getProcId, query.getCategoryId());
        }
        if (query.getName() != null && !query.getName().isBlank()) {
            wrapper.like(InstInfoPO::getName, query.getName());
        }
        if (query.getSn() != null && !query.getSn().isBlank()) {
            wrapper.like(InstInfoPO::getSn, query.getSn());
        }
        if (query.getStarter() != null && !query.getStarter().isBlank()) {
            wrapper.eq(InstInfoPO::getStarter, query.getStarter());
        }
        if (query.getStatus() != null) {
            wrapper.eq(InstInfoPO::getStatus, query.getStatus());
        }
        if (query.getUrgency() != null && !query.getUrgency().isBlank()) {
            wrapper.eq(InstInfoPO::getUrgency, query.getUrgency());
        }
        if (query.getBusinessKey() != null && !query.getBusinessKey().isBlank()) {
            wrapper.eq(InstInfoPO::getBusinessKey, query.getBusinessKey());
        }
        if (query.getBusinessType() != null && !query.getBusinessType().isBlank()) {
            wrapper.eq(InstInfoPO::getBusinessType, query.getBusinessType());
        }

        wrapper.eq(InstInfoPO::getDeleteStatus, 0);
        return wrapper;
    }

    /**
     * 根据实例ID查询
     */
    public InstInfoVO getByInstId(String instId) {
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("workflow:instance:get_by_id");
        traceContext.setBusinessKey(instId);

        try {
            log.info("请求流程实例详情: instId={}", instId);
            ProcessInstance instance = processInstanceRepository.findById(instId).orElse(null);
            if (instance == null) {
                throw new WorkflowBusinessException("流程实例不存在 " + instId);
            }
            return WorkflowPOConverter.INSTANCE.toInstInfoVOFromDomain(instance);
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            flowMetrics.recordQueryDuration("instance_get_by_id", duration);
            log.debug("请求流程实例详情完成: instId={}, duration={}ms", instId, duration);
        }
    }

    /**
     * 20260522-对齐jiusys：流程监控列表查询
     * jiusys接口：/process/getAllInstList
     * jiusysController：ProcessController#getAllInstList
     * 
     * 对齐说明：
     * 1. 输入参数一致：cateId(分类ID/流程定义ID)、name(工作名称,模糊查询)、sn(流水号,模糊查询)、
     *    status(状态:1申请/2办理中/3已结束)、fromdate/todate(时间范围yyyy-MM-dd)、pageNum/pageSize(分页)
     * 2. 返回结构一致：data/list(列表数据,双字段兼容)、totalCount/total(总数,双字段兼容)、
     *    pageNo/pageNum/page(页码,三字段兼容)、pageSize(每页条数)
     * 3. curhandler口径对齐：从oa_inst_step表批量查询当前步骤的办理人列表，多人用逗号分隔，
     *    对齐jiusysSQL: SELECT curhandler FROM oa_inst_step WHERE inst_id=? AND is_current=1
     * 4. SQL过滤条件一致：delFlag=0(未删除)、按startime倒序、支持模糊查询name/sn、精确匹配status/procId、
     *    时间范围fromdate 00:00:00 至 todate 23:59:59
     * 5. 异常处理一致：参数错误抛出IllegalArgumentException，使用WorkflowErrorCode错误码
     * 6. 字段映射一致：instid/instId、procid/procId、stepid/stepId、formid/formId、frmver/frmVer、
     *    taskid/taskId双字段兼容，确保新旧前端都能正常访问
     * 7. 业务逻辑步骤一致：参数校验→构建SQL过滤条件→分页查询→批量查询curhandler→组装返回Map
     * 
     * @param cateId 分类ID/流程定义ID（精确匹配procId字段）
     * @param name 工作名称（模糊查询name字段）
     * @param sn 流水号（模糊查询sn字段）
     * @param status 状态（1:申请 2:办理中 3:已结束，精确匹配）
     * @param fromdate 开始日期（yyyy-MM-dd格式，自动补充00:00:00）
     * @param todate 结束日期（yyyy-MM-dd格式，自动补充23:59:59）
     * @param pageNum 页码（从1开始，必填且>0）
     * @param pageSize 每页条数（必填且>0）
     * @return Map包含data/list(列表)、totalCount/total(总数)、pageNo/pageNum/page(页码)、pageSize(每页条数)
     * @throws IllegalArgumentException 参数错误时抛出（pageNum/pageSize<=0、fromdate>todate、status格式错误）
     */
    public Map<String, Object> queryMonitorPage(String cateId,
                                                String name,
                                                String sn,
                                                String status,
                                                String fromdate,
                                                String todate,
                                                Integer pageNum,
                                                Integer pageSize) {
        log.debug("20260522-queryMonitorPage开始: cateId={}, name={}, sn={}, status={}, fromdate={}, todate={}, pageNum={}, pageSize={}",
                  cateId, name, sn, status, fromdate, todate, pageNum, pageSize);
        
        if (pageNum == null || pageNum < 1) {
            throw new IllegalArgumentException(WorkflowErrorCode.PARAM_ERROR.getMessage());
        }
        if (pageSize == null || pageSize < 1) {
            throw new IllegalArgumentException(WorkflowErrorCode.PARAM_ERROR.getMessage());
        }
        if (fromdate != null && !fromdate.isBlank() && todate != null && !todate.isBlank() 
            && fromdate.compareTo(todate) > 0) {
            throw new IllegalArgumentException("开始日期不能大于结束日期");
        }
        
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        wrapper.eq(InstInfoPO::getDelFlag, 0);
        if (cateId != null && !cateId.isBlank()) {
            wrapper.eq(InstInfoPO::getProcId, cateId);
        }
        if (name != null && !name.isBlank()) {
            wrapper.like(InstInfoPO::getName, name);
        }
        if (sn != null && !sn.isBlank()) {
            wrapper.like(InstInfoPO::getSn, sn);
        }
        if (status != null && !status.isBlank()) {
            try {
                wrapper.eq(InstInfoPO::getStatus, Integer.parseInt(status));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(WorkflowErrorCode.PARAM_ERROR.getMessage());
            }
        }
        if (fromdate != null && !fromdate.isBlank()) {
            wrapper.ge(InstInfoPO::getStartime, fromdate + " 00:00:00");
        }
        if (todate != null && !todate.isBlank()) {
            wrapper.le(InstInfoPO::getStartime, todate + " 23:59:59");
        }
        wrapper.orderByDesc(InstInfoPO::getStartime);

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<InstInfoPO> page =
                instInfoMapper.selectPage(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNum, pageSize), wrapper);
        
        List<String> instIds = page.getRecords().stream()
                .map(InstInfoPO::getInstId)
                .filter(Objects::nonNull)
                .toList();
        // 20260718-修复：fe_wf_inst_step 表对历史脏数据可能为空，导致"当前步骤/当前办理人"显示空白
        // 这里构建 inst_id → (step_name, curhandler) 的兜底映射：
        // 1) 优先使用 fe_wf_inst_step 的当前待办步骤（业务表，sort_no 最小）
        // 2) 若 inst_step 为空但 inst_info 有 current_step_name（兼容老数据）→ 用 starter 作为 curhandler
        // 3) 都没有 → 留空，由前端降级展示
        Map<String, String> curhandlerMap = new HashMap<>();
        Map<String, String> curstepMap = new HashMap<>();
        if (!instIds.isEmpty()) {
            try {
                List<org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO> currentSteps =
                    instStepMapper.selectCurrentStepsByInstIds(instIds);
                for (org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO step : currentSteps) {
                    if (step.getInstId() != null) {
                        if (step.getStepName() != null && !step.getStepName().isBlank()) {
                            curstepMap.putIfAbsent(step.getInstId(), step.getStepName());
                        }
                        if (step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                            curhandlerMap.putIfAbsent(step.getInstId(), step.getCurhandler());
                        }
                    }
                }
                log.debug("20260522-批量查询curhandler/curstep完成: instIds.size={}, curhandlerMap.size={}, curstepMap.size={}",
                        instIds.size(), curhandlerMap.size(), curstepMap.size());
            } catch (Exception e) {
                log.warn("20260522-批量查询curhandler/curstep失败，继续返回数据: {}", e.getMessage());
            }
        }
        
        List<Map<String, Object>> rows = page.getRecords().stream().map(po -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", po.getId());
            row.put("instid", po.getInstId());
            row.put("instId", po.getInstId());
            row.put("procid", po.getProcId());
            row.put("procId", po.getProcId());
            row.put("stepid", po.getStepid() != null ? po.getStepid() : po.getCurrentStepId());
            row.put("stepId", po.getStepid() != null ? po.getStepid() : po.getCurrentStepId());
            row.put("formid", po.getFormId());
            row.put("formId", po.getFormId());
            row.put("frmver", po.getFrmVer());
            row.put("frmVer", po.getFrmVer());
            row.put("taskid", po.getTaskid());
            row.put("taskId", po.getTaskid());
            row.put("sn", po.getSn());
            row.put("name", po.getName());
            row.put("startuser", po.getStarter());
            row.put("startdate", po.getStartime() != null ? DATE_FORMATTER.format(po.getStartime()) : null);
            row.put("urgency", po.getUrgency());

            // 20260718-当前步骤：优先 fe_wf_inst_step 表 → 否则使用实例表 current_step_name → 否则为空
            String stepName = curstepMap.get(po.getInstId());
            if (stepName == null || stepName.isBlank()) {
                stepName = po.getCurrentStepName();
            }
            row.put("curstep", stepName);

            // 20260718-当前办理人：优先 fe_wf_inst_step 表 → 否则使用实例表 current_step_name 对应的处理人 → 否则空
            String curHandler = curhandlerMap.get(po.getInstId());
            if (curHandler == null || curHandler.isBlank()) {
                // 历史脏数据兜底：status=2（办理中）的实例没记录步骤 → 用发起人作为展示
                if (po.getStatus() != null && po.getStatus() == 2) {
                    curHandler = po.getStarter();
                }
            }
            row.put("curhandler", curHandler);

            row.put("status", po.getStatus());
            row.put("deleteStatus", po.getDeleteStatus());
            row.put("holdUpStatus", po.getHoldUpStatus());
            return row;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", rows);
        result.put("list", rows);
        result.put("totalCount", page.getTotal());
        result.put("total", page.getTotal());
        result.put("pageNo", pageNum);
        result.put("pageNum", pageNum);
        result.put("page", pageNum);
        result.put("pageSize", pageSize);
        
        log.debug("20260522-queryMonitorPage完成: total={}, rows.size={}", page.getTotal(), rows.size());
        return result;
    }

    /**
     * 启动流程实例（外层编排入口，不开事务）。
     *
     * <p>20260724-重构：三层防御架构 ——
     * <ul>
     *   <li><b>L1 核心</b>：{@link #startCore} —— 在单一主事务里写
     *       {@code fe_wf_inst_info} + 调 {@code WorkflowStartStepApplicationService.initStartStep}
     *       写 {@code fe_wf_inst_step} + {@code fe_wf_step_sign_user}，原子提交；</li>
     *   <li><b>L2 引擎</b>：{@link #startFlowableInstance} —— 主事务 commit 之后才调 Flowable，
     *       Flowable 用自己的事务提交 {@code act_ru_*}，主事务回滚不到它；</li>
     *   <li><b>L3 副作用</b>：主事务 commit 之后发 {@code InstanceStartedEvent}，
     *       {@code @TransactionalEventListener(AFTER_COMMIT)} 异步执行通知 / 抄送 / WebSocket 推送。</li>
     * </ul>
     *
     * <p>为什么拆方法 + 不在本方法加 {@code @Transactional}：
     * 旧实现加 {@code @Transactional} 包裹整个 {@code start}，导致 Flowable 调用、通知、抄送
     * 都在主事务里；任何外部异常都会污染主事务，而 Flowable 的写入又回滚不了（独立 commit），
     * 形成"待办 5 条 / 流程实例 0 条"脏数据。新方案把事务边界严格收敛到 {@code startCore} 内，
     * Flowable 与副作用全部在主事务外执行。
     *
     * @param dto 启动参数
     * @param userId 发起人
     * @return 流程实例视图
     */
    public ProcessInstanceVO start(ProcessInstanceCreateDTO dto, String userId) {
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("workflow:instance:start");
        traceContext.setUserId(userId);
        traceContext.setBusinessKey(dto.getBusinessKey());

        try {
            log.info("启动流程实例: procKey={}, procId={}, title={}, userId={}",
                    dto.getProcKey(), dto.getProcId(), dto.getTitle(), userId);

            // ============ L1 核心：业务主表 + 待办（单一主事务） ============
            StartCoreResult coreResult = startCore(dto, userId);
            InstInfoPO instInfo = coreResult.getInstInfo();
            ProcInfoPO procDef = coreResult.getProcDef();
            Map<String, Object> variables = coreResult.getVariables();

            // ============ L2 引擎：主事务已 commit，调 Flowable（独立事务） ============
            startFlowableInstance(procDef.getProcKey(), instInfo.getInstId(), variables);

            // ============ L3 副作用：发事件，异步消费通知 / 抄送 / WebSocket ============
            // 事件发布不在任何事务里，监听器会在最新事务 commit 之后异步执行。
            // 即使通知服务全挂，也只是 WARN 日志，不影响流程已启动的事实。
            String firstStepId = null;
            String firstStepName = null;
            String firstTaskId = null;
            try {
                // 20260724-修复-Bug：InstInfoPO 的方法是 getCurrentStepId() / getCurrentStepName() /
                // getTaskid()（Lombok 按字段名生成），不是 getStepId() / getTaskId()。
                // 之前错误地用了驼峰名 + 把 stepId 当成 Long，实际是 String。
                firstStepId = instInfo.getCurrentStepId();
                firstStepName = instInfo.getStepName();
                firstTaskId = instInfo.getTaskid();
                java.util.Set<String> assigneeUsers = coreResult.getAssigneeUsers();
                InstanceStartedEvent event = InstanceStartedEvent.builder()
                        .instId(instInfo.getInstId())
                        .procId(procDef.getProcId())
                        .procKey(procDef.getProcKey())
                        .starterId(instInfo.getStarter())
                        .firstStepId(firstStepId)
                        .firstStepName(firstStepName)
                        .firstTaskId(firstTaskId)
                        .assigneeUsers(assigneeUsers)
                        .emittedAt(java.time.LocalDateTime.now())
                        .build();
                applicationEventPublisher.publishEvent(event);
            } catch (Exception e) {
                // 事件发布失败（极端情况，比如 ApplicationEventPublisher 自身挂了），
                // 不影响流程已启动的事实 —— 业务主表 / 引擎表都已 commit。
                log.warn("[启动-手动] 发布 InstanceStartedEvent 失败: instId={}, err={}",
                        instInfo.getInstId(), e.getMessage(), e);
            }

            log.info("启动流程实例成功: instId={}", instInfo.getInstId());

            // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
            if (firstStepId != null) {
                try {
                    processOperateLogService.addInstOperateLog(
                        instInfo.getInstId(), firstStepId, firstTaskId,
                        "START_PROCESS",
                        userId, userId,
                        "发起流程：" + (dto.getTitle() != null ? dto.getTitle() : procDef.getName()),
                        null, null, null,
                        String.format("{\"procKey\":\"%s\",\"procName\":\"%s\",\"title\":\"%s\"}",
                                procDef.getProcKey(),
                                procDef.getName() != null ? procDef.getName() : "",
                                dto.getTitle() != null ? dto.getTitle() : ""));
                } catch (Exception logErr) {
                    log.warn("[启动流程] 操作日志写入失败（不影响启动）: instId={}, err={}", instInfo.getInstId(), logErr.getMessage());
                }
            }

            // 记录指标
            flowMetrics.recordSubmit(procDef.getProcKey());

            return new ProcessInstanceVO(
                    instInfo.getInstId(),
                    instInfo.getName(),
                    instInfo.getSn(),
                    instInfo.getStarter(),
                    null, // starterName
                    instInfo.getProcId(),
                    instInfo.getProcKey(),
                    instInfo.getProcessName(),
                    instInfo.getStatus(),
                    instInfo.getHoldUpStatus(),
                    instInfo.getTimeOutStatus(),
                    instInfo.getUrgency(),
                    instInfo.getBusinessKey(),
                    instInfo.getBusinessType(),
                    instInfo.getStartime(),
                    null, // endTime
                    instInfo.getCreateTime()
            );
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            flowMetrics.recordSubmitDuration(dto.getProcKey(), duration);
            log.debug("启动流程实例完成: procKey={}, duration={}ms", dto.getProcKey(), duration);
        }
    }

    /**
     * L1 核心：业务主表 + 第一个步骤的待办（单一主事务，必须原子）。
     *
     * <p>20260724-重构：单独方法 + {@code @Transactional(REQUIRED)}，
     * 严格只做业务侧三张表的写入，确保三者要么一起 commit 要么一起回滚。
     *
     * <p>本方法禁止调用：Flowable 引擎 / 通知 / 抄送 / WebSocket —— 这些都是 L2 / L3 职责。
     */
    @Transactional(rollbackFor = Exception.class)
    public StartCoreResult startCore(ProcessInstanceCreateDTO dto, String userId) {
        // 兼容旧端发起口径：支持仅传 procId，或仅传 procKey；两者都为空时按参数错误处理。
        if ((dto.getProcKey() == null || dto.getProcKey().isBlank())
                && (dto.getProcId() == null || dto.getProcId().isBlank())) {
            throw new WorkflowBusinessException("流程定义标识不能为空");
        }

        // 查询流程定义信息（优先使用procKey，否则使用procId）
        ProcInfoPO procDef = null;
        if (dto.getProcKey() != null && !dto.getProcKey().isBlank()) {
            procDef = procInfoMapper.selectLatestByKey(dto.getProcKey());
        } else if (dto.getProcId() != null && !dto.getProcId().isBlank()) {
            procDef = procInfoMapper.selectByProcId(dto.getProcId());
        }
        // 兜底：procId 可能是 Flowable 的 versioned id（如 "model_xxx:2:2506"），这种 id 在
        // fe_wf_proc_info 表里查不到；也可能是 fe_wf_model.id（Long）。分别按 modelKey 反查 proc_info。
        if (procDef == null && dto.getProcId() != null && !dto.getProcId().isBlank()) {
            if (dto.getProcId().contains(":")) {
                String possibleKey = dto.getProcId().split(":")[0];
                if (!possibleKey.isBlank()) {
                    procDef = procInfoMapper.selectLatestByKey(possibleKey);
                    if (procDef != null) {
                        log.info("【start】通过 Flowable id 反查 procInfo 成功: procId={} -> procKey={}", dto.getProcId(), possibleKey);
                    }
                }
            } else {
                // 纯数字字符串 → 当成 fe_wf_model.id（Long）反查 proc_info
                try {
                    Long modelId = Long.parseLong(dto.getProcId());
                    // 用 modelId 直接查 proc_info（fe_wf_proc_info.modelid = fe_wf_model.id）
                    ProcInfoPO byModelId = procInfoMapper.selectLatestByModelId(String.valueOf(modelId));
                    if (byModelId != null) {
                        procDef = byModelId;
                        log.info("【start】通过 fe_wf_model.id 直接查 procInfo 成功: procId={} -> procKey={}", dto.getProcId(), byModelId.getProcKey());
                    } else {
                        // 兜底：查 fe_wf_model 再反查（向后兼容）
                        WorkflowModelPO sameModel = workflowModelMapper.selectById(modelId);
                        if (sameModel != null) {
                            procDef = procInfoMapper.selectLatestByKey(sameModel.getModelKey());
                            if (procDef != null) {
                                log.info("【start】通过 fe_wf_model.id 反查 procInfo 成功: procId={} -> modelKey={}", dto.getProcId(), sameModel.getModelKey());
                            }
                        }
                    }
                } catch (NumberFormatException nfe) {
                    // 非数字，原样抛错
                }
            }
        }
        // 兜底：所有 proc_info 路径都走不通时，直接从 Flowable API 查流程定义
        if (procDef == null) {
            String searchKey = (dto.getProcKey() != null && !dto.getProcKey().isBlank())
                    ? dto.getProcKey()
                    : (dto.getProcId() != null && !dto.getProcId().contains(":"))
                            ? dto.getProcId() : null;
            if (searchKey != null) {
                org.flowable.engine.repository.ProcessDefinition flowableDef =
                        processEngine.getRepositoryService()
                                .createProcessDefinitionQuery()
                                .processDefinitionKey(searchKey)
                                .latestVersion()
                                .singleResult();
                if (flowableDef != null) {
                    procDef = new ProcInfoPO();
                    procDef.setProcId(flowableDef.getId());
                    procDef.setProcKey(flowableDef.getKey());
                    procDef.setName(flowableDef.getName());
                    procDef.setVersion(flowableDef.getVersion());
                    log.info("【start】Flowable API 兜底查询成功: key={} -> procId={}", searchKey, flowableDef.getId());
                }
            }
        }
        if (procDef == null) {
            throw new WorkflowBusinessException("流程不存在 procKey=" + dto.getProcKey() + ", procId=" + dto.getProcId());
        }

        // 兜底：如果 userId 仍为空（理论上 Controller 已处理），给一个安全默认值
        String safeUserId = (userId != null && !userId.isBlank()) ? userId : "SYSTEM";

        // ============ 20260723-补：流程标题三段式优先级 ============
        // 业务规则（用户 9:10 明确指出， /workflow/workflow/definition）：
        //   ① 流程定义 BPMN 里有【名称】→ 取 BPMN <bpmn:process name="...">（即 procDef.getName()）
        //      这里【名称】是流程定义列表里"名称"列下拉框里说的"名称"——它是 BPMN 流程节点的 name
        //      注意不是 UserTask 节点的 name；UserTask 节点的 name 是节点显示名。
        //   ② BPMN 没设 name → 取 workflow_model.model_name（流程定义列表里"业务名称"列）
        //   ③ 都没有 → dto.getTitle() → procKey 兜底
        //
        // 20260723-优化：只 selectByModelKey 一次，modelPo 复用到下面的业务分类反查里。
        String bpmnProcName = procDef.getName();
        WorkflowModelPO flowModelPoCache = null;
        String modelBizName = null;
        try {
            // 20260729-版本化部署：必须按 procDef.getId() 反查对应的 fe_wf_model 行（proc_definition_db_id 字段），
            //      而非 selectByModelKey（会返回最新版本，导致 snapshot 写错版本）。
            //      兜底链：①proc_def_id → ②selectByModelKey。
            String resolvedProcId = procDef.getProcId();
            flowModelPoCache = workflowModelMapper.selectByProcDefinitionDbIdOrFallback(
                    resolvedProcId, procDef.getProcKey());
            if (flowModelPoCache != null && flowModelPoCache.getModelName() != null && !flowModelPoCache.getModelName().isBlank()) {
                modelBizName = flowModelPoCache.getModelName();
            }
        } catch (Exception e) {
            log.warn("[start] 读 workflow_model.modelName 失败但不影响主流程: {}", e.getMessage());
        }
        String flowName;
        if (bpmnProcName != null && !bpmnProcName.isBlank()) {
            flowName = bpmnProcName;
        } else if (modelBizName != null && !modelBizName.isBlank()) {
            flowName = modelBizName;
        } else if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
            flowName = dto.getTitle();
        } else {
            flowName = procDef.getProcKey() != null ? procDef.getProcKey() : "未知流程";
        }
        log.info("[start] 流程标题解析: bpmnProcName='{}', modelBizName='{}', dtoTitle='{}' -> 实际使用='{}'",
                bpmnProcName, modelBizName, dto.getTitle(), flowName);

        // ============ 20260723-补：业务类型 = 流程定义时选的【业务分类】(中文名) ============
        // 业务规则（用户 9:10， /workflow/workflow/definition）：
        //   ① 取 workflow_model.category_id（数字，指向 fe_wf_category.id）
        //   ② 在 fe_wf_category 表里查 category_name（如"财务审批"）写入 inst_info.business_type
        //   ③ 业务分类缺失 → 兜底 dto.getBusinessType()（外部触发场景）
        String businessType = null;
        String modelCategoryId = null;
        // 20260723-优化：复用上面已查到的 modelPo，不再二次 selectByModelKey。
        if (flowModelPoCache != null && flowModelPoCache.getCategoryId() != null && !flowModelPoCache.getCategoryId().isBlank()) {
            modelCategoryId = flowModelPoCache.getCategoryId();
            try {
                // 20260723-修复：用 MP 自带 selectById(Long) 查 fe_wf_category 拿到 category_name；
                // categoryId 是 "4" 这种数字字符串，先转 Long；转不成说明历史脏数据/UUID，原样兜底。
                Long catId;
                try {
                    catId = Long.parseLong(modelCategoryId.trim());
                } catch (NumberFormatException nfe) {
                    // 不是数字，可能是 UUID/字符串 code——尝试 selectByCategoryId(UUID) 兜底
                    CategoryPO byCode = categoryMapper.selectByCategoryId(modelCategoryId);
                    businessType = (byCode != null && byCode.getCategoryName() != null)
                            ? byCode.getCategoryName() : modelCategoryId;
                    log.info("[start] businessType 通过 selectByCategoryId 解析: '{}' -> '{}'",
                            modelCategoryId, businessType);
                    // 跳出到 DTO 兜底判断
                    throw nfe;
                }
                CategoryPO categoryPo = categoryMapper.selectById(catId);
                if (categoryPo != null && categoryPo.getCategoryName() != null) {
                    businessType = categoryPo.getCategoryName();
                } else {
                    // 字典项被删/未配——原样存 categoryId，前端会显示 "4"，等字典项补齐即可
                    businessType = modelCategoryId;
                    log.warn("[start] fe_wf_category.id={} 未匹配到字典项，businessType 兜底为 id 本身", catId);
                }
            } catch (NumberFormatException nfe) {
                // 已在内层处理完 businessType，这里不再覆盖
            } catch (Exception ex) {
                log.warn("[start] 反查分类名失败，使用 categoryId 兜底: {}", ex.getMessage());
                businessType = modelCategoryId;
            }
        }
        // 兜底：DTO 里如果传了 businessType（外部触发场景），则用 DTO 的
        if ((businessType == null || businessType.isBlank())
                && dto.getBusinessType() != null && !dto.getBusinessType().isBlank()) {
            businessType = dto.getBusinessType();
        }
        log.info("[start] 业务类型解析: modelCategoryId='{}', dtoBusinessType='{}' -> 实际使用='{}'",
                modelCategoryId, dto.getBusinessType(), businessType);

        // 创建流程实例记录
        InstInfoPO instInfo = new InstInfoPO();
        String newInstId = flowableEngineService.generateInstId();
        instInfo.setInstId(newInstId);
        instInfo.setName(flowName);
        instInfo.setProcessName(flowName);
        // 20260801-修复：fe_wf_inst_info.num 是 NOT NULL，参照老路径 ProcessApplicationService.generateNum() 生成唯一编号
        instInfo.setNum("NUM" + System.currentTimeMillis());
        // 统一走流水号服务，配置缺失时它内部走 generateDefaultNumber 兜底为 WFyyyyMMdd-<instId>
        instInfo.setSn(serialNumberApplicationService.generateSerialNumber(procDef.getProcId(), newInstId));
        instInfo.setStarter(safeUserId);
        instInfo.setUrgency(normalizeUrgency(dto.getUrgency()));
        instInfo.setProcId(procDef.getProcId());
        instInfo.setProcKey(procDef.getProcKey());
        instInfo.setStatus(1);
        instInfo.setHoldUpStatus(0);
        instInfo.setTimeOutStatus(0);
        instInfo.setDeleteStatus(0);
        instInfo.setDelFlag(0);
        instInfo.setBusinessKey(dto.getBusinessKey());
        instInfo.setBusinessType(businessType);
        // 保存表单ID和版本
        instInfo.setFormId(procDef.getFormid());
        instInfo.setFrmVer(procDef.getFrmver());
        instInfo.setStartime(LocalDateTime.now());
        instInfo.setCreateTime(LocalDateTime.now());

        // 20260729-版本化重构：把启动那一刻的 BPMN XML 全文 + step_setting 全文 + 业务版本号 + 流程定义 DB id
        //                  写入 inst_info 的快照字段，运行时不再依赖 fe_wf_step_setting 实时表。
        //                  保证"已发起的实例不受后续修改流程图或修改 step_setting 的影响"。
        // PR #5: v3 表已废弃，step_setting 快照改走 legacy 表（fe_wf_step_setting）。
        try {
            String snapBpmn = null;

            // BPMN XML：取 proc_def_id 对应的 Flowable 模型 XML
            try {
                snapBpmn = flowableEngineService.getBpmnXmlByProcInstId(procDef.getProcId());
            } catch (Exception ignored) {
            }
            // 兜底：取 flowModelPoCache 的 bpmn_xml
            if ((snapBpmn == null || snapBpmn.isBlank()) && flowModelPoCache != null) {
                snapBpmn = flowModelPoCache.getBpmnXml();
            }
            if (snapBpmn != null && !snapBpmn.isBlank()) {
                instInfo.setBpmnXmlSnapshot(snapBpmn);
            }

            // step_setting 快照：用 flowModelPoCache 的 modelId 查 legacy 表
            //      注：legacy 表单维度 modelId 无版本约束；快照里包含 (model_id, step_id) 已足够区分流程。
            List<StepSetting> snapStepList = null;
            if (flowModelPoCache != null && flowModelPoCache.getId() != null) {
                String snapModelId = String.valueOf(flowModelPoCache.getId());
                try {
                    snapStepList = stepSettingLegacyRepository.listActive(snapModelId);
                    if (snapStepList != null && !snapStepList.isEmpty()) {
                        try {
                            instInfo.setSnapshotStepSettings(objectMapper.writeValueAsString(snapStepList));
                        } catch (Exception e) {
                            log.warn("[start] 序列化 stepSetting 快照失败: {}", e.getMessage());
                        }
                    }
                } catch (Exception ex) {
                    log.warn("[start] 查 legacy stepSetting 快照失败: snapModelId={}, err={}",
                            snapModelId, ex.getMessage());
                }
                // 流程定义 DB id 和版本号
                if (flowModelPoCache.getProcDefinitionDbId() != null) {
                    instInfo.setProcDefinitionDbId(flowModelPoCache.getProcDefinitionDbId());
                }
                instInfo.setProcVersion(flowModelPoCache.getProcVersion());
            }

            // 快照哈希（用于审计追溯）
            try {
                String snapHashInput = (snapBpmn == null ? "" : snapBpmn)
                        + "|version=" + (flowModelPoCache == null ? "?" : flowModelPoCache.getProcVersion())
                        + "|stepCnt=" + (snapStepList == null ? 0 : snapStepList.size());
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                byte[] digest = md.digest(snapHashInput.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                for (byte b : digest) {
                    sb.append(String.format("%02x", b));
                }
                instInfo.setSnapshotHash(sb.toString());
            } catch (Exception ignored) {
            }
        } catch (Exception e) {
            log.warn("[start] 写入实例快照失败（不阻塞启动）: {}", e.getMessage());
        }

        instInfoMapper.insert(instInfo);

        // 准备流程变量（用于 L2 调用 Flowable + L3 事件回传）
        Map<String, Object> variables = dto.getVariables();
        if (variables == null) {
            variables = new HashMap<>();
        }
        variables.put("instId", instInfo.getInstId());
        variables.put("starter", userId);

        // 20260717-修复：流程启动后生成第一个步骤的待办（fe_wf_inst_step / fe_wf_step_sign_user），
        // 并回填 fe_wf_inst_info 的当前步骤字段。"待我审批" Tab 直接依赖这两张表。
        // 手动发起（/workflow/workflow/start）→ 待办人 = 发起人（功能说明 11 行）
        //
        // 20260724-补充：initStartStep 现在返回 StartStepResult，内含"本次启动关联的待办人集合"。
        // 手动发起场景 = starterId；外部发起场景 = step_setting 配置的所有人。
        // 不再硬编码只放 starterId —— 之前那样写会让外部发起场景的通知漏发。
        org.flowengine.workflow.application.workflow.service.WorkflowStartStepApplicationService.StartStepResult stepResult = null;
        java.util.Set<String> assigneeUsers = new java.util.LinkedHashSet<>();
        try {
            StartStepInitContext stepCtx = StartStepInitContext.builder()
                    .instId(instInfo.getInstId())
                    .procId(procDef.getProcId())
                    .procKey(procDef.getProcKey())
                    .starterId(safeUserId)
                    .startMode(StartMode.MANUAL_START)
                    .triggerScene(TriggerScene.FRONTEND_BUTTON)
                    .variables(variables)
                    // 20260729-版本化部署：把启动那一刻的 proc_version 和 model.id 带给 step_sign_user，
                    //                  后续即使部署新版本，老实例的待办也锁在旧版本。
                    .procVersion(instInfo.getProcVersion())
                    // 20260802-修复：modelId 必须是 fe_wf_model.id（业务 model 行主键），而不是
                    //   procDefinitionDbId（即 act_re_deployment.id_）。如果传错，step_sign_user.model_id
                    //   会指向不存在的 step_setting 行，导致前端看到"暂无默认"。
                    //   兜底链：flowModelPoCache.getId() → instInfo.modelid 字符串 → null
                    .modelId(resolveStartStepModelId(flowModelPoCache, instInfo))
                    .build();
            stepResult = workflowStartStepApplicationService.initStartStep(stepCtx);
            // 20260724-关键修复：从结果里拿真实的待办人集合，传递给 L3 事件。
            if (stepResult != null && stepResult.getAssigneeUsers() != null) {
                assigneeUsers.addAll(stepResult.getAssigneeUsers());
            }
            // 极端兜底：initStartStep 内部同人双写失败但 starterId 必写入
            if (assigneeUsers.isEmpty()) {
                assigneeUsers.add(safeUserId);
            }
            // 20260724-补充：回调后再次读取 inst_info，取出 initStartStep 内回填的
            // 当前步骤字段（currentStepId / currentStepName / taskid）—— 这些字段就是事件需要的
            // 第一个步骤信息。注意：InstInfoPO 里字段是 stepid / currentStepId / taskid（小写 i），
            // Lombok 生成的方法是 getStepid() / getCurrentStepId() / getTaskid()。
            // setStepid() 写的是 @TableField(exist=false) 的内存字段，但这次是从 DB 读，
            // 用 currentStepId（持久化字段）拿到的值更准确。
            ProcessInstance refreshed = processInstanceRepository.findById(instInfo.getInstId()).orElse(null);
            if (refreshed != null) {
                instInfo.setCurrentStepId(refreshed.getCurrentStepId());
                instInfo.setCurrentStepName(refreshed.getCurrentStepName());
                instInfo.setTaskid(refreshed.getTaskid());
                instInfo.setStepid(refreshed.getCurrentStepId());
            }
        } catch (Exception e) {
            // 步骤初始化失败不影响流程已启动的事实；流程可以由"提交/驳回"逻辑继续流转，
            // 待办缺口也能在历史 active task 出现后被补齐（如果将来加 FlowableListener）。
            // assigneeUsers 兜底用 starterId，至少保证通知能发出（虽然只有 1 人）。
            if (assigneeUsers.isEmpty()) {
                assigneeUsers.add(safeUserId);
            }
            log.warn("[启动-手动] 生成第一个步骤待办失败: instId={}, err={}",
                    instInfo.getInstId(), e.getMessage(), e);
        }

        // 保存表单数据到流程变量（也在主事务里，作用于 fe_wf_form_data / 业务字段）
        saveFormData(instInfo.getInstId(), dto.getFormData());

        return new StartCoreResult(instInfo, procDef, variables, assigneeUsers);
    }

    /**
     * L2 引擎：主事务 commit 之后调 Flowable 启动流程。
     *
     * <p>本方法<strong>不加任何事务注解</strong>。Flowable 引擎自身用
     * {@code ACT_RU_*} / {@code ACT_HI_*} 表写入，独立 commit。即使应用层事务回滚，
     * Flowable 的写入也已经持久化 —— 这就是 L2 与 L1 拆分的本质：L2 必须放在 L1 之后，
     * 避免"业务主表回滚但 Flowable 表留下"这种部分脏数据。
     *
     * <p>失败处理：Flowable 启动失败抛异常 → 上层 {@link #start} 把异常冒到 Controller，
     * Controller 给出错误响应。此时 L1 已经 commit（inst_info / step / sign_user 都在），
     * 但 Flowable 没建。我们认为这是"业务已启动但引擎未启动"的过渡状态，由
     * {@code OrphanInstanceCleanupJob} 定时扫描清理（删除孤立 inst_info 记录，或重新
     * 调 Flowable）。
     */
    public void startFlowableInstance(String procKey, String instId, Map<String, Object> variables) {
        if (procKey == null || procKey.isBlank()) {
            throw new WorkflowBusinessException("procKey 不能为空");
        }
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("instId 不能为空");
        }
        log.info("[L2] 启动 Flowable 流程实例: procKey={}, instId={}", procKey, instId);
        try {
            flowableEngineService.startProcessInstance(procKey, instId, variables);
        } catch (Exception e) {
            // 20260724-健壮性：L2 失败后保留 L1 的业务主表（inst_info / step / sign_user），
            // 抛出 WorkflowBusinessException 让 Controller 知道；定时任务 OrphanInstanceCleanupJob
            // 会扫描这种情况（inst_info 有但 act_ru_execution 没有），按策略标记 / 补建 / 删除。
            log.error("[L2] Flowable 启动失败，但 L1 业务主表已 commit: instId={}, procKey={}, err={}",
                    instId, procKey, e.getMessage(), e);
            throw new WorkflowBusinessException(
                    "Flowable 引擎启动失败，但流程业务主表已写入，请联系管理员检查: instId=" + instId, e);
        }
    }

    /**
     * L1 核心层（{@link #startCore}）返回值。
     * 承载 instInfo / procDef / variables / 待办人，供 L2 / L3 复用。
     */
    @lombok.Data
    @lombok.AllArgsConstructor
    public static class StartCoreResult {
        private InstInfoPO instInfo;
        private ProcInfoPO procDef;
        private Map<String, Object> variables;
        private java.util.Set<String> assigneeUsers;
    }

    /**
     * 标准化紧急程度
     */
    private String normalizeUrgency(String urgency) {
        if (urgency == null || urgency.isBlank()) {
            return "general";
        }
        return switch (urgency.toLowerCase()) {
            case "urgent", "紧急" -> "urgent";
            case "very_urgent", "非常紧急", "加急" -> "very_urgent";
            default -> "general";
        };
    }

    /**
     * 获取流程发起表单配置
     * 
     * @param procKey 流程定义Key
     * @return 表单JSON配置，如果没有配置表单则返回空JSON
     */
    public String getStartForm(String procKey) {
        log.info("获取流程发起表单: procKey={}", procKey);
        
        // 查询流程定义信息
        ProcessInstance processInstance = processInstanceRepository.findByProcKey(procKey).orElse(null);
        if (processInstance == null) {
            log.warn("流程不存在 procKey={}", procKey);
            return "{}";
        }
        
        // 从流程定义中获取表单ID（如果配置了的话）
        String formId = processInstance.getFormId();
        if (formId == null || formId.isBlank()) {
            log.info("流程未配置表单 procKey={}", procKey);
            return "{}";
        }
        
        try {
            // 获取表单内容
            Integer formIdInt = Integer.parseInt(formId);
            // 直接返回空JSON字符串，表单内容获取逻辑暂未实现
            log.info("获取表单配置: procKey={}, formId={}", procKey, formId);
            return "{}";
            
        } catch (NumberFormatException e) {
            log.error("表单ID格式错误: formId={}", formId, e);
            return "{}";
        }
    }

    /**
     * 获取流程定义详情
     * 
     * @param procKey 流程定义Key
     * @return 流程定义信息
     */
    public InstInfoVO getProcessDefinition(String procKey) {
        log.info("获取流程定义: procKey={}", procKey);
        ProcessInstance processInstance = processInstanceRepository.findByProcKey(procKey).orElse(null);
        if (processInstance == null) {
            throw new WorkflowBusinessException("流程不存在 " + procKey);
        }
        return WorkflowPOConverter.INSTANCE.toInstInfoVOFromDomain(processInstance);
    }

    /**
     * 保存表单数据到流程实例
     * 
     * @param instId 流程实例ID
     * @param formData 表单数据
     */
    public void saveFormData(String instId, Map<String, Object> formData) {
        log.info("保存表单数据: instId={}", instId);
        if (formData == null || formData.isEmpty()) {
            log.info("表单数据为空，跳过保存 instId={}", instId);
            return;
        }
        
        log.info("保存表单数据: instId={}, dataSize={}", instId, formData.size());
        
        // 存储表单数据到流程变量
        try {
            for (Map.Entry<String, Object> entry : formData.entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();
                if (key != null && !key.isBlank() && value != null) {
                    flowableEngineService.setVariable(instId, key, value);
                    log.debug("保存表单字段: instId={}, key={}, value={}", instId, key, 
                            value instanceof String ? value : "[object]");
                }
            }
            log.info("表单数据保存成功: instId={}", instId);
        } catch (Exception e) {
            log.error("保存表单数据失败: instId={}", instId, e);
            // 不抛出异常，避免影响主流程
        }
    }

    /**
     * 20260522-对齐jiusys：挂起/取消挂起流程实例
     * jiusys接口：/process/holdUpProcessInst
     * jiusysController：ProcessController#holdUpProcessInst
     * 
     * 对齐说明：
     * 1. 输入参数一致：instId(流程实例ID,必填)、stepId(步骤ID,可选)、userId(操作人ID,可选)
     * 2. 返回结构一致：成功返回void，失败抛出异常
     * 3. 异常处理一致：FLOW_INST_CHANGE_URGENCY_ID_NULL，实例不存在抛出FLOW_INST_NOT_EXIST，
     *    已挂起状态抛出FLOW_INST_HOLD_UP，挂起失败抛出FLOW_INST_HOLD_UP_FAIL
     * 4. 业务逻辑步骤一致：参数校验→查询实例→判断当前挂起状态→切换挂起状态→更新数据库→调用Flowable引擎
     * 5. holdUpStatus口径：0=正常运行，1=已挂起，对齐jiusysoa_inst_info.hold_up_status字段
     * 6. 事务范围：流程实例表（InstInfoPO update: holdUpStatus）+ Flowable引擎suspend/activate
     * 
     * @param instId 流程实例ID（必填）
     * @param userId 操作人ID（可选，用于日志记录）
     * @throws IllegalArgumentException instId为空时抛出
     * @throws WorkflowBusinessException 实例不存在、已挂起、挂起失败时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void suspend(String instId, String userId) {
        log.info("20260522-挂起流程实例: instId={}, userId={}", instId, userId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(
                WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(
                    WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        if (instance.getHoldUpStatus() != null && instance.getHoldUpStatus() == 1) {
            log.warn("20260522-流程实例已挂起: instId={}", instId);
            throw new WorkflowBusinessException(
                WorkflowErrorCode.FLOW_INST_HOLD_UP.getMessage()
                    .replace("[#]", userId != null ? userId : ""));
        }

        try {
            flowableEngineService.suspendProcessInstance(instId);
            instance.setHoldUpStatus(1);
            processInstanceRepository.update(instance);
            log.info("20260522-挂起流程实例成功: instId={}, holdUpStatus=1", instId);
        } catch (Exception e) {
            log.error("20260522-挂起流程实例失败: instId={}", instId, e);
            throw new WorkflowBusinessException(
                WorkflowErrorCode.FLOW_INST_HOLD_UP_FAIL.getMessage());
        }
    }

    /**
     * 20260522-对齐jiusys：激活/取消挂起流程实例
     * jiusys接口：/process/holdUpProcessInst（holdUpStatus=0时为取消挂起）
     * jiusysController：ProcessController#holdUpProcessInst
     * 
     * 对齐说明：
     * 1. 输入参数一致：instId(流程实例ID,必填)、userId(操作人ID,可选)
     * 2. 返回结构一致：成功返回void，失败抛出异常
     * 3. 异常处理一致：instId为空抛出FLOW_INST_CHANGE_URGENCY_ID_NULL，实例不存在抛出FLOW_INST_NOT_EXIST
     * 4. 业务逻辑步骤一致：参数校验→查询实例→判断当前挂起状态→切换为正常状态→更新数据库→调用Flowable引擎
     * 5. holdUpStatus口径：0=正常运行，1=已挂起，对齐jiusysoa_inst_info.hold_up_status字段
     * 6. 事务范围：流程实例表（InstInfoPO update: holdUpStatus=0）+ Flowable引擎activate
     * 
     * @param instId 流程实例ID（必填）
     * @param userId 操作人ID（可选，用于日志记录）
     * @throws IllegalArgumentException instId为空时抛出
     * @throws WorkflowBusinessException 实例不存在时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void activate(String instId, String userId) {
        log.info("20260522-激活流程实例: instId={}, userId={}", instId, userId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(
                WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(
                    WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        try {
            flowableEngineService.activateProcessInstance(instId);
            instance.setHoldUpStatus(0);
            processInstanceRepository.update(instance);
            log.info("20260522-激活流程实例成功: instId={}, holdUpStatus=0", instId);
        } catch (Exception e) {
            log.error("20260522-激活流程实例失败: instId={}", instId, e);
            throw new WorkflowBusinessException("激活流程实例失败: " + e.getMessage());
        }
    }

    /**
     * 删除流程实例（逻辑删除）
     * 事务范围：流程实例表（deleteStatus=1）
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(String instId, String userId) {
        log.info("删除流程实例: instId={}, userId={}", instId, userId);

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));

        // 标记删除
        instance.setDeleteStatus(1);
        processInstanceRepository.update(instance);

        log.info("删除流程实例成功: instId={}", instId);
    }

    /**
     * 取消流程实例
     * 事务范围：流程实例表（status=0, deleteStatus=1） + Flowable 引擎 delete
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String instId, String reason, String userId) {
        log.info("取消流程实例: instId={}, reason={}, userId={}", instId, reason, userId);

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));

        flowableEngineService.deleteProcessInstance(instId, reason);

        instance.setStatus("0"); // 已取消
        instance.setDeleteStatus(1);
        processInstanceRepository.update(instance);

        log.info("取消流程实例成功: instId={}", instId);
    }

    /**
     * 获取流程概况
     */
    public Map<String, Object> getProfile(String procId, String instId, String stepId, String taskId) {
        return getProfile(procId, instId, stepId, taskId, null);
    }

    /**
     * 20260728-新增：getProfile 重载，支持 activeStepId（用户手动切换的步骤）。
     * 详见 {@link #enrichProfileLayoutConfig(Map, InstInfoPO, String)}。
     */
    public Map<String, Object> getProfile(String procId, String instId, String stepId, String taskId, String activeStepId) {
        log.info("获取流程概况: procId={}, instId={}, stepId={}, taskId={}, activeStepId={}",
                procId, instId, stepId, taskId, activeStepId);
        Map<String, Object> profile = new HashMap<>();
        profile.put("procId", procId);
        profile.put("instId", instId);
        profile.put("stepId", stepId);
        profile.put("taskId", taskId);
        profile.put("variables", new HashMap<>());
        if (instId != null && !instId.isBlank()) {
            InstInfoPO po = instInfoMapper.selectByInstId(instId);
            if (po != null) {
                profile.put("name", po.getName());
                profile.put("sn", po.getSn());
                profile.put("status", po.getStatus());
                profile.put("urgency", po.getUrgency());
                profile.put("starter", po.getStarter());
                profile.put("startime", po.getStartime());
                // 20260711-增强：补齐流程概况所需的展示配置（前端 StepForm 依赖这些字段渲染布局）
                enrichProfileLayoutConfig(profile, po, activeStepId);
            } else {
                // 20260724-修复：inst_info 表无记录（实例来自 Flowable 历史/外部创建）时，必须调用默认布局配置，
                // 否则 profile.formConfig / funList 等字段为 undefined，前端 FormBody 走 NEmpty"暂无表单"、
                // 按钮区也不渲染。applyDefaultLayoutConfig 内部已经设了空 formConfig，让前端至少能渲染框架。
                log.info("[getProfile] fe_wf_inst_info 无记录，走默认布局配置: instId={}", instId);
                applyDefaultLayoutConfig(profile);
            }
        }
        return profile;
    }

    /**
     * 20260716-重构：从步骤配置(fe_wf_step_setting)读取完整的展示配置，填充 profile 所有字段。
     *
     * 数据来源说明：
     * - 步骤条布局：pcStepPosition / pcStepStyle / showProcessStepChart → pcStepShowPosition / pcStepShowStyle / showStepFlag
     * - 区块可见性：showPublicAtt / showRelatedData / showOpinionEdit → showPublicAttFlag / showRelatedDataFlag / showOpinionFlag
     * - 意见框配置：showQuick / showAgree / requiredOption / opinionStyle / showAutographPhoto → 各对应字段
     * - 表单配置：formConfig(JSON) → formConfig(Object)，含 formId / formName / formVersion
     * - 按钮配置：buttonConfig(JSON) / fe_wf_button_config表 → funList[]
     *
     * 聚合策略说明：
     * - 流程定义下有多个步骤，每个步骤可有不同配置（如不同意见样式）
     * - 取第一个有配置的步骤值作为 profile 全局值（currentStepId 匹配的步骤优先）
     * - 聚合时以"第一个非 null 的值"为准，保留原始数据类型不做类型转换
     *
     * @param profile 输出参数，填充所有展示配置字段
     * @param po      流程实例 PO，用于获取 procId / modelId 查步骤配置
     */
    @SuppressWarnings("unchecked")
    private void enrichProfileLayoutConfig(Map<String, Object> profile, InstInfoPO po) {
        enrichProfileLayoutConfig(profile, po, null);
    }

    /**
     * 20260728-新增：重载支持 activeStepId。
     * <p>
     * activeStepId 不为空且在 step_settings 中能命中：优先取该 step 的字段（不聚合其他 step）；
     * 否则回退原"所有 step 取第一个非空值"聚合逻辑。
     * 这样用户在步骤条上点击切换某个 step 后，会看到该 step 自己的表单/按钮/flag 配置。
     * </p>
     */
    @SuppressWarnings("unchecked")
    private void enrichProfileLayoutConfig(Map<String, Object> profile, InstInfoPO po, String activeStepId) {
        try {
            // ========== Step1: 解析用于查 step_settings 的 modelId ==========
            //
            // 问题：InstInfoPO 的字段语义在历史版本里被混用——
            //   - procId：Flowable processDefinitionId，格式如 "model_xxx:1:47504"（带版本号）
            //   - modelid：fe_wf_proc_info.modelid，对应 fe_wf_model.id（雪花数字 ID）
            // 但 step_settings 表的 model_id / proc_id 是雪花数字 ID（如 "2074885026097352705"）。
            // 直接用 procId 查会全部不匹配 → 走默认配置 → 用户在 step-settings 配置的 flag 全失效。
            //
            // 解析策略（按优先级）：
            //   1. 如果 po.modelid 已经是雪花数字 ID 格式（不含 ":"），优先用
            //   2. 否则尝试把 po.procId 当作 procDefinitionId 解析出数字 ID（fe_wf_proc_info.procid）
            //   3. 兜底仍然返回原 procId（让 selectAllByModelId 的 OR 条件尝试兜底）
            String rawProcId = po.getProcId();
            String rawModelId = po.getModelid();
            String modelId = resolveModelIdForStepSetting(rawProcId, rawModelId, po);
            if (modelId == null || modelId.isBlank()) {
                applyDefaultLayoutConfig(profile);
                return;
            }

            // ========== Step2: 查询该流程定义下所有步骤的【启动时版本】配置 ==========
            // PR #5: v3 表已废弃，改走 legacy 表（fe_wf_step_setting），按 modelId 取全量步骤配置。
            Integer instProcVersion = po.getProcVersion();
            java.util.List<StepSetting> legacySettings = null;
            String resolvedModelId = (org.flowengine.common.core.utils.StringUtils.isNumeric(modelId) ? modelId : null);
            if (resolvedModelId != null) {
                try {
                    // PR #5: 通过 v3 mapper 的硬性 4 元组约束已废弃；这里按 modelId 单维度取全量
                    legacySettings = stepSettingLegacyRepository.listActive(resolvedModelId);
                } catch (Exception ex) {
                    log.warn("[enrichProfileLayoutConfig] 查 legacy stepSetting 失败: {}", ex.getMessage());
                }
            } else {
                // modelId 非数字 → 按 legacy 表 modelId(String)维度查
                try {
                    legacySettings = stepSettingLegacyRepository.listActive(modelId);
                } catch (Exception ex) {
                    log.warn("[enrichProfileLayoutConfig] 查 legacy stepSetting 失败 (string modelId): {}", ex.getMessage());
                }
            }
            // 兼容 v2 逻辑：用 adapter 包装成 List<StepSetting> 一样 getter 的对象（PR #5：直接用 legacy PO 包装，省掉 v3 adapter）
            List<org.flowengine.workflow.application.workflow.adapter.StepSettingPoAdapter> settings;
            if (legacySettings != null) {
                settings = new java.util.ArrayList<>(legacySettings.size());
                for (var legacy : legacySettings) {
                    settings.add(new org.flowengine.workflow.application.workflow.adapter.StepSettingPoAdapter(
                            legacy, objectMapper));
                }
            } else {
                settings = java.util.Collections.emptyList();
            }
            if (settings.isEmpty()) {
                log.warn("[enrichProfileLayoutConfig] legacy stepSetting 为空，使用默认配置: instId={}, rawProcId={}, rawModelId={}, instProcVersion={}",
                        po.getInstId(), rawProcId, rawModelId, instProcVersion);
                applyDefaultLayoutConfig(profile);
                return;
            }

            // 20260728-新增：activeStepId 命中逻辑 —— 用户在步骤条点击切换时使用
            // 优先级：
            //   1. 显式传入的 activeStepId（用户在步骤条点击切换时）→ 命中用此值
            //   2. activeStepId 为空 → 用 po.getCurrentStepId()（curStepId，当前待办步骤）作为隐式 activeStepId
            //   3. 命中 → 仅取该 step 的字段
            //   4. 未命中 → 仍然按 effectiveActiveStepId 创建一个空配置占位
            //      （不要走"所有 step 聚合"，否则用户看到的是第一步的配置而非当前步骤的配置）
            //
            // 语义说明：刷新/重进页面时，前端不传 activeStepId → 后端按 curStepId 取配置
            //   → 等价于"默认待办步骤"，满足用户刷新回到默认的预期。
            String effectiveActiveStepId = activeStepId;
            if (effectiveActiveStepId == null || effectiveActiveStepId.isBlank()) {
                effectiveActiveStepId = po.getCurrentStepId();
            }
            log.info("[enrichProfileLayoutConfig] effectiveActiveStepId={} (input activeStepId={}, po.curStepId={})",
                    effectiveActiveStepId, activeStepId, po.getCurrentStepId());
            List<org.flowengine.workflow.application.workflow.adapter.StepSettingPoAdapter> activeSettings = null;
            if (effectiveActiveStepId != null && !effectiveActiveStepId.isBlank()) {
                for (var s : settings) {
                    if (s != null && effectiveActiveStepId.equals(s.getStepId())) {
                        activeSettings = java.util.Collections.singletonList(s);
                        break;
                    }
                }
            }
            if (activeSettings != null) {
                log.info("[enrichProfileLayoutConfig] 命中 effectiveActiveStepId={} 对应的 stepSetting（仅取该 step 配置）",
                        effectiveActiveStepId);
            } else {
                log.warn("[enrichProfileLayoutConfig] 未命中 effectiveActiveStepId={} 对应的 stepSetting（可能该步骤尚未配置表单/按钮）",
                        effectiveActiveStepId);
                if (effectiveActiveStepId != null && !effectiveActiveStepId.isBlank()) {
                    org.flowengine.workflow.application.workflow.adapter.StepSettingPoAdapter placeholder =
                            new org.flowengine.workflow.application.workflow.adapter.StepSettingPoAdapter(
                                    effectiveActiveStepId, null);
                    activeSettings = java.util.Collections.singletonList(placeholder);
                    log.info("[enrichProfileLayoutConfig] 已为未命中的 effectiveActiveStepId={} 创建空配置占位，让前端看到正确的当前步骤",
                            effectiveActiveStepId);
                }
            }
            java.util.List<org.flowengine.workflow.application.workflow.adapter.StepSettingPoAdapter> targetSettings =
                    activeSettings != null ? activeSettings : settings;

            // ========== Step3: 从配置列表中聚合各字段值（取第一个非 null 的值） ==========
            for (var s : settings) {
                if (log.isDebugEnabled()) {
                    log.debug("[enrichProfileLayoutConfig] stepSetting: stepId={}, formConfigLen={}",
                            s.getStepId(), s.getFormConfig() != null ? s.getFormConfig().length() : 0);
                }
            }
            // --- 步骤条布局 ---
            String pcStepShowPosition = null;
            String pcStepShowStyle = null;
            Boolean showStepFlag = null;

            // --- 区块可见性 ---
            Boolean showPublicAttFlag = null;
            Boolean showRelatedDataFlag = null;
            Boolean showOpinionFlag = null;
            Boolean pcFormTitleShowFlag = null;
            Boolean showAutographPhoto = null;

            // --- 意见框 ---
            Integer showQuick = null;
            Integer showAgree = null;
            Integer requiredOption = null;
            Integer agreeRequired = null;
            Integer disagreeRequired = null;
            Integer opinionRequired = null;
            String opinionStyle = null;
            String opinionName = null;
            String opinionTip = null;
            Integer backupOpinionAbled = null;

            // --- 宽度 ---
            Integer formWith = null;
            Integer flowWith = null;
            Integer publicFileWith = null;
            Integer opinionWith = null;

            // --- 表单配置 JSON（后续解析） ---
            String formConfigRaw = null;
            String defaultFormId = null;
            String defaultFormVersion = null;

            // --- 按钮配置 JSON（后续解析） ---
            String buttonConfigRaw = null;

            // --- 遍历所有步骤配置，聚合第一个非 null 的值 ---
            for (var s : targetSettings) {
                if (s == null) continue;

                // 步骤条布局（取第一个非空值）
                if (pcStepShowPosition == null && s.getPcStepPosition() != null && !s.getPcStepPosition().isBlank()) {
                    pcStepShowPosition = s.getPcStepPosition();
                }
                if (pcStepShowStyle == null && s.getPcStepStyle() != null && !s.getPcStepStyle().isBlank()) {
                    pcStepShowStyle = s.getPcStepStyle();
                }
                // showProcessStepChart: null/1=显示(默认true), 0=隐藏(false)
                if (showStepFlag == null && s.getShowProcessStepChart() != null) {
                    showStepFlag = s.getShowProcessStepChart() != 0;
                }

                // 区块可见性（1=显示, 0/其他=隐藏, null=默认true）
                if (showPublicAttFlag == null && s.getShowPublicAtt() != null) {
                    showPublicAttFlag = s.getShowPublicAtt() == 1;
                }
                if (showRelatedDataFlag == null && s.getShowRelatedData() != null) {
                    showRelatedDataFlag = s.getShowRelatedData() == 1;
                }
                if (showOpinionFlag == null && s.getShowOpinionEdit() != null) {
                    showOpinionFlag = s.getShowOpinionEdit() == 1;
                }
                if (pcFormTitleShowFlag == null && s.getShowCustomLabel() != null) {
                    pcFormTitleShowFlag = s.getShowCustomLabel() == 1;
                }
                if (showAutographPhoto == null && s.getShowAutographPhoto() != null) {
                    showAutographPhoto = s.getShowAutographPhoto() == 1;
                }

                // 意见框（取第一个非空值）
                if (showQuick == null && s.getShowQuick() != null) {
                    showQuick = s.getShowQuick();
                }
                if (showAgree == null && s.getShowAgree() != null) {
                    showAgree = s.getShowAgree();
                }
                if (requiredOption == null && s.getRequiredOption() != null) {
                    requiredOption = s.getRequiredOption();
                }
                if (agreeRequired == null && s.getAgreeRequired() != null) {
                    agreeRequired = s.getAgreeRequired();
                }
                if (disagreeRequired == null && s.getDisagreeRequired() != null) {
                    disagreeRequired = s.getDisagreeRequired();
                }
                if (opinionRequired == null && s.getRequiredOpinion() != null) {
                    opinionRequired = s.getRequiredOpinion();
                }
                if (opinionStyle == null && s.getOpinionStyle() != null && !s.getOpinionStyle().isBlank()) {
                    opinionStyle = s.getOpinionStyle();
                }
                if (opinionName == null && s.getOpinionName() != null && !s.getOpinionName().isBlank()) {
                    opinionName = s.getOpinionName();
                }
                if (opinionTip == null && s.getOpinionTip() != null && !s.getOpinionTip().isBlank()) {
                    opinionTip = s.getOpinionTip();
                }
                if (backupOpinionAbled == null && s.getBackupOpinionAbled() != null) {
                    backupOpinionAbled = s.getBackupOpinionAbled();
                }

                // 表单配置（取第一个非空 JSON）
                if (formConfigRaw == null && s.getFormConfig() != null && !s.getFormConfig().isBlank()) {
                    formConfigRaw = s.getFormConfig();
                }
                if (defaultFormId == null && s.getDefaultForm() != null && !s.getDefaultForm().isBlank()) {
                    defaultFormId = s.getDefaultForm();
                }
                if (defaultFormVersion == null && s.getDefaultVersion() != null && !s.getDefaultVersion().isBlank()) {
                    defaultFormVersion = s.getDefaultVersion();
                }

                // 按钮配置（取第一个非空 JSON）
                if (buttonConfigRaw == null && s.getButtonConfig() != null && !s.getButtonConfig().isBlank()) {
                    buttonConfigRaw = s.getButtonConfig();
                }
            }

            // ========== Step4: 填充 profile 字段（null 时使用默认值） ==========
            // 步骤条布局
            profile.put("pcStepShowPosition", pcStepShowPosition != null ? pcStepShowPosition : "up");
            profile.put("pcStepShowStyle", pcStepShowStyle != null ? pcStepShowStyle : "1");
            profile.put("showStepFlag", showStepFlag != null ? showStepFlag : true);
            profile.put("showHoldUpFlag", true);
            profile.put("headPosition", "left");

            // 区块可见性
            profile.put("showPublicAttFlag", showPublicAttFlag != null ? showPublicAttFlag : true);
            profile.put("showRelatedDataFlag", showRelatedDataFlag != null ? showRelatedDataFlag : true);
            profile.put("showOpinionFlag", showOpinionFlag != null ? showOpinionFlag : true);
            profile.put("pcFormTitleShowFlag", pcFormTitleShowFlag != null ? pcFormTitleShowFlag : true);
            profile.put("showAutographPhoto", showAutographPhoto != null ? showAutographPhoto : false);

            // 意见框
            profile.put("showQuick", showQuick != null ? showQuick : 1);
            profile.put("showAgree", showAgree != null ? showAgree : 1);
            profile.put("requiredOption", requiredOption != null ? requiredOption : 0);
            profile.put("agreeRequired", agreeRequired != null ? agreeRequired : 0);
            profile.put("disagreeRequired", disagreeRequired != null ? disagreeRequired : 0);
            profile.put("opinionRequired", opinionRequired != null ? opinionRequired : 0);
            profile.put("opinionStyle", opinionStyle != null ? opinionStyle : "1");
            profile.put("opinionName", opinionName != null ? opinionName : "");
            profile.put("opinionTip", opinionTip != null ? opinionTip : "请输入审批意见");
            profile.put("backupOpinionAbled", backupOpinionAbled != null ? backupOpinionAbled : 1);

            // 宽度
            profile.put("formWith", formWith != null ? formWith : 0);
            profile.put("flowWith", flowWith != null ? flowWith : 0);
            profile.put("publicFileWith", publicFileWith != null ? publicFileWith : 0);
            profile.put("opinionWith", opinionWith != null ? opinionWith : 0);

            // ========== Step5: 解析 formConfig JSON，构建前端所需的 formConfig 结构 ==========
            if (log.isDebugEnabled()) {
                log.debug("[buildFormConfig] 输入: formConfigRaw.len={}, defaultFormId={}",
                        formConfigRaw != null ? formConfigRaw.length() : 0, defaultFormId);
            }
            Object formConfigObj = buildFormConfig(formConfigRaw, defaultFormId, defaultFormVersion);
            profile.put("formConfig", formConfigObj);

            // 20260801-bug-fix：把"当前步骤 ID"和"共享步骤 ID"写进 formConfig，
            //   否则前端 FormBody.loadBizFormData 拿不到 cfg.currentStepId，
            //   加载时只能走后端 fallback 'legacy' → 刷新后表单空白（与暂存时不一致）。
            // 来源：
            //   - 共享步骤（formConfig JSON 内含 sharingMode=shared）→ formConfigJSON.shareStepId
            //   - 独立步骤 → activeStepId（即 effectiveActiveStepId）
            if (formConfigObj instanceof Map) {
                Map<String, Object> fc = (Map<String, Object>) formConfigObj;
                try {
                    // 尝试从原始 formConfigRaw 解析 sharingMode / shareStepId
                    // 注意：sharingMode 字段在 step_setting.form_config JSON 中（"sharingMode":"shared" / "sharedSourceStepId":"xxx"）
                    if (formConfigRaw != null && !formConfigRaw.isBlank()) {
                        String raw = org.flowengine.common.core.xss.HtmlEscapeUtils.unescapeHtml(formConfigRaw);
                        java.util.Map<String, Object> rawObj = SHARED_OBJECT_MAPPER.readValue(raw, java.util.Map.class);
                        if (rawObj != null) {
                            // 共享模式判定：旧系统把 sharingMode 放在 formConfig JSON 里
                            Object sm = rawObj.get("sharingMode");
                            if (sm != null && String.valueOf(sm).equalsIgnoreCase("shared")) {
                                Object ss = rawObj.get("sharedSourceStepId");
                                if (ss != null && String.valueOf(ss).trim().length() > 0) {
                                    fc.put("shareStepId", String.valueOf(ss).trim());
                                }
                            }
                        }
                    }
                } catch (Exception e) {
                    log.debug("[enrichProfileLayoutConfig] 解析 formConfigRaw.sharingMode 失败，忽略（不影响主流程）: {}", e.getMessage());
                }
                // currentStepId 始终放（前端 FormBody 读取的兜底字段）
                fc.put("currentStepId", effectiveActiveStepId);
            }
            if (log.isDebugEnabled() && formConfigObj instanceof Map) {
                Map<?, ?> fc = (Map<?, ?>) formConfigObj;
                log.debug("[buildFormConfig] 输出: formId={}, fields.size={}, tabs.size={}, currentStepId={}, shareStepId={}",
                        fc.get("formId"),
                        (fc.get("fields") instanceof java.util.Collection) ? ((java.util.Collection<?>) fc.get("fields")).size() : 0,
                        (fc.get("tabs") instanceof java.util.Collection) ? ((java.util.Collection<?>) fc.get("tabs")).size() : 0,
                        fc.get("currentStepId"),
                        fc.get("shareStepId"));
            }

            // ========== Step6: 构建 funList（优先用步骤配置的按钮配置，其次查 fe_wf_button_config 表，最后用默认） ==========
            List<?> funListResult = buildFunList(buttonConfigRaw, modelId);
            profile.put("funList", funListResult);

            // ========== Step7: moreForms / headFieldList（待业务表单接入，此处为空列表） ==========
            profile.put("moreForms", List.of());
            profile.put("headFieldList", List.of());


            log.debug("[enrichProfileLayoutConfig] 配置填充完成: modelId={}, settingsCount={}, activeStepId={}, formConfig={}, funListSize={}",
                    modelId, targetSettings.size(), activeStepId,
                    profile.get("formConfig"),
                    ((List<?>) profile.get("funList")).size());

        } catch (Exception e) {
            log.error("[enrichProfileLayoutConfig] 填充步骤配置时发生异常: instId={}, err={}", po.getInstId(), e.getMessage(), e);
            applyDefaultLayoutConfig(profile);
        }
    }

    /**
     * 20260721-新增：把 InstInfoPO 的 procId / modelid 解析成 step_settings.model_id 可匹配的 ID。
     *
     * <p>问题背景：
     * fe_wf_step_setting 表的 model_id / proc_id 列保存的是 fe_wf_model.id（雪花数字 ID，
     * 例如 "2074885026097352705"）。
     * 但 InstInfoPO 的字段语义在历史版本里被混用——
     *   - po.procId  实际上常是 Flowable processDefinitionId（如 "model_xxx:1:47504"）
     *   - po.modelid 是 fe_wf_proc_info.modelid（数字 ID）
     * 直接用 po.procId 查 step_settings 会全部不匹配 → 走默认配置 → 用户在 step-settings 页
     * 配置的"显示公共附件/显示相关数据/显示意见编辑区/业务步骤图可见"等开关全部失效。
     *
     * <p>解析策略：
     *   1. 若 po.modelid 已经像雪花数字 ID（不含 ":"），优先返回它；
     *   2. 否则把 po.procId 当 Flowable processDefinitionId，到 fe_wf_proc_info 查 modelid 列；
     *   3. 兜底返回原始 procId（让 selectAllByModelId 的 OR 条件再尝试一次）。
     *
     * @param rawProcId  来自 InstInfoPO.procId（可能是 Flowable 风格或数字）
     * @param rawModelId 来自 InstInfoPO.modelid（通常已经是数字 ID）
     * @return step_settings.model_id 可匹配的值；查不到时返回原 rawProcId 让上层继续兜底
     */
    private String resolveModelIdForStepSetting(String rawProcId, String rawModelId, InstInfoPO po) {
        // 20260728-诊断日志：追踪加载时 model_id 的解析路径，用于和保存时做对比
        String resolved = _resolveModelIdImpl(rawProcId, rawModelId, po);
        log.info("【LOAD-TRACE】resolveModelIdForStepSetting: rawProcId={}, rawModelId={} → resolved={}",
                rawProcId, rawModelId, resolved);
        return resolved;
    }

    private String _resolveModelIdImpl(String rawProcId, String rawModelId, InstInfoPO po) {
        // 1. 优先用 InstInfoPO.modelid（fe_wf_proc_info.modelid 已经是数字 ID）
        if (rawModelId != null && !rawModelId.isBlank() && !rawModelId.contains(":")) {
            return rawModelId;
        }
        // 2. 用 procId 反查 fe_wf_proc_info 取 modelid
        if (rawProcId != null && !rawProcId.isBlank()) {
            try {
                ProcInfoPO procInfo = procInfoMapper.selectByProcId(rawProcId);
                if (procInfo != null && procInfo.getModelid() != null && !procInfo.getModelid().isBlank()) {
                    return procInfo.getModelid();
                }
            } catch (Exception e) {
                log.warn("[_resolveModelIdImpl] fe_wf_proc_info 查询异常: rawProcId={}, err={}", rawProcId, e.getMessage());
            }
            // 3. procId 为 Flowable 格式（model_xxx:version:xxx）时，从 fe_wf_model 反查雪花数字 ID
            if (rawProcId.contains(":")) {
                String modelKey = rawProcId.substring(0, rawProcId.indexOf(":"));
                try {
                    // 20260729-版本化：必须按 inst 启动时的 proc_version 查，否则会拿到"最新版"
                    //                   致 step_setting 错配（老实例读新版本配置，违反版本隔离语义）
                    org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO model = null;
                    if (po != null && po.getProcVersion() != null) {
                        model = workflowModelMapper.selectByModelKeyAndVersion(modelKey, po.getProcVersion());
                    }
                    if (model == null) {
                        model = workflowModelMapper.selectByModelKey(modelKey);
                    }
                    if (model != null && model.getId() != null) {
                        return String.valueOf(model.getId());
                    }
                } catch (Exception e) {
                    log.warn("[_resolveModelIdImpl] fe_wf_model 查询异常: modelKey={}, err={}", modelKey, e.getMessage());
                }
            }
            // 4. 兜底返回原 procId
            log.debug("[_resolveModelIdImpl] 兜底返回 rawProcId={}", rawProcId);
            return rawProcId;
        }
        return null;
    }

    /**
     * 20260716-构建前端所需的 formConfig 对象。
     *
     * <p>数据来源优先级（兜底链）：
     * 1. formConfigRaw (JSON) 解析 formList[]，取 defaultForm=true 的项
     *    → 表单基本信息（formId/formName/formVersion/type/url）来自 step_settings
     *    → 表单字段（fields）需要格式转换：step_settings 的 fieldName/fieldType/attriSet
     *      转换为 DynamicForm 期望的 id/name/type/required 格式
     * 2. defaultFormId / defaultFormVersion (独立字段) 作为兜底
     *
     * <p>健壮性设计：
     * - XSS 过滤逆处理：数据库存的 JSON 可能被 HtmlEscape，需 unescape 后再解析
     * - 空值兜底：JSON 解析失败时用独立字段；独立字段也为空时保留默认空值
     * - 字段格式转换：step_settings 里的字段渲染兜底（fe_wf_form_design 表已彻底移除）
     * - 多表单兜底：formList 的每项都生成 tabKey，避免前端 v-for :key 报错
     *
     * @param formConfigRaw       StepSetting.formConfig JSON 字符串
     * @param defaultFormId       StepSetting.defaultForm 独立字段
     * @param defaultFormVersion  StepSetting.defaultVersion 独立字段
     * @return 前端所需的 formConfig 对象，永不为 null
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> buildFormConfig(String formConfigRaw, String defaultFormId, String defaultFormVersion) {
        Map<String, Object> result = new HashMap<>();
        result.put("formId", "");
        result.put("formName", "");
        result.put("formVersion", "");
        result.put("formType", "custom");
        result.put("formUrl", "");
        result.put("fields", List.of());
        result.put("tabs", List.of());
        result.put("defaultTab", "");
        result.put("tabPosition", "top");

        // ===== 兜底填充：独立字段（defaultForm / defaultVersion）优先 ======
        // 即使 formConfigRaw 为空，只要 defaultFormId 有值，就应该设置 formId，
        // 这样前端至少知道"有关联表单，只是配置数据为空"
        if (formConfigRaw == null || formConfigRaw.isBlank()) {
            if (defaultFormId != null && !defaultFormId.isBlank()) {
                result.put("formId", defaultFormId);
                result.put("formVersion", defaultFormVersion != null ? defaultFormVersion : "");
            }
        } else {
            // formConfigRaw 非空时，独立字段作为顶层兜底值（后续 JSON 解析会覆盖）
            if (defaultFormId != null && !defaultFormId.isBlank()) {
                result.put("formId", defaultFormId);
                result.put("formVersion", defaultFormVersion != null ? defaultFormVersion : "");
            }
        }

        // ===== 解析 formConfigRaw JSON =====
        try {
            // 20260721-修复：PO 字段读取时可能被 XSS 过滤（"&#34;" 等），
            // 需要先 unescape，否则 JSON.parse 会失败并被吞掉异常，导致 formList 为空。
            String raw = formConfigRaw;
            try {
                raw = org.flowengine.common.core.xss.HtmlEscapeUtils.unescapeHtml(formConfigRaw);
            } catch (Exception ignore) {
                // unescape 失败用原值兜底
            }
            Map<String, Object> formObj = SHARED_OBJECT_MAPPER.readValue(raw, Map.class);
            if (formObj == null) {
                // JSON 解析返回 null，继续走 injectFormDesignContent 兜底
                log.debug("[buildFormConfig] formObj 为 null，继续后续兜底逻辑");
            } else {
                // 20260721-健壮性：兼容两种格式
                // 1. 新格式：{ "formList": [{ "formId": "xxx", "formName": "yyy", "fields": [...] }, ...] }
                // 2. 旧格式：{ "formId": "xxx", "formName": "yyy", "fields": [...] }
                Object formListObj = formObj.get("formList");
                if (formListObj instanceof List) {
                    List<Map<String, Object>> formList = (List<Map<String, Object>>) formListObj;
                    // 20260721-修复：遍历 formList，每项都生成 tabKey（前端 NTabs :key="form.tabKey" 必须）
                    // 并把 fields 转换为 DynamicForm 期望的格式（fieldName→id/name, fieldType→type）
                    for (int i = 0; i < formList.size(); i++) {
                        Map<String, Object> formItem = formList.get(i);
                        if (formItem == null) continue;
                        // 生成 tabKey：优先用 formId，其次用 formName，最后用索引
                        String tabKey = generateTabKey(formItem, i);
                        formItem.put("tabKey", tabKey);
                        // 转换 fields 格式（step_settings 存的是 fieldName/fieldType，前端需要 id/name/type）
                        normalizeFieldsInFormItem(formItem);
                    }
                    // 整个 formList 暴露给前端（用于多表单 tabs 渲染）
                    result.put("formList", formList);

                    // 20260721-修复：优先取 defaultForm=true 的项填到顶层 fields/formId；
                    // 若无 defaultForm，回退第一个非空项。
                    // 这样单表单时 result.fields 能直接被 DynamicForm 使用。
                    Map<String, Object> pickedForm = null;
                    for (Map<String, Object> form : formList) {
                        if (form == null) continue;
                        if (Boolean.TRUE.equals(form.get("defaultForm"))) {
                            pickedForm = form;
                            break;
                        }
                    }
                    if (pickedForm == null) {
                        for (Map<String, Object> form : formList) {
                            if (form != null) {
                                pickedForm = form;
                                break;
                            }
                        }
                    }
                    if (pickedForm != null) {
                        fillFormConfigFromMap(result, pickedForm);
                    }
                } else {
                    // 旧格式：直接用整个 formObj，同样转换 fields
                    normalizeFieldsInFormItem(formObj);
                    fillFormConfigFromMap(result, formObj);
                }
            }
        } catch (Exception e) {
            log.warn("[buildFormConfig] 解析 formConfig JSON 失败，formConfigRaw={}, err={}", formConfigRaw, e.getMessage());
            // JSON 解析失败时用独立字段兜底（formId/formVersion），fields 保持空列表
            if (defaultFormId != null && !defaultFormId.isBlank()) {
                result.put("formId", defaultFormId);
                result.put("formVersion", defaultFormVersion != null ? defaultFormVersion : "");
            }
        }

        // ===== 尝试从 form_design_content 表拉取字段定义（覆盖 step_settings 的 fields）=====
        // 20260801-简化：仅查 form_design_content 表（fe_wf_form_design 表已彻底移除）
        // 因此 step_settings 里已经格式转换好的 fields 始终有兜底。
        injectFormDesignContent(result);

        return result;
    }

    // ================================================================
    // 辅助方法：generateTabKey / normalizeFieldsInFormItem
    // ================================================================

    /**
     * 20260721-新增：为 formList 中的每个表单项生成 tabKey，供前端 NTabs :key="form.tabKey" 使用。
     *
     * <p>健壮性：
     * - 优先用 formId（最稳定）
     * - 其次用 formName（可能有重复）
     * - 最后用索引（绝对唯一，但不够语义化）
     * - 兜底使用 "tab-" + 索引确保字符串类型
     *
     * @param formItem 表单项 Map
     * @param idx      在 formList 中的索引
     * @return tabKey 字符串，永不为空
     */
    private String generateTabKey(Map<String, Object> formItem, int idx) {
        Object formId = formItem.get("formId");
        if (formId != null && !formId.toString().isBlank()) {
            return formId.toString();
        }
        Object formName = formItem.get("formName");
        if (formName != null && !formName.toString().isBlank()) {
            return formName.toString();
        }
        return "tab-" + idx;
    }

    /**
     * 20260721-新增：将表单项的 fields 数组从 step_settings 的格式转换为前端 DynamicForm 期望的格式。
     *
     * <p>step_settings 存的字段格式（来自步骤设置表单管理）：
     * { fieldName, fieldType, attriSet, dataSource, link, dataStorage, dicData, attach, abstract, ... }
     *
     * <p>DynamicForm 期望的 FormField 格式（见 types.ts FormField 接口）：
     * { id, name, label, type, required, readonly, defaultValue, rules, width, options, dataSourceId }
     *
     * <p>转换规则：
     * - fieldName → id（字段唯一标识）
     * - fieldName → name（字段变量名）
     * - fieldName → label（展示名称）
     * - fieldType → type（字段类型，直接映射：input/text/textarea/number/select/radio/checkbox/datePicker/rate/switch/file/slider/tree/colorPicker）
     * - attriSet: "required" → required: true；"hidden" → display: false；其他 → 保持默认
     *
     * <p>健壮性：
     * - fields 为 null 或非 List 时直接跳过，不抛异常
     * - 每个字段项为 null 时跳过
     * - 缺失字段用空对象兜底，不覆盖已有值
     * - 直接在 formItem 上修改 fields（引用传递），无需返回值
     */
    @SuppressWarnings("unchecked")
    private void normalizeFieldsInFormItem(Map<String, Object> formItem) {
        Object fieldsObj = formItem.get("fields");
        if (!(fieldsObj instanceof List)) {
            return;
        }
        List<Object> rawFields = (List<Object>) fieldsObj;
        List<Map<String, Object>> normalizedFields = new java.util.ArrayList<>();
        for (Object item : rawFields) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<String, Object> field = (Map<String, Object>) item;
            Map<String, Object> out = new HashMap<>();

            // fieldName → id / name / label（三合一，最重要的标识字段）
            Object fieldName = field.get("fieldName");
            String fieldNameStr = fieldName != null ? fieldName.toString().trim() : "";
            if (!fieldNameStr.isEmpty()) {
                out.put("id", fieldNameStr);
                out.put("name", fieldNameStr);
                out.put("label", fieldNameStr);
            }

            // fieldType → type（直接透传，DynamicForm 能识别的类型）
            Object fieldType = field.get("fieldType");
            if (fieldType != null && !fieldType.toString().isBlank()) {
                out.put("type", fieldType.toString());
            }

            // attriSet → required / display
            Object attriSet = field.get("attriSet");
            if (attriSet != null) {
                String as = attriSet.toString();
                if ("required".equals(as)) {
                    out.put("required", true);
                } else if ("hidden".equals(as)) {
                    out.put("display", false);
                }
            }

            // dataStorage → defaultValue（第一个非空值）
            Object dataStorage = field.get("dataStorage");
            if (dataStorage instanceof List) {
                List<?> storageList = (List<?>) dataStorage;
                for (Object entry : storageList) {
                    if (entry instanceof Map) {
                        Map<?, ?> entryMap = (Map<?, ?>) entry;
                        Object val = entryMap.get("val");
                        if (val != null && !val.toString().isBlank()) {
                            out.put("defaultValue", val);
                            break;
                        }
                        Object value2 = entryMap.get("value");
                        if (value2 != null && !value2.toString().isBlank()) {
                            out.put("defaultValue", value2);
                            break;
                        }
                    }
                }
            }

            // dicData → options（逗号分隔的字符串转为 [{label, value}] 数组）
            Object dicData = field.get("dicData");
            if (dicData != null && !dicData.toString().isBlank()) {
                List<Map<String, Object>> options = new java.util.ArrayList<>();
                String[] parts = dicData.toString().split(",");
                for (String part : parts) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) {
                        Map<String, Object> opt = new HashMap<>();
                        opt.put("label", trimmed);
                        opt.put("value", trimmed);
                        options.add(opt);
                    }
                }
                if (!options.isEmpty()) {
                    out.put("options", options);
                }
            }

            // dataSource.valType === "dict" → dataSourceId（数据字典引用）
            Object dataSource = field.get("dataSource");
            if (dataSource instanceof Map) {
                Map<?, ?> dsMap = (Map<?, ?>) dataSource;
                Object valType = dsMap.get("valType");
                if ("dict".equals(valType)) {
                    Object dictId = dsMap.get("dictId");
                    if (dictId != null && !dictId.toString().isBlank()) {
                        out.put("dataSourceId", dictId.toString());
                    }
                }
            }

            normalizedFields.add(out);
        }
        if (!normalizedFields.isEmpty()) {
            formItem.put("fields", normalizedFields);
        }
    }

    /**
     * 20260721-新增（重写）：从表单设计表拉取字段定义，注入到 result 的 rules/options/tabs。
     *
     * <p>数据源（20260801-简化，仅 form_design_content 表）：
     * 1. form_design_content 表（formId + formVersion）→ formContent JSON
     * 2. form_design_content 表（formId + 最新版本）→ formContent JSON
     *
     * <p>健壮性策略：
     * - formId 为空 → 跳过，保留 step_settings 里 normalizeFieldsInFormItem 已转换好的 fields
     * - formId 非数字 → 跳过（无法查库）
     * - 所有表都查不到 / 抛异常 → 打印日志，继续保留现有 fields（step_settings 的兜底数据）
     * - XSS 过滤："&#34;" 等 → unescape 后解析
     * - JSON 解析失败 → 保留现有 fields
     * - form_design_content 返回的 fields 为空 → 保留现有 fields（不覆盖）
     *
     * <p>覆盖策略：
     * - 只在 form_design_content 有非空 fields 时才覆盖 result.fields（保留 step_settings 的兜底）
     * - tabs/defaultTab/tabPosition：直接覆盖（这些在 step_settings 里通常为空）
     *
     * @param result buildFormConfig 构建的结果，方法内部会注入 fields/tabs 等
     */
    @SuppressWarnings("unchecked")
    private void injectFormDesignContent(Map<String, Object> result) {
        Object formIdObj = result.get("formId");
        // ===== 路径 A：顶层 formId（单表单 / 默认表单）=====
        // formId 为空 → 不影响 formList 路径（见路径 B）
        if (formIdObj != null && !formIdObj.toString().isBlank()) {
            injectFormDesignContentForSingleResult(result, formIdObj.toString().trim());
        } else {
            log.debug("[injectFormDesignContent] 顶层 formId 为空，跳过顶层注入（仍会尝试 formList）");
        }

        // ===== 路径 B：formList 多表单（每项都要注入对应表单的 rules/options）=====
        // 20260801-bug-fix：之前只查顶层 formId，formList 里每项的表单去前端 FormCreateRenderer onMounted
        //                          重新请求 formContentView，导致首屏延迟 N 倍（每 tab 一次后端）。
        //              现在遍历 formList，把每项 formId 对应的 formContent 一并注入到 formItem.rules/options。
        Object formListObj = result.get("formList");
        if (formListObj instanceof List) {
            List<Map<String, Object>> formList = (List<Map<String, Object>>) formListObj;
            for (Map<String, Object> formItem : formList) {
                if (formItem == null) continue;
                Object itemFormIdObj = formItem.get("formId");
                if (itemFormIdObj == null || itemFormIdObj.toString().isBlank()) continue;
                injectFormDesignContentForSingleResult(formItem, itemFormIdObj.toString().trim());
            }
        }
    }

    /**
     * 20260801-新增：注入单个表单（result 或 formList[i]）的 formContent（rules/options/tabs）。
     * injectFormDesignContent 的内部子方法，复用于"顶层 result"和"formList 中每项"。
     */
    @SuppressWarnings("unchecked")
    private void injectFormDesignContentForSingleResult(Map<String, Object> result, String formIdStr) {
        Integer formIdInt;
        try {
            formIdInt = Integer.parseInt(formIdStr);
        } catch (NumberFormatException e) {
            log.debug("[injectFormDesignContent] formId 不是整数（formId={}），跳过", formIdStr);
            return;
        }

        // ===== 尝试 1：查 form_design_content 表（formId + formVersion）=====
        String formContent = tryFetchFromFormDesignContent(formIdInt, result);
        if (formContent != null && !formContent.isBlank()) {
            parseAndMergeFormContent(formContent, result, "form_design_content(formId+ver)");
            return;
        }

        // ===== 尝试 2：查 form_design_content 表（formId + 最新版本）=====
        // formVersion 可能为空或无效，此时查最新版本
        Object formVersionObj = result.get("formVersion");
        if (formVersionObj == null || formVersionObj.toString().isBlank()) {
            formContent = tryFetchLatestFromFormDesignContent(formIdInt);
            if (formContent != null && !formContent.isBlank()) {
                parseAndMergeFormContent(formContent, result, "form_design_content(latest)");
                return;
            }
        }

        // 所有数据源都查不到，说明表单确实没有独立存储的字段内容
        log.debug("[injectFormDesignContent] form_design_content 查不到，fields 保持 step_settings 转换结果");
    }

    /**
     * 20260721-新增：尝试从 form_design_content 表按 formId + formVersion 查询。
     *
     * @param formIdInt 表单 ID（Integer 类型）
     * @param result    用于读取 formVersion
     * @return 表单内容 JSON，查询失败返回 null
     */
    private String tryFetchFromFormDesignContent(Integer formIdInt, Map<String, Object> result) {
        if (formIdInt == null) return null;
        Object formVersionObj = result.get("formVersion");
        Integer formVersion = null;
        if (formVersionObj != null && !formVersionObj.toString().isBlank()) {
            try {
                formVersion = Integer.parseInt(formVersionObj.toString().trim());
            } catch (NumberFormatException ignored) {
            }
        }
        if (formVersion == null) return null;

        try {
            String sql = "SELECT form_content FROM form_design_content WHERE form_id = ? AND form_version = ? AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1";
            var list = jdbcTemplate.queryForList(sql, formIdInt, formVersion);
            if (list.isEmpty()) {
                log.debug("[tryFetchFromFormDesignContent] form_design_content 无记录: formId={}, ver={}", formIdInt, formVersion);
                return null;
            }
            Object content = list.get(0).get("form_content");
            log.debug("[tryFetchFromFormDesignContent] form_design_content 查到内容: formId={}, ver={}, len={}",
                    formIdInt, formVersion, content != null ? content.toString().length() : 0);
            return content != null ? content.toString() : null;
        } catch (Exception e) {
            log.debug("[tryFetchFromFormDesignContent] 查询失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 20260721-新增：尝试从 form_design_content 表按 formId 查最新版本。
     *
     * @param formIdInt 表单 ID
     * @return 表单内容 JSON，查询失败返回 null
     */
    private String tryFetchLatestFromFormDesignContent(Integer formIdInt) {
        if (formIdInt == null) return null;
        try {
            String sql = "SELECT form_content FROM form_design_content WHERE form_id = ? AND (del_flag = 0 OR del_flag IS NULL) ORDER BY form_version DESC LIMIT 1";
            var list = jdbcTemplate.queryForList(sql, formIdInt);
            if (list.isEmpty()) {
                log.debug("[tryFetchLatestFromFormDesignContent] 无记录: formId={}", formIdInt);
                return null;
            }
            Object content = list.get(0).get("form_content");
            log.debug("[tryFetchLatestFromFormDesignContent] 查到内容: formId={}, len={}",
                    formIdInt, content != null ? content.toString().length() : 0);
            return content != null ? content.toString() : null;
        } catch (Exception e) {
            log.debug("[tryFetchLatestFromFormDesignContent] 查询失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 20260721-新增：解析 formContent JSON 并合并到 result。
     *
     * <p>合并策略：
     * - fields：只在 formContent 里非空且非空 List 时才覆盖（保留 step_settings 的兜底）
     * - tabs/defaultTab/tabPosition：直接覆盖（step_settings 里通常为空）
     * - 如果 formContent 顶层直接是数组，当成 fields 处理
     *
     * @param formContent 表单内容 JSON 字符串
     * @param result      目标 result
     * @param source      数据来源描述（用于日志）
     */
@SuppressWarnings("unchecked")
    private void parseAndMergeFormContent(String formContent, Map<String, Object> result, String source) {
        if (formContent == null || formContent.isBlank()) {
            log.debug("[parseAndMergeFormContent] formContent 为空，跳过");
            return;
        }

        // XSS 过滤逆处理
        String raw = formContent;
        try {
            raw = org.flowengine.common.core.xss.HtmlEscapeUtils.unescapeHtml(formContent);
        } catch (Exception ignored) {
            // unescape 失败用原值
        }

        try {
            Map<String, Object> formObj = SHARED_OBJECT_MAPPER.readValue(raw, Map.class);
            if (formObj == null) {
                log.debug("[parseAndMergeFormContent] JSON 解析返回 null，跳过");
                return;
            }

            // 20260801-bug-fix：form-create 顶层结构是 {rule: [...], options: {...}}
            //   原代码读 formObj.fields（错，formContent 没有 fields）→ 拿不到真实字段
            //   应改为读 formObj.rule，并同时注入 options 给 FormCreateRenderer 复用（省一次接口调用）
            Object rule = formObj.get("rule");
            boolean hasValidRule = rule instanceof List && !((List<?>) rule).isEmpty();
            if (hasValidRule) {
                // 顶层 rules（FormCreateRenderer 直接消费的字段列表）
                result.put("rules", rule);
                // 兼容老字段名：前端 detail.vue / FormBody 仍读 result.fields → 也注入
                // （后续阶段彻底删除 DynamicForm 后可去掉 fields 字段）
                result.put("fields", rule);
                log.debug("[parseAndMergeFormContent] [{}] 已注入 rules: {} 个", source, ((List<?>) rule).size());
            }

            // 20260801-bug-fix：options 也注入（form-create 的 form 级配置，含 labelPosition/submitBtn/form/row 等）
            Object options = formObj.get("options");
            if (options instanceof Map) {
                result.put("options", options);
                log.debug("[parseAndMergeFormContent] [{}] 已注入 options keys={}", source,
                    ((Map<?, ?>) options).keySet());
            }

            // tabs / defaultTab / tabPosition：form-create v3 不常用，但保留兼容
            Object tabs = formObj.get("tabs");
            if (tabs instanceof List && !((List<?>) tabs).isEmpty()) {
                result.put("tabs", tabs);
            }
            Object defaultTab = formObj.get("defaultTab");
            if (defaultTab != null && !defaultTab.toString().isBlank()) {
                result.put("defaultTab", defaultTab.toString());
            }
            Object tabPosition = formObj.get("tabPosition");
            if (tabPosition != null && !tabPosition.toString().isBlank()) {
                result.put("tabPosition", tabPosition.toString());
            }

            // 兼容：formContent 顶层直接是数组的情况（旧 jeespring-formdesign JSON 格式）
            // 注意：form-create 顶层永远是对象（{rule, options}），只有老 jeespring 才是数组
            if (!hasValidRule && formObj instanceof List) {
                List<?> arr = (List<?>) formObj;
                if (!arr.isEmpty()) {
                    result.put("rules", arr);
                    result.put("fields", arr);
                    log.debug("[parseAndMergeFormContent] [{}] 顶层为数组，当成 rules 注入: {} 个", source, arr.size());
                }
            }

            log.debug("[parseAndMergeFormContent] [{}] 已注入表单设计内容，ruleSize={}",
                source, ((List<?>) result.getOrDefault("rules", List.of())).size());
        } catch (Exception e) {
            log.warn("[parseAndMergeFormContent] [{}] 解析 formContent JSON 失败: formContent.len={}, err={}",
                source, raw.length() > 500 ? 500 : raw.length(), e.getMessage());
            // 解析失败保留现有 fields，不中断流程
        }
    }

    /**
     * 20260716-从 Map 中提取 formId/formName/formVersion/formType/formUrl 等字段到 result 中。
     * 只填充非空的字段，保留 result 中已有的默认值。
     */
    @SuppressWarnings("unchecked")
    private void fillFormConfigFromMap(Map<String, Object> result, Map<String, Object> src) {
        if (src == null) return;
        Object formId = src.get("formId");
        if (formId != null && !formId.toString().isBlank()) {
            result.put("formId", formId.toString());
        }
        Object formName = src.get("formName");
        if (formName != null && !formName.toString().isBlank()) {
            result.put("formName", formName.toString());
        }
        Object formVersion = src.get("formVersion");
        if (formVersion != null && !formVersion.toString().isBlank()) {
            result.put("formVersion", formVersion.toString());
        }
        Object formType = src.get("formType");
        if (formType != null && !formType.toString().isBlank()) {
            result.put("formType", formType.toString());
        }
        Object formUrl = src.get("formUrl");
        if (formUrl != null && !formUrl.toString().isBlank()) {
            result.put("formUrl", formUrl.toString());
        }
        Object fields = src.get("fields");
        if (fields instanceof List) {
            result.put("fields", fields);
        }
        Object tabs = src.get("tabs");
        if (tabs instanceof List) {
            result.put("tabs", tabs);
        }
        Object defaultTab = src.get("defaultTab");
        if (defaultTab != null && !defaultTab.toString().isBlank()) {
            result.put("defaultTab", defaultTab.toString());
        }
        Object tabPosition = src.get("tabPosition");
        if (tabPosition != null && !tabPosition.toString().isBlank()) {
            result.put("tabPosition", tabPosition.toString());
        }
    }

    /**
     * 20260721-新增：把 enrichProfileLayoutConfig 写入的 flag/width 字段从 Map 复制到 builder。
     *
     * 【数据来源】fe_wf_step_setting 表（PO: StepSetting），由 enrichProfileLayoutConfig
     * 读取后写入临时 Map<String,Object>。本方法只做"map key → VO setter"的搬运工作，
     * 不做数据读取，也不做业务计算。
     *
     * 【为何需要这一层搬运】
     * Jackson 序列化 VO 时只识别带 setter 的字段。如果只在 map 里塞数据而不搬到本 VO 上，
     * 前端 fetchInstProfile 拿到的 JSON 里就不会有 showPublicAttFlag/opinionRequired 等字段，
     * UI 会走前端 `?? 默认值` 兜底，step_settings 表里配的可见性/必填/宽度全部失效。
     *
     * 【复用本类已有的辅助方法】
     * 直接复用下面的 str() / bool() / int_() 转换方法，不再重复定义（重复定义会与已有
     * 实例方法签名冲突导致编译失败）。
     *
     * 【与 enrichProfileLayoutConfig 的关系】
     * - enrichProfileLayoutConfig 负责"从 DB 读 → 写到 map"（line 950-1078）
     * - copyLayoutFlags 负责"从 map 搬到 builder"（本方法）
     * - builder.build() 后 Jackson 自动把字段序列化到 JSON 返回给前端
     */
    private void copyLayoutFlags(ProcessInstanceProfileVO.ProcessInstanceProfileVOBuilder builder,
                                 Map<String, Object> src) {
        if (src == null || builder == null) return;
        try {
            // ---- 步骤条布局（数据源：step_settings.pc_step_position / pc_step_style / show_process_step_chart） ----
            builder.pcStepShowPosition(str(src.get("pcStepShowPosition"), "up"));
            builder.pcStepShowStyle(str(src.get("pcStepShowStyle"), "1"));
            builder.showStepFlag(bool(src.get("showStepFlag"), true));
            // showHoldUpFlag 在 enrichProfileLayoutConfig 里写死兜底 true，无对应 step_settings 列
            builder.showHoldUpFlag(bool(src.get("showHoldUpFlag"), true));
            // headPosition 在 enrichProfileLayoutConfig 里写死兜底 "left"，无对应 step_settings 列
            builder.headPosition(str(src.get("headPosition"), "left"));

            // ---- 区块可见性（数据源：step_settings.show_public_att / show_related_data / show_opinion_edit / show_custom_label / show_autograph_photo） ----
            builder.showPublicAttFlag(bool(src.get("showPublicAttFlag"), true));
            builder.showRelatedDataFlag(bool(src.get("showRelatedDataFlag"), true));
            builder.showOpinionFlag(bool(src.get("showOpinionFlag"), true));
            builder.pcFormTitleShowFlag(bool(src.get("pcFormTitleShowFlag"), true));
            builder.showAutographPhoto(bool(src.get("showAutographPhoto"), false));

            // ---- 意见框（数据源：step_settings.show_quick / show_agree / required_option / agree_required / disagree_required / required_opinion / opinion_style / opinion_name / opinion_tip / backup_opinion_abled） ----
            builder.showQuick(int_(src.get("showQuick"), 1));
            builder.showAgree(int_(src.get("showAgree"), 1));
            builder.requiredOption(int_(src.get("requiredOption"), 0));
            builder.agreeRequired(int_(src.get("agreeRequired"), 0));
            builder.disagreeRequired(int_(src.get("disagreeRequired"), 0));
            builder.opinionRequired(int_(src.get("opinionRequired"), 0));
            builder.opinionStyle(str(src.get("opinionStyle"), "1"));
            builder.opinionName(str(src.get("opinionName"), ""));
            builder.opinionTip(str(src.get("opinionTip"), "请输入审批意见"));
            builder.backupOpinionAbled(int_(src.get("backupOpinionAbled"), 1));

            // ---- 宽度（数据源：step_settings.form_with / flow_with / public_file_with / opinion_with） ----
            builder.formWith(int_(src.get("formWith"), 0));
            builder.flowWith(int_(src.get("flowWith"), 0));
            builder.publicFileWith(int_(src.get("publicFileWith"), 0));
            builder.opinionWith(int_(src.get("opinionWith"), 0));

            // ---- 撤回/评分（数据源：step_settings.show_evaluate；show_withdraw_flag 无对应列，由前端按 status 推导） ----
            // showWithdrawFlag / showEvaluate 当前没在 enrichProfileLayoutConfig 里设置；
            // 这里显式置 null，让前端走 ?? 兜底，避免误传固定值覆盖未来的 step_settings 配置。
            builder.showWithdrawFlag(null);
            builder.showEvaluate(null);

            // ---- holdUpStatus / holdUpUserName 由流程实例 PO（fe_wf_inst_info）提供，不在这里设置 ----
        } catch (Exception e) {
            log.warn("[copyLayoutFlags] 复制布局 flag 失败: err={}", e.getMessage());
        }
    }

    /**
     * 20260716-构建前端所需的 funList 按钮列表。
     *
     * 数据来源优先级：
     * 1. buttonConfigRaw (JSON) → 解析 buttonConfig.list[]，每项含 key/label/foldFlag/position
     * 2. fe_wf_button_config 表 → 按 definitionId 查可见按钮，过滤 isVisible=1
     * 3. buildDefaultFunList() → 13 个默认系统按钮（兜底）
     *
     * funList 每项结构：{ key, label, foldFlag, position, disabled }
     * - key: 按钮唯一标识
     * - label: 显示文本
     * - foldFlag: 是否折叠进"更多"下拉
     * - position: 0=平铺展示, 2=折叠展示
     * - disabled: 是否禁用
     *
     * @param buttonConfigRaw StepSetting.buttonConfig JSON 字符串
     * @param definitionId    流程定义ID，用于查 fe_wf_button_config 表
     * @return 按钮列表，永不为 null
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> buildFunList(String buttonConfigRaw, String definitionId) {
        log.info("[buildFunList] 开始构建按钮列表: buttonConfigRaw.len={}, definitionId={}",
                buttonConfigRaw != null ? buttonConfigRaw.length() : 0, definitionId);
        // 20260721-修复：前端 ButtonConfigPanel.vue 实际保存到 step_settings.button_config 的 JSON 结构是
        //   {
        //     "sponsor":      { "do": [...], "done": [...] },
        //     "signUser":     { "do": [...], "done": [...] },
        //     "tempSignUser": { "do": [...], "done": [...] },
        //     "ccSignUser":   { "do": [...], "done": [...] },
        //     "assignUser":   { "do": [...], "done": [...] },
        //     "sponsorBtnList": [...], "signBtnList": [...], ...
        //     "sponsorActionList": [...], ...
        //   }
        // do=待办时(done=false)/经办时(done=true)；列表里每一项 { key, label, value, foldFlag, position }。
        // value=true 表示按钮启用，要出现在详情页 funList 里；value=false 表示禁用，不渲染。
        //
        // 之前 buildFunList 期望的 { "list": [...] } 结构根本不存在，导致永远走不到 buttonConfig 解析，
        // 详情页只能依赖 fe_wf_button_config 表或默认 13 个按钮。这就是为什么用户在 step_settings 改了
        // 按钮配置但页面没反应。
        //
        // 【数据优先级】
        // 1. step_settings.button_config JSON（用户实际配置的真相）→ 解析 do/done/btnList → 转成 funList
        // 2. fe_wf_button_config 表（旧链路兜底，兼容老流程定义）
        // 3. 默认 13 个系统按钮（兜底兜底）

        if (buttonConfigRaw != null && !buttonConfigRaw.isBlank()) {
            if (log.isDebugEnabled()) {
                log.debug("[buildFunList] buttonConfigRaw 长度={}", buttonConfigRaw.length());
            }
            try {
                Map<String, Object> btnObj = SHARED_OBJECT_MAPPER.readValue(buttonConfigRaw, Map.class);
                if (btnObj != null) {
                    // 兼容旧格式：{ "list": [...] }
                    Object listObj = btnObj.get("list");
                    if (listObj instanceof List) {
                        List<Map<String, Object>> rawList = (List<Map<String, Object>>) listObj;
                        if (!rawList.isEmpty()) {
                            List<Map<String, Object>> funList = parseFlatButtonList(rawList);
                            if (log.isDebugEnabled()) {
                                log.debug("[buildFunList] 从 buttonConfig JSON (list) 解析出 {} 个按钮", funList.size());
                            }
                            return funList;
                        }
                    }

                    // 新格式：sponsor/signUser/... { do, done }  +  btnList 系列
                    List<Map<String, Object>> funList = parseRoleBasedButtonConfig(btnObj);
                    if (!funList.isEmpty()) {
                        if (log.isDebugEnabled()) {
                            log.debug("[buildFunList] 从 buttonConfig JSON (role-based) 解析出 {} 个按锄: {}",
                                    funList.size(), funList.stream().map(b -> String.valueOf(b.get("key"))).toList());
                        }
                        return funList;
                    } else {
                        if (log.isDebugEnabled()) {
                            log.debug("[buildFunList] buttonConfig JSON 解析后 funList 为空，尝试下一优先级");
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[buildFunList] 解析 buttonConfig JSON 失败: {}, err={}", buttonConfigRaw, e.getMessage());
            }
        } else {
            if (log.isDebugEnabled()) {
                log.debug("[buildFunList] buttonConfigRaw 为空，尝试下一优先级");
            }
        }

        // 优先级2：从 fe_wf_button_config 表查询
        try {
            List<org.flowengine.workflow.infrastructure.workflow.persistence.FlowButtonConfigPO> dbButtons =
                    flowButtonConfigMapper.selectVisibleByDefinitionId(definitionId);
            if (dbButtons != null && !dbButtons.isEmpty()) {
                List<Map<String, Object>> funList = new ArrayList<>(dbButtons.size());
                for (var b : dbButtons) {
                    if (b == null) continue;
                    Map<String, Object> btn = new HashMap<>();
                    btn.put("key", b.getButtonCode() != null ? b.getButtonCode() : "");
                    btn.put("label", b.getButtonName() != null ? b.getButtonName() : "");
                    // position 字段不存在，用默认值 0（平铺），foldFlag=false 表示平铺
                    btn.put("foldFlag", false);
                    btn.put("position", 0);
                    btn.put("disabled", b.getIsEnabled() != null && b.getIsEnabled() == 0);
                    funList.add(btn);
                }
                log.debug("[buildFunList] 从 fe_wf_button_config 表查询出 {} 个可见按钮", funList.size());
                return funList;
            }
        } catch (Exception e) {
            log.warn("[buildFunList] 查询 fe_wf_button_config 表失败: definitionId={}, err={}", definitionId, e.getMessage());
        }

        // 优先级3：返回默认 13 个系统按钮
        return buildDefaultFunList();
    }

    /**
     * 20260721-新增：把前端 ButtonConfigPanel 的 role-based 结构（sponsor/signUser/... + do/done + btnList/actionList）
     * 转换成统一的 funList [{ key, label, foldFlag, position, disabled }]。
     *
     * <p>转换规则：
     * <ul>
     *   <li>sponsor/signUser/tempSignUser/ccSignUser/assignUser 的 do[] 视为"待办时可见"按钮</li>
     *   <li>每个按钮项只取 value=true 的（value=false 表示禁用，不渲染）</li>
     *   <li>value=false 的不输出（前端 setButton() 看不到，不会渲染对应按钮）</li>
     *   <li>foldFlag=true 的折叠到"更多"下拉；position: 1=上、2=下（详情页暂都用 foldFlag 决定）</li>
     *   <li>btnList（自定义按钮） / actionList（操作按钮）也并入，统一走 key/label/foldFlag 规则</li>
     * </ul>
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseRoleBasedButtonConfig(Map<String, Object> btnObj) {
        List<Map<String, Object>> funList = new ArrayList<>();
        if (btnObj == null || btnObj.isEmpty()) {
            return funList;
        }

        // 1. 处理 role.do / role.done 列表
        String[] roleKeys = {"sponsor", "signUser", "tempSignUser", "ccSignUser", "assignUser"};
        for (String roleKey : roleKeys) {
            Object roleObj = btnObj.get(roleKey);
            if (!(roleObj instanceof Map)) continue;
            Map<String, Object> role = (Map<String, Object>) roleObj;
            // do = 待办时; done = 已办时。详情页默认只显示 do（用户当前步骤是待办时）。
            // 兼容：done 也展示，让前端能 setButton() 识别（虽然详情页逻辑上以 do 为主）。
            for (String instType : new String[]{"do", "done"}) {
                Object arr = role.get(instType);
                if (!(arr instanceof List)) continue;
                for (Object item : (List<?>) arr) {
                    if (!(item instanceof Map)) continue;
                    Map<String, Object> entry = parseButtonEntry((Map<String, Object>) item);
                    if (entry != null) {
                        funList.add(entry);
                    }
                }
            }
        }

        // 2. 处理 sponsorBtnList / signBtnList / tempSignBtnList / ccSignBtnList / assignBtnList（自定义按钮）
        String[] btnListKeys = {"sponsorBtnList", "signBtnList", "tempSignBtnList", "ccSignBtnList", "assignBtnList"};
        for (String listKey : btnListKeys) {
            Object arr = btnObj.get(listKey);
            if (!(arr instanceof List)) continue;
            for (Object item : (List<?>) arr) {
                if (!(item instanceof Map)) continue;
                Map<String, Object> entry = parseButtonEntry((Map<String, Object>) item);
                if (entry != null) {
                    funList.add(entry);
                }
            }
        }

        // 3. 处理 sponsorActionList / signActionList / tempSignActionList / ccSignActionList / assignActionList（操作按钮）
        String[] actionListKeys = {"sponsorActionList", "signActionList", "tempSignActionList", "ccSignActionList", "assignActionList"};
        for (String listKey : actionListKeys) {
            Object arr = btnObj.get(listKey);
            if (!(arr instanceof List)) continue;
            for (Object item : (List<?>) arr) {
                if (!(item instanceof Map)) continue;
                Map<String, Object> entry = parseButtonEntry((Map<String, Object>) item);
                if (entry != null) {
                    funList.add(entry);
                }
            }
        }

        return funList;
    }

    /**
     * 20260721-新增：把单个按钮项转为统一 funList 元素。
     * - key 必填（前端 setButton() 用），key 为空则丢弃
     * - value=false 的视为禁用，丢弃
     * - label 默认为 key
     * - foldFlag/position 透传
     */
    private Map<String, Object> parseButtonEntry(Map<String, Object> item) {
        if (item == null) return null;
        Object valueObj = item.get("value");
        boolean value = true; // 默认启用
        if (valueObj instanceof Boolean) value = (Boolean) valueObj;
        else if (valueObj instanceof Integer) value = ((Integer) valueObj) == 1;
        else if (valueObj instanceof Number) value = ((Number) valueObj).intValue() == 1;
        if (!value) {
            return null; // value=false 表示用户禁用了这个按钮，不渲染
        }

        String key = str(item.get("key"), "");
        if (key.isBlank()) return null;

        Map<String, Object> btn = new HashMap<>();
        btn.put("key", key);
        btn.put("label", str(item.get("label"), key));
        btn.put("foldFlag", bool(item.get("foldFlag"), false));
        btn.put("position", int_(item.get("position"), 0));
        btn.put("disabled", false);
        return btn;
    }

    /**
     * 20260721-新增：把扁平 list 格式 [{key,label,foldFlag,position,disabled},...] 转成 funList。
     */
    private List<Map<String, Object>> parseFlatButtonList(List<Map<String, Object>> rawList) {
        List<Map<String, Object>> funList = new ArrayList<>(rawList.size());
        for (Map<String, Object> item : rawList) {
            if (item == null) continue;
            String key = str(item.get("key"), "");
            if (key.isBlank()) continue;
            Map<String, Object> btn = new HashMap<>();
            btn.put("key", key);
            btn.put("label", str(item.get("label"), key));
            btn.put("foldFlag", bool(item.get("foldFlag"), false));
            btn.put("position", int_(item.get("position"), 0));
            btn.put("disabled", bool(item.get("disabled"), false));
            funList.add(btn);
        }
        return funList;
    }

    /**
     * 20260716-辅助方法：将 Object 安全转为 String，null/空时返回默认值。
     */
    private String str(Object val, String defaultVal) {
        return (val != null && !val.toString().isBlank()) ? val.toString() : defaultVal;
    }

    /**
     * 20260716-辅助方法：将 Object 安全转为 Boolean。
     * 规则：Integer 1=true, 0=false；Boolean 直接返回；其他返回默认值。
     */
    private Boolean bool(Object val, Boolean defaultVal) {
        if (val == null) return defaultVal;
        if (val instanceof Boolean) return (Boolean) val;
        if (val instanceof Integer) return ((Integer) val) == 1;
        if (val instanceof Number) return ((Number) val).intValue() == 1;
        return defaultVal;
    }

    /**
     * 20260716-辅助方法：将 Object 安全转为 Integer，转换失败返回默认值。
     */
    private Integer int_(Object val, Integer defaultVal) {
        if (val == null) return defaultVal;
        if (val instanceof Integer) return (Integer) val;
        if (val instanceof Number) return ((Number) val).intValue();
        try {
            return Integer.parseInt(val.toString());
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    /** 默认布局配置（兜底） */
    private void applyDefaultLayoutConfig(Map<String, Object> profile) {
        profile.put("pcStepShowPosition", "up");
        profile.put("pcStepShowStyle", "1");
        profile.put("showStepFlag", true);
        profile.put("showHoldUpFlag", true);
        profile.put("headPosition", "left");
        profile.put("showPublicAttFlag", true);
        profile.put("showRelatedDataFlag", true);
        profile.put("showOpinionFlag", true);
        profile.put("opinionStyle", "1");
        profile.put("pcFormTitleShowFlag", true);
        profile.put("formWith", 0);
        profile.put("flowWith", 0);
        profile.put("publicFileWith", 0);
        profile.put("opinionWith", 0);
        profile.put("requiredOption", 0);
        profile.put("agreeRequired", 0);
        profile.put("disagreeRequired", 0);
        profile.put("opinionRequired", 0);
        profile.put("showQuick", 1);
        profile.put("showAgree", 1);
        profile.put("funList", buildDefaultFunList());
        profile.put("moreForms", List.of());
        profile.put("headFieldList", List.of());
        // 20260721-修复：兜底也必须设 formConfig（即使是空 Map），
        // 否则 builder.formConfig() 不会调用，前端 profile.formConfig 是 undefined，
        // FormBody 表单区走 NEmpty"暂无表单"，且 props.profile.formConfig 条件分支跳过。
        // 设空 Map 让前端至少走到 DynamicForm，由 DynamicForm 根据 fields.length===0 提示用户。
        profile.put("formConfig", buildFormConfig(null, null, null));
    }

    /**
     * 20260711-默认 funList（13 个按钮，与旧前端 StepFormDetails 对齐）。
     * 每项：key / label / foldFlag（折叠进"更多"下拉）/ position（0=主按钮，2=折叠）
     * foldFlag=true 表示该按钮宽度不够时折叠进 a-dropdown
     */
    private List<Map<String, Object>> buildDefaultFunList() {
        Object[][] arr = new Object[][] {
                {"print", "打印", true, 0},
                {"saveDraft", "暂存", false, 0},
                {"submit", "提交", false, 0},
                {"addTempSignUser", "临时加签", true, 0},
                {"procImage", "流程图", true, 0},
                {"instLog", "日志", true, 0},
                {"sendBack", "退回", false, 0},
                {"copyTo", "抄送", true, 0},
                {"holdUp", "挂起", true, 0},
                {"freeSubmit", "自由调转", true, 0},
                {"instEnd", "结束流程", true, 0},
                {"instInfo", "流程详情", true, 0},
                {"entrust", "委托", true, 0}
        };
        List<Map<String, Object>> list = new java.util.ArrayList<>(arr.length);
        for (Object[] row : arr) {
            Map<String, Object> btn = new HashMap<>();
            btn.put("key", row[0]);
            btn.put("label", row[1]);
            btn.put("foldFlag", row[2]);
            btn.put("position", row[3]);
            list.add(btn);
        }
        return list;
    }

    /** 简单 JSON 解析（不引 jackson 直接） */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJson(String json) {
        try {
            if (json == null || json.isBlank()) return null;
            return SHARED_OBJECT_MAPPER.readValue(json, Map.class);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取流程时间线
     */
    public List<Map<String, Object>> getTimeline(String instId) {
        log.info("获取流程时间线 instId={}", instId);
        if (instId == null || instId.isBlank()) {
            return List.of();
        }

        ProcessInstance instance = processInstanceRepository.findById(instId).orElse(null);
        if (instance == null) {
            return List.of();
        }

        List<Map<String, Object>> timeline = new ArrayList<>();

        Map<String, Object> start = new HashMap<>();
        start.put("type", "start");
        start.put("time", instance.getStartime());
        start.put("user", instance.getStarter());
        start.put("title", "流程发起");
        timeline.add(start);

        List<org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO> steps = instStepMapper.selectByInstId(instId);
        for (org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO step : steps) {
            Map<String, Object> item = new HashMap<>();
            item.put("type", step.getDealTime() == null ? "todo" : "done");
            item.put("stepId", step.getStepId());
            item.put("stepName", step.getStepName());
            item.put("user", step.getDealUser());
            item.put("receiveTime", step.getReceiveTime());
            item.put("dealTime", step.getDealTime());
            timeline.add(item);
        }

        Integer status = instance.getStatus() != null ? Integer.parseInt(instance.getStatus()) : null;
        if (status != null && status != 1) {
            // 迁移兼容：流程实例表当前无 endtime 字段，使用“非运行态(status!=1)”作为流程结束判定。
            Map<String, Object> end = new HashMap<>();
            end.put("type", "end");
            end.put("time", instance.getUpdateTime());
            end.put("status", status);
            end.put("title", "流程结束");
            timeline.add(end);
        }

        return timeline;
    }

    /**
     * 获取流程进度SVG
     * 用于任务办理页面展示流程进度
     *
     * @param instId 流程实例ID
     * @return SVG字符串
     */
    public String getTrace(String instId) {
        log.info("获取流程进度: instId={}", instId);
        if (instId == null || instId.isBlank()) {
            log.warn("流程实例ID为空");
            return "";
        }
        try {
            return flowableEngineService.getProcessTraceSvg(instId);
        } catch (Exception e) {
            log.error("获取流程进度失败: instId={}", instId, e);
            return "";
        }
    }

    /**
     * 收藏流程
     * 对应前端点 /process/favoriteProcess
     */
    public void favorite(String instId) {
        log.info("收藏流程: instId={}", instId);
        String userId = getCurrentUserId();
        boolean exists = instFavoriteRepository.existsByUserAndInst(userId, instId);
        if (exists) {
            log.info("已收藏，跳过: instId={}, userId={}", instId, userId);
            return;
        }
        
        // 检查流程实例是否存在
        processInstanceRepository.findById(instId).orElseThrow(() -> 
            new WorkflowBusinessException("流程实例不存在 " + instId)
        );
        
        InstFavorite instFavorite = InstFavorite.builder()
                .userId(userId)
                .instId(instId)
                .createTime(LocalDateTime.now())
                .build();
        instFavoriteRepository.save(instFavorite);
        log.info("收藏成功: instId={}, userId={}", instId, userId);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "FAVORITE",
                    userId, userId,
                    "收藏流程",
                    null, null, null, "{}");
        } catch (Exception logErr) {
            log.warn("[收藏] 操作日志写入失败（不影响收藏）: instId={}, err={}", instId, logErr.getMessage());
        }
    }

    /**
     * 取消收藏
     * 对应前端点 /process/cancelFavoriteProcess
     */
    public void cancelFavorite(String instId) {
        log.info("取消收藏: instId={}", instId);
        String userId = getCurrentUserId();
        instFavoriteRepository.delete(userId, instId);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "CANCEL_FAVORITE",
                    userId, userId,
                    "取消收藏",
                    null, null, null, "{}");
        } catch (Exception logErr) {
            log.warn("[取消收藏] 操作日志写入失败（不影响取消）: instId={}, err={}", instId, logErr.getMessage());
        }
    }

    /**
     * 获取当前用户ID
     */
    private String getCurrentUserId() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取紧急程度
     */
    public String getUrgency(String instId) {
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        return instance.getUrgency() != null ? instance.getUrgency() : "通用";
    }

    /**
     * 更新紧急程度
     * 事务范围：流程实例表（InstInfoPO update）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateUrgency(String instId, String urgency) {
        log.info("更新紧急程度 instId={}, urgency={}", instId, urgency);
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        String oldUrgency = instance.getUrgency();
        instance.setUrgency(urgency);
        processInstanceRepository.update(instance);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "UPDATE_URGENCY",
                    getCurrentUserId(), getCurrentUserId(),
                    "更新紧急程度：" + oldUrgency + " → " + urgency,
                    null,
                    null,
                    null,
                    String.format("{\"old\":\"%s\",\"new\":\"%s\"}", oldUrgency != null ? oldUrgency : "", urgency));
        } catch (Exception logErr) {
            log.warn("[更新紧急程度] 操作日志写入失败（不影响更新）: instId={}, err={}", instId, logErr.getMessage());
        }
    }

    /**
     * 更新工作名称
     * 事务范围：流程实例表（InstInfoPO update）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateWorkName(String instId, String workName) {
        log.info("更新工作名称: instId={}, workName={}", instId, workName);
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        String oldName = instance.getName();
        instance.setName(workName);
        processInstanceRepository.update(instance);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "UPDATE_WORK_NAME",
                    getCurrentUserId(), getCurrentUserId(),
                    "更新工作名称：" + oldName + " → " + workName,
                    null,
                    null,
                    null,
                    String.format("{\"old\":\"%s\",\"new\":\"%s\"}", oldName != null ? oldName : "", workName));
        } catch (Exception logErr) {
            log.warn("[更新工作名称] 操作日志写入失败（不影响更新）: instId={}, err={}", instId, logErr.getMessage());
        }
    }

    /**
     * 获取关联标题
     */
    public String getTitle(String stepId, String procId, String instId) {
        log.info("获取关联标题: stepId={}, procId={}, instId={}", stepId, procId, instId);
        if (instId != null && !instId.isBlank()) {
            return processInstanceRepository.findById(instId)
                    .map(ProcessInstance::getName)
                    .orElse(null);
        }
        return "流程标题";
    }

    /**
     * 获取关联流程列表
     */
    public List<InstInfoVO> getRelatedInstList(String instId) {
        log.info("获取关联流程列表: instId={}", instId);
        if (instId == null || instId.isBlank()) {
            return List.of();
        }

        ProcessInstance current = processInstanceRepository.findById(instId).orElse(null);
        if (current == null) {
            return List.of();
        }



        // 迁移兼容：旧端“关联流程”在缺少显式关联关系表时，按“同发起人+同流程定义”返回最近实例。
        List<ProcessInstance> related = processInstanceRepository.findByStarterAndProcKey(
                current.getStarter(), current.getProcKey(), 20);
        return WorkflowPOConverter.INSTANCE.toInstInfoVOListFromDomain(related);
    }

    /**
     * 终止流程
     * 事务范围：流程实例表（InstInfoPO update: status=9）
     * 禁止事项：禁止在此方法中调用外部接口或发送通知
     */
    @Transactional(rollbackFor = Exception.class)
    public void terminate(String instId, String stepId) {
        log.info("终止流程: instId={}, stepId={}", instId, stepId);
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        instance.setStatus("9"); // 9=已终止
        processInstanceRepository.update(instance);
    }

    /**
     * 恢复流程
     * 事务范围：流程实例表（InstInfoPO update: deleteStatus=0）
     * 禁止事项：禁止在此方法中调用外部接口或发送通知
     */
    @Transactional(rollbackFor = Exception.class)
    public void restore(String instId) {
        log.info("恢复流程: instId={}", instId);
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        instance.setDeleteStatus(0);
        processInstanceRepository.update(instance);
    }

    /**
     * 20260522-对齐jiusys：彻底删除流程实例（物理删除）
     * jiusys接口：/process/deleteLogic
     * jiusysController：ProcessController#deleteLogic
     * 
     * 对齐说明：
     * 1. 输入参数一致：instId(流程实例ID,必填)
     * 2. 返回结构一致：成功返回void，失败抛出异常
     * 3. 异常处理一致：instId为空抛出FLOW_INST_CHANGE_URGENCY_ID_NULL，实例不存在抛出FLOW_INST_NOT_EXIST，
     *    删除失败抛出FLOW_INST_DELETE_FAIL
     * 4. 业务逻辑步骤一致：参数校验→查询实例→标记彻底删除→记录操作日志
     * 5. deleteStatus口径：2=彻底删除（不可恢复），对齐jiusysoa_inst_info.delete_status字段
     * 6. 事务范围：流程实例表（InstInfoPO update: deleteStatus=2）
     * 7. 注意：彻底删除后数据不可恢复，需要用户二次确认
     * 
     * @param instId 流程实例ID（必填）
     * @throws IllegalArgumentException instId为空时抛出
     * @throws WorkflowBusinessException 实例不存在或删除失败时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteLogic(String instId) {
        log.info("20260522-彻底删除流程实例: instId={}", instId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(
                WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(
                    WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        try {
            instance.setDeleteStatus(2);
            processInstanceRepository.update(instance);
            log.info("20260522-彻底删除流程实例成功: instId={}, deleteStatus=2", instId);
        } catch (Exception e) {
            log.error("20260522-彻底删除流程实例失败: instId={}", instId, e);
            throw new WorkflowBusinessException(
                WorkflowErrorCode.FLOW_INST_DELETE_FAIL.getMessage());
        }
    }

    // ==================== 新增功能方法 ====================

    /**
     * 获取实例选择器数据
     * 对应前端点 /process/getSelectorDataInstList
     * 用于下拉选择流程实例
     *
     * @param dto 选择器查询条件
     * @return 符合条件的流程实例列表
     */
    public List<ProcessInstanceSelectorVO> getSelectorDataInstList(ProcessInstanceSelectorDTO dto) {
        log.info("获取实例选择器数据 procId={}, starter={}, keyword={}, status={}",
                dto.getProcId(), dto.getStarter(), dto.getKeyword(), dto.getStatus());

        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();

        if (dto.getProcId() != null && !dto.getProcId().isBlank()) {
            wrapper.eq(InstInfoPO::getProcId, dto.getProcId());
        }
        if (dto.getInstId() != null && !dto.getInstId().isBlank()) {
            wrapper.eq(InstInfoPO::getInstId, dto.getInstId());
        }
        if (dto.getStarter() != null && !dto.getStarter().isBlank()) {
            wrapper.eq(InstInfoPO::getStarter, dto.getStarter());
        }
        if (dto.getStatus() != null) {
            wrapper.eq(InstInfoPO::getStatus, dto.getStatus());
        }
        if (dto.getKeyword() != null && !dto.getKeyword().isBlank()) {
            wrapper.and(w -> w.like(InstInfoPO::getName, dto.getKeyword())
                    .or().like(InstInfoPO::getSn, dto.getKeyword()));
        }

        wrapper.eq(InstInfoPO::getDeleteStatus, 0)
                .orderByDesc(InstInfoPO::getStartime);

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<InstInfoPO> page =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(dto.getPageNum(), dto.getPageSize());
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO> finalWrapper = wrapper;
        List<InstInfoPO> list = instInfoMapper.selectPage(page, finalWrapper).getRecords();

        return list.stream()
                .map(this::toSelectorVO)
                .collect(Collectors.toList());
    }

    /**
     * 转换为选择器VO
     */
    private ProcessInstanceSelectorVO toSelectorVO(InstInfoPO po) {
        return new ProcessInstanceSelectorVO(
                po.getInstId(),
                po.getName(),
                po.getSn(),
                po.getStarter(),
                null, // starterName 需要通过用户服务获取
                po.getProcId(),
                null, // procName 需要通过流程定义服务获取
                po.getCurrentStepName(),
                po.getStatus(),
                getStatusText(po.getStatus()),
                po.getStartime() != null ? po.getStartime().format(DATE_FORMATTER) : null,
                po.getUrgency(),
                getUrgencyText(po.getUrgency())
        );
    }

    /**
     * 获取状态文本
     */
    private String getStatusText(Integer status) {
        if (status == null) return null;
        return switch (status) {
            case -1 -> "草稿";
            case 0 -> "已取消";
            case 1 -> "进行中";
            case 2 -> "已完成";
            case 9 -> "已终止";
            default -> "未知";
        };
    }

    /**
     * 获取紧急程度文本
     */
    private String getUrgencyText(String urgency) {
        if (urgency == null || urgency.isBlank()) return "普通";
        return switch (urgency) {
            case "urgent", "紧急" -> "紧急";
            case "very_urgent", "非常紧急", "加急" -> "非常紧急";
            default -> "普通";
        };
    }

    /**
     * 获取流程实例profile概要（新增版）
     * 对应前端点 /process/inst/profile
     *
     * @param procId 流程定义ID
     * @param instId 实例ID
     * @param stepId 步骤ID
     * @param taskId 任务ID
     * @return 实例概要信息
     */
    public ProcessInstanceProfileVO getProfileDetail(String procId, String instId, String stepId, String taskId) {
        return getProfileDetail(procId, instId, stepId, taskId, null);
    }

    /**
     * 20260728-新增：重载方法，支持 activeStepId（用户手动切换的步骤）。
     * <p>
     * 当用户在步骤条上点击切换时，前端会把被点击的 stepId 作为 activeStepId 传入，
     * 后端优先按 activeStepId 命中 step_setting（formConfig / funList / 各 flag），
     * 命中失败时回退原聚合逻辑（所有 step 第一个非空值）。
     * </p>
     */
    public ProcessInstanceProfileVO getProfileDetail(String procId, String instId, String stepId, String taskId, String activeStepId) {
        // ===== 20260728 诊断：加载流程详情全链路追踪 =====
        log.info("获取流程实例概要: procId={}, instId={}, stepId={}, taskId={}, activeStepId={}",
                procId, instId, stepId, taskId, activeStepId);

        ProcessInstanceProfileVO.ProcessInstanceProfileVOBuilder builder = ProcessInstanceProfileVO.builder()
                .procId(procId)
                .instId(instId)
                .stepId(stepId)
                .taskId(taskId)
                .variables(new HashMap<>());

        // 20260723-修复：无论 instId 是否能查到、解析是否异常，funList 都必须有兜底值，
        // 避免前端详情页 funList 为空（导致 detail.vue 显示"后端未返回按钮配置"警告）。
        builder.funList(buildDefaultFunList());

        // 20260716-获取当前登录用户ID，用于判断是否为发起人
        String currentUserId = null;
        try {
            currentUserId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
        } catch (Exception e) {
            log.warn("获取当前登录用户失败: {}", e.getMessage());
        }

        if (instId != null && !instId.isBlank()) {

            InstInfoPO po = instInfoMapper.selectByInstId(instId);
            if (po != null && log.isDebugEnabled()) {
                log.debug("[getProfileDetail] PO 原始字段值: po.getProcId()={}, po.getModelid()={} (PO 内存字段，从 DB 查询不会填充)",
                        po.getProcId(), po.getModelid());
            }

            // 20260724-修复：fe_wf_inst_info 为空时降级从 Flowable 查询（历史数据未同步到 fe_wf_inst_info）
            if (po == null) {
                try {
                    // 尝试 1: 直接用 instId 查 act_hi_procinst.proc_inst_id_
                    var hist = flowableEngineService.getHistoricProcessInstance(instId);

                    // 尝试 2: 用 instId 当 business_key_ 查 act_hi_procinst.business_key_
                    if (hist == null) {
                        String realProcInstId = flowableEngineService.findProcInstIdByBusinessKey(instId);
                        if (realProcInstId != null) {
                            hist = flowableEngineService.getHistoricProcessInstance(realProcInstId);
                        }
                    }

                    if (hist != null) {
                        po = new InstInfoPO();
                        po.setInstId(hist.getId());
                        po.setProcId(hist.getProcessDefinitionId());
                        // 从 procDefId 格式 key:version:deployId 提取 procKey
                        String procDefId = hist.getProcessDefinitionId();
                        String extractedProcKey = null;
                        if (procDefId != null && procDefId.contains(":")) {
                            extractedProcKey = procDefId.split(":")[0];
                            po.setProcKey(extractedProcKey);
                        }
                        // Flowable HistoricProcessInstance 用 java.util.Date，需要转 LocalDateTime
                        if (hist.getStartTime() != null) {
                            po.setStartime(java.time.LocalDateTime.ofInstant(
                                    hist.getStartTime().toInstant(), java.time.ZoneId.systemDefault()));
                        }
                        po.setStatus(hist.getEndTime() == null ? 2 : 3); // 2=执行中, 3=已结束
                        po.setStarter(hist.getStartUserId());
                        po.setName(hist.getName());
                        // 与 startCore 保持一致走流水号服务
                        String definitionId = po.getProcId() != null ? po.getProcId() : extractedProcKey;
                        if (definitionId != null) {
                            po.setSn(serialNumberApplicationService.generateSerialNumber(
                                    definitionId, po.getInstId()));
                        }

                        // 获取 BPMN XML
                        String bpmnXml = flowableEngineService.getBpmnXmlByProcInstId(hist.getId());
                        if (bpmnXml != null && !bpmnXml.isBlank()) {
                            po.setBpmnXmlSnapshot(bpmnXml);
                        }
                    } else {
                        // 20260725-最后兜底：再尝试 act_hi_taskinst 试图找到一个 procInstId
                        // 个别历史实例可能 act_hi_procinst 被清理但任务历史还在
                        try {
                            String realProcInstId = flowableEngineService.findProcInstIdByTaskInstId(instId);
                            if (realProcInstId != null) {
                                hist = flowableEngineService.getHistoricProcessInstance(realProcInstId);
                            }
                        } catch (Exception innerE) {
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }

            if (po != null) {
                // 20260716-修复：填充紧急程度名称（后端存 general/urgent/very_urgent，前端显示中文）
                String urgency = po.getUrgency();
                String urgencyName = urgency == null ? "一般" : switch (urgency) {
                    case "urgent" -> "紧急";
                    case "very_urgent" -> "非常紧急";
                    default -> "一般";
                };

                // 20260716-修复：查询发起人信息（姓名、部门、头像）
                String starterNameVal = null;
                String deptNameVal = null;
                Long userIdVal = null;
                String userPhotoVal = null;
                Boolean startFlagVal = false;

                if (po.getStarter() != null && !po.getStarter().isBlank()) {
                    log.info("[getProfileDetail] po.getStarter() = {}", po.getStarter());
                    try {
                        Long starterUserId = Long.parseLong(po.getStarter());
                        log.info("[getProfileDetail] 查询发起人: starterUserId={}", starterUserId);
                        var starterUser = workflowSysUserMapper.selectByLoginName(starterUserId);
                        log.info("[getProfileDetail] selectByLoginName 结果: {}", starterUser);
                        if (starterUser != null) {
                            userIdVal = starterUser.getUserId();
                            // avatar 是 bigint (文件ID)，转为字符串
                            if (starterUser.getAvatar() != null) {
                                userPhotoVal = String.valueOf(starterUser.getAvatar());
                            }
                            // 优先取 nickName，其次 userName
                            starterNameVal = starterUser.getNickName();
                            if (starterNameVal == null || starterNameVal.isBlank()) {
                                starterNameVal = starterUser.getUserName();
                            }
                log.info("[getProfileDetail] 发起人姓名: starterNameVal={}", starterNameVal);
                            deptNameVal = starterUser.getDepartmentName();
                        }
                    } catch (Exception e) {
                        log.warn("查询发起人信息失败, starter={}, err={}", po.getStarter(), e.getMessage(), e);
                    }
                }

                // 20260716-修复：判断当前用户是否为发起人本人
                if (currentUserId != null && po.getStarter() != null) {
                    startFlagVal = currentUserId.equals(po.getStarter()) ||
                                   String.valueOf(userIdVal).equals(currentUserId);
                }

                builder.name(po.getName())
                        .sn(po.getSn())
                        .status(po.getStatus())
                        .urgency(po.getUrgency())
                        .urgencyName(urgencyName)
                        .starter(po.getStarter())
                        .starterName(starterNameVal)
                        .userId(userIdVal)
                        .userName(starterNameVal)  // 兼容 trunk userName
                        .userPhoto(userPhotoVal)
                        .deptName(deptNameVal)
                        .startFlag(startFlagVal)
                        .startTime(po.getStartime() != null ? po.getStartime().format(DATE_FORMATTER) : null)
                        // 20260721-修复：字段名对齐前端 FlowProfile 接口（curStepName/curStepId/curTaskId）。
                        .curStepId(po.getCurrentStepId())
                        .curStepName(po.getCurrentStepName())
                        // 20260731-修复：po.getTaskid() 在历史脏数据中可能存的是"stepId_UUID"假 taskId
                        //                （来源：启动时 listActiveTasksByInstanceId 因 procInstId ≠ inst_id 返回空，
                        //                进而走 BPMN 解析分支生成了 stepId_UUID 假值，落库到 fe_wf_inst_info.taskid）。
                        //                这种假 taskId 喂给 /workflow/task/{taskId}/next-steps 会抛"任务不存在"。
                        //                这里做兜底：若 po.taskid 在 ACT_RU_TASK 查不到，则用 ACT_RU_TASK.PROC_INST_ID_=inst_id
                        //                反查后取当前 userTask 的真实 ID 替换返回给前端，并回填库。
                        .curTaskId(resolveRealCurrentTaskId(po, instId))
                        // 20260721-新增：挂起状态。前端 holdUpStatus===1 时禁用编辑按钮。
                        // InstInfoPO 没有 holdUpUserName 字段，留空给前端兜底。
                        .holdUpStatus(po.getHoldUpStatus() != null ? po.getHoldUpStatus() : 0);

                // 20260716-新增：调用 enrichProfileLayoutConfig 填充 funList 等布局配置
                // 20260803-说明：先用传入的 activeStepId 暂存，等下面构建完 steps 后再用精准 activeStepId 重新填充并覆盖。
                String pendingActiveStepId = activeStepId;
                try {
                    Map<String, Object> tempProfile = new HashMap<>();
                    enrichProfileLayoutConfig(tempProfile, po, pendingActiveStepId);
                    // 从临时 profile 中取出 funList
                    Object funListObj = tempProfile.get("funList");
                    if (funListObj instanceof List) {
                        builder.funList((List<Map<String, Object>>) funListObj);
                        log.debug("填充 funList 成功: size={}", ((List<?>) funListObj).size());
                    }
                    // 20260720-新增：取出 formConfig 用于前端渲染步骤关联的表单
                    Object formConfigObj = tempProfile.get("formConfig");
                    if (formConfigObj instanceof Map) {
                        builder.formConfig((Map<String, Object>) formConfigObj);
                        log.debug("填充 formConfig 成功");
                    }
                    // 20260721-新增：把所有 flag 字段从临时 profile 搬到 builder，
                    // 否则前端 detail.vue 读取的 showPublicAttFlag/opinionRequired 等都是 undefined。
                    copyLayoutFlags(builder, tempProfile);
                } catch (Exception e) {
                    log.warn("填充 funList/formConfig 失败: instId={}, err={}", instId, e.getMessage());
                    // 失败时使用默认 funList
                    builder.funList(buildDefaultFunList());
                }

                // 获取流程变量
                try {
                    Map<String, Object> variables = flowableEngineService.getProcessVariables(instId);
                    builder.variables(variables);
                } catch (Exception e) {
                    log.warn("获取流程变量失败: instId={}", instId, e);
                }
            }

            // 20260716-修复：查询流程步骤列表，填充前端 profile.steps[]
            // detail.vue 依赖 steps[0].id 作为 curClickStepId 加载意见/附件/相关数据
            // 注意：InstStepPO 字段名与前端 FlowStep 不同，这里做字段映射对齐前端接口契约。
            // 20260720-修复：步骤条必须包含流程定义中的所有节点，不能只取已走过的实例步骤。
            // 与旧系统 jiusys 一致：先从 BPMN 模型解析所有节点，再用 inst_step 数据填充已发生步骤的状态/办理人/时间。
            // 20260725-修复：po 仍可能为 null（fe_wf_inst_info 与 Flowable 双向都查不到），必须自身防御避免 NPE。
            try {
                if (po == null) {
                    builder.steps(List.of());
                } else {
                    List<Map<String, Object>> stepsForFrontend = buildStepsForFrontend(po);
                    builder.steps(stepsForFrontend);
                    log.info("[getProfileDetail] 步骤列表构建完成: instId={}, steps={}", instId, stepsForFrontend.size());
                    if (!stepsForFrontend.isEmpty()) {
                        log.info("[getProfileDetail] 第一个步骤结构: {}", stepsForFrontend.get(0));
                    }

                    // 20260803-核心：用"当前正在办理的步骤"的 stepDefinitionId 作为精准 activeStepId
                    //   重新调用 enrichProfileLayoutConfig，覆盖之前的兜底配置。
                    //
                    // 规则（与前端一致）：
                    //   1. 前端传入 activeStepId -> 直接用它（用户在步骤条点击切换）
                    //   2. 流程已结束 -> 最后一步的 stepDefinitionId
                    //   3. status='process' 的步骤 -> 它的 stepDefinitionId
                    //   4. 兜底 -> po.getCurrentStepId()
                    //
                    // 这样做的好处：前端只需调用一次 /profile 接口，无需二次加载，
                    //   直接拿到当前步骤的 formConfig / funList / flag。
                    String smartActiveStepId = null;
                    if (activeStepId != null && !activeStepId.isBlank()) {
                        smartActiveStepId = activeStepId;
                        log.info("[getProfileDetail] 使用前端传入的 activeStepId={} 重新填充 formConfig", smartActiveStepId);
                    } else {
                        Integer instStatusNum = null;
                        try {
                            if (po.getStatus() != null) {
                                instStatusNum = Integer.valueOf(po.getStatus().toString());
                            }
                        } catch (Exception ignore) {}
                        boolean isEnded = instStatusNum != null
                                && (instStatusNum == 3 || instStatusNum == 9 || instStatusNum == 99);

                        if (isEnded && !stepsForFrontend.isEmpty()) {
                            // 20260803-核心功能：已结束流程进入详情时，默认选中"实际提交到结束的那个步骤"。
                            //
                            // 业务背景（用户原始诉求）：
                            //   流程模型：开始 → A → B → C → D → 结束
                            //   可能的结束场景：
                            //     - A 提交后流程被强制结束 → A 才是"实际提交到结束的那个步骤"
                            //     - C 提交后流程被强制结束 → C 才是"实际提交到结束的那个步骤"
                            //     - D 提交后流程正常走完 → D 才是"实际提交到结束的那个步骤"
                            //   用户期望：进入已结束流程的详情，默认选中"实际提交到结束的那个步骤"，
                            //     而不是流程图上指向结束节点的固定步骤 D。
                            //
                            // 实现策略：
                            //   从后往前遍历 steps（BPMN 模型顺序），找到第一个 status='finish' 的步骤。
                            //   status='finish' 表示该步骤 dealTime 不为空（已办理完成）。
                            //   从后往前找，能确保拿到的是"最后一个完成的步骤"，
                            //   即"提交到结束的那个步骤"。
                            //
                            // 兜底：用 steps 最后一项（BPMN 模型顺序的最后一步，可能 status='wait'，
                            //   这种情况理论上不应该出现，因为流程已结束意味着至少有一条 finish 的步骤）。
                            Map<String, Object> lastFinishedStep = null;
                            int lastFinishedIdx = -1;
                            for (int i = stepsForFrontend.size() - 1; i >= 0; i--) {
                                Map<String, Object> s = stepsForFrontend.get(i);
                                if ("finish".equals(s.get("status"))) {
                                    lastFinishedStep = s;
                                    lastFinishedIdx = i;
                                    break;
                                }
                            }
                            Map<String, Object> lastStep = stepsForFrontend.get(stepsForFrontend.size() - 1);
                            if (lastFinishedStep != null) {
                                smartActiveStepId = (String) lastFinishedStep.get("stepDefinitionId");
                                log.info("[getProfileDetail] 流程已结束，使用最后完成步骤的 stepDefinitionId={} 重新填充 formConfig "
                                                + "(BPMN 最后一步的 defId={}，status={})",
                                        smartActiveStepId,
                                        lastStep.get("stepDefinitionId"),
                                        lastStep.get("status"));
                            } else {
                                // 兜底：BPMN 模型最后一步
                                smartActiveStepId = (String) lastStep.get("stepDefinitionId");
                                log.warn("[getProfileDetail] 流程已结束但未找到 finish 状态的步骤，使用 BPMN 最后一步的 stepDefinitionId={} 重新填充 formConfig",
                                        smartActiveStepId);
                            }
                        } else {
                            // 20260803-核心：找"当前正在办理的步骤"
                            // 优先按 po.getCurrentStepId() 精确匹配（BPMN key 唯一确定当前待办）
                            // 兜底：steps 中第一个 status='process' 的步骤
                            //   （处理历史脏数据或并行分支场景：po.getCurrentStepId() 找不到匹配 defId 时）
                            String curStepIdFromPo = po.getCurrentStepId();
                            Map<String, Object> processStep = null;
                            Map<String, Object> firstProcessStep = null;
                            for (Map<String, Object> s : stepsForFrontend) {
                                String status = (String) s.get("status");
                                String defId = (String) s.get("stepDefinitionId");
                                if (!"process".equals(status)) continue;
                                if (firstProcessStep == null) firstProcessStep = s;
                                // BPMN key 与 stepDefinitionId 同源（都来自 taskDefinitionKey），
                                //   所以 po.getCurrentStepId() 应该等于某个 step 的 stepDefinitionId
                                if (curStepIdFromPo != null && !curStepIdFromPo.isBlank()
                                        && curStepIdFromPo.equals(defId)) {
                                    processStep = s;
                                    break;
                                }
                            }
                            if (processStep == null) processStep = firstProcessStep;

                            if (processStep != null) {
                                smartActiveStepId = (String) processStep.get("stepDefinitionId");
                                log.info("[getProfileDetail] 使用 process 步骤的 stepDefinitionId={} 重新填充 formConfig",
                                        smartActiveStepId);
                            } else if (curStepIdFromPo != null && !curStepIdFromPo.isBlank()) {
                                smartActiveStepId = curStepIdFromPo;
                                log.info("[getProfileDetail] 未找到 process 步骤，回退到 po.getCurrentStepId()={} 重新填充 formConfig",
                                        smartActiveStepId);
                            } else {
                                log.warn("[getProfileDetail] 无法确定当前步骤的 stepDefinitionId，跳过重新填充");
                            }
                        }
                    }

                    if (smartActiveStepId != null && !smartActiveStepId.isBlank()) {
                        try {
                            Map<String, Object> finalProfile = new HashMap<>();
                            enrichProfileLayoutConfig(finalProfile, po, smartActiveStepId);
                            Object finalFunList = finalProfile.get("funList");
                            if (finalFunList instanceof List) {
                                builder.funList((List<Map<String, Object>>) finalFunList);
                                log.info("[getProfileDetail] 用 activeStepId={} 重新填充 funList: size={}",
                                        smartActiveStepId, ((List<?>) finalFunList).size());
                            }
                            Object finalFormConfig = finalProfile.get("formConfig");
                            if (finalFormConfig instanceof Map) {
                                builder.formConfig((Map<String, Object>) finalFormConfig);
                                log.info("[getProfileDetail] 用 activeStepId={} 重新填充 formConfig.formId={}",
                                        smartActiveStepId,
                                        ((Map<?, ?>) finalFormConfig).get("formId"));
                            }
                            copyLayoutFlags(builder, finalProfile);
                        } catch (Exception e2) {
                            log.warn("[getProfileDetail] 用 activeStepId={} 重新填充失败: err={}",
                                    smartActiveStepId, e2.getMessage());
                        }
                    }
                }
            } catch (Exception e) {
                log.error("[getProfileDetail] ❌ 查询流程步骤列表异常: instId={}, error={}", instId, e.getMessage(), e);
                builder.steps(List.of());
            }
        }

        return builder.build();
    }

    /**
     * 20260731-新增：解析 fe_wf_inst_info.taskid 中的"假 taskId"。
     * <p>
     * 历史脏数据成因：{@code WorkflowStartStepApplicationService.initStartStep} 调用
     * {@code listActiveTasksByInstanceId(fe_wf_inst_info.inst_id)} 时把 inst_id 当成 Flowable 的 procInstId，
     * 但实际上 {@code inst_id} 在历史实现里是被当作 businessKey 传给 Flowable 的，Flowable 自身会再分配一个
     * 完全不同的 PROC_INST_ID_（如 inst_id=064b8bf2...27815，PROC_INST_ID_=17501）。于是查询返回空，
     * 启动代码就走 {@code findFirstTaskFromBpmnModel} 分支拼出 {@code stepId_UUID16} 这种假 taskId 落库。
     * 之后前端拿到这个假 taskId 调 {@code /workflow/task/{taskId}/next-steps}，Flowable 自然抛
     * {@code FlowableObjectNotFoundException: 任务不存在}。
     * </p>
     *
     * <p>本方法的兜底策略：
     * <ol>
     *   <li>若 {@code po.taskid} 在 {@code ACT_RU_TASK} 查得到（命中 ID_ 或 EXECUTION_ID_/PROC_INST_ID_+stepDefKey），直接返回；</li>
     *   <li>否则用 {@code fe_wf_inst_info.inst_id} 作 businessKey 反查 {@code ACT_HI_PROCINST.PROC_INST_ID_}，
     *       再用真实 procInstId 查当前 active userTask；</li>
     *   <li>查到后回填 {@code fe_wf_inst_info.taskid}（避免下次再走兜底），并返回真实 taskId；</li>
     *   <li>仍查不到（已结束/无任务）→ 返回原 po.taskid 不变（不影响历史已结束的实例）。</li>
     * </ol>
     */
    private String resolveRealCurrentTaskId(InstInfoPO po, String instId) {
        if (po == null) return null;
        String stored = po.getTaskid();
        if (stored == null || stored.isBlank()) return stored;

        // 1) 先用原值查 ACT_RU_TASK（命中 = 存的就是真 taskId，不需修复）
        try {
            if (flowableEngineService.getTaskById(stored) != null) {
                return stored;
            }
        } catch (Exception e) {
            log.debug("[resolveRealCurrentTaskId] getTaskById({}) 异常: {}", stored, e.getMessage());
        }

        // 2) 反查真实 procInstId
        String realProcInstId = null;
        try {
            realProcInstId = flowableEngineService.findProcInstIdByBusinessKey(instId);
        } catch (Exception e) {
            log.warn("[resolveRealCurrentTaskId] findProcInstIdByBusinessKey({}) 异常: {}", instId, e.getMessage());
        }
        if (realProcInstId == null || realProcInstId.isBlank()) {
            // 兜底：兼容"inst_id == procInstId"的实例（极少数走新设计的）
            realProcInstId = instId;
        }

        // 3) 用真实 procInstId 找当前 active userTask
        String resolved = null;
        try {
            List<org.flowable.task.api.Task> tasks =
                    flowableEngineService.listActiveTasksByInstanceId(realProcInstId);
            if (tasks != null && !tasks.isEmpty()) {
                // 优先匹配 currentStepId 对应的那一条；否则取最早创建的
                String wantedKey = po.getCurrentStepId();
                org.flowable.task.api.Task picked = null;
                if (wantedKey != null && !wantedKey.isBlank()) {
                    for (org.flowable.task.api.Task t : tasks) {
                        if (wantedKey.equals(t.getTaskDefinitionKey())) {
                            picked = t;
                            break;
                        }
                    }
                }
                if (picked == null) picked = tasks.get(0);
                resolved = picked.getId();
                log.info("[resolveRealCurrentTaskId] 修复脏数据: instId={}, 原 taskId={} → 新 taskId={}, procInstId={}, stepKey={}",
                        instId, stored, resolved, realProcInstId, picked.getTaskDefinitionKey());
            }
        } catch (Exception e) {
            log.warn("[resolveRealCurrentTaskId] listActiveTasksByInstanceId({}) 异常: {}", realProcInstId, e.getMessage());
        }

        if (resolved == null) {
            // 仍查不到（可能流程已结束 / 已被清理）→ 不强行改库，原样返回避免误伤
            log.warn("[resolveRealCurrentTaskId] 无法解析真实 taskId, 原样返回: instId={}, taskId={}", instId, stored);
            return stored;
        }

        // 4) 异步回填库（不影响当前响应；即便失败下次还能再兜底）
        try {
            ProcessInstance instance = processInstanceRepository.findById(instId).orElse(null);
            if (instance != null) {
                instance.setTaskid(resolved);
                instance.setUpdateTime(LocalDateTime.now());
                processInstanceRepository.update(instance);
                log.info("[resolveRealCurrentTaskId] 已回填 fe_wf_inst_info.taskid: instId={}, newTaskId={}", instId, resolved);
            }
        } catch (Exception e) {
            log.warn("[resolveRealCurrentTaskId] 回填 fe_wf_inst_info.taskid 失败: instId={}, err={}", instId, e.getMessage());
        }
        return resolved;
    }

    /**
     * 20260720-新增：构建前端 FlowStep 列表。
     * <p>
     * 旧系统 jiusys 的 getStepSet 接口返回全流程定义的所有步骤；前端步骤条要按序号列出所有节点，
     * 而不是只显示当前实例已发生的那一步。这里对齐 jiusys：
     * 1) 从 BPMN 模型解析全部 userTask/task 节点
     * 2) 用 inst_step 表填充已发生步骤的状态/办理人/时间
     * 3) 未走到的步骤保留为空，状态为 wait
     * </p>
     */
    private List<Map<String, Object>> buildStepsForFrontend(InstInfoPO po) {
        List<Map<String, Object>> result = new java.util.ArrayList<>();

        // 20260725-修复：po 防御（即使调用方忘了判 null 也保证不 NPE，返回空步骤列表）
        if (po == null || po.getInstId() == null) {
            return result;
        }


        // 1) 解析模型得到所有步骤定义
        List<Map<String, String>> modelSteps = parseAllStepsFromModel(po);
        if (modelSteps.isEmpty()) {
            // 降级：用实例已发生步骤（保持向前兼容）
            return buildStepsFromInstStepOnly(po);
        }

        // 2) 优先从 fe_wf_inst_step 加载步骤状态
        List<InstStepPO> instSteps = instStepMapper.selectByInstId(po.getInstId());
        // key: stepDefinitionId（即 instStep.stepId），value: instStep
        Map<String, InstStepPO> instStepMap = new java.util.LinkedHashMap<>();
        for (InstStepPO s : instSteps) {
            if (s.getStepId() != null) {
                instStepMap.put(s.getStepId(), s);
            }
        }

        // 2.1) 20260724-新增：fe_wf_inst_step 为空/不全时，从 Flowable 的 act_hi_taskinst 补全步骤状态
        //      历史数据未同步到 fe_wf_inst_step 时仍能正确显示当前步骤/已过步骤/未开始
        // 20260731-修复：触发条件由 "instStepMap 完全为空" 改为 "instStepMap.size() < modelSteps.size()"，
        //   否则像当前流程（5 个步骤但 inst_step 只有 1 条）就一直 fall through 到 status='wait'。
        Map<String, HistoricTaskInstance> flowableStepMap = new java.util.LinkedHashMap<>();
        if (po.getInstId() != null && instStepMap.size() < modelSteps.size()) {
            try {
                // 20260731-修复：必须先 findProcInstIdByBusinessKey 把 instId 转为 procInstId，
                //   否则 listHistoricTasks 传业务 instId 永远查不到 Flowable 历史任务。
                String procInstId = flowableEngineService.findProcInstIdByBusinessKey(po.getInstId());
                if (procInstId == null || procInstId.isBlank()) {
                    procInstId = po.getInstId();
                }
                var historicTasks = flowableEngineService.listHistoricTasks(procInstId);
                if (historicTasks != null) {
                    for (var ht : historicTasks) {
                        if (ht.getTaskDefinitionKey() == null) continue;
                        flowableStepMap.put(ht.getTaskDefinitionKey(), ht);
                    }

                    // 20260731-新增：把 Flowable 历史任务同步到 fe_wf_inst_step 表，避免下次再回填。
                    //   只对 instStepMap 中没有的 stepId 写入，已存在的跳过。
                    syncFlowableHistoryToInstStep(po, historicTasks);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        // 3) 合并：按模型顺序输出所有步骤
        int idx = 0;
        for (Map<String, String> def : modelSteps) {
            String stepDefId = def.get("key");
            String stepName = def.get("label");
            InstStepPO inst = instStepMap.get(stepDefId);

            Map<String, Object> mapped = new java.util.LinkedHashMap<>();
            if (inst != null) {
                // fe_wf_inst_step 命中：取实例步骤的真实数据
                mapped.put("id", inst.getStepInstanceId());
                mapped.put("instanceId", inst.getInstId());
                mapped.put("stepDefinitionId", inst.getStepId());
                mapped.put("name", inst.getStepName() != null ? inst.getStepName() : stepName);
                mapped.put("index", inst.getSortNo() != null ? inst.getSortNo() : idx);
                mapped.put("status", inst.getDealTime() == null ? "process" : "finish");
                mapped.put("assigneeId", inst.getDealUser());
                mapped.put("startTime", inst.getReceiveTime() != null ? inst.getReceiveTime().format(DATE_FORMATTER) : null);
                mapped.put("endTime", inst.getDealTime() != null ? inst.getDealTime().format(DATE_FORMATTER) : null);
                mapped.put("dealTime", inst.getDealTime() != null ? inst.getDealTime().format(DATE_FORMATTER) : null);
                mapped.put("clickFlag", inst.getDealUser() == null || inst.getDealUser().isBlank());
            } else {
                // fe_wf_inst_step 没记录 → 查 Flowable 历史任务
                var flowTask = flowableStepMap.get(stepDefId);
                if (flowTask != null) {
                    // Flowable 历史：endTime==null 即当前步骤（process），否则 finish
                    mapped.put("id", flowTask.getId());
                    mapped.put("instanceId", po.getInstId());
                    mapped.put("stepDefinitionId", flowTask.getTaskDefinitionKey());
                    mapped.put("name", flowTask.getName() != null ? flowTask.getName() : stepName);
                    mapped.put("index", idx);
                    mapped.put("status", flowTask.getEndTime() == null ? "process" : "finish");
                    mapped.put("assigneeId", flowTask.getAssignee());
                    mapped.put("startTime", flowTask.getStartTime() != null ? flowTask.getStartTime().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().format(DATE_FORMATTER) : null);
                    mapped.put("endTime", flowTask.getEndTime() != null ? flowTask.getEndTime().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().format(DATE_FORMATTER) : null);
                    mapped.put("dealTime", flowTask.getEndTime() != null ? flowTask.getEndTime().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime().format(DATE_FORMATTER) : null);
                    mapped.put("clickFlag", flowTask.getAssignee() == null || flowTask.getAssignee().isBlank());
                } else {
                    // 未到达：状态为 wait
                    mapped.put("id", stepDefId);
                    mapped.put("instanceId", po.getInstId());
                    mapped.put("stepDefinitionId", stepDefId);
                    mapped.put("name", stepName);
                    mapped.put("index", idx);
                    mapped.put("status", "wait");
                    mapped.put("assigneeId", null);
                    mapped.put("startTime", null);
                    mapped.put("endTime", null);
                    mapped.put("dealTime", null);
                    mapped.put("clickFlag", false);
                }
            }
            mapped.put("opinion", null);
            mapped.put("approvalResult", null);
            mapped.put("needSignature", false);
            mapped.put("needStamp", false);
            mapped.put("stampUrl", null);
            mapped.put("stepUserFlag", false);
            // 20260720-新增：步骤级 UI 控制字段（对齐旧前端 hideFlag/hideFormFlag）
            // 简化处理：当前先置 false，未来从 step_settings.stepSet 解析填充
            mapped.put("hideFormFlag", false);
            mapped.put("hideFlag", false);
            // 20260802-修复：补 assigneeName 字段。前端模板（detail.vue NStep :description）渲染 step.assigneeName，
            // 但此前 buildStepsForFrontend 只返回 assigneeId，导致步骤描述区只显示 dealTime 不显示处理人姓名。
            // 此处先占位 null，下方循环结束后批量查 user 表回填。
            mapped.put("assigneeName", null);
            result.add(mapped);
            idx++;
        }

        // 20260802-新增：批量补 assigneeName（按 assigneeId 查 sys_user.nick_name）
        enrichAssigneeNames(result);

        return result;
    }

    /**
     * 20260802-新增：批量补 assigneeName。
     * <p>
     * 入参 result 中每条 step 已有 assigneeId（instStep.dealUser 或 Flowable.assignee 或 null）。
     * 收集所有非空、非纯空白的 assigneeId → selectByUserIds 批量查 → 写回 assigneeName。
     * </p>
     * <p>
     * 性能：一次 SQL 查所有用户，O(1) 网络往返；N=步骤数（一般 < 20）。
     * 失败兜底：查不到或异常时，assigneeName 保持 null，不影响原有 status/assigneeId 字段。
     * </p>
     */
    private void enrichAssigneeNames(List<Map<String, Object>> result) {
        if (result == null || result.isEmpty() || workflowSysUserMapper == null) return;
        java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<>();
        for (Map<String, Object> step : result) {
            Object aid = step.get("assigneeId");
            if (aid != null) {
                String s = String.valueOf(aid).trim();
                if (!s.isEmpty()) ids.add(s);
            }
        }
        if (ids.isEmpty()) return;
        try {
            List<org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO> users =
                    workflowSysUserMapper.selectByUserIds(new java.util.ArrayList<>(ids));
            if (users == null || users.isEmpty()) return;
            // key=assigneeId (String), value=展示名（优先 nick_name，其次 user_name）
            java.util.Map<String, String> nameMap = new java.util.HashMap<>(users.size() * 2);
            for (var u : users) {
                if (u.getUserId() == null) continue;
                String key = String.valueOf(u.getUserId());
                String display = u.getNickName();
                if (display == null || display.isBlank()) display = u.getUserName();
                if (display != null && !display.isBlank()) {
                    nameMap.put(key, display);
                }
            }
            // 回填
            for (Map<String, Object> step : result) {
                Object aid = step.get("assigneeId");
                if (aid == null) continue;
                String s = String.valueOf(aid).trim();
                String name = nameMap.get(s);
                if (name != null) {
                    step.put("assigneeName", name);
                }
            }
        } catch (Exception e) {
            log.warn("[enrichAssigneeNames] 批量补 assigneeName 失败，不影响其他字段: err={}", e.getMessage());
        }
    }

    /**
     * 仅基于 inst_step 表构建步骤列表（模型解析失败时的降级方案）。
     */
    private List<Map<String, Object>> buildStepsFromInstStepOnly(InstInfoPO po) {
        List<InstStepPO> instSteps = instStepMapper.selectByInstId(po.getInstId());
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (InstStepPO s : instSteps) {
            Map<String, Object> mapped = new java.util.LinkedHashMap<>();
            mapped.put("id", s.getStepInstanceId());
            mapped.put("instanceId", s.getInstId());
            mapped.put("stepDefinitionId", s.getStepId());
            mapped.put("name", s.getStepName());
            mapped.put("index", s.getSortNo());
            mapped.put("status", s.getDealTime() == null ? "process" : "finish");
            mapped.put("assigneeId", s.getDealUser());
            mapped.put("startTime", s.getReceiveTime() != null ? s.getReceiveTime().format(DATE_FORMATTER) : null);
            mapped.put("endTime", s.getDealTime() != null ? s.getDealTime().format(DATE_FORMATTER) : null);
            mapped.put("dealTime", s.getDealTime() != null ? s.getDealTime().format(DATE_FORMATTER) : null);
            mapped.put("clickFlag", s.getDealUser() == null || s.getDealUser().isBlank());
            mapped.put("opinion", null);
            mapped.put("approvalResult", null);
            mapped.put("needSignature", false);
            mapped.put("needStamp", false);
            mapped.put("stampUrl", null);
            mapped.put("stepUserFlag", false);
            // 20260720-新增：步骤级 UI 控制字段（对齐旧前端 hideFlag/hideFormFlag）
            // 简化处理：当前先置 false，未来从 step_settings.stepSet 解析填充
            mapped.put("hideFormFlag", false);
            mapped.put("hideFlag", false);
            // 20260802-修复：与主路径对齐补 assigneeName（占位，下方统一回填）
            mapped.put("assigneeName", null);
            result.add(mapped);
        }
        // 20260802-新增：批量补 assigneeName（降级路径也走一次，与主路径保持一致）
        enrichAssigneeNames(result);
        return result;
    }

    /**
     * 20260731-新增：把 Flowable 历史任务同步到 fe_wf_inst_step 表。
     * <p>
     * 用途：旧版代码在 TaskApplicationService.completeTask 中根本没写 deal_time，导致步骤条永远停在"申请"。
     * 新版本已加 updateDealTime，但历史的脏数据需要回填。
     * 这里在 buildStepsForFrontend 加载时检测到 "inst_step 比 model 少" 时触发同步。
     * </p>
     *
     * @param po 实例 PO
     * @param historicTasks Flowable 历史任务列表
     */
    private void syncFlowableHistoryToInstStep(InstInfoPO po, List<HistoricTaskInstance> historicTasks) {
        if (po == null || po.getInstId() == null || historicTasks == null || historicTasks.isEmpty()) {
            return;
        }
        // 1. 加载已有的 inst_step，按 step_id 建索引
        List<InstStepPO> existing = instStepMapper.selectByInstId(po.getInstId());
        Map<String, InstStepPO> existingMap = new java.util.HashMap<>();
        for (InstStepPO s : existing) {
            if (s.getStepId() != null) {
                existingMap.put(s.getStepId(), s);
            }
        }

        int sortNo = existing.size() + 1;
        for (HistoricTaskInstance ht : historicTasks) {
            String stepId = ht.getTaskDefinitionKey();
            if (stepId == null) continue;

            InstStepPO old = existingMap.get(stepId);
            if (old != null && old.getDealTime() != null) {
                // 已经同步过，跳过
                continue;
            }

            try {
                if (old == null) {
                    // 全新插入
                    InstStepPO ins = new InstStepPO();
                    ins.setStepInstanceId(java.util.UUID.randomUUID().toString().replace("-", ""));
                    ins.setInstId(po.getInstId());
                    ins.setProcId(po.getProcId());
                    ins.setStepId(stepId);
                    ins.setStepName(ht.getName() != null ? ht.getName() : stepId);
                    ins.setSortNo(sortNo++);
                    if (ht.getStartTime() != null) {
                        ins.setReceiveTime(LocalDateTime.ofInstant(ht.getStartTime().toInstant(), java.time.ZoneId.systemDefault()));
                    }
                    if (ht.getEndTime() != null) {
                        ins.setDealTime(LocalDateTime.ofInstant(ht.getEndTime().toInstant(), java.time.ZoneId.systemDefault()));
                        ins.setDealUser(ht.getAssignee());
                    } else {
                        ins.setDealUser(ht.getAssignee());
                    }
                    ins.setDelFlag(0);
                    instStepMapper.insertIfAbsent(ins);
                } else {
                    // 已有但 deal_time 为空，补充
                    if (ht.getEndTime() != null && old.getDealTime() == null) {
                        InstStepPO upd = new InstStepPO();
                        upd.setId(old.getId());
                        upd.setDealTime(LocalDateTime.ofInstant(ht.getEndTime().toInstant(), java.time.ZoneId.systemDefault()));
                        if (ht.getAssignee() != null) {
                            upd.setDealUser(ht.getAssignee());
                        }
                        // 直接通过 updateById 更新（MyBatis-Plus）
                        instStepMapper.updateById(upd);
                    }
                }
            } catch (Exception e) {
                log.warn("[syncFlowableHistoryToInstStep] 写入失败: instId={}, stepId={}, err={}",
                        po.getInstId(), stepId, e.getMessage());
            }
        }
    }

    /**
     * 从 BPMN 模型解析所有节点（userTask / task / serviceTask）。
     *
     * <p>20260723-新增：优先读取 fe_wf_inst_info.bpmn_xml_snapshot 快照，
     * 保证运行中的实例即使后来被修改流程图也不受影响。没有快照时才回退读最新 fe_wf_model。
     */
    private List<Map<String, String>> parseAllStepsFromModel(InstInfoPO po) {
        List<Map<String, String>> steps = new java.util.ArrayList<>();
        if (po == null) {
            return steps;
        }

        // 1) 优先读取实例自带的 BPMN XML 快照（启动时已固化）
        String snapshotXml = po.getBpmnXmlSnapshot();
        if (snapshotXml != null && !snapshotXml.isBlank()) {
            List<Map<String, String>> result = parseStepsFromBpmnXml(snapshotXml);
            return result;
        }

        // 2) 没有快照：从 procKey 查 fe_wf_model
        // 20260729-版本化部署：按 po.procVersion + po.procDefinitionDbId 取该实例启动时的版本，
        //                  找不到才退回最新版本（兼容老数据 / 历史实例）。
        String modelKey = po.getProcKey();
        if (modelKey == null || modelKey.isBlank()) {
            String procId = po.getProcId();
            if (procId != null && procId.contains(":")) {
                modelKey = procId.split(":")[0];
            }
            if (modelKey == null || modelKey.isBlank()) {
                return steps;
            }
        }

        try {
            // 优先：按 modelKey + 启动时的 procVersion 精确取，避免读到新版
            var model = workflowModelMapper.selectByModelKeyAndVersion(modelKey, po.getProcVersion());
            if (model == null) {
                // 兜底：取最新版（仅在历史实例缺失版本信息时使用）
                log.warn("[parseAllStepsFromModel] 按 modelKey+version 查无结果，降级为最新版: modelKey={}, version={}",
                        modelKey, po.getProcVersion());
                model = workflowModelMapper.selectLatestByModelKey(modelKey);
            }
            if (model == null) {
                return steps;
            }

            String bpmnXml = extractBpmnXml(model);
            if (bpmnXml == null || bpmnXml.isBlank()) {
                return steps;
            }
            List<Map<String, String>> result = parseStepsFromBpmnXml(bpmnXml);
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            return steps;
        }
    }

    /**
     * 从一段 BPMN XML 文本中提取主干路径上的所有 UserTask 节点。
     * <p>
     * 20260803-重构：用 Flowable {@link BpmnXMLConverter} 解析 XML 为 {@link BpmnModel}，
     * 然后从 {@link StartEvent} 出发，沿 {@link SequenceFlow} 做 BFS，**仅收集主干可达**
     * 的 UserTask。这样能避免旧正则实现把"游离 / 孤立 / 子流程里未连入主线的 userTask"
     * 全部列出来的脏数据问题（用户截图：列表显示 2 步，详情步骤条显示 4 步）。
     * </p>
     * <p>
     * 行为契约：
     * <ul>
     *   <li>优先走 BpmnModel 解析路径；如果 XML 解析失败（如编辑期的设计 JSON 转的格式不规范），自动回退到旧正则实现，保证不出现"步骤条空白"的回归；</li>
     *   <li>BpmnModel 解析成功后节点为 0 → 同样回退到正则；</li>
     *   <li>顺序：按首次被主干访问到的顺序（即 BFS 入队顺序）。</li>
     * </ul>
     * </p>
     */
    private List<Map<String, String>> parseStepsFromBpmnXml(String bpmnXml) {
        if (bpmnXml == null || bpmnXml.isBlank()) {
            return new java.util.ArrayList<>();
        }

        // 1) 优先用 BpmnModel 解析 + 主干 BFS
        try {
            List<Map<String, String>> bpmnModelSteps = parseStepsByBpmnModel(bpmnXml);
            if (!bpmnModelSteps.isEmpty()) {
                return bpmnModelSteps;
            }
            log.warn("[parseStepsFromBpmnXml] BpmnModel 解析返回 0 个步骤，回退到正则实现: xmlLen={}",
                    bpmnXml.length());
        } catch (Exception e) {
            log.warn("[parseStepsFromBpmnXml] BpmnModel 解析失败，回退到正则实现: err={}",
                    e.getMessage());
        }

        // 2) 回退：旧实现（按文档顺序收集所有 userTask/task/serviceTask/manualTask）
        return parseStepsFromBpmnXmlByRegex(bpmnXml);
    }

    /**
     * 20260803-新增：用 {@link BpmnXMLConverter} 把 BPMN XML 转成 {@link BpmnModel}，
     * 再从 StartEvent 沿 SequenceFlow 做 BFS，仅收集主干可达的 UserTask。
     */
    private List<Map<String, String>> parseStepsByBpmnModel(String bpmnXml) {
        List<Map<String, String>> steps = new java.util.ArrayList<>();
        BpmnXMLConverter converter = new BpmnXMLConverter();

        // InputStreamProvider：包一层 ByteArrayInputStream。Flowable 7 的 API 是 InputStreamProvider 接口。
        InputStreamProvider provider = () -> new java.io.ByteArrayInputStream(
                bpmnXml.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        BpmnModel model;
        try {
            // 第二个参数 validateSchema=false：自定义 BPMN 可能没声明标准 XSD，避免抛错
            // 第三个参数 enableSafeBpmnXml=false：保持与运行时其他位置一致
            model = converter.convertToBpmnModel(provider, false, false);
        } catch (FlowableException fe) {
            log.warn("[parseStepsByBpmnModel] Flowable 解析 BPMN 异常: {}", fe.getMessage());
            return steps;
        }
        if (model == null || model.getProcesses() == null || model.getProcesses().isEmpty()) {
            return steps;
        }

        // 一个 BPMN 可能包含多个 Process（pool），但前端步骤条只关心主流程。
        // 取第一个 Process（一般只有一个）。
        Process mainProcess = model.getProcesses().get(0);
        if (mainProcess == null || mainProcess.getFlowElements() == null) {
            return steps;
        }

        // 找到所有 StartEvent（一般只有一个）
        java.util.List<StartEvent> startEvents = new java.util.ArrayList<>();
        for (FlowElement fe : mainProcess.getFlowElements()) {
            if (fe instanceof StartEvent) {
                startEvents.add((StartEvent) fe);
            }
        }
        if (startEvents.isEmpty()) {
            log.warn("[parseStepsByBpmnModel] 主流程没有 StartEvent: processId={}", mainProcess.getId());
            return steps;
        }

        // BFS：沿 SequenceFlow 可达的 UserTask，按访问顺序记录
        java.util.Set<String> visited = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<FlowElement> queue = new java.util.ArrayDeque<>();

        for (StartEvent start : startEvents) {
            queue.add(start);
            visited.add(start.getId());
        }

        int safetyLimit = 10000; // 防御性上限，避免异常模型死循环
        int processed = 0;
        while (!queue.isEmpty() && processed < safetyLimit) {
            FlowElement current = queue.poll();
            processed++;

            java.util.List<SequenceFlow> outgoing = null;
            if (current instanceof org.flowable.bpmn.model.Activity) {
                outgoing = ((org.flowable.bpmn.model.Activity) current).getOutgoingFlows();
            } else if (current instanceof org.flowable.bpmn.model.Gateway) {
                outgoing = ((org.flowable.bpmn.model.Gateway) current).getOutgoingFlows();
            } else if (current instanceof StartEvent) {
                outgoing = ((StartEvent) current).getOutgoingFlows();
            } else if (current instanceof SequenceFlow) {
                outgoing = java.util.Collections.singletonList((SequenceFlow) current);
            } else if (current instanceof org.flowable.bpmn.model.Event) {
                outgoing = ((org.flowable.bpmn.model.Event) current).getOutgoingFlows();
            }

            if (outgoing == null) continue;

            for (SequenceFlow sf : outgoing) {
                FlowElement target = sf.getTargetFlowElement();
                if (target == null) continue;
                String tid = target.getId();
                if (tid == null || visited.contains(tid)) continue;

                // 记录 UserTask（按访问顺序），不下钻 SubProcess
                if (target instanceof UserTask) {
                    visited.add(tid);
                    Map<String, String> step = new java.util.LinkedHashMap<>();
                    step.put("key", tid);
                    String label = target.getName();
                    step.put("label", label == null ? "" : label);
                    steps.add(step);
                    // UserTask 后面通常还有出口，沿 SequenceFlow 继续走
                    queue.add(target);
                } else if (target instanceof org.flowable.bpmn.model.EndEvent) {
                    visited.add(tid);
                    // 结束事件不记录为步骤
                } else if (target instanceof org.flowable.bpmn.model.SubProcess) {
                    // 20260803-决策：不递归进入 SubProcess。主流程步骤条不展开子流程节点。
                    // 如果用户后续反馈"子流程步骤丢了"，再加 enableSubProcess 选项。
                    visited.add(tid);
                    log.debug("[parseStepsByBpmnModel] 跳过 SubProcess（暂不递归）: subProcessId={}", tid);
                } else {
                    // Gateway / IntermediateEvent / 其他 FlowElement：标记访问过，继续沿 outgoing 走
                    visited.add(tid);
                    queue.add(target);
                }
            }
        }
        if (processed >= safetyLimit) {
            log.warn("[parseStepsByBpmnModel] BFS 触达 safetyLimit={}，提前停止: processId={}", safetyLimit, mainProcess.getId());
        }
        log.info("[parseStepsByBpmnModel] 主干 BFS 完成: processId={}, userTask 数={}", mainProcess.getId(), steps.size());
        return steps;
    }

    /**
     * 20260803-保留：旧的正则实现，作为 BpmnModel 解析失败时的兜底。
     * 按文档顺序收集所有 userTask/task/serviceTask/manualTask 节点（不去重分支）。
     */
    private List<Map<String, String>> parseStepsFromBpmnXmlByRegex(String bpmnXml) {
        List<Map<String, String>> steps = new java.util.ArrayList<>();
        java.util.regex.Pattern elementPattern = java.util.regex.Pattern.compile(
                "<(bpmn:)?(userTask|task|serviceTask|manualTask)([^>]*)",
                java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher m = elementPattern.matcher(bpmnXml);
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        while (m.find()) {
            String attrs = m.group(3);
            String id = extractAttr(attrs, "bpmn:id");
            if (id == null || id.isBlank()) id = extractAttr(attrs, "id");
            if (id == null || id.isBlank()) id = extractAttr(attrs, "bpmnID");
            String name = extractAttr(attrs, "bpmn:name");
            if (name == null || name.isBlank()) name = extractAttr(attrs, "name");
            if (id == null || id.isBlank() || seen.contains(id)) continue;
            seen.add(id);
            Map<String, String> step = new java.util.LinkedHashMap<>();
            step.put("key", id);
            step.put("label", name == null ? "" : name);
            steps.add(step);
        }
        return steps;
    }

    /**
     * 按 modelId 或 modelKey 解析出 WorkflowModelPO。
     */
    private org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO
            resolveWorkflowModel(String modelKey) {
        try {
            Long id = Long.parseLong(modelKey);
            return workflowModelMapper.selectById(id);
        } catch (NumberFormatException ignore) {
            // 非数字，按 modelKey 查
            return workflowModelMapper.selectByModelKey(modelKey);
        }
    }

    /**
     * 20260802-新增：解析"启动首个步骤"用的 step_sign_user.model_id。
     *
     * 设计目的：
     *   - 原代码错误地使用 instInfo.getProcDefinitionDbId()（存的是 act_re_deployment.id_），
     *     这导致 step_sign_user.model_id 被写成了 deployment id（如 "15001"）。
     *   - 但是 step_setting 表 model_id 列存的是 fe_wf_model.id（如 "2082744405316296706"）。
     *   - 两者不一致 → 所有 step_sign_user 关联 step_setting 全部查不到 → 前端"暂无默认"。
     *
     * 兜底链：
     *   1) flowModelPoCache.getId() —— fe_wf_model.id 主键（最权威）
     *   2) instInfo.modelid 字符串字段 —— 业务字段（可能为空）
     *   3) null —— 让 step_sign_user.model_id 留空（外部 fallback），
     *      但务必修复写入侧的 modelid 字段，否则后续 InstInfoPO 也读不到
     */
    private String resolveStartStepModelId(org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO flowModelPoCache,
                                           InstInfoPO instInfo) {
        // 1) 最权威：cache 直接来自 fe_wf_model 行，getId() = 主键雪花 ID
        if (flowModelPoCache != null && flowModelPoCache.getId() != null) {
            String id = String.valueOf(flowModelPoCache.getId());
            // 顺便补写 instInfo.modelid，避免下次再走兜底链
            if (instInfo != null && (instInfo.getModelid() == null || instInfo.getModelid().isBlank())) {
                instInfo.setModelid(id);
            }
            return id;
        }
        // 2) 业务字段
        if (instInfo != null && instInfo.getModelid() != null && !instInfo.getModelid().isBlank()
                && !instInfo.getModelid().contains(":")) {
            return instInfo.getModelid();
        }
        log.warn("[resolveStartStepModelId] 无法解析 modelId，flowModelPoCache={}, instInfo.modelid={}",
                flowModelPoCache == null ? "null" : "loaded", instInfo == null ? "null" : instInfo.getModelid());
        return null;
    }

    /**
     * 从 WorkflowModelPO 中提取 BPMN XML（优先 bpmn_xml，否则从 model_editor_json 解 JSON 拿 bpmnXml）。
     */
    private String extractBpmnXml(org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO model) {
        String bpmnXml = model.getBpmnXml();
        if (bpmnXml != null && !bpmnXml.isBlank()) return bpmnXml;
        String editorJson = model.getModelEditorJson();
        if (editorJson == null || editorJson.isBlank()) return null;
        String trimmed = editorJson.trim();
        if (trimmed.startsWith("<?xml") || trimmed.startsWith("<definitions")
                || trimmed.startsWith("<bpmn:definitions")) {
            return trimmed;
        }
        if (trimmed.startsWith("{")) {
            try {
                Map<String, Object> json = SHARED_OBJECT_MAPPER.readValue(editorJson, Map.class);
                Object xml = json.get("bpmnXml");
                if (xml != null && xml.toString().startsWith("<")) {
                    return xml.toString();
                }
            } catch (Exception e) {
                log.warn("解析 model_editor_json 失败: {}", e.getMessage());
            }
        }
        return null;
    }

    private String extractAttr(String attrs, String attrName) {
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(
                "\\b" + attrName + "=\"([^\"]+)\"", java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher m = p.matcher(attrs);
        return m.find() ? m.group(1) : null;
    }

    /**
     * 20260522-对齐jiusys：删除流程实例（逻辑删除）
     * jiusys接口：/process/deleteProcessInst
     * jiusysController：ProcessController#deleteProcessInst
     * 
     * 对齐说明：
     * 1. 输入参数一致：instId(流程实例ID,必填)、reason(删除原因,可选)、operatorId(操作人ID,可选)
     * 2. 返回结构一致：成功返回void，失败抛出异常
     * 3. 异常处理一致：instId为空抛出FLOW_INST_CHANGE_URGENCY_ID_NULL，实例不存在抛出FLOW_INST_NOT_EXIST，
     *    删除失败抛出FLOW_INST_DELETE_FAIL
     * 4. 业务逻辑步骤一致：参数校验→查询实例→调用Flowable引擎删除→标记逻辑删除→记录操作日志
     * 5. deleteStatus口径：0=正常，1=已删除（逻辑删除），对齐jiusysoa_inst_info.delete_status字段
     * 6. 事务范围：流程实例表（InstInfoPO update: deleteStatus=1）+ Flowable引擎deleteProcessInstance
     * 7. 注意：jiusys使用逻辑删除而非物理删除，保留数据用于恢复和审计
     * 
     * @param instId 流程实例ID（必填）
     * @param reason 删除原因（可选，用于日志记录）
     * @param operatorId 操作人ID（可选，用于日志记录）
     * @throws IllegalArgumentException instId为空时抛出
     * @throws WorkflowBusinessException 实例不存在或删除失败时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteProcessInst(String instId, String reason, String operatorId) {
        log.info("20260522-删除流程实例（逻辑删除）: instId={}, reason={}, operatorId={}", instId, reason, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(
                WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(
                    WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        try {
            flowableEngineService.deleteProcessInstance(instId, reason);
        } catch (Exception e) {
            log.warn("20260522-Flowable引擎删除失败，继续标记逻辑删除: instId={}, error={}", instId, e.getMessage());
        }

        try {
            instance.setDeleteStatus(1); // 1=已删除
            instance.setUpdateTime(LocalDateTime.now());
            processInstanceRepository.update(instance);
            log.info("20260522-删除流程实例成功（逻辑删除）: instId={}, deleteStatus=1", instId);
        } catch (Exception e) {
            log.error("20260522-标记逻辑删除失败: instId={}", instId, e);
            throw new WorkflowBusinessException(
                WorkflowErrorCode.FLOW_INST_DELETE_FAIL.getMessage());
        }
    }

    /**
     * 20260522-对齐jiusys：恢复流程实例
     * jiusys接口：/process/restoreProcessInst
     * jiusysController：ProcessController#restoreProcessInst
     * 
     * 对齐说明：
     * 1. 输入参数一致：instId(流程实例ID,必填)、operatorId(操作人ID,可选)
     * 2. 返回结构一致：成功返回void，失败抛出异常
     * 3. 异常处理一致：instId为空抛出FLOW_INST_CHANGE_URGENCY_ID_NULL，实例不存在或未删除抛出FLOW_INST_NOT_EXIST
     * 4. 业务逻辑步骤一致：参数校验→查询已删除实例→恢复deleteStatus为0→尝试激活Flowable引擎→记录操作日志
     * 5. deleteStatus口径：从1（已删除）恢复为0（正常），对齐jiusysoa_inst_info.delete_status字段
     * 6. 事务范围：流程实例表（InstInfoPO update: deleteStatus=0）+ Flowable引擎activateProcessInstance
     * 7. 容错处理：Flowable引擎激活失败不影响本地恢复，仅记录警告日志
     * 
     * @param instId 流程实例ID（必填）
     * @param operatorId 操作人ID（可选，用于日志记录）
     * @throws IllegalArgumentException instId为空时抛出
     * @throws WorkflowBusinessException 实例不存在或未删除时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void restoreProcessInst(String instId, String operatorId) {
        log.info("20260522-恢复流程实例: instId={}, operatorId={}", instId, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(
                WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(
                    WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage() + "或未删除"));

        if (instance.getDeleteStatus() == null || instance.getDeleteStatus() != 1) {
            throw new WorkflowBusinessException(
                WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage() + "或未删除");
        }

        instance.setDeleteStatus(0);
        instance.setUpdateTime(LocalDateTime.now());
        processInstanceRepository.update(instance);

        try {
            flowableEngineService.activateProcessInstance(instId);
            log.info("20260522-Flowable引擎激活成功: instId={}", instId);
        } catch (Exception e) {
            log.warn("20260522-Flowable引擎激活失败，本地恢复已完成: instId={}, error={}", instId, e.getMessage());
        }

        log.info("20260522-恢复流程实例成功: instId={}, deleteStatus=0", instId);
    }

    /**
     * 20260522-对齐jiusys：停止/终止流程实例
     * jiusys接口：/process/stopProcessInst
     * jiusysController：ProcessController#stopProcessInst
     * 
     * 对齐说明：
     * 1. 输入参数一致：instId(流程实例ID,必填)、stepId(步骤ID,可选)、reason(终止原因,可选)、operatorId(操作人ID,可选)
     * 2. 返回结构一致：成功返回void，失败抛出异常
     * 3. 异常处理一致：instId为空抛出FLOW_INST_CHANGE_URGENCY_ID_NULL，实例不存在抛出FLOW_INST_NOT_EXIST
     * 4. 业务逻辑步骤一致：参数校验→查询实例→调用Flowable引擎终止→更新状态为已终止→记录操作日志
     * 5. status口径：9=已终止，对齐jiusysoa_inst_info.status字段
     * 6. 事务范围：流程实例表（InstInfoPO update: status=9）+ Flowable引擎stopProcessInstance
     * 7. 禁止事项：禁止在此方法中调用通知服务等外部耗时操作
     * 
     * @param instId 流程实例ID（必填）
     * @param stepId 步骤ID（可选，用于记录终止位置）
     * @param reason 终止原因（可选，用于日志记录）
     * @param operatorId 操作人ID（可选，用于日志记录）
     * @throws IllegalArgumentException instId为空时抛出
     * @throws WorkflowBusinessException 实例不存在时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void stopProcessInst(String instId, String stepId, String reason, String operatorId) {
        log.info("20260522-停止流程: instId={}, stepId={}, reason={}, operatorId={}", instId, stepId, reason, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(
                WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(
                    WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        // 先检查 Flowable 引擎中是否存在该实例
        boolean engineHasInstance = false;
        try {
            org.flowable.engine.RuntimeService localRuntimeService = processEngine.getRuntimeService();
            org.flowable.engine.runtime.ProcessInstance engineInst =
                localRuntimeService.createProcessInstanceQuery().processInstanceId(instId).singleResult();
            engineHasInstance = (engineInst != null);
        } catch (Exception e) {
            log.warn("20260522-检查Flowable引擎实例失败: instId={}, error={}", instId, e.getMessage());
        }

        try {
            if (engineHasInstance) {
                // 引擎中存在，正常停止
                flowableEngineService.stopProcessInstance(instId, reason);
            } else {
                // 引擎中不存在（可能已完成或历史数据），仅记录警告
                log.warn("20260522-流程实例在Flowable引擎中不存在，仅更新本地状态: instId={}", instId);
            }
            instance.setStatus("9"); // 9=已终止
            instance.setUpdateTime(LocalDateTime.now());
            processInstanceRepository.update(instance);
            log.info("20260522-停止流程成功: instId={}, status=9, engineExists={}", instId, engineHasInstance);
        } catch (Exception e) {
            log.error("20260522-停止流程失败: instId={}", instId, e);
            throw new WorkflowBusinessException("停止流程失败: " + e.getMessage());
        }
    }

    /**
     * 20260718-新增：恢复已终止的流程实例
     * 对齐jiusys语义：与删除后的 restore 不同，本方法仅针对已终止(status=9)的实例，
     * 将状态改回"办理中(2)"，允许继续走流程。
     *
     * 注意：Flowable 引擎实例已被 stopProcessInstance 删除，本方法不会重新拉起引擎实例，
     * 仅恢复本地业务状态，避免误操作重启流程引擎导致历史不一致。
     *
     * @param instId 流程实例ID（必填）
     * @throws WorkflowBusinessException 实例不存在或当前状态不是已终止时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void restartProcessInst(String instId) {
        log.info("20260718-恢复已终止流程: instId={}", instId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(
                WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(
                    WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));
        // 仅允许从"已终止(9)"恢复到"办理中(2)"，避免误改其它状态的实例
        if (instance.getStatus() == null || !instance.getStatus().equals("9")) {
            throw new WorkflowBusinessException(
                "当前流程实例状态不是已终止，无法恢复: instId=" + instId + ", status=" + instance.getStatus());
        }

        instance.setStatus("2"); // 2=办理中
        instance.setUpdateTime(LocalDateTime.now());
        processInstanceRepository.update(instance);
        log.info("20260718-恢复已终止流程成功: instId={}, status=2", instId);
    }

    /**
     * 获取我的相关实例列表
     * 对应前端点 /process/getMyRelateInstList
     * 包含发起、办理、抄送的流程实例
     *
     * @param userId 用户ID
     * @param keyword 关键字搜索
     * @param relateType 关联类型，launch-发起, handle-办理, cc-抄送
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 相关实例列表
     */
    public List<MyRelatedInstanceVO> getMyRelateInstList(String userId, String keyword,
                                                          String relateType, int pageNum, int pageSize) {
        log.info("获取我的相关实例: userId={}, keyword={}, relateType={}, pageNum={}, pageSize={}",
                userId, keyword, relateType, pageNum, pageSize);

        List<InstInfoPO> instances = new ArrayList<>();

        // 根据关联类型查询
        if (relateType == null || relateType.isBlank() || "launch".equalsIgnoreCase(relateType)) {
            // 我发起的
            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
            wrapper.eq(InstInfoPO::getStarter, userId)
                    .eq(InstInfoPO::getDeleteStatus, 0);
            if (keyword != null && !keyword.isBlank()) {
                wrapper.and(w -> w.like(InstInfoPO::getName, keyword)
                        .or().like(InstInfoPO::getSn, keyword));
            }
            wrapper.orderByDesc(InstInfoPO::getStartime);
            instances.addAll(instInfoMapper.selectList(wrapper));
        }

        if (relateType == null || relateType.isBlank() || "handle".equalsIgnoreCase(relateType)) {
            // 我办理的（需要查询Flowable任务）
            try {
                List<String> handledInstIds = flowableEngineService.getHandledInstanceIds(userId);
                if (handledInstIds != null && !handledInstIds.isEmpty()) {
                    for (String instId : handledInstIds) {
                        InstInfoPO po = instInfoMapper.selectByInstId(instId);
                        if (po != null && po.getDeleteStatus() == 0) {
                            if (keyword == null || keyword.isBlank()
                                    || (po.getName() != null && po.getName().contains(keyword))
                                    || (po.getSn() != null && po.getSn().contains(keyword))) {
                                if (!instances.contains(po)) {
                                    instances.add(po);
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("获取办理实例失败: userId={}", userId, e);
            }
        }

        // 分页
        int start = (pageNum - 1) * pageSize;
        int end = Math.min(start + pageSize, instances.size());
        if (start >= instances.size()) {
            return List.of();
        }
        List<InstInfoPO> pagedList = instances.subList(start, end);

        return pagedList.stream()
                .map(po -> new MyRelatedInstanceVO(
                        po.getInstId(),
                        po.getName(),
                        po.getSn(),
                        po.getStarter(),
                        null, // starterName
                        po.getProcId(),
                        po.getProcessName(),
                        po.getCurrentStepName(),
                        po.getStatus(),
                        po.getStartime() != null ? po.getStartime().format(DATE_FORMATTER) : null,
                        po.getUpdateTime() != null ? po.getUpdateTime().format(DATE_FORMATTER) : null,
                        po.getUrgency(),
                        determineRelateType(po, userId),
                        po.getStartime() != null ? po.getStartime().format(DATE_FORMATTER) : null
                ))
                .collect(Collectors.toList());
    }

    /**
     * 判断关联类型
     */
    private String determineRelateType(InstInfoPO po, String userId) {
        if (userId.equals(po.getStarter())) {
            return "launch";
        }
        // 后续可通过查询任务历史判断是handle还是cc
        return "handle";
    }

    // ==================== 草稿保存回调功能 ====================

    /**
     * 保存草稿回调
     * 对应前端 /workflow/saveDraftCallback
     * 用于前端定时保存草稿后的回调，保存草稿数据到流程实例变量（draft_xxx）
     * 事务范围：流程实例表（InstInfoPO insert/update）+ Flowable 流程变量 setVariable
     * 异常策略：异常向上抛，触发 @Transactional 回滚；Controller 层不再吞错。
     *
     * @param dto 草稿保存数据
     * @return 草稿保存结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveDraftResultVO saveDraftCallback(SaveDraftCallbackDTO dto) {
        log.info("保存草稿回调: instId={}, draftDataLen={}, autoSave={}",
                dto.getInstId(),
                dto.getDraftData() == null ? 0 : dto.getDraftData().length(),
                dto.getAutoSave());

        String instId = dto.getInstId();

        // 如果没有实例ID，创建一个草稿实例
        if (instId == null || instId.isBlank()) {
            instId = createDraftInstance(dto);
        } else {
            // 更新已有草稿
            // 20260724-改：instId 可能是 processInstanceId（已发起实例）而非草稿 instId，
            //              fe_wf_inst_info 里查不到就 warn + 记录 partial，仍继续写变量
            try {
                updateDraftInstance(instId, dto);
            } catch (Exception e) {
                log.warn("[saveDraftCallback] updateDraftInstance 跳过（instId 可能不在 fe_wf_inst_info，已发起实例？）：instId={}, err={}",
                        instId, e.getMessage());
            }
        }

        // 保存草稿数据到流程变量（不阻塞，失败只记 warn）
        int varsWritten = 0;
        int varsFailed = 0;
        if (dto.getDraftData() != null && !dto.getDraftData().isBlank()) {
            Map<String, Object> draftMap = parseDraftData(dto.getDraftData());
            for (Map.Entry<String, Object> entry : draftMap.entrySet()) {
                String key = entry.getKey();
                if (key == null || key.isBlank()) continue;
                boolean ok = flowableEngineService.setVariable(instId, "draft_" + key, entry.getValue());
                if (ok) varsWritten++; else varsFailed++;
            }
            boolean verOk = flowableEngineService.setVariable(instId, "_draft_version", System.currentTimeMillis());
            if (verOk) varsWritten++; else varsFailed++;
            boolean autoOk = flowableEngineService.setVariable(instId, "_draft_auto_save", dto.getAutoSave() != null ? dto.getAutoSave() : false);
            if (autoOk) varsWritten++; else varsFailed++;
        }

        log.info("[saveDraftCallback] 完成: instId={}, varsWritten={}, varsFailed={}", instId, varsWritten, varsFailed);

        // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        // 暂存（草稿保存）也是用户操作，应该在日志里有记录。
        // extraData 记录：标题、紧急程度、表单数据摘要（truncate避免过大）、保存变量数量等。
        try {
            Map<String, Object> draftMap = parseDraftData(dto.getDraftData());
            String extraData = buildDraftExtraData(dto, draftMap, varsWritten, varsFailed);
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    dto.getAutoSave() != null && dto.getAutoSave() ? "AUTO_SAVE" : "SAVE_DRAFT",
                    dto.getUserId(),
                    dto.getUserName(),
                    "草稿保存" + (dto.getAutoSave() != null && dto.getAutoSave() ? "（自动）" : "（手动）"),
                    null, null,
                    null,
                    extraData);
        } catch (Exception logErr) {
            log.warn("[saveDraftCallback] 操作日志写入失败（不影响草稿保存）: instId={}, err={}", instId, logErr.getMessage());
        }
        // 20260724-修复：永远返回 success → 根据实际结果返回 partial
        // varsFailed > 0 说明至少有一个变量没写进去（有 execution 不存在的情况）
        if (varsFailed > 0) {
            return SaveDraftResultVO.partial(instId, varsWritten, varsFailed);
        }
        return SaveDraftResultVO.success(instId, varsWritten);
    }

    /**
     * 创建草稿实例
     */
    private String createDraftInstance(SaveDraftCallbackDTO dto) {
        // 查询流程定义信息
        ProcessInstance processInstance = processInstanceRepository.findByProcKey(dto.getProcKey()).orElse(null);
        if (processInstance == null) {
            throw new WorkflowBusinessException("流程不存在 " + dto.getProcKey());
        }

        // 创建草稿实例记录
        InstInfoPO instInfo = new InstInfoPO();
        String draftInstId = flowableEngineService.generateInstId();
        instInfo.setInstId(draftInstId);
        instInfo.setName(dto.getTitle() != null ? dto.getTitle() : processInstance.getName());
        instInfo.setStarter(dto.getUserId());
        instInfo.setUrgency(normalizeUrgency(dto.getUrgency()));
        instInfo.setProcId(processInstance.getProcId());
        instInfo.setProcKey(dto.getProcKey());
        instInfo.setStatus(-1); // -1=草稿状态
        instInfo.setHoldUpStatus(0);
        instInfo.setTimeOutStatus(0);
        instInfo.setDeleteStatus(0);
        instInfo.setBusinessKey(dto.getBusinessKey());
        instInfo.setBusinessType(dto.getBusinessType());
        instInfo.setFormId(processInstance.getFormId());
        instInfo.setFrmVer(processInstance.getFrmVer());
        instInfo.setStartime(LocalDateTime.now());
        instInfo.setCreateTime(LocalDateTime.now());
        // 20260801-修复：fe_wf_inst_info.num 是 NOT NULL，必须赋值
        instInfo.setNum("NUM" + System.currentTimeMillis());
        // 与 startCore 保持一致走流水号服务
        instInfo.setSn(serialNumberApplicationService.generateSerialNumber(processInstance.getProcId(), draftInstId));

        instInfoMapper.insert(instInfo);
        log.info("创建草稿实例成功: instId={}", instInfo.getInstId());

        return instInfo.getInstId();
    }

    /**
     * 更新草稿实例
     */
    private void updateDraftInstance(String instId, SaveDraftCallbackDTO dto) {
        ProcessInstance processInstance = processInstanceRepository.findById(instId).orElse(null);
        if (processInstance == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        // 更新草稿信息
        if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
            processInstance.setName(dto.getTitle());
        }
        if (dto.getUrgency() != null && !dto.getUrgency().isBlank()) {
            processInstance.setUrgency(normalizeUrgency(dto.getUrgency()));
        }
        processInstance.setUpdateTime(LocalDateTime.now());

        processInstanceRepository.update(processInstance);
        log.info("更新草稿实例成功: instId={}", instId);
    }

    /**
     * 解析草稿数据（JSON格式）。
     * 解析失败直接抛异常，让 Controller 返回 4xx 给前端，不能吞掉，否则前端永远不知道格式错。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseDraftData(String draftData) {
        if (draftData == null || draftData.isBlank()) {
            return new HashMap<>();
        }
        try {
            return SHARED_OBJECT_MAPPER.readValue(draftData, Map.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("draftData 解析失败: " + e.getMessage(), e);
        }
    }

    /**
     * 构建暂存/草稿保存日志的 extraData JSON。
     * 包含：标题、紧急程度、表单数据摘要（截断避免过大）、保存结果等。
     */
    private String buildDraftExtraData(SaveDraftCallbackDTO dto, Map<String, Object> draftMap,
                                       int varsWritten, int varsFailed) {
        java.util.Map<String, Object> extraData = new java.util.LinkedHashMap<>();
        extraData.put("procKey", dto.getProcKey() != null ? dto.getProcKey() : "");
        extraData.put("title", dto.getTitle() != null ? dto.getTitle() : "");
        extraData.put("urgency", dto.getUrgency() != null ? dto.getUrgency() : "");
        extraData.put("businessKey", dto.getBusinessKey() != null ? dto.getBusinessKey() : "");
        extraData.put("businessType", dto.getBusinessType() != null ? dto.getBusinessType() : "");
        extraData.put("autoSave", dto.getAutoSave() != null ? dto.getAutoSave() : false);
        extraData.put("varsWritten", varsWritten);
        extraData.put("varsFailed", varsFailed);

        // 表单数据摘要：截取前 2000 字符，避免日志过大
        if (draftMap != null && !draftMap.isEmpty()) {
            try {
                String data = SHARED_OBJECT_MAPPER.writeValueAsString(draftMap);
                extraData.put("draftDataLength", data.length());
                extraData.put("draftDataSummary", data.length() > 2000 ? data.substring(0, 2000) + "...(truncated)" : data);
            } catch (Exception ignored) {
                extraData.put("draftDataLength", 0);
            }
        }
        return com.alibaba.fastjson2.JSON.toJSONString(extraData);
    }

    /**
     * 获取草稿数据
     *
     * @param instId 流程实例ID
     * @return 草稿数据Map
     */
    public Map<String, Object> getDraftData(String instId) {
        log.info("获取草稿数据: instId={}", instId);

        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> variables = flowableEngineService.getVariables(instId);
            if (variables != null) {
                for (Map.Entry<String, Object> entry : variables.entrySet()) {
                    if (entry.getKey() != null && entry.getKey().startsWith("draft_") && entry.getValue() != null) {
                        String key = entry.getKey().substring(6); // 去掉 "draft_" 前缀
                        result.put(key, entry.getValue());
                    }
                }
            }
        } catch (Exception e) {
            log.error("获取草稿数据失败: instId={}", instId, e);
        }

        return result;
    }
}
