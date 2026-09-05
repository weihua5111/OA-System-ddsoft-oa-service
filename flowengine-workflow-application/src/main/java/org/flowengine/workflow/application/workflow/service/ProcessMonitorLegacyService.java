package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 流程监控兼容旧接口服务
 * 职责：保持旧接口兼容性
 * 开发时间：2026-09-05
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含旧接口兼容方法，用于保持接口兼容性，不适合简单的Repository端口抽象")
public class ProcessMonitorLegacyService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessMonitorLegacyService.class);

    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final InstCCMapper instCCMapper;

    /**
     * 获取待办已办数量（旧接口兼容）
     */
    public Map<String, Object> countDoAndDeal(String userId, String procId) {
        log.info("获取待办已办数量: userId={}, procId={}", userId, procId);

        Map<String, Object> counts = new HashMap<>();

        try {
            long doNum;
            long dealNum;

            // 对齐旧端"用户维度待办/已办"口径：优先按步骤表统计当前用户实际待办/已办，
            // 避免用实例发起人(starter)统计导致数字偏离。
            if (userId != null && !userId.isBlank()) {
                doNum = instStepMapper.countTodoByDealUser(userId);
                dealNum = instStepMapper.countDoneByDealUser(userId);
            } else {
                doNum = instStepMapper.countByStatus(0);
                dealNum = instStepMapper.countByStatus(1);
            }

            // 若带流程定义过滤条件，则回落到实例范围统计并按状态过滤。
            if (procId != null && !procId.isBlank()) {
                var pendingWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
                pendingWrapper.eq(InstInfoPO::getDeleteStatus, 0);
                pendingWrapper.eq(InstInfoPO::getProcId, procId);
                pendingWrapper.in(InstInfoPO::getStatus, 1, 2);
                if (userId != null && !userId.isBlank()) {
                    pendingWrapper.eq(InstInfoPO::getStarter, userId);
                }
                doNum = instInfoMapper.selectCount(pendingWrapper);

                var doneWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
                doneWrapper.eq(InstInfoPO::getDeleteStatus, 0);
                doneWrapper.eq(InstInfoPO::getProcId, procId);
                doneWrapper.eq(InstInfoPO::getStatus, 3);
                if (userId != null && !userId.isBlank()) {
                    doneWrapper.eq(InstInfoPO::getStarter, userId);
                }
                dealNum = instInfoMapper.selectCount(doneWrapper);
            }

            // 说明：抄送数量改为真实统计，避免"固定0"导致已标100%模块出现口径漂移。
            long ccMyNum = userId != null && !userId.isBlank() ? instCCMapper.countCcToUserActive(userId) : 0;
            long myCcNum = userId != null && !userId.isBlank() ? instCCMapper.countCcFromUserActive(userId) : 0;

            counts.put("doNum", doNum);
            counts.put("dealNum", dealNum);
            counts.put("ccMyNum", ccMyNum);
            counts.put("myCcNum", myCcNum);

            log.info("获取待办已办数量完成: doNum={}, dealNum={}, ccMyNum={}", doNum, dealNum, ccMyNum);
        } catch (Exception e) {
            log.error("获取待办已办数量异常", e);
            counts.put("doNum", 0);
            counts.put("dealNum", 0);
            counts.put("ccMyNum", 0);
            counts.put("myCcNum", 0);
        }

        return counts;
    }

    /**
     * 标准化待办已办数量数据
     */
    public Map<String, Object> normalizeCountDoAndDeal(Map<String, Object> source) {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        long doNum = toLong(source.get("doNum"));
        long dealNum = toLong(source.get("dealNum"));
        long ccMyNum = toLong(source.get("ccMyNum"));
        long myCcNum = toLong(source.get("myCcNum"));
        result.put("doNum", doNum);
        result.put("dealNum", dealNum);
        result.put("ccMyNum", ccMyNum);
        result.put("myCcNum", myCcNum);
        result.put("todo", doNum);
        result.put("done", dealNum);
        result.put("copyToMe", ccMyNum);
        result.put("myCopy", myCcNum);
        result.put("total", doNum + dealNum + ccMyNum + myCcNum);
        return result;
    }

    /**
     * 转换为Long类型
     */
    private long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}