package org.flowengine.avue.application.support;

/**
 * 20261003-chenweihua：新建行为的后置钩子
 * <p>
 * 行为 A（crud）不需要钩子——数据执行器写完行即结束。
 * 行为 B（自由流）与行为 C（发起流程）由实现方接走：
 * 钩子与数据行写入在同一事务内，钩子失败则业务行整体回滚，不留孤儿数据。
 */
public interface AvueSubmitHook {

    /**
     * @param addBehavior crud / freeflow / process
     * @return 本钩子是否处理该行为
     */
    boolean supports(String addBehavior);

    /**
     * 业务行已写入后执行
     */
    void afterSubmit(AvueSubmitContext context);
}
