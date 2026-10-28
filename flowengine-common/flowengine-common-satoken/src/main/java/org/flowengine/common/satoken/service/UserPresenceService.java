package org.flowengine.common.satoken.service;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 用户级统一空闲时钟（20261022-chenweihua）
 *
 * <p>背景：Sa-Token 的 {@code active-timeout}（空闲冻结）按 <b>token</b> 各自计时，而
 * 桌面端、webview、浏览器各自持有不同 token（is-share=false，每次登录/续期新建一张）。
 * 结果是用户在 webview 里活跃操作时，桌面 shell 那张 token 的空闲时钟并不被续签，
 * 表现为「明明一直在用系统，不到 30 分钟却被告知登录过期」。</p>
 *
 * <p>本服务把空闲判定从「每张 token」上收到「每个用户」：以
 * {@code auth:idle:<tenantId>:<userId>} 为键维护一个带 TTL 的 Redis 哨兵键，
 * 任何一次已鉴权请求都续签它。同一账号的所有设备共享同一条活跃时间线，
 * 任一设备有活动，其余设备都不算空闲。「过期与否」完全由后台计算，
 * 各端只消费结果（401 → 既有静默续期链路自动接回）。</p>
 *
 * <p>窗口时长由配置文件设定（环境变量优先）：
 * {@code flowengine.auth.idle-timeout}，默认 30 天。配套把
 * {@code sa-token.active-timeout} 默认置 -1，关闭框架侧的按 token 计时，
 * 避免两套时钟并存、旧的那套继续误伤。</p>
 *
 * <p>失效语义：哨兵键消失（超过窗口无任何请求）即视为登录态过期，抛
 * {@link NotLoginException}（TOKEN_TIMEOUT 口径），与各端既有的
 * 「401 → 静默续期 → 重放」链路自然衔接——7 天刷新票据有效期内续回，过期才真正要求重登。</p>
 *
 * <p>注意：本机制只加严、不放松——它叠加在 Sa-Token 自身的绝对有效期
 * （sa-token.timeout）与 JWT eff 声明之上，任何一关过期都照样 401。</p>
 */
@Slf4j
@Service
public class UserPresenceService {

    /** 哨兵键前缀。刻意不放 CacheConstants：该键仅本服务读写，无跨模块消费方 */
    private static final String IDLE_KEY_PREFIX = "auth:idle:";

    /**
     * 续签宽限（秒）：距上次续签不足 1 分钟时跳过写入，
     * 把哨兵键的写放大压到「每用户每分钟至多一次」，空闲判定精度损失上界也只有 1 分钟。
     */
    private static final long RENEW_GRACE_SECONDS = 60;

    /**
     * 空闲窗口（秒）。非正数表示整个机制关闭（含检查与续签），回退框架原生行为。
     * 默认 30 天：桌面/多端并行场景下「半小时没碰就掉线」只惩罚真实用户，
     * 安全兜底本就由绝对有效期 + 7 天刷新票据 + 静默续期承担。
     * 由配置文件下发（flowengine.auth.idle-timeout），环境变量可覆盖。
     */
    @Value("${flowengine.auth.idle-timeout:2592000}")
    private long idleTimeoutSeconds;

    /** 机制是否启用（配置为非正数时整段短路，行为与本特性上线前完全一致） */
    public boolean isEnabled() {
        return idleTimeoutSeconds > 0;
    }

    /**
     * 校验并续签当前登录用户的空闲时钟。
     *
     * <p>必须在 {@code StpUtil.checkLogin()} 之后调用：此处假定请求已带合法 token。
     * {@code @SaIgnore} 端点（/auth/login、/auth/refresh 等）不会进入本方法，
     * 匿名续期通路不会被空闲判定误伤。</p>
     *
     * <p>键缺失有两种成因，必须区分，否则误伤：</p>
     * <ol>
     *   <li><b>真过期</b>：距上一次活动已超过窗口，TTL 到点自然蒸发；</li>
     *   <li><b>从未写入</b>：本次登录发生在哨兵机制生效之前（刚上线、Redis 被清、
     *       或该会话上线后的第一个请求）。</li>
     * </ol>
     * <p>判据用「会话创建时间」：会话年龄还没达到窗口 → 不可能是成因 1，放行并补写基线；
     * 会话创建早于「现在 - 窗口」且键不存在 → 判定空闲过期。</p>
     *
     * <p>读写间隙的并发重复请求最多少判一次过期或双写同值 TTL，无正确性影响，
     * 不值得为此引入分布式锁。</p>
     *
     * @throws NotLoginException 用户级空闲超过窗口（前端按 401 处置，可走静默续期自愈）
     */
    public void checkAndRenew() {
        if (!isEnabled()) {
            return;
        }
        LoginUser loginUser = LoginHelper.getLoginUser();
        if (loginUser == null || loginUser.getUserId() == null) {
            // 取不到用户身份（异常上下文）不误伤：本机制只在能明确定位用户时生效
            return;
        }
        String key = idleKey(loginUser);
        // 一次 TTL 读同时回答「键在不在」与「上次活动距今多久」，热路径不再多做 hasKey
        Long remaining = RedisUtils.getExpire(key);
        if (remaining == null) {
            // 先补基线再判：无论哪种成因，都要给这条时间线一个「本次活动」的起点
            touch(key);
            if (!isSessionElderThanWindow()) {
                // 成因 2：新会话没有基线属正常，放行
                return;
            }
            // 成因 1：距上一次活动已超过 idle 窗口（或 Redis 数据被清）
            log.info("[UserPresence] 用户空闲超过窗口，判定登录过期: userId={}, window={}s",
                loginUser.getUserId(), idleTimeoutSeconds);
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                NotLoginException.TOKEN_TIMEOUT, "登录状态已超时，请重新登录", null);
        }
        // 任一设备活动 → 续签整条用户级时间线（1 分钟宽限内跳过写入，压写放大）
        if (remaining < idleTimeoutSeconds - RENEW_GRACE_SECONDS) {
            touch(key);
        }
    }

    /**
     * 当前 token 的会话创建时间是否早于「现在 - 空闲窗口」。
     * 取不到创建时间时按「未超窗」处理——宁可不判过期，不误伤在线用户。
     */
    private boolean isSessionElderThanWindow() {
        try {
            long createTime = StpUtil.getTokenSession().getCreateTime();
            return createTime > 0 && System.currentTimeMillis() - createTime > idleTimeoutSeconds * 1000L;
        } catch (Exception e) {
            log.debug("[UserPresence] 读取会话创建时间失败，按未超窗处理: {}", e.getMessage());
            return false;
        }
    }

    private void touch(String key) {
        RedisUtils.setCacheObject(key, System.currentTimeMillis(), Duration.ofSeconds(idleTimeoutSeconds));
    }

    private String idleKey(LoginUser loginUser) {
        String tenantId = loginUser.getTenantId() == null ? "0" : loginUser.getTenantId();
        return IDLE_KEY_PREFIX + tenantId + ":" + loginUser.getUserId();
    }
}
