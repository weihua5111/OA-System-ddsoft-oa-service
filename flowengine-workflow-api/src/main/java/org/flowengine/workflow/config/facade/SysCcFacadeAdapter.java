package org.flowengine.workflow.config.facade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 系统抄送门面适配器 —— 20260805-P0-fix (#20) 新建。
 *
 * <p>原 ccUser 解析在 {@link org.flowengine.workflow.domain.service.UserResolveDomainService#resolveCcUser}
 * 是 placeholder。现在提供基于 fe_wf_inst_cc 的真实 SQL 查询。
 *
 * <p>性能：
 * <ul>
 *   <li>主键查询：走 (inst_id, step_id) 索引（20260805-P0 DB Schema 已加 idx_inst_cc_inst_step）</li>
 *   <li>结果 distinct（cc_to_user_id）</li>
 *   <li>异常兜底：返回空集合，绝不抛错</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SysCcFacadeAdapter implements UserResolveDomainService.SysCcFacade {

    private final InstCCMapper instCCMapper;

    @Override
    public List<String> getCcUserIds(String instId, String stepId) {
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank()) {
            return Collections.emptyList();
        }
        try {
            // 20260805-P0-fix：走 (inst_id, step_id) 复合索引 idx_inst_cc_inst_step
            List<InstCCPO> ccs = instCCMapper.selectByInstIdAndStepId(instId, stepId);
            if (ccs == null || ccs.isEmpty()) {
                return Collections.emptyList();
            }
            return ccs.stream()
                    .map(InstCCPO::getCcToUserId)
                    .filter(Objects::nonNull)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[SysCcFacade] getCcUserIds 失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }
}
