package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.domain.enums.WorkflowUrgencyLevelEnum;
import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStepDetail;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.model.subscription.InstSubscribe;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.InstSubscribeRepository;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProcessApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessApplicationService.class);

    private final ProcessInstanceRepository processInstanceRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final WorkflowStatsCounterService statsCounterService;
    private final DocumentProcessingService documentProcessingService;
    private final SendMsgApplicationService sendMsgApplicationService;
    private final InstUrgeRepository instUrgeRepository;
    private final InstFavoriteRepository instFavoriteRepository;
    private final InstSubscribeRepository instSubscribeRepository;
    /** 导出数据范围要含"本部门"，需按 deptId 取成员；该门面由 api 模块适配 sys_dept/sys_user。 */
    private final UserResolveDomainService.SysDeptFacade sysDeptFacade;
    /** 流水号统一走编号配置生成（键=模型主键，各发起路径共用） */
    private final SerialNumberApplicationService serialNumberApplicationService;
    private final WorkflowModelRepository workflowModelRepository;

    private static final String SUBSCRIBE_PREFIX = "workflow:subscribe:";

    @Transactional(rollbackFor = Exception.class)
    public ProcessInstanceVO startProcess(StartProcessDTO dto, String userId) {
        log.info("Start process: procKey={}, userId={}, businessKey={}",
                dto.getProcKey(), userId, dto.getBusinessKey());

        InstInfo procInfo = instInfoRepository.findFirstByProcKey(dto.getProcKey()).orElse(null);
        if (procInfo == null) {
            throw new WorkflowBusinessException("Process not found: " + dto.getProcKey());
        }

        InstInfo instInfo = new InstInfo();
        instInfo.setInstId(generateInstId());
        instInfo.setName(dto.getTitle() != null ? dto.getTitle() : procInfo.getName());
        // 流水号统一走编号配置生成（键=模型主键），替代「SN」+毫秒占位号
        var serialModel = workflowModelRepository.findByModelKey(dto.getProcKey()).orElse(null);
        instInfo.setSn(serialNumberApplicationService.generateSerialNumber(
                serialModel != null && serialModel.getId() != null ? String.valueOf(serialModel.getId()) : procInfo.getModelid(),
                instInfo.getInstId()));
        instInfo.setStarter(userId);
        // 原默认值写字面量 "NORMAL"，与域枚举 WorkflowUrgencyLevelEnum 的
        // GENERAL("general", ...) 口径不一致。后果是详情页 resolveUrgencyName 的 switch 认不出
        // "NORMAL"，走 default 分支把原始英文码直接显示给用户。
        // 此处改为按枚举取编码与中文名，两列一起落库，读侧不再需要猜。
        WorkflowUrgencyLevelEnum urgencyLevel = WorkflowUrgencyLevelEnum.getByCode(dto.getUrgency());
        instInfo.setUrgency(urgencyLevel.getCode());
        instInfo.setUrgencyName(urgencyLevel.getDescription());
        instInfo.setNum(generateNum());
        instInfo.setProcId(procInfo.getProcId());
        instInfo.setProcKey(dto.getProcKey());
        instInfo.setStatus(1);
        instInfo.setHoldUpStatus(0);
        instInfo.setTimeOutStatus(0);
        instInfo.setDeleteStatus(0);
        instInfo.setBusinessKey(dto.getBusinessKey());
        instInfo.setBusinessType(dto.getBusinessType());
        instInfo.setDelFlag(0);
        instInfo.setCreateTime(LocalDateTime.now());

        instInfoRepository.insert(instInfo);

        Map<String, Object> variables = dto.getVariables();
        if (variables == null) {
            variables = new HashMap<>();
        }
        variables.put("instId", instInfo.getInstId());
        variables.put("starter", userId);

        flowableEngineGateway.startProcessInstance(dto.getProcKey(), instInfo.getInstId(), variables);
        // N3-03：Redis 申请计数挂到事务提交后，事务回滚不再泄漏 apply 计数。
        runAfterCommit(() -> statsCounterService.onProcessStarted(userId));

        log.info("Process started: instId={}", instInfo.getInstId());
        return convertToVO(instInfo);
    }

    /**
     * N3-03：把 Redis 统计计数变更挂到数据库事务提交之后执行。
     * <p>Redis 操作不受 DB 事务管辖，提交前直接 incr，事务回滚后计数已变更且无反向补偿。
     * 无活动事务（测试直调）时同步执行，行为不变。
     */
    private void runAfterCommit(Runnable task) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            task.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    task.run();
                } catch (Exception e) {
                    // 已提交事务不能被此处异常回滚，只留痕
                    log.error("[统计计数] 事务提交后的计数更新失败: err={}", e.getMessage(), e);
                }
            }
        });
    }

    public ProcessInstanceVO getProcessInstance(String instId) {
        log.info("Get process instance: instId={}", instId);
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        return convertToVO(instInfo);
    }

    public List<ProcessInstanceVO> getProcessInstanceList(String starter, String status, int offset, int limit) {
        List<InstInfo> list;
        if (starter != null && !starter.isBlank()) {
            if (status != null && !status.isBlank()) {
                list = instInfoRepository.findByStarterAndStatus(starter, Integer.parseInt(status), offset, limit);
            } else {
                list = instInfoRepository.findByStarter(starter, offset, limit);
            }
        } else {
            list = instInfoRepository.findAll(offset, limit);
        }
        return list.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    public List<Map<String, Object>> getHistoryList(String instId) {
        log.info("Get process history: instId={}", instId);
        List<InstStepDetail> steps = instStepQueryRepository.findByInstId(instId);
        return steps.stream().map(step -> {
            Map<String, Object> history = new HashMap<>();
            history.put("stepId", step.getStepId());
            history.put("stepName", step.getStepName());
            history.put("dealUser", step.getDealUser());
            history.put("dealTime", step.getDealTime() != null ? step.getDealTime().toString() : null);
            history.put("receiveTime", step.getReceiveTime() != null ? step.getReceiveTime().toString() : null);
            return history;
        }).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelProcess(String instId, String userId, String reason) {
        log.info("Cancel process: instId={}, userId={}, reason={}", instId, userId, reason);
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("Process instance not found");
        }
        if (!instInfo.getStarter().equals(userId)) {
            throw new WorkflowBusinessException("Only starter can cancel process");
        }
        if (instInfo.getStatus() == 3) {
            throw new WorkflowBusinessException("Process already completed, cannot cancel");
        }
        instInfo.setStatus(4);
        instInfoRepository.updateByInstId(instInfo);
        log.info("Process cancelled: instId={}", instId);
    }

    public Map<String, Object> getVariables(String instId) {
        log.info("Get process variables: instId={}", instId);
        return flowableEngineGateway.getVariables(instId);
    }

    public void setVariable(String instId, String variableName, Object value) {
        log.info("Set process variable: instId={}, name={}", instId, variableName);
        flowableEngineGateway.setVariable(instId, variableName, value);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean toggleFavorite(String instId, String userId) {
        boolean exists = instFavoriteRepository.existsByUserAndInst(userId, instId);
        if (exists) {
            instFavoriteRepository.deleteByUserAndInst(userId, instId);
            return false;
        } else {
            InstFavorite favorite = InstFavorite.builder()
                    .userId(userId)
                    .instId(instId)
                    .createTime(LocalDateTime.now())
                    .build();
            instFavoriteRepository.save(favorite);
            return true;
        }
    }

    public Map<String, Object> flowSubscribe(String instId, String userId, String type) {
        log.info("Subscribe: instId={}, userId={}, type={}", instId, userId, type);
        Map<String, Object> result = new HashMap<>();

        if (instId == null || instId.isEmpty()) {
            result.put("success", false);
            result.put("message", "Instance ID cannot be empty");
            return result;
        }

        if (userId == null || userId.isEmpty()) {
            result.put("success", false);
            result.put("message", "User ID cannot be empty");
            return result;
        }

        String subscribeType = type != null ? type.toLowerCase() : "all";

        try {
            String subscribeKey = SUBSCRIBE_PREFIX + instId + ":" + userId;
            boolean isSubscribe = true;
            if ("off".equals(subscribeType) || "cancel".equals(subscribeType) || "unsubscribe".equals(subscribeType)) {
                isSubscribe = false;
            }

            if (isSubscribe) {
                Map<String, Object> subscribeInfo = new HashMap<>();
                subscribeInfo.put("instId", instId);
                subscribeInfo.put("userId", userId);
                subscribeInfo.put("type", subscribeType);
                subscribeInfo.put("subscribeTime", LocalDateTime.now().toString());
                RedisUtils.setCacheObject(subscribeKey, subscribeInfo, java.time.Duration.ofDays(7));
                saveSubscribeRecord(instId, userId, subscribeType);
                result.put("success", true);
                result.put("subscribed", true);
                result.put("userId", userId);
                result.put("type", subscribeType);
                result.put("message", "Subscribe success");
                result.put("expireTime", LocalDateTime.now().plusDays(7).toString());
                log.info("Subscribe success: instId={}, userId={}, type={}", instId, userId, subscribeType);
            } else {
                RedisUtils.deleteObject(subscribeKey);
                deleteSubscribeRecord(instId, userId);
                result.put("success", true);
                result.put("subscribed", false);
                result.put("userId", userId);
                result.put("message", "Unsubscribe success");
                log.info("Unsubscribe: instId={}, userId={}", instId, userId);
            }
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "Operation failed: " + e.getMessage());
            log.error("Subscribe failed: instId={}, userId={}", instId, userId, e);
        }
        return result;
    }

    private void saveSubscribeRecord(String instId, String userId, String type) {
        try {
            int exists = instSubscribeRepository.existsByUserAndInst(instId, userId);
            if (exists == 0) {
                InstSubscribe subscribe = new InstSubscribe();
                subscribe.setInstId(instId);
                subscribe.setUserId(userId);
                subscribe.setSubscribeType(type);
                subscribe.setSubscribeTime(LocalDateTime.now());
                subscribe.setExpireTime(LocalDateTime.now().plusDays(7));
                subscribe.setCreateTime(LocalDateTime.now());
                subscribe.setDelFlag(0);
                instSubscribeRepository.insert(subscribe);
                log.debug("Save subscribe record success: instId={}, userId={}", instId, userId);
            } else {
                instSubscribeRepository.updateExpireTime(instId, userId, LocalDateTime.now().plusDays(7));
                log.debug("Update subscribe expire time: instId={}, userId={}", instId, userId);
            }
        } catch (Exception e) {
            log.warn("Save subscribe record failed: {}", e.getMessage());
        }
    }

    private void deleteSubscribeRecord(String instId, String userId) {
        try {
            instSubscribeRepository.unsubscribe(instId, userId);
            log.debug("Delete subscribe record success: instId={}, userId={}", instId, userId);
        } catch (Exception e) {
            log.warn("Delete subscribe record failed: {}", e.getMessage());
        }
    }

    public List<Map<String, Object>> getUserSubscribes(String userId, int page, int size) {
        int offset = page * size;
        List<InstSubscribe> subscribes = instSubscribeRepository.selectByUserId(userId, offset, size);
        return subscribes.stream().map(sub -> {
            Map<String, Object> item = new HashMap<>();
            item.put("instId", sub.getInstId());
            item.put("subscribeType", sub.getSubscribeType());
            item.put("subscribeTime", sub.getSubscribeTime() != null ? sub.getSubscribeTime().toString() : null);
            item.put("expireTime", sub.getExpireTime() != null ? sub.getExpireTime().toString() : null);
            return item;
        }).toList();
    }

    public List<String> getInstSubscribers(String instId) {
        List<InstSubscribe> subscribes = instSubscribeRepository.selectByInstId(instId);
        return subscribes.stream().map(InstSubscribe::getUserId).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void urgeProcess(String instId, String userId, String message) {
        log.info("Urge process: instId={}, userId={}", instId, userId);
        InstUrge urge = new InstUrge();
        urge.setInstId(instId);
        urge.setFromUserId(userId);
        urge.setMessage(message);
        urge.setCreateTime(LocalDateTime.now());
        instUrgeRepository.insert(urge);
        log.info("Urge success: instId={}", instId);
    }

    public List<InstUrge> getUrgeList(String instId) {
        return instUrgeRepository.findByInstId(instId);
    }

    /**
     * 导出流程数据。
     * <p>
     * 05）：不再信任客户端传入的用户标识，身份从服务端认证上下文解析；
     * 数据范围收敛为——管理员可全量导出，其余登录人只能导出「本人 + 本部门」发起的实例，
     * 且必须显式指定 flowId（禁止"猜不到 flowId 就全量导出"的兜底路径）。
     * <p>
     * 补本部门维度，并把范围/日期/分页一起下推到 SQL
     * （见 DocumentProcessingService#queryFlowData 与 InstInfoRepository#findForExport）。
     * <p>
     * 修正身份口径：fe_wf_inst_info.starter 存的是<b>数字用户 ID</b>
     * （实测值形如 "1"），不是 Sa-Token 登录标识 "sys_user:1"。原实现拿
     * {@code StpUtil.getLoginIdAsString()} 去比 starter，永远不相等，
     * 结果是非管理员导出恒为空。这里统一取 {@code LoginHelper.getUserId()} 折算成字符串。
     */
    public Map<String, Object> exportFlowData(ExportFlowDataDTO request, String ignoredClientUserId) {
        boolean admin = SecurityUtils.isAdmin();

        log.info("Export flow data: flowId={}, admin={}", request.getFlowId(), admin);

        Map<String, Object> result = new HashMap<>();
        if (request.getFlowId() == null || request.getFlowId().trim().isEmpty()) {
            result.put("success", false);
            result.put("message", "flowId cannot be empty");
            return result;
        }
        if (!admin && currentOperator() == null) {
            result.put("success", false);
            result.put("message", "无法识别导出人身份，请重新登录后再导出");
            return result;
        }

        try {
            // 管理员不限发起人（传 null）；其余按「本人 + 本部门」白名单过滤。
            Set<String> starterScope = admin ? null : exportStarterScope();
            String fileName = generateExportFileName();
            request.setExcelTotalAddress(fileName);
            String fileUrl = documentProcessingService.exportFlowDataToOss(request, starterScope);
            result.put("success", true);
            result.put("message", "Export success");
            result.put("fileName", fileName);
            result.put("fileUrl", fileUrl);
            log.info("Export completed: fileName={}, fileUrl={}, 限定发起人={}人",
                    fileName, fileUrl, starterScope == null ? -1 : starterScope.size());
        } catch (Exception e) {
            log.error("Export failed: {}", e.getMessage(), e);
            result.put("success", false);
            result.put("message", "Export failed: " + e.getMessage());
        }
        return result;
    }

    /**
     * 05）：组装非管理员导出的发起人白名单 = 本人 + 本部门成员。
     *
     * <p>为什么连本部门一起给：OA 的流程数据天然是部门内流转的，只给「本人」会让
     * 部门主管完全看不到下属发起的单子，导出功能形同虚设；但范围必须由服务端从
     * 认证上下文推出，不能让前端传 userId/deptId 进来。
     *
     * <p>身份口径：starter 列存数字用户 ID 字符串（实测 "1"），
     * 因此统一用 {@code LoginHelper.getUserId()} 折算，不用 Sa-Token 的 "sys_user:1"。
     *
     * @return 发起人 ID 白名单；本人 ID 解析不出来时返回一个不可能命中的集合（fail-closed），
     *         绝不返回空集合——空集合在仓储层语义是"不限发起人"，等于放开全量。
     */
    private Set<String> exportStarterScope() {
        // 永不命中的哨兵值：下游语义是"非空即过滤"，用它可以表达"导不到任何数据"
        Set<String> scope = new LinkedHashSet<>();
        scope.add("__no_visible_starter__");

        Long currentUserId = LoginHelper.getUserId();
        if (currentUserId == null) {
            log.warn("导出数据范围解析失败：当前登录用户主键为空，按无可导出数据处理");
            return scope;
        }
        scope.add(String.valueOf(currentUserId));

        Long deptId = LoginHelper.getDeptId();
        if (deptId != null) {
            List<String> deptUsers;
            try {
                deptUsers = sysDeptFacade.getUsersByDeptId(String.valueOf(deptId));
            } catch (Exception e) {
                // 部门成员取不到只收敛范围，不放宽：宁可少导，不可越权。
                log.warn("导出数据范围：取本部门成员异常，按仅本人处理: deptId={}, err={}",
                        deptId, e.getMessage());
                return scope;
            }
            // 自审修正：SysDeptFacadeAdapter 内部把异常吞掉并返回空集合，
            // 上面那个 catch 实际几乎不会触发 —— 「拿到空集合」才是部门维度失效的真实信号。
            // 一个人既然有 deptId，他自己就该出现在部门成员列表里，空列表说明门面出了问题。
            // 不记日志的话，运维只会看到「导出的数据莫名其妙少了一大片」，无从排查。
            if (deptUsers == null || deptUsers.isEmpty()) {
                log.warn("导出数据范围：部门成员为空，导出范围退化为仅本人: deptId={}", deptId);
            } else {
                scope.addAll(deptUsers);
            }
        }
        return scope;
    }

    /** 取当前登录用户 ID（数字主键字符串，与 fe_wf_inst_info.starter 的存储口径一致）；未登录返回 null。 */
    private String currentOperator() {
        try {
            Long userId = LoginHelper.getUserId();
            return userId == null ? null : String.valueOf(userId);
        } catch (Exception e) {
            return null;
        }
    }

    private String generateExportFileName() {
        String timestamp = cn.hutool.core.date.DateUtil.format(new Date(), "yyyyMMddHHmmss");
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        return "export_" + timestamp + "_" + uuid + ".xlsx";
    }

    private String getStatusText(Integer status) {
        if (status == null) return "Unknown";
        return switch (status) {
            case 1 -> "Apply";
            case 2 -> "Running";
            case 3 -> "Completed";
            case 4 -> "Cancelled";
            default -> "Unknown";
        };
    }

    private ProcessInstanceVO convertToVO(InstInfo po) {
        if (po == null) return null;
        ProcessInstanceVO vo = new ProcessInstanceVO();
        vo.setInstId(po.getInstId());
        vo.setProcKey(po.getProcKey());
        vo.setName(po.getName());
        vo.setSn(po.getSn());
        vo.setStarter(po.getStarter());
        vo.setStartTime(po.getStartime());
        vo.setProcessName(po.getProcessName());
        vo.setStatus(po.getStatus());
        vo.setStatusText(getStatusText(po.getStatus()));
        vo.setHoldUpStatus(po.getHoldUpStatus());
        vo.setUrgency(po.getUrgency());
        vo.setNum(po.getNum());
        vo.setCurrentStepId(po.getCurrentStepId());
        vo.setCurrentStepName(po.getCurrentStepName());
        vo.setTaskId(po.getTaskid());
        vo.setBusinessKey(po.getBusinessKey());
        vo.setBusinessType(po.getBusinessType());
        return vo;
    }

    private String generateInstId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private String generateNum() {
        return "NUM" + System.currentTimeMillis();
    }
}