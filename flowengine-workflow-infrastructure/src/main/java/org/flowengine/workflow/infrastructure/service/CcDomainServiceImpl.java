package org.flowengine.workflow.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.service.CcDomainService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 抄送领域服务实现（infrastructure层）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CcDomainServiceImpl implements CcDomainService {

    private final InstInfoMapper instInfoMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final InstCCMapper instCcMapper;

    @Override
    public CcValidationResult validateCcPermission(String instId, String userId, List<String> ccUserIds) {
        log.info("[抄送领域] 校验抄送权限: instId={}, userId={}, ccUserIds={}", instId, userId, ccUserIds);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            return CcValidationResult.failure("INST_NOT_FOUND", "流程实例不存在");
        }

        if (instInfo.getStatus() != 1) {
            return CcValidationResult.failure("INVALID_STATUS", "流程状态不允许抄送，仅进行中的流程可以抄送");
        }

        List<String> validUsers = new ArrayList<>();
        for (String ccUserId : ccUserIds) {
            if (isUserInProcess(instId, ccUserId)) {
                log.warn("[抄送领域] 用户已在流程中，跳过: ccUserId={}", ccUserId);
                continue;
            }

            if (isAlreadyCc(instId, ccUserId)) {
                log.warn("[抄送领域] 用户已被抄送过，跳过: ccUserId={}", ccUserId);
                continue;
            }

            validUsers.add(ccUserId);
        }

        if (validUsers.isEmpty()) {
            return CcValidationResult.failure("NO_VALID_USERS", "没有有效的抄送用户");
        }

        return CcValidationResult.success(validUsers);
    }

    @Override
    public boolean canCc(String instId) {
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            return false;
        }
        return instInfo.getStatus() == 1;
    }

    @Override
    public boolean isAlreadyCc(String instId, String ccUserId) {
        int count = instCcMapper.countByInstIdAndUserId(instId, ccUserId);
        return count > 0;
    }

    @Override
    public boolean isUserInProcess(String instId, String userId) {
        List<StepSignUserPO> signUsers = stepSignUserMapper.selectByInstId(instId);
        return signUsers.stream()
                .anyMatch(s -> userId.equals(s.getUserId()));
    }
}
