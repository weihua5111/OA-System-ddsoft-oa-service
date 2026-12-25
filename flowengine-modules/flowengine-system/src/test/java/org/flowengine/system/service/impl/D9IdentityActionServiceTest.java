package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD9IdentityLink;
import org.flowengine.system.domain.SysD9LoginChallenge;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD9IdentityLinkMapper;
import org.flowengine.system.mapper.SysD9LoginChallengeMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D9-02-01 统一身份适配：挑战防重放、身份映射冲突、解绑幂等与租户隔离。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D9IdentityActionServiceTest {

    private static final String SECRET = "srv-secret";
    private static final String CODE = "12345678";

    @Mock SysD9IdentityLinkMapper linkMapper;
    @Mock SysD9LoginChallengeMapper challengeMapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private D9ActionSupport support() {
        return new D9ActionSupport(new D8ActionSupport(outboxMapper, new ObjectMapper()));
    }

    private D9IdentityActionService service() {
        return new D9IdentityActionService(linkMapper, challengeMapper, support());
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private void withLogin(LoginUser user, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user);
            login.when(() -> LoginHelper.isSuperAdmin(user.getUserId())).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            action.run();
        }
    }

    private void withUnauthorizedLogin(LoginUser user, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user);
            login.when(() -> LoginHelper.isSuperAdmin(user.getUserId())).thenReturn(false);
            action.run();
        }
    }

    private SysD9LoginChallenge challenge(String codeHash, LocalDateTime expiresAt, LocalDateTime consumedAt, int attempts) {
        SysD9LoginChallenge row = new SysD9LoginChallenge();
        row.setId(3L);
        row.setTenantId("000000");
        row.setProvider("WECOM");
        row.setTarget("13800000000");
        row.setChallengeId("c-1");
        row.setCodeHash(codeHash);
        row.setExpiresAt(expiresAt);
        row.setConsumedAt(consumedAt);
        row.setAttempts(attempts);
        return row;
    }

    private SysD9IdentityLink activeLink(Long id, Long userId, String requestKey) {
        SysD9IdentityLink row = new SysD9IdentityLink();
        row.setId(id);
        row.setTenantId("000000");
        row.setProvider("WECOM");
        row.setExternalId("ext-1");
        row.setUserId(userId);
        row.setStatus("ACTIVE");
        row.setRequestKey(requestKey);
        return row;
    }

    @Test
    void createChallengeShouldPersistHashWithoutPlaintextCode() {
        withLogin(user("system:identity:edit"), () -> {
            Map<String, Object> out = service().createChallenge("SMS", "13800000000", SECRET);
            assertNotNull(out.get("challengeId"));
            assertEquals("SMS", out.get("provider"));
            assertEquals("SMS", out.get("delivery"));
            assertNotNull(out.get("expiresAt"));
            assertFalse(out.containsKey("code"));
            assertFalse(out.containsKey("codeHash"));
            ArgumentCaptor<SysD9LoginChallenge> cap = ArgumentCaptor.forClass(SysD9LoginChallenge.class);
            verify(challengeMapper).insert(cap.capture());
            assertEquals(64, cap.getValue().getCodeHash().length());
            assertEquals(0, cap.getValue().getAttempts());
            assertNull(cap.getValue().getConsumedAt());
            assertEquals("000000", cap.getValue().getTenantId());
            verify(outboxMapper, never()).insert(any(SysEventOutbox.class));
        });
    }

    @Test
    void verifyChallengeShouldConsumeOnceAndEmitEvent() {
        SysD9LoginChallenge row = challenge(support().sha256(SECRET + ":" + CODE),
                LocalDateTime.now().plusMinutes(5), null, 0);
        when(challengeMapper.selectOne(any())).thenReturn(row);
        withLogin(user("system:identity:edit"), () -> {
            Map<String, Object> out = service().verifyChallenge("c-1", CODE, SECRET);
            assertEquals(true, out.get("verified"));
            assertEquals("c-1", out.get("challengeId"));
            assertEquals("WECOM", out.get("provider"));
            assertNotNull(row.getConsumedAt());
            verify(challengeMapper).updateById(row);
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9IdentityChallengeVerified", ev.getValue().getEventType());
            ServiceException replay = assertThrows(ServiceException.class,
                    () -> service().verifyChallenge("c-1", CODE, SECRET));
            assertTrue(replay.getMessage().contains("D9_CHALLENGE_CONSUMED"));
        });
    }

    @Test
    void linkShouldBindExternalIdentityAndEmitEvent() {
        SysD9LoginChallenge row = challenge(support().sha256(SECRET + ":" + CODE),
                LocalDateTime.now().plusMinutes(5), null, 0);
        when(challengeMapper.selectOne(any())).thenReturn(row);
        withLogin(user("system:identity:edit"), () -> {
            Map<String, Object> out = service().link("WECOM", "ext-1", 42L, "c-1", CODE, SECRET, "req-link-1");
            assertEquals(42L, out.get("userId"));
            assertEquals("ACTIVE", out.get("status"));
            assertEquals(false, out.get("replayed"));
            assertEquals("ext-1", out.get("externalId"));
            ArgumentCaptor<SysD9IdentityLink> cap = ArgumentCaptor.forClass(SysD9IdentityLink.class);
            verify(linkMapper).insert(cap.capture());
            assertEquals("ACTIVE", cap.getValue().getStatus());
            assertEquals("req-link-1", cap.getValue().getRequestKey());
            assertEquals("000000", cap.getValue().getTenantId());
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D9IdentityLinked", ev.getValue().getEventType());
            assertFalse(ev.getValue().getPayload().contains(SECRET));
            assertFalse(ev.getValue().getPayload().contains(CODE));
        });
    }

    @Test
    void linkShouldRejectConflictWhenExternalIdBoundToOtherUser() {
        SysD9LoginChallenge row = challenge(support().sha256(SECRET + ":" + CODE),
                LocalDateTime.now().plusMinutes(5), null, 0);
        when(challengeMapper.selectOne(any())).thenReturn(row);
        when(linkMapper.selectOne(any())).thenReturn(null, activeLink(7L, 99L, "req-other"));
        withLogin(user("system:identity:edit"), () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().link("WECOM", "ext-1", 42L, "c-1", CODE, SECRET, "req-new"));
            assertTrue(ex.getMessage().contains("D9_IDENTITY_CONFLICT"));
            verify(linkMapper, never()).insert(any(SysD9IdentityLink.class));
            verify(outboxMapper, never()).insert(any(SysEventOutbox.class));
        });
    }

    @Test
    void linkShouldReplayWhenSameUserAndRequestKey() {
        when(linkMapper.selectOne(any())).thenReturn(activeLink(11L, 42L, "req-link-1"));
        withLogin(user("system:identity:edit"), () -> {
            Map<String, Object> out = service().link("WECOM", "ext-1", 42L, "c-1", CODE, SECRET, "req-link-1");
            assertEquals(11L, out.get("linkId"));
            assertEquals(true, out.get("replayed"));
            assertEquals("ACTIVE", out.get("status"));
            verify(linkMapper, never()).insert(any(SysD9IdentityLink.class));
            verify(challengeMapper, never()).selectOne(any());
        });
    }

    @Test
    void verifyChallengeShouldLockAfterFiveInvalidAttempts() {
        SysD9LoginChallenge row = challenge(support().sha256(SECRET + ":" + CODE),
                LocalDateTime.now().plusMinutes(5), null, 4);
        when(challengeMapper.selectOne(any())).thenReturn(row);
        withLogin(user("system:identity:edit"), () -> {
            ServiceException invalid = assertThrows(ServiceException.class,
                    () -> service().verifyChallenge("c-1", "00000000", SECRET));
            assertTrue(invalid.getMessage().contains("D9_CHALLENGE_INVALID"));
            ArgumentCaptor<SysD9LoginChallenge> cap = ArgumentCaptor.forClass(SysD9LoginChallenge.class);
            verify(challengeMapper).updateById(cap.capture());
            assertEquals(5, cap.getValue().getAttempts());
            ServiceException locked = assertThrows(ServiceException.class,
                    () -> service().verifyChallenge("c-1", CODE, SECRET));
            assertTrue(locked.getMessage().contains("D9_CHALLENGE_LOCKED"));
            assertNull(row.getConsumedAt());
        });
    }

    @Test
    void expiredChallengeShouldBeRejected() {
        SysD9LoginChallenge row = challenge(support().sha256(SECRET + ":" + CODE),
                LocalDateTime.now().minusMinutes(1), null, 0);
        when(challengeMapper.selectOne(any())).thenReturn(row);
        withLogin(user("system:identity:edit"), () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().verifyChallenge("c-1", CODE, SECRET));
            assertTrue(ex.getMessage().contains("D9_CHALLENGE_EXPIRED"));
            verify(challengeMapper, never()).updateById(any(SysD9LoginChallenge.class));
        });
    }

    @Test
    void unlinkShouldMarkUnboundAndBeIdempotent() {
        SysD9IdentityLink active = activeLink(5L, 42L, "req-unlink-1");
        SysD9IdentityLink unbound = activeLink(5L, 42L, "req-unlink-1");
        unbound.setStatus("UNBOUND");
        unbound.setUnboundAt(LocalDateTime.now());
        when(linkMapper.selectOne(any())).thenReturn(null, active, unbound);
        withLogin(user("system:identity:edit"), () -> {
            Map<String, Object> first = service().unlink("WECOM", "ext-1", "req-unlink-1");
            assertEquals("UNBOUND", first.get("status"));
            assertEquals("ext-1", first.get("externalId"));
            assertNotNull(active.getUnboundAt());
            Map<String, Object> second = service().unlink("WECOM", "ext-1", "req-unlink-1");
            assertEquals("UNBOUND", second.get("status"));
            verify(linkMapper, times(1)).updateById(active);
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper, times(1)).insert(ev.capture());
            assertEquals("D9IdentityUnlinked", ev.getValue().getEventType());
        });
    }

    @Test
    void invalidProviderAndMissingPermissionShouldBeRejected() {
        withLogin(user("system:identity:edit"), () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().createChallenge("GITHUB", "target", SECRET));
            assertTrue(ex.getMessage().contains("D9_IDENTITY_PROVIDER_INVALID"));
            verify(challengeMapper, never()).insert(any(SysD9LoginChallenge.class));
        });
        withUnauthorizedLogin(user("other:perm"), () -> {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().createChallenge("SMS", "13800000000", SECRET));
            assertTrue(ex.getMessage().contains("D8_FORBIDDEN"));
            verify(challengeMapper, never()).insert(any(SysD9LoginChallenge.class));
        });
    }

    @Test
    void resolveShouldNotLeakForeignTenantRow() {
        SysD9IdentityLink foreign = activeLink(8L, 88L, "req-foreign");
        foreign.setTenantId("999999");
        when(linkMapper.selectOne(any())).thenReturn(foreign);
        withLogin(user("system:identity:query"), () -> {
            Map<String, Object> out = service().resolve("WECOM", "ext-1");
            assertEquals("NOT_FOUND", out.get("status"));
            assertNull(out.get("userId"));
            assertEquals("ext-1", out.get("externalId"));
        });
    }
}
