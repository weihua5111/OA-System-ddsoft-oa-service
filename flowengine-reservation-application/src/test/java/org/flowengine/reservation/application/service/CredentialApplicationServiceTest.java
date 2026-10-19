package org.flowengine.reservation.application.service;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.api.vo.AccessVerifyResultVO;
import org.flowengine.reservation.application.cmd.AccessVerifyCmd;
import org.flowengine.reservation.application.cmd.CredentialIssueCmd;
import org.flowengine.reservation.domain.entity.FeRsvAccessLog;
import org.flowengine.reservation.domain.entity.FeRsvCredential;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.repository.FeRsvAccessLogRepository;
import org.flowengine.reservation.domain.repository.FeRsvCredentialRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 凭证签发与门禁核验测试。
 * 20261007-chenweihua：P5 审计补测。重点覆盖四个此前完全没有测试守护的地方——
 * revoke 的 version 谓词、checkout 的只留痕语义、静态码 HMAC 密钥缺失时的拒绝行为、
 * 核销重试的兜底分支。这几条都是并发正确性的最后一环，靠人工读代码读不出来。
 */
@Tag("dev")
@DisplayName("凭证签发与门禁核验")
class CredentialApplicationServiceTest {

    /** 换码用例里的「当前登录人」，与 {@link #orderRepository} 造出的订单申请人保持一致 */
    private static final long CURRENT_USER = 9001L;

    private CredentialApplicationService service;
    private StubCredentialRepository credentialRepository;
    private StubAccessLogRepository accessLogRepository;
    private FeRsvOrderRepository orderRepository;
    private MockedStatic<LoginHelper> loginHelper;
    private MockedStatic<StpUtil> stpUtil;

    @BeforeEach
    void setUp() {
        credentialRepository = new StubCredentialRepository();
        accessLogRepository = new StubAccessLogRepository();

        // 20261018：换码与查询类接口统一先走 assertHolder 做凭证归属校验，它第一件事就是查订单。
        // 这里必须给出订单，否则 refreshDynamicToken 会在断言前抛「预约单不存在」，
        // 表现为待测的换码逻辑根本没被执行到。
        orderRepository = Mockito.mock(FeRsvOrderRepository.class);
        Mockito.when(orderRepository.selectById(100L))
                .thenReturn(new FeRsvOrder().setId(100L).setApplicantUserId(CURRENT_USER));

        // 单测没有 SaToken 会话，LoginHelper/StpUtil 的静态方法会抛 NotLoginException。
        // 固定成「当前登录人就是订单申请人本人、无额外查询权限、非超管」，
        // 让归属校验落在 assertHolder 的默认放行分支上（这是本类用例要守护的语义）。
        loginHelper = Mockito.mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(CURRENT_USER);
        loginHelper.when(LoginHelper::isSuperAdmin).thenReturn(false);
        stpUtil = Mockito.mockStatic(StpUtil.class);
        stpUtil.when(() -> StpUtil.hasPermission("reservation:order:query")).thenReturn(false);

        service = new CredentialApplicationService(credentialRepository, accessLogRepository, orderRepository);
        // 默认给一把测试密钥；缺密钥的用例单独覆盖
        ReflectionTestUtils.setField(service, "hmacKey", "unit-test-hmac-key");
        ReflectionTestUtils.setField(service, "qrBaseUrl", "http://test.local");
    }

    @AfterEach
    void tearDown() {
        // mockStatic 是线程级的，不关会污染同 JVM 内后续执行的其它单测
        stpUtil.close();
        loginHelper.close();
    }

    // ------------------------------------------------------------ 签发

    @Test
    @DisplayName("动态码签发不依赖 HMAC 密钥")
    void issueDynamicWorksWithoutHmacKey() {
        ReflectionTestUtils.setField(service, "hmacKey", "");
        CredentialIssueCmd cmd = baseCmd();
        cmd.setQrMode("dynamic");

        var vo = service.issue(cmd);

        assertNotNull(vo.getQrUrl());
        assertTrue(vo.getQrUrl().contains("/reservation/qr/"));
        assertNotNull(credentialRepository.inserted.get(0).getDynamicToken());
    }

    @Test
    @DisplayName("静态码缺 HMAC 密钥时拒绝签发，不静默降级到内置默认密钥")
    void issueStaticFailsWithoutHmacKey() {
        ReflectionTestUtils.setField(service, "hmacKey", "");
        CredentialIssueCmd cmd = baseCmd();
        cmd.setQrMode("static_inline");

        ServiceException e = assertThrows(ServiceException.class, () -> service.issue(cmd));

        assertTrue(e.getMessage().contains("签名密钥"));
        // 关键：一条凭证都不能落库，否则等于「看起来正常、实际用的是公开密钥」
        assertTrue(credentialRepository.inserted.isEmpty());
    }

    @Test
    @DisplayName("静态码签名随密钥变化，相同入参不同密钥产出不同 payload")
    void staticPayloadDependsOnKey() {
        CredentialIssueCmd cmd = baseCmd();
        cmd.setQrMode("static_inline");
        String first = service.issue(cmd).getQrUrl();
        credentialRepository.inserted.clear();

        ReflectionTestUtils.setField(service, "hmacKey", "another-key");
        String second = service.issue(cmd).getQrUrl();

        assertFalse(first.equals(second), "换密钥后签名必须变化，否则签名形同虚设");
    }

    @Test
    @DisplayName("签发前撤销旧证时带上 version 谓词")
    void issueRevokesOldCredentialWithVersion() {
        FeRsvCredential old = activeCredential(100L, 7L);
        credentialRepository.byOrder = old;

        service.issue(baseCmd());

        assertEquals(1, credentialRepository.revokeCalls.get());
        // 第4 个参数必须是旧凭证读出来的 version，带错值则条件更新恒影响 0 行
        assertEquals(7L, credentialRepository.lastRevokeVersion);
    }

    // ------------------------------------------------------------ 核销

    @Test
    @DisplayName("一次性凭证入场核销后置 used")
    void entryConsumesOnce() {
        FeRsvCredential c = activeCredential(100L, 1L);
        credentialRepository.byToken = c;

        AccessVerifyResultVO vo = service.accessVerify(verifyCmd(c.getToken()));

        assertTrue(vo.getAllow());
        assertEquals("PASS", vo.getReason());
        assertEquals(1, credentialRepository.consumeCalls.get());
        assertEquals("used", c.getStatus());
    }

    @Test
    @DisplayName("checkout 只留痕不二次核销：已 used 的凭证仍放行")
    void checkoutOnUsedCredentialStillPasses() {
        // 模拟入场已核销：状态是 used
        FeRsvCredential c = activeCredential(100L, 3L).setStatus("used");
        credentialRepository.byOrder = c;
        credentialRepository.byToken = c;

        AccessVerifyResultVO vo = service.checkout(100L, 9L);

        // 这是本次审计修掉的真 bug：默认路径会把 used 判成 reused 拒绝出场，
        // 结果是访客进得去出不来
        assertTrue(vo.getAllow(), "出场核销必须放行，实际 reason=" + vo.getReason());
        assertEquals(0, credentialRepository.consumeCalls.get(), "出场不能再次核销");
        assertEquals("used", c.getStatus(), "出场不改凭证状态");
    }

    @Test
    @DisplayName("checkout 仍写 access_log，拒绝也要留痕")
    void checkoutAlwaysWritesAccessLog() {
        FeRsvCredential c = activeCredential(100L, 3L).setStatus("used");
        credentialRepository.byOrder = c;
        credentialRepository.byToken = c;

        service.checkout(100L, 9L);

        assertEquals(1, accessLogRepository.logs.size());
        assertEquals("allow", accessLogRepository.logs.get(0).getResult());
    }

    @Test
    @DisplayName("已 used 的凭证走默认核验路径仍应拒绝（防二次消费）")
    void usedCredentialRejectedOnEntryPath() {
        FeRsvCredential c = activeCredential(100L, 3L).setStatus("used");
        credentialRepository.byToken = c;

        AccessVerifyResultVO vo = service.accessVerify(verifyCmd(c.getToken()));

        assertFalse(vo.getAllow());
        assertTrue(vo.getReason().contains("已被使用"));
        assertEquals(0, credentialRepository.consumeCalls.get());
    }

    @Test
    @DisplayName("核销连续两次影响 0 行且状态仍有效时按 conflict 拒绝，不放行未核销的凭证")
    void consumeConflictFailsClosed() {
        FeRsvCredential c = activeCredential(100L, 0L);
        credentialRepository.byToken = c;
        // 仓储恒返回 0：模拟并发窗口内状态一直被抢
        credentialRepository.consumeResult = 0;

        AccessVerifyResultVO vo = service.accessVerify(verifyCmd(c.getToken()));

        assertFalse(vo.getAllow(), "放行但未核销是一次性凭证的安全漏洞，必须失败关闭");
        // 对外reason 是可读文案而非机读码，核验端只展示这个
        assertTrue(vo.getReason().contains("冲突"), "实际 reason=" + vo.getReason());
    }

    @Test
    @DisplayName("撤销已终态凭证不触发写库")
    void revokeSkipsTerminalCredential() {
        FeRsvCredential c = activeCredential(100L, 1L).setStatus("revoked");
        credentialRepository.byOrder = c;

        service.revoke(100L, "manual", 1L);

        assertEquals(0, credentialRepository.revokeCalls.get());
    }

    // ------------------------------------------------------------ 定位

    @Test
    @DisplayName("扫到二维码落地页 URL 时能剥离出令牌")
    void locateStripsQrUrlPrefix() {
        FeRsvCredential c = activeCredential(100L, 1L);
        c.setDynamicToken("dtoken123");
        credentialRepository.byDynamicToken = c;

        AccessVerifyCmd cmd = new AccessVerifyCmd();
        cmd.setDynamicToken("http://test.local/reservation/qr/dtoken123");
        cmd.setVerifyMode("qrcode");

        AccessVerifyResultVO vo = service.accessVerify(cmd);

        assertTrue(vo.getAllow(), "URL 形态的扫码内容也要能定位到凭证");
    }

    @Test
    @DisplayName("查无凭证时拒绝并留痕，不抛异常")
    void unknownCredentialRejectedAndLogged() {
        AccessVerifyResultVO vo = service.accessVerify(verifyCmd("nonexistent"));

        assertFalse(vo.getAllow());
        assertEquals(1, accessLogRepository.logs.size());
        assertEquals("reject", accessLogRepository.logs.get(0).getResult());
    }

    // ------------------------------------------------------------ 换码

    @Test
    @DisplayName("换码成功时同步重写 qrUrl，不返回旧 URL")
    void refreshSyncsQrUrl() {
        FeRsvCredential c = activeCredential(100L, 0L);
        credentialRepository.byOrder = c;

        var vo = service.refreshDynamicToken(100L);

        assertNotNull(vo.getDynamicToken());
        assertTrue(vo.getQrUrl().contains(vo.getDynamicToken()),
            "qrUrl 必须含新令牌，否则扫到的是已作废旧码");
    }

    @Test
    @DisplayName("换码连续三次冲突才报错，且每次都带最新 version 重试")
    void refreshRetriesWithFreshVersion() {
        FeRsvCredential c = activeCredential(100L, 0L);
        credentialRepository.byOrder = c;
        credentialRepository.rotateResult = 0;

        assertThrows(ServiceException.class, () -> service.refreshDynamicToken(100L));

        assertEquals(3, credentialRepository.rotateCalls.get());
    }

    // ------------------------------------------------------------------ 夹具

    private static CredentialIssueCmd baseCmd() {
        CredentialIssueCmd cmd = new CredentialIssueCmd();
        cmd.setOrderId(100L);
        cmd.setIssuerId(1L);
        cmd.setValidTo(LocalDateTime.now().plusDays(1));
        return cmd;
    }

    private static AccessVerifyCmd verifyCmd(String token) {
        AccessVerifyCmd cmd = new AccessVerifyCmd();
        cmd.setToken(token);
        cmd.setVerifyMode("qrcode");
        return cmd;
    }

    private static FeRsvCredential activeCredential(Long orderId, Long version) {
        return new FeRsvCredential()
                .setId(orderId)
                .setOrderId(orderId)
                .setToken("token-" + orderId)
                .setConsumeMode("once")
                .setSingleUse("1")
                .setStatus("active")
                .setVersion(version == null ? null : version.intValue())
                .setDelFlag("0")
                .setValidTo(LocalDateTime.now().plusDays(1));
    }

    /** 仓储替身：记录调用次数与入参，条件更新结果可编排 */
    private static class StubCredentialRepository implements FeRsvCredentialRepository {

        final List<FeRsvCredential> inserted = new ArrayList<>();
        final AtomicInteger revokeCalls = new AtomicInteger();
        final AtomicInteger consumeCalls = new AtomicInteger();
        final AtomicInteger rotateCalls = new AtomicInteger();
        volatile Long lastRevokeVersion;
        volatile int consumeResult = 1;
        volatile int rotateResult = 1;
        FeRsvCredential byOrder;
        FeRsvCredential byToken;
        FeRsvCredential byDynamicToken;

        @Override
        public FeRsvCredential selectByOrder(Long orderId) {
            return byOrder;
        }

        @Override
        public FeRsvCredential selectByToken(String token) {
            return byToken;
        }

        @Override
        public FeRsvCredential selectByDynamicToken(String dynamicToken) {
            return byDynamicToken;
        }

        @Override
        public FeRsvCredential selectById(Long id) {
            return byOrder != null && byOrder.getId().equals(id) ? byOrder : null;
        }

        @Override
        public int insert(FeRsvCredential c) {
            if (c.getId() == null) {
                c.setId(System.nanoTime());
            }
            inserted.add(c);
            return 1;
        }

        @Override
        public int revoke(Long id, String reason, Long updateBy, Integer version) {
            revokeCalls.incrementAndGet();
            lastRevokeVersion = version == null ? null : version.longValue();
            return 1;
        }

        @Override
        public int consumeOnce(Long id, Long gateId, Integer version) {
            consumeCalls.incrementAndGet();
            return consumeResult;
        }

        @Override
        public int rotateDynamicToken(Long id, Integer oldVersion, String newDynamicToken,
                                      String newQrUrl, LocalDateTime newExpireAt) {
            rotateCalls.incrementAndGet();
            return rotateResult;
        }

        @Override
        public int expireOverdue(LocalDateTime now) {
            return 0;
        }

        @Override
        public int update(FeRsvCredential credential) {
            return 1;
        }

        @Override
        public List<FeRsvCredential> listByOrder(Long orderId) {
            return List.of();
        }
    }

    /** 留痕仓储替身 */
    private static class StubAccessLogRepository implements FeRsvAccessLogRepository {

        final List<FeRsvAccessLog> logs = new ArrayList<>();

        @Override
        public int insert(FeRsvAccessLog log) {
            log.setId((long) logs.size());
            logs.add(log);
            return 1;
        }

        @Override
        public long countActiveOnSite() {
            return logs.stream().filter(l -> "allow".equals(l.getResult())).count();
        }
    }
}