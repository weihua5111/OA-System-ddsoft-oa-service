package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.UrgencyChangeRequest;
import org.flowengine.workflow.application.workflow.dto.UrgencyChangeResult;
import org.flowengine.workflow.application.workflow.vo.UrgencyChangeLogVO;
import org.flowengine.workflow.domain.enums.WorkflowUrgencyLevelEnum;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.WfUrgencyChangeLog;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.WfUrgencyChangeLogRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UrgencyApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(UrgencyApplicationService.class);

    private final InstInfoRepository instInfoRepository;
    private final WfUrgencyChangeLogRepository urgencyChangeLogRepository;

    @Transactional(rollbackFor = Exception.class)
    public UrgencyChangeResult changeUrgency(UrgencyChangeRequest request, String userId, String userName) {
        log.info("Change urgency level: instId={}, newUrgency={}, userId={}",
                request.getInstId(), request.getNewUrgency(), userId);

        InstInfo instInfo = instInfoRepository.findByInstId(request.getInstId()).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("Process instance not found: " + request.getInstId());
        }

        if (instInfo.getStatus() != null && instInfo.getStatus() == 3) {
            return new UrgencyChangeResult(false, "Process already finished, cannot change urgency level", null, null);
        }

        WorkflowUrgencyLevelEnum oldLevel = WorkflowUrgencyLevelEnum.getByCode(instInfo.getUrgency());
        WorkflowUrgencyLevelEnum newLevel = WorkflowUrgencyLevelEnum.getByCode(request.getNewUrgency());

        if (oldLevel == newLevel) {
            return new UrgencyChangeResult(true, "Urgency level unchanged", oldLevel.getCode(), newLevel.getCode());
        }

        instInfo.setUrgency(newLevel.getCode());
        // 中文名一并落库。fe_wf_inst_info.urgency_name 这一列一直存在
        // 但全仓没有任何写入方，详情页只能拿编码现推，推导逻辑全仓有 5 份且口径不一
        // （其中一份连 "NORMAL" 都认不出，会把英文码直接显示给用户）。
        // 这里是最权威的紧急程度变更入口，补上写入后读侧就有唯一事实来源。
        instInfo.setUrgencyName(newLevel.getDescription());
        instInfoRepository.updateById(instInfo);

        WfUrgencyChangeLog changeLog = new WfUrgencyChangeLog();
        changeLog.setLogId(UUID.randomUUID().toString().replace("-", ""));
        changeLog.setInstId(request.getInstId());
        changeLog.setProcId(instInfo.getProcId());
        changeLog.setProcKey(instInfo.getProcKey());
        changeLog.setOldUrgency(oldLevel.getCode());
        changeLog.setOldUrgencyName(oldLevel.getDescription());
        changeLog.setNewUrgency(newLevel.getCode());
        changeLog.setNewUrgencyName(newLevel.getDescription());
        changeLog.setChangeUserId(userId);
        changeLog.setChangeUserName(userName);
        changeLog.setChangeReason(request.getReason());
        changeLog.setChangeTime(LocalDateTime.now());
        changeLog.setCreateTime(LocalDateTime.now());
        changeLog.setDelFlag(0);

        urgencyChangeLogRepository.insert(changeLog);

        log.info("Urgency level changed successfully: instId={}, oldUrgency={}, newUrgency={}",
                request.getInstId(), oldLevel.getDescription(), newLevel.getDescription());

        return new UrgencyChangeResult(true,
                "Urgency level changed from " + oldLevel.getDescription() + " to " + newLevel.getDescription(),
                oldLevel.getCode(), newLevel.getCode());
    }

    public String getUrgency(String instId) {
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        return instInfo != null ? instInfo.getUrgency() : null;
    }

    public String getUrgencyName(String instId) {
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            return null;
        }
        String urgencyCode = instInfo.getUrgency();
        if (urgencyCode == null || urgencyCode.isBlank()) {
            return null;
        }
        WorkflowUrgencyLevelEnum level = WorkflowUrgencyLevelEnum.getByCode(urgencyCode);
        return level != null ? level.getDescription() : null;
    }

    public List<UrgencyChangeLogVO> getUrgencyChangeHistory(String instId) {
        return WorkflowPOConverter.INSTANCE.toUrgencyChangeLogVOListFromDomain(urgencyChangeLogRepository.findByInstId(instId));
    }

    public List<UrgencyChangeLogVO> getRecentUrgencyChanges(String instId, int limit) {
        return WorkflowPOConverter.INSTANCE.toUrgencyChangeLogVOListFromDomain(urgencyChangeLogRepository.findRecentByInstId(instId, limit));
    }
}
