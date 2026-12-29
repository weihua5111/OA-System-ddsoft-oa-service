package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysEvalRun;
import org.flowengine.system.domain.SysEvalSuite;
import org.flowengine.system.mapper.SysEvalRunMapper;
import org.flowengine.system.mapper.SysEvalSuiteMapper;
import org.flowengine.system.mapper.SysEvolutionProposalMapper;
import org.flowengine.system.mapper.SysReleasePlanMapper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.SmartTransactionObject;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 回归（D1-12-02）：EvalOpsActionService 类级 @Transactional + executeSuite 的 action 分支 catch 网关异常，
 * 会让共享事务被标记 rollback-only，runSuite 提交阶段抛 {@link org.springframework.transaction.UnexpectedRollbackException}
 * （HTTP 200 但 code=500，且 sys_eval_run 无记录）。
 *
 * <p>本测试用最小 Spring 事务上下文（真实的 {@code @EnableTransactionManagement} 代理 + 事务管理器桩）复刻该语义：
 * Action 网关 bean 同样带 {@code @Transactional(REQUIRED)}，其抛出的契约异常会把参与的事务标记 rollback-only。
 * 修复后单用例网关调用走 REQUIRES_NEW 独立事务，异常只回滚该独立事务，套件 run 正常以结构化失败结果落库并提交。
 */
@Tag("dev")
@Tag("local")
class EvalOpsActionServiceTransactionTest {

    @Test
    void rejectedActionCaseMustPersistRunAndCommitWithoutUnexpectedRollback() {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(TxTestConfig.class);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            StubTransactionManager tx = ctx.getBean(StubTransactionManager.class);
            EvalOpsActionService svc = ctx.getBean(EvalOpsActionService.class);
            SysEvalSuiteMapper suiteMapper = ctx.getBean(SysEvalSuiteMapper.class);
            SysEvalRunMapper runMapper = ctx.getBean(SysEvalRunMapper.class);

            SysEvalSuite suite = new SysEvalSuite();
            suite.setTenantId("000000");
            suite.setCode("s-tx-reject");
            suite.setTargetType("AGENT");
            suite.setTargetVersion("1.0.0");
            suite.setGateThreshold(new BigDecimal("0.9"));
            suite.setCasesJson("[{\"id\":\"a1\",\"actionCode\":\"oa.leave.apply\",\"actionVersion\":\"9.9.9\","
                + "\"args\":{\"days\":2},\"expected\":\"leave\"}]");
            when(suiteMapper.selectOne(any())).thenReturn(suite);

            // 网关拒绝（契约版本不存在）不得把整个套件运行事务打成 rollback-only
            Map<String, Object> out = svc.runSuite("s-tx-reject", "1.0.0", "trace-tx");
            assertEquals("FAILED", out.get("status"));
            assertEquals(Boolean.FALSE, out.get("gatePassed"));
            List<?> failures = (List<?>) out.get("failures");
            assertEquals(1, failures.size());
            Map<?, ?> failure = (Map<?, ?>) failures.get(0);
            assertEquals("EXECUTION_ERROR", failure.get("reasonCode"));
            assertTrue(String.valueOf(failure.get("detail")).contains("ACTION_VERSION_NOT_FOUND"));

            // 失败用例状态随 run 落库（sys_eval_run 有记录）
            ArgumentCaptor<SysEvalRun> cap = ArgumentCaptor.forClass(SysEvalRun.class);
            verify(runMapper).insert(cap.capture());
            assertEquals("FAILED", cap.getValue().getStatus());
            assertTrue(cap.getValue().getFailuresJson().contains("ACTION_VERSION_NOT_FOUND"));

            // 事务边界：外层 suite 运行事务提交；只有单用例的独立事务（REQUIRES_NEW）回滚
            assertEquals(1, tx.commits, "套件运行事务必须正常提交");
            assertEquals(1, tx.rollbacks, "只有单用例独立事务回滚");
            assertEquals(2, tx.begins, "外层运行事务 + 单用例独立事务");
            assertFalse(tx.committedWithRollbackOnly, "外层提交时不得带 rollback-only 标记");
        }
    }

    private static LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    // ==================== 最小 Spring 事务上下文 ====================

    @Configuration
    @EnableTransactionManagement(proxyTargetClass = true)
    static class TxTestConfig {

        @Bean
        StubTransactionManager transactionManager() {
            return new StubTransactionManager();
        }

        @Bean
        SysEvalSuiteMapper suiteMapper() {
            return mock(SysEvalSuiteMapper.class);
        }

        @Bean
        SysEvalRunMapper runMapper() {
            return mock(SysEvalRunMapper.class);
        }

        @Bean
        SysReleasePlanMapper releaseMapper() {
            return mock(SysReleasePlanMapper.class);
        }

        @Bean
        SysEvolutionProposalMapper proposalMapper() {
            return mock(SysEvolutionProposalMapper.class);
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        ActionGatewayActionPort actionGateway() {
            return new RejectingActionGateway();
        }

        @Bean
        EvalOpsActionService evalOpsActionService(SysEvalSuiteMapper suiteMapper, SysEvalRunMapper runMapper,
                                                  SysReleasePlanMapper releaseMapper,
                                                  SysEvolutionProposalMapper proposalMapper,
                                                  ObjectMapper objectMapper,
                                                  ActionGatewayActionPort actionGateway) {
            EvalOpsActionService svc = new EvalOpsActionService(suiteMapper, runMapper, releaseMapper,
                proposalMapper, objectMapper);
            svc.setActionGateway(actionGateway);
            return svc;
        }
    }

    /**
     * 模拟真实 Action 网关的事务属性：类级 @Transactional（REQUIRED）。
     * 契约版本不存在时抛 ServiceException（与生产 ACTION_VERSION_NOT_FOUND 一致）。
     */
    @Transactional(rollbackFor = Exception.class)
    static class RejectingActionGateway implements ActionGatewayActionPort {
        @Override
        public Map<String, Object> invoke(String actionCode, String version, Map<String, Object> args,
                                          String requestKey, String caller, boolean agent,
                                          String confirmCode, Boolean dryRun) {
            throw new ServiceException("[ACTION_VERSION_NOT_FOUND] 未找到版本: " + actionCode + "@" + version);
        }

        @Override
        public Map<String, Object> invokeRunConfirmed(String actionCode, String version, Map<String, Object> args,
                                                      String requestKey, String caller, boolean agent,
                                                      String runCode, String stepId, String proposalId,
                                                      String idempotencyKey, Boolean dryRun) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Object> register(String actionCode, String version, Map<String, Object> manifest) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Object> activate(String actionCode, String version) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Object> discover(String agentAllowed, String risk, String capabilityType) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Object> manifest(String actionCode, String version) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Object> confirm(Long hitlId, String decision, Long approverId, boolean dualReview) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Object> compensate(Long invocationId, Map<String, Object> args) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Object> audit(String actionCode, Integer limit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Map<String, Object> stats() {
            throw new UnsupportedOperationException();
        }
    }

    /**
     * 事务管理器桩：复刻 AbstractPlatformTransactionManager 对 REQUIRED / REQUIRES_NEW 的语义——
     * 参与事务失败时在同一事务对象上打 rollback-only 标记，最外层提交时据此抛 UnexpectedRollbackException；
     * REQUIRES_NEW 会挂起外层状态（doSuspend）并在内层结束后恢复（doResume）。
     */
    static class StubTransactionManager extends AbstractPlatformTransactionManager {

        private final ThreadLocal<TxObject> current = new ThreadLocal<>();
        int begins;
        int commits;
        int rollbacks;
        boolean committedWithRollbackOnly;

        static final class TxObject implements SmartTransactionObject {
            boolean active;
            boolean rollbackOnly;

            @Override
            public boolean isRollbackOnly() {
                return rollbackOnly;
            }

            @Override
            public void flush() {
                // no-op
            }
        }

        static final class Suspended {
            boolean active;
            boolean rollbackOnly;
        }

        @Override
        protected Object doGetTransaction() {
            TxObject tx = current.get();
            return tx != null ? tx : new TxObject();
        }

        @Override
        protected boolean isExistingTransaction(Object transaction) {
            return transaction instanceof TxObject tx && tx.active;
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            TxObject tx = (TxObject) transaction;
            tx.active = true;
            tx.rollbackOnly = false;
            current.set(tx);
            begins++;
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            committedWithRollbackOnly = committedWithRollbackOnly || status.isGlobalRollbackOnly();
            commits++;
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            rollbacks++;
        }

        @Override
        protected Object doSuspend(Object transaction) {
            TxObject tx = (TxObject) transaction;
            Suspended suspended = new Suspended();
            suspended.active = tx.active;
            suspended.rollbackOnly = tx.rollbackOnly;
            tx.active = false;
            current.remove();
            return suspended;
        }

        @Override
        protected void doResume(Object transaction, Object suspendedResources) {
            TxObject tx = (TxObject) transaction;
            Suspended suspended = (Suspended) suspendedResources;
            tx.active = suspended.active;
            tx.rollbackOnly = suspended.rollbackOnly;
            current.set(tx);
        }

        @Override
        protected void doSetRollbackOnly(DefaultTransactionStatus status) {
            TxObject tx = (TxObject) status.getTransaction();
            assertNotNull(tx);
            tx.rollbackOnly = true;
        }

        @Override
        protected void doCleanupAfterCompletion(Object transaction) {
            TxObject tx = (TxObject) transaction;
            tx.active = false;
            tx.rollbackOnly = false;
            if (current.get() == tx) {
                current.remove();
            }
        }
    }
}
