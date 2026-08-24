package org.flowengine.workflow.application.workflow.service.stepsetting;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.repo.StepSettingLegacyRepository;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * 步骤配置独立事务读取辅助 —— 20260805-P0-fix (#11) 配套。
 *
 * <p>解决：StepSettingCommandApplicationService.insertOne 失败转 update 时，
 * 在当前 REPEATABLE_READ 事务下，findOne 看不到其他事务刚提交的行。
 * 通过 {@link Propagation#REQUIRES_NEW} 开启独立事务，强制读取最新已提交数据。
 *
 * <p>独立成 Component 是因为 Spring 自调用（self-invocation）不会触发 @Transactional 代理，
 * 把方法搬到另一个 Bean 才能真正生效。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StepSettingTxHelper {

    private final StepSettingLegacyRepository repository;

    /**
     * 在独立事务中按 (modelId, procVersion, stepId) 读取最新已提交行。
     * <p>用 {@code REQUIRES_NEW}：无论外层事务如何，本方法一定开新事务。
     * <p>本方法只读，不加锁，对外层事务零影响。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<StepSettingPO> findOneInNewTx(String modelId, Integer procVersion, String stepId) {
        return repository.findOne(modelId, procVersion, stepId);
    }
}
