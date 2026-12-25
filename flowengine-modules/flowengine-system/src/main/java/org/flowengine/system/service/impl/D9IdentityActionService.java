package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD9IdentityLink;
import org.flowengine.system.domain.SysD9LoginChallenge;
import org.flowengine.system.mapper.SysD9IdentityLinkMapper;
import org.flowengine.system.mapper.SysD9LoginChallengeMapper;
import org.flowengine.system.service.D9IdentityActionPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 统一身份适配：挑战登记、一次性核验与租户内身份映射，所有写操作均需鉴权并留痕。 */
@Service
@RequiredArgsConstructor
public class D9IdentityActionService implements D9IdentityActionPort {

    private static final Set<String> PROVIDERS = Set.of("WECOM", "DINGTALK", "FEISHU", "SMS", "EMAIL");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_ATTEMPTS = 5;
    private static final int CHALLENGE_TTL_MINUTES = 5;
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_UNBOUND = "UNBOUND";

    private final SysD9IdentityLinkMapper linkMapper;
    private final SysD9LoginChallengeMapper challengeMapper;
    private final D9ActionSupport support;

    /**
     * 自身代理引用：失败次数必须在独立事务中提交，否则抛出的校验异常会把计数一并回滚，导致暴力破解无法限流。
     * 单测直接 new 本类时该字段为 null，调用处回退到 this（无事务语义），不影响行为断言。
     */
    @Autowired(required = false)
    @Lazy
    private D9IdentityActionService self;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createChallenge(String provider, String target, String secret) {
        String tenantId = support.requirePermission("system:identity:edit");
        String channel = requireProvider(provider);
        String destination = support.requireNonBlank(target, "target");
        String key = support.requireNonBlank(secret, "secret");

        String code = generateCode();
        LocalDateTime now = LocalDateTime.now();
        SysD9LoginChallenge row = new SysD9LoginChallenge();
        row.setTenantId(tenantId);
        row.setProvider(channel);
        row.setTarget(destination);
        row.setChallengeId(UUID.randomUUID().toString());
        row.setCodeHash(support.sha256(key + ":" + code));
        row.setExpiresAt(now.plusMinutes(CHALLENGE_TTL_MINUTES));
        row.setAttempts(0);
        row.setCreatedAt(now);
        challengeMapper.insert(row);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("challengeId", row.getChallengeId());
        out.put("provider", channel);
        out.put("expiresAt", row.getExpiresAt().toString());
        out.put("delivery", delivery(channel));
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> verifyChallenge(String challengeId, String code, String secret) {
        String tenantId = support.requirePermission("system:identity:edit");
        SysD9LoginChallenge row = verifyChallengeInternal(tenantId, challengeId, code, secret);
        support.appendEvent("D9IdentityChallengeVerified", "D9LoginChallenge", row.getChallengeId(), tenantId,
                Map.of("challengeId", row.getChallengeId(), "provider", row.getProvider(), "target", row.getTarget()));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("verified", true);
        out.put("challengeId", row.getChallengeId());
        out.put("provider", row.getProvider());
        out.put("target", row.getTarget());
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> link(String provider, String externalId, Long userId, String challengeId,
                                    String code, String secret, String requestKey) {
        String tenantId = support.requirePermission("system:identity:edit");
        String channel = requireProvider(provider);
        String extId = support.requireNonBlank(externalId, "externalId");
        String key = support.requireRequestKey(requestKey);
        if (userId == null || userId <= 0) {
            throw new ServiceException("[D9_IDENTITY_USER_INVALID] userId 非法");
        }

        // 幂等键先判：成功绑定后客户端重试时挑战已消费，不能因此误报挑战失败。
        SysD9IdentityLink keyed = findByRequestKey(tenantId, key);
        if (keyed != null) {
            requireReplayableLink(keyed, channel, extId, userId);
            return linkResult(keyed, true);
        }
        // 内联执行挑战核验，避免独立事务消费挑战后绑定失败造成绕过。
        SysD9LoginChallenge challenge = verifyChallengeInternal(tenantId, challengeId, code, secret);

        SysD9IdentityLink active = findActive(tenantId, channel, extId);
        if (active != null) {
            if (!userId.equals(active.getUserId())) {
                throw new ServiceException("[D9_IDENTITY_CONFLICT] 外部身份已绑定其他用户");
            }
            return linkResult(active, true);
        }

        LocalDateTime now = LocalDateTime.now();
        SysD9IdentityLink row = new SysD9IdentityLink();
        row.setTenantId(tenantId);
        row.setProvider(channel);
        row.setExternalId(extId);
        row.setUserId(userId);
        row.setStatus(STATUS_ACTIVE);
        row.setBoundBy(support.actorId());
        row.setBoundAt(now);
        row.setRequestKey(key);
        linkMapper.insert(row);
        support.appendEvent("D9IdentityLinked", "D9IdentityLink", String.valueOf(row.getId()), tenantId,
                Map.of("provider", channel, "externalId", extId, "userId", userId,
                        "status", STATUS_ACTIVE, "challengeId", challenge.getChallengeId()));
        return linkResult(row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> unlink(String provider, String externalId, String requestKey) {
        String tenantId = support.requirePermission("system:identity:edit");
        String channel = requireProvider(provider);
        String extId = support.requireNonBlank(externalId, "externalId");
        String key = support.requireRequestKey(requestKey);

        SysD9IdentityLink keyed = findByRequestKey(tenantId, key);
        if (keyed != null) {
            if (!STATUS_UNBOUND.equals(keyed.getStatus())
                    || !channel.equals(keyed.getProvider()) || !extId.equals(keyed.getExternalId())) {
                throw new ServiceException("[D9_IDENTITY_REQUEST_KEY_CONFLICT] 幂等键已被其他操作占用");
            }
            return unlinkResult(keyed);
        }
        SysD9IdentityLink active = findActive(tenantId, channel, extId);
        if (active == null) {
            throw new ServiceException("[D9_IDENTITY_NOT_FOUND] 未找到有效的身份映射");
        }
        active.setStatus(STATUS_UNBOUND);
        active.setUnboundAt(LocalDateTime.now());
        linkMapper.updateById(active);
        support.appendEvent("D9IdentityUnlinked", "D9IdentityLink", String.valueOf(active.getId()), tenantId,
                Map.of("provider", channel, "externalId", extId, "userId", active.getUserId(),
                        "requestKey", key, "status", STATUS_UNBOUND));
        return unlinkResult(active);
    }

    @Override
    public Map<String, Object> resolve(String provider, String externalId) {
        String tenantId = support.requirePermission("system:identity:query");
        String channel = requireProvider(provider);
        String extId = support.requireNonBlank(externalId, "externalId");
        SysD9IdentityLink active = findActive(tenantId, channel, extId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("provider", channel);
        out.put("externalId", extId);
        out.put("userId", active == null ? null : active.getUserId());
        out.put("status", active == null ? "NOT_FOUND" : active.getStatus());
        return out;
    }

    /** 失败计数必须脱离当前事务提交，确保超限后后续请求被稳定锁定。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void recordFailedAttemptInNewTransaction(Long challengeId, String tenantId, int nextAttempts) {
        SysD9LoginChallenge fresh = challengeMapper.selectOne(new LambdaQueryWrapper<SysD9LoginChallenge>()
                .eq(SysD9LoginChallenge::getId, challengeId)
                .eq(SysD9LoginChallenge::getTenantId, tenantId)
                .last("LIMIT 1"));
        if (fresh == null) {
            return;
        }
        int current = fresh.getAttempts() == null ? 0 : fresh.getAttempts();
        fresh.setAttempts(Math.max(current + 1, nextAttempts));
        challengeMapper.updateById(fresh);
    }

    private SysD9LoginChallenge verifyChallengeInternal(String tenantId, String challengeId, String code, String secret) {
        String cid = support.requireNonBlank(challengeId, "challengeId");
        String inputCode = support.requireNonBlank(code, "code");
        String key = support.requireNonBlank(secret, "secret");
        SysD9LoginChallenge row = challengeMapper.selectOne(new LambdaQueryWrapper<SysD9LoginChallenge>()
                .eq(SysD9LoginChallenge::getTenantId, tenantId)
                .eq(SysD9LoginChallenge::getChallengeId, cid)
                .last("LIMIT 1"));
        if (row == null || !tenantId.equals(row.getTenantId())) {
            throw new ServiceException("[D9_CHALLENGE_NOT_FOUND] 挑战不存在或跨租户");
        }
        LocalDateTime now = LocalDateTime.now();
        if (row.getConsumedAt() != null) {
            throw new ServiceException("[D9_CHALLENGE_CONSUMED] 挑战已消费，禁止重放");
        }
        if (row.getExpiresAt() == null || row.getExpiresAt().isBefore(now)) {
            throw new ServiceException("[D9_CHALLENGE_EXPIRED] 挑战已过期");
        }
        int attempts = row.getAttempts() == null ? 0 : row.getAttempts();
        if (attempts >= MAX_ATTEMPTS) {
            throw new ServiceException("[D9_CHALLENGE_LOCKED] 挑战校验次数超限");
        }
        String expected = support.sha256(key + ":" + inputCode);
        String stored = row.getCodeHash();
        if (stored == null || expected == null || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), stored.getBytes(StandardCharsets.UTF_8))) {
            D9IdentityActionService proxy = self == null ? this : self;
            proxy.recordFailedAttemptInNewTransaction(row.getId(), tenantId, attempts + 1);
            throw new ServiceException("[D9_CHALLENGE_INVALID] 验证码校验失败");
        }
        row.setConsumedAt(now);
        challengeMapper.updateById(row);
        return row;
    }

    private String generateCode() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        String hex = HexFormat.of().formatHex(bytes);
        return String.format(Locale.ROOT, "%08d", Long.parseLong(hex.substring(0, 8), 16) % 100_000_000);
    }

    private String requireProvider(String provider) {
        if (provider == null || !PROVIDERS.contains(provider)) {
            throw new ServiceException("[D9_IDENTITY_PROVIDER_INVALID] 身份提供方非法");
        }
        return provider;
    }

    private String delivery(String provider) {
        return switch (provider) {
            case "SMS" -> "SMS";
            case "EMAIL" -> "EMAIL";
            default -> "EXTERNAL";
        };
    }

    private SysD9IdentityLink findActive(String tenantId, String provider, String externalId) {
        SysD9IdentityLink row = linkMapper.selectOne(new LambdaQueryWrapper<SysD9IdentityLink>()
                .eq(SysD9IdentityLink::getTenantId, tenantId)
                .eq(SysD9IdentityLink::getProvider, provider)
                .eq(SysD9IdentityLink::getExternalId, externalId)
                .eq(SysD9IdentityLink::getStatus, STATUS_ACTIVE)
                .last("LIMIT 1"));
        return row != null && tenantId.equals(row.getTenantId()) ? row : null;
    }

    private SysD9IdentityLink findByRequestKey(String tenantId, String requestKey) {
        SysD9IdentityLink row = linkMapper.selectOne(new LambdaQueryWrapper<SysD9IdentityLink>()
                .eq(SysD9IdentityLink::getTenantId, tenantId)
                .eq(SysD9IdentityLink::getRequestKey, requestKey)
                .last("LIMIT 1"));
        return row != null && tenantId.equals(row.getTenantId()) ? row : null;
    }

    private void requireReplayableLink(SysD9IdentityLink row, String provider, String externalId, Long userId) {
        if (!STATUS_ACTIVE.equals(row.getStatus()) || !provider.equals(row.getProvider())
                || !externalId.equals(row.getExternalId()) || !userId.equals(row.getUserId())) {
            throw new ServiceException("[D9_IDENTITY_REQUEST_KEY_CONFLICT] 幂等键已被其他操作占用");
        }
    }

    private Map<String, Object> linkResult(SysD9IdentityLink row, boolean replayed) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("linkId", row.getId());
        out.put("provider", row.getProvider());
        out.put("externalId", row.getExternalId());
        out.put("userId", row.getUserId());
        out.put("status", row.getStatus());
        out.put("replayed", replayed);
        return out;
    }

    private Map<String, Object> unlinkResult(SysD9IdentityLink row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("provider", row.getProvider());
        out.put("externalId", row.getExternalId());
        out.put("status", STATUS_UNBOUND);
        return out;
    }
}
