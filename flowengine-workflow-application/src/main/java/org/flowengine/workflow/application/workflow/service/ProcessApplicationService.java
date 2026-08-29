package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProcessApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessApplicationService.class);

    private final ProcessInstanceRepository processInstanceRepository;
    private final FlowableEngineService flowableEngineService;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final WorkflowStatsCounterService statsCounterService;
    private final DocumentProcessingService documentProcessingService;
    private final SendMsgApplicationService sendMsgApplicationService;
    private final InstUrgeMapper instUrgeMapper;
    private final TimingSubmitMapper timingSubmitMapper;
    private final InstFavoriteMapper instFavoriteMapper;
    private final InstSubscribeMapper instSubscribeMapper;

    private static final String SUBSCRIBE_PREFIX = "workflow:subscribe:";

    @Transactional(rollbackFor = Exception.class)
    public ProcessInstanceVO startProcess(StartProcessDTO dto, String userId) {
        log.info("Start process: procKey={}, userId={}, businessKey={}",
                dto.getProcKey(), userId, dto.getBusinessKey());

        InstInfoPO procInfo = instInfoMapper.selectByProcKey(dto.getProcKey());
        if (procInfo == null) {
            throw new WorkflowBusinessException("Process not found: " + dto.getProcKey());
        }

        InstInfoPO instInfo = new InstInfoPO();
        instInfo.setInstId(generateInstId());
        instInfo.setName(dto.getTitle() != null ? dto.getTitle() : procInfo.getName());
        instInfo.setSn(generateSn());
        instInfo.setStarter(userId);
        instInfo.setUrgency(dto.getUrgency() != null ? dto.getUrgency() : "NORMAL");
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

        instInfoMapper.insert(instInfo);

        Map<String, Object> variables = dto.getVariables();
        if (variables == null) {
            variables = new HashMap<>();
        }
        variables.put("instId", instInfo.getInstId());
        variables.put("starter", userId);

        flowableEngineService.startProcessInstance(dto.getProcKey(), instInfo.getInstId(), variables);
        statsCounterService.onProcessStarted(userId);

        log.info("Process started: instId={}", instInfo.getInstId());
        return convertToVO(instInfo);
    }

    public ProcessInstanceVO getProcessInstance(String instId) {
        log.info("Get process instance: instId={}", instId);
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        return convertToVO(instInfo);
    }

    public List<ProcessInstanceVO> getProcessInstanceList(String starter, String status, int offset, int limit) {
        List<InstInfoPO> list;
        if (starter != null && !starter.isBlank()) {
            if (status != null && !status.isBlank()) {
                list = instInfoMapper.selectByStarterAndStatus(starter, Integer.parseInt(status), offset, limit);
            } else {
                list = instInfoMapper.selectByStarter(starter, offset, limit);
            }
        } else {
            list = instInfoMapper.selectAll(offset, limit);
        }
        return list.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    public List<Map<String, Object>> getHistoryList(String instId) {
        log.info("Get process history: instId={}", instId);
        List<InstStepPO> steps = instStepMapper.selectByInstId(instId);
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
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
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
        instInfoMapper.updateByInstId(instInfo);
        log.info("Process cancelled: instId={}", instId);
    }

    public Map<String, Object> getVariables(String instId) {
        log.info("Get process variables: instId={}", instId);
        return flowableEngineService.getVariables(instId);
    }

    public void setVariable(String instId, String variableName, Object value) {
        log.info("Set process variable: instId={}, name={}", instId, variableName);
        flowableEngineService.setVariable(instId, variableName, value);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean toggleFavorite(String instId, String userId) {
        int exists = instFavoriteMapper.existsByUserAndInst(userId, instId);
        if (exists > 0) {
            instFavoriteMapper.deleteByUserAndInst(userId, instId);
            return false;
        } else {
            InstFavoritePO favorite = new InstFavoritePO();
            favorite.setUserId(userId);
            favorite.setInstId(instId);
            favorite.setCreateTime(LocalDateTime.now());
            instFavoriteMapper.insert(favorite);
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
            int exists = instSubscribeMapper.existsByUserAndInst(instId, userId);
            if (exists == 0) {
                InstSubscribePO subscribe = new InstSubscribePO();
                subscribe.setInstId(instId);
                subscribe.setUserId(userId);
                subscribe.setSubscribeType(type);
                subscribe.setSubscribeTime(LocalDateTime.now());
                subscribe.setExpireTime(LocalDateTime.now().plusDays(7));
                subscribe.setCreateTime(LocalDateTime.now());
                subscribe.setDelFlag(0);
                instSubscribeMapper.insert(subscribe);
                log.debug("Save subscribe record success: instId={}, userId={}", instId, userId);
            } else {
                instSubscribeMapper.updateExpireTime(instId, userId, LocalDateTime.now().plusDays(7));
                log.debug("Update subscribe expire time: instId={}, userId={}", instId, userId);
            }
        } catch (Exception e) {
            log.warn("Save subscribe record failed: {}", e.getMessage());
        }
    }

    private void deleteSubscribeRecord(String instId, String userId) {
        try {
            instSubscribeMapper.unsubscribe(instId, userId);
            log.debug("Delete subscribe record success: instId={}, userId={}", instId, userId);
        } catch (Exception e) {
            log.warn("Delete subscribe record failed: {}", e.getMessage());
        }
    }

    public List<Map<String, Object>> getUserSubscribes(String userId, int page, int size) {
        int offset = page * size;
        List<InstSubscribePO> subscribes = instSubscribeMapper.selectByUserId(userId, offset, size);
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
        List<InstSubscribePO> subscribes = instSubscribeMapper.selectByInstId(instId);
        return subscribes.stream().map(InstSubscribePO::getUserId).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void urgeProcess(String instId, String userId, String message) {
        log.info("Urge process: instId={}, userId={}", instId, userId);
        InstUrgePO urge = new InstUrgePO();
        urge.setInstId(instId);
        urge.setFromUserId(userId);
        urge.setMessage(message);
        urge.setCreateTime(LocalDateTime.now());
        instUrgeMapper.insert(urge);
        log.info("Urge success: instId={}", instId);
    }

    public List<InstUrgePO> getUrgeList(String instId) {
        return instUrgeMapper.selectByInstId(instId);
    }

    public Map<String, Object> exportFlowData(ExportFlowDataDTO request, String userId) {
        log.info("Export flow data: flowId={}, startDate={}, endDate={}, userId={}",
                request.getFlowId(), request.getStartDate(), request.getEndDate(), userId);
        Map<String, Object> result = new HashMap<>();
        try {
            if (request.getFlowId() == null || request.getFlowId().trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "flowId cannot be empty");
                return result;
            }
            String fileName = generateExportFileName();
            request.setExcelTotalAddress(fileName);
            String fileUrl = documentProcessingService.exportFlowDataToOss(request);
            result.put("success", true);
            result.put("message", "Export success");
            result.put("fileName", fileName);
            result.put("fileUrl", fileUrl);
            log.info("Export completed: fileName={}, fileUrl={}", fileName, fileUrl);
        } catch (Exception e) {
            log.error("Export failed: {}", e.getMessage(), e);
            result.put("success", false);
            result.put("message", "Export failed: " + e.getMessage());
        }
        return result;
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

    private ProcessInstanceVO convertToVO(InstInfoPO po) {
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

    private String generateSn() {
        return "SN" + System.currentTimeMillis();
    }

    private String generateNum() {
        return "NUM" + System.currentTimeMillis();
    }
}