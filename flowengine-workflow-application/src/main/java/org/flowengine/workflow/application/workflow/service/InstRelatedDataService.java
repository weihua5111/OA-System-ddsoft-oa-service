package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.RelatedDataVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstRelatedDataMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstRelatedDataPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InstRelatedDataService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(InstRelatedDataService.class);

    private final InstRelatedDataMapper instRelatedDataMapper;
    private final ProcessOperateLogService processOperateLogService;

    @Transactional(rollbackFor = Exception.class)
    public void saveInstRelatedData(String instId, String stepId, String userId, String userName, List<Map<String, Object>> dataList) {
        log.info("保存相关数据: instId={}, stepId={}, count={}", instId, stepId, dataList != null ? dataList.size() : 0);

        // 20260720-修复：兜底取当前登录用户，避免 userName 为空导致列表展示"null"
        if (userId == null || userId.isBlank()) {
            try {
                userId = String.valueOf(org.flowengine.common.satoken.utils.LoginHelper.getUserId());
            } catch (Exception ignore) {
                // ignore
            }
        }
        if (userName == null || userName.isBlank()) {
            try {
                userName = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
            } catch (Exception ignore) {
                // ignore
            }
        }

        try {
            if (stepId != null && !stepId.isEmpty()) {
                instRelatedDataMapper.deleteInstRelatedData(instId, stepId);
            }

            if (dataList != null && !dataList.isEmpty()) {
                LocalDateTime now = LocalDateTime.now();
                for (int i = 0; i < dataList.size(); i++) {
                    Map<String, Object> data = dataList.get(i);
                    InstRelatedDataPO po = new InstRelatedDataPO();
                    po.setId(UUID.randomUUID().toString());
                    po.setInstId(instId);
                    po.setStepId(stepId);
                    po.setLoginName(userId);
                    po.setUserName(userName);
                    po.setDataContent(data.get("dataContent") != null ? data.get("dataContent").toString() : "");
                    po.setModuleName(data.get("moduleName") != null ? data.get("moduleName").toString() : "");
                    po.setDateId(data.get("dateId") != null ? data.get("dateId").toString() : "");
                    po.setSortNo(i + 1);
                    po.setCreateTime(now);
                    po.setIsDelete(false);

                    instRelatedDataMapper.saveInstRelatedData(po);
                }
            }

            // 20260729-新增：写操作日志到 fe_wf_operate_log。
            try {
                processOperateLogService.addInstOperateLog(
                        instId, stepId, null,
                        "SAVE_RELATED_DATA",
                        userId, userName,
                        "保存相关数据（" + (dataList != null ? dataList.size() : 0) + " 条）",
                        null, null, null,
                        String.format("{\"count\":%d,\"stepId\":\"%s\"}",
                                dataList != null ? dataList.size() : 0, stepId != null ? stepId : ""));
            } catch (Exception logErr) {
                log.warn("[相关数据] 操作日志写入失败（不影响保存）: instId={}, err={}", instId, logErr.getMessage());
            }

            log.info("保存相关数据成功: instId={}, stepId={}", instId, stepId);
        } catch (Exception e) {
            log.error("保存相关数据失败: instId={}, stepId={}, error={}", instId, stepId, e.getMessage(), e);
            throw e;
        }
    }

    public List<RelatedDataVO> getInstRelatedDataList(String instId, String stepId) {
        log.info("获取相关数据列表: instId={}, stepId={}", instId, stepId);
        List<InstRelatedDataPO> poList = instRelatedDataMapper.getInstRelatedDataList(instId, stepId);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVOListFromInst(poList);
    }

    public RelatedDataVO getInstRelatedDataOne(String id) {
        log.info("获取单条相关数据: id={}", id);
        InstRelatedDataPO po = instRelatedDataMapper.getInstRelatedDataOne(id);
        return po != null ? WorkflowPOConverter.INSTANCE.toRelatedDataVOFromInst(po) : null;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteInstRelatedData(String instId, String stepId) {
        log.info("删除相关数据: instId={}, stepId={}", instId, stepId);
        instRelatedDataMapper.deleteInstRelatedData(instId, stepId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteInstRelatedDataById(String id) {
        log.info("删除相关数据: id={}", id);
        instRelatedDataMapper.deleteInstRelatedDataById(id);
    }
}
