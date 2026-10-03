package org.flowengine.avue.application.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.avue.application.freeflow.AvueFreeFlowApplicationService;
import org.springframework.stereotype.Component;

/**
 * 20261003-chenweihua：行为 B「自由流」提交钩子
 * <p>
 * 业务行写库后，把行交棒给自由流引擎（建实例 + 首棒队列 + 抄送）。
 * 与业务行同事务：apply 抛异常（如收件人为空）时，外围事务一起回滚，
 * 不留孤儿业务行。bizTable/bizId 用物理表名 + 行主键，自由流按此定位业务行。
 */
@Component
@RequiredArgsConstructor
public class FreeFlowSubmitHook implements AvueSubmitHook {

    private final AvueFreeFlowApplicationService freeFlowService;

    @Override
    public boolean supports(String addBehavior) {
        return "freeflow".equals(addBehavior);
    }

    @Override
    public void afterSubmit(AvueSubmitContext context) {
        freeFlowService.apply(
                Long.valueOf(context.getConfigId()),
                context.getTableName(),
                context.getRowId(),
                context.getTitle(),
                context.getTargetUsers(),
                context.getCcUsers());
    }
}