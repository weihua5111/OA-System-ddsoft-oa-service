package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.application.cmd.AccessVerifyCmd;
import org.flowengine.reservation.application.cmd.CredentialIssueCmd;
import org.flowengine.reservation.api.vo.AccessVerifyResultVO;
import org.flowengine.reservation.api.vo.CredentialVO;
import org.flowengine.reservation.api.vo.QrRefreshVO;
import org.flowengine.reservation.api.vo.QrVerifyResultVO;
import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.domain.entity.FeRsvAccessLog;
import org.flowengine.reservation.domain.entity.FeRsvCredential;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.repository.FeRsvAccessLogRepository;
import org.flowengine.reservation.domain.repository.FeRsvCredentialRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Set;

/**
 * 凭证应用服务。
 * 20261007-chenweihua：P5 核心服务——签发、动态码刷新、扫码核验、门禁核验、
 * 一次性核销、撤销，全部围绕「短时效 dynamicToken + 实时状态校验 + 一次性核销」
 * 三重防伪机制。
 *
 * <p>合规基线：明文姓名/证件号绝不进入 token/qrPayload；
 * token/dynamicToken 一律 {@link SecureRandom} 生成，不含任何可推测字段。
 *
 * <p>并发正确性三处都下沉到仓储的条件更新（version+status 谓词）：
 * 换码防旧覆盖新、核销防重复、撤销幂等。应用层只负责编排与留痕。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CredentialApplicationService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int DEFAULT_REFRESH_SEC = 60;
    private static final int DYNAMIC_TOKEN_TTL_SEC = 120;

    /** 允许核验通过的状态：签发未激活也视为可用（validFrom 控制生效时间） */
    private static final Set<String> VERIFY_OK_STATUS = Set.of("issued", "active");

    /** 未配置 HMAC 密钥的告警只发一次，避免批量签发刷屏 */
    private static final java.util.concurrent.atomic.AtomicBoolean WARNED_NO_HMAC_KEY =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    private final FeRsvCredentialRepository credentialRepository;
    private final FeRsvAccessLogRepository accessLogRepository;
    private final FeRsvOrderRepository orderRepository;

    /**
     * 静态码 HMAC 签名密钥。
     *
     * <p><b>不设默认值</b>：默认写一个常量密钥等于把私钥公开在源码仓库里——
     * 部署漏配环境变量时静态码仍能正常签发（看起来一切正常），
     * 但攻击者能用同一把公开密钥自己算出合法 payload，伪造出可通行的二维码。
     * 这是「静默降级到弱密钥」，比直接报错危险得多。
     *
     * <p>缺失时的行为：动态码模式不受影响（dynamicToken 是随机数，不依赖密钥），
     * 只有静态码签发被拒，并一次性告警指出配置项名。
     */
    @Value("${reservation.credential.hmac-key:}")
    private String hmacKey;

    /** 二维码编码的访问地址前缀（扫码后浏览器打开的核验页） */
    @Value("${reservation.credential.qr-base-url:http://localhost:9527}")
    private String qrBaseUrl;

    // ------------------------------------------------------------------ 签发

    /**
     * 签发凭证（A3 订单通过审批/支付后调用）。
     *
     * <p>一个订单同时只有一张在用凭证：签发前先查旧凭证，存在则先撤销，
     * 语义是「改约/补发 = 旧证作废、新证生效」。
     */
    @Transactional(rollbackFor = Exception.class)
    public CredentialVO issue(CredentialIssueCmd cmd) {
        if (cmd == null || cmd.getOrderId() == null) {
            throw new ServiceException("签发凭证必须指定订单");
        }
        if (cmd.getValidFrom() != null && cmd.getValidTo() != null && cmd.getValidFrom().isAfter(cmd.getValidTo())) {
            throw new ServiceException("凭证生效时间不能晚于失效时间");
        }

        // 旧证作废：幂等，旧证已撤销/已核销时 revoke 内部直接放过
        FeRsvCredential old = credentialRepository.selectByOrder(cmd.getOrderId());
        if (old != null && VERIFY_OK_STATUS.contains(old.getStatus())) {
            // 带 version：并发补发时后一个请求拿着自己读到的 version 提交，
            // 影响 0 行说明前一个请求已经撤销过了，按幂等放过
            credentialRepository.revoke(old.getId(), "manual", cmd.getIssuerId(), old.getVersion());
        }

        String qrMode = "static_inline".equals(cmd.getQrMode()) ? "static_inline" : "dynamic";
        String consumeMode = "auto".equals(cmd.getConsumeMode()) ? "auto" : "once";

        // 20261007-chenweihua：手写 SQL 绕过了 MP 的 ASSIGN_ID 自动发号，
        // id/version/del_flag 必须显式赋值——它们是 NOT NULL 列，
        // 显式 NULL 会击穿 DDL DEFAULT（审计修复：原实现直接插 NULL 必炸）
        FeRsvCredential c = new FeRsvCredential()
                .setId(IdWorker.getId())
                .setVersion(0)
                .setDelFlag("0")
                .setCreateTime(LocalDateTime.now())
                .setUpdateTime(LocalDateTime.now())
                .setOrderId(cmd.getOrderId())
                .setCredentialType(cmd.getCredentialType() == null ? "visitor_pass" : cmd.getCredentialType())
                .setToken(randomHex(32))
                .setQrMode(qrMode)
                .setConsumeMode(consumeMode)
                .setSingleUse("once".equals(consumeMode) ? "1" : "0")
                .setZones(cmd.getZones())
                .setBindGateId(cmd.getBindGateId())
                .setDynamicRefreshSec(cmd.getDynamicRefreshSec() == null || cmd.getDynamicRefreshSec() < 10
                        ? DEFAULT_REFRESH_SEC : cmd.getDynamicRefreshSec())
                .setValidFrom(cmd.getValidFrom())
                .setValidTo(cmd.getValidTo())
                .setIssuerId(cmd.getIssuerId())
                .setStatus("active");

        if ("dynamic".equals(qrMode)) {
            rotateFields(c, LocalDateTime.now());
        } else {
            // 静态模式：内容 = HMAC(orderId|token|validTo|zones)，短时效字段留空。
            // 密钥缺失时拒绝签发而不是用内置默认密钥——见 hmacKey 字段注释
            c.setQrPayload(hmac(payloadBase(c.getToken(), cmd.getOrderId(), cmd.getValidTo(), cmd.getZones())));
            c.setQrUrl(qrBaseUrl + "/reservation/access-verify?payload=" + c.getQrPayload());
        }

        credentialRepository.insert(c);
        log.info("凭证已签发 orderId={} type={} mode={}", cmd.getOrderId(), c.getCredentialType(), qrMode);
        return toVO(c);
    }

    // -------------------------------------------------------------- 查询/换码

    /** 按订单取在用凭证（订单详情/凭证页展示）：仅申请人本人或持查询权限的管理端可见 */
    public CredentialVO getByOrder(Long orderId) {
        assertHolder(orderId);
        FeRsvCredential c = credentialRepository.selectByOrder(orderId);
        return c == null ? null : toVO(c);
    }

    /**
     * 凭证归属校验：超管/持 reservation:order:query 的管理端放行，否则须为订单申请人本人。
     * 防止按 orderId 枚举读取他人凭证（含二维码 URL/动态令牌）。
     */
    private void assertHolder(Long orderId) {
        if (orderId == null) {
            throw new ServiceException("订单ID不能为空");
        }
        FeRsvOrder order = orderRepository.selectById(orderId);
        if (order == null) {
            throw new ServiceException("预约单不存在");
        }
        Long currentUser = LoginHelper.getUserId();
        if (LoginHelper.isSuperAdmin() || StpUtil.hasPermission("reservation:order:query")
                || (currentUser != null && currentUser.equals(order.getApplicantUserId()))) {
            return;
        }
        throw new ServiceException("无权查看该订单凭证");
    }

    /**
     * 刷新动态码（前端凭证页定时/手动调用）。
     *
     * <p>乐观锁换码：影响行数 0 说明并发窗口内凭证状态已变（被核销/撤销/换过码），
     * 重读最新状态再判断——最多重试 3 次，仍失败则按当前状态给出明确报错。
     */
    @Transactional(rollbackFor = Exception.class)
    public QrRefreshVO refreshDynamicToken(Long orderId) {
        assertHolder(orderId);
        for (int i = 0; i < 3; i++) {
            FeRsvCredential c = credentialRepository.selectByOrder(orderId);
            if (c == null) {
                throw new ServiceException("该订单还没有可用的通行凭证");
            }
            if (!VERIFY_OK_STATUS.contains(c.getStatus())) {
                throw new ServiceException("凭证当前状态为 " + c.getStatus() + "，无法刷新动态码");
            }
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime expireAt = now.plusSeconds(DYNAMIC_TOKEN_TTL_SEC);
            // 审计修复：换码必须同步重写 qrUrl——二维码编码的就是动态令牌，
            // URL 不更新的话扫码拿到的是已作废的旧 token，动态码机制整体失联
            String newToken = randomHex(32);
            int rows = credentialRepository.rotateDynamicToken(c.getId(), c.getVersion(),
                    newToken, qrBaseUrl + "/reservation/qr/" + newToken, expireAt);
            if (rows > 0) {
                QrRefreshVO vo = new QrRefreshVO();
                vo.setDynamicToken(newToken);
                vo.setQrUrl(qrBaseUrl + "/reservation/qr/" + newToken);
                vo.setQrExpireAt(expireAt.format(DATETIME));
                return vo;
            }
        }
        throw new ServiceException("动态码刷新冲突，请稍后重试");
    }

    // ------------------------------------------------------------------ 核验

    /**
     * 扫码落地页核验（匿名 GET /reservation/qr/{dynamicToken}，不核销）。
     * 核验端展示凭证是否有效；真正核销走 {@link #accessVerify}。
     */
    public QrVerifyResultVO verifyQr(String dynamicToken) {
        QrVerifyResultVO vo = new QrVerifyResultVO();
        FeRsvCredential c = dynamicToken == null ? null : credentialRepository.selectByDynamicToken(dynamicToken);
        if (c == null) {
            vo.setValid(false);
            vo.setReason("invalid");
            return vo;
        }
        vo.setOrderId(String.valueOf(c.getOrderId()));
        vo.setCredentialType(c.getCredentialType());
        vo.setZones(c.getZones());
        vo.setValidTo(c.getValidTo() == null ? null : c.getValidTo().format(DATETIME));
        vo.setConsumed("used".equalsIgnoreCase(c.getStatus()));
        String reason = rejectReason(c, c.getBindGateId(), LocalDateTime.now());
        if (reason == null) {
            vo.setValid(true);
        } else {
            vo.setValid(false);
            vo.setReason(reason);
        }
        return vo;
    }

    /**
     * 门禁核验（匿名 POST /reservation/access/verify）。
     *
     * <p>无论放行还是拒绝都写 access_log：拒绝记录是风控与疏散清点的基础，
     * 只记放行等于丢掉一半证据链。
     *
     * <p>已知缺口：verifyMode=idcard 时本期无法匹配（黑名单/证件绑定依赖
     * fe_rsv_external_applicant 的扩展字段，暂缺），一律拒绝 not_found 并留痕。
     */
    @Transactional(rollbackFor = Exception.class)
    public AccessVerifyResultVO accessVerify(AccessVerifyCmd cmd) {
        LocalDateTime now = LocalDateTime.now();
        Long gateId = cmd.getGateId();
        // 契约归一：外部设备可能传 'id_card'，统一为冻结枚举 'idcard'
        String mode = cmd.getVerifyMode() == null ? "qrcode"
                : ("id_card".equalsIgnoreCase(cmd.getVerifyMode()) ? "idcard" : cmd.getVerifyMode());

        AccessVerifyResultVO vo = new AccessVerifyResultVO();
        FeRsvCredential c = locate(cmd);
        String reason;
        if (c == null) {
            reason = "invalid";
        } else {
            reason = rejectReason(c, gateId, now);
            // traceOnly（出场核验）不改变凭证状态：入场时一次性凭证已核销成 used，
            // 出场要确认的是「确实是从这个闸机出去的」，不是再核销一次。
            // 走默认路径会被上面的 used -> reused 拦下，访客进得去出不来。
            // 因此核销分支整段跳过，但 used 状态本身仍要放行（出场凭证本就已是 used）。
            boolean traceOnly = Boolean.TRUE.equals(cmd.getTraceOnly());
            if (traceOnly && "reused".equals(reason)) {
                reason = null;
            }
            if (reason == null && !traceOnly && "once".equals(c.getConsumeMode())) {
                // 一次性核销：条件更新影响行数 0 说明并发窗口内状态已变（被核销/被换码）。
                // 重读后重试一次：若是换码并发则用最新 version 补核销；
                // 若已被核销或失效，重读出的状态给出准确 reason，不武断报 reused
                for (int attempt = 0; attempt < 2; attempt++) {
                    if (credentialRepository.consumeOnce(c.getId(), gateId, c.getVersion()) > 0) {
                        c.setStatus("used").setUsedTime(now).setUsedGateId(gateId);
                        break;
                    }
                    FeRsvCredential latest = credentialRepository.selectById(c.getId());
                    c = latest == null ? c : latest;
                    reason = rejectReason(c, gateId, now);
                    if (reason != null) {
                        break;
                    }
                }
                // 兕底：两次重试仍未核销且状态仍有效（极端并发），不放行——
                // 一次性凭证「放行但未核销」是安全漏洞，宁可让访客重扫
                if (reason == null && !"used".equals(c.getStatus())) {
                    reason = "conflict";
                }
            }
        }
        logAccess(c, cmd, gateId, mode, reason == null ? "allow" : "reject", reason, now);

        vo.setAllow(reason == null);
        vo.setReason(reason == null ? "PASS" : readable(reason));
        vo.setZones(c == null ? null : c.getZones());
        vo.setOrderId(c == null ? null : String.valueOf(c.getOrderId()));
        return vo;
    }

    /**
     * 核销（匿名 POST /reservation/access/checkout，闸机出场扫码）。
     *
     * <p><b>只留痕不改状态</b>：入场核验时一次性凭证已经核销成 used，
     * 出场是「确认这个人确实是从这个闸机出去的」，属于逆向确认而非再次消费。
     * 若走默认核销路径，used 状态会被判成 reused 而拒绝——访客进得去出不来。
     * 这里打开 traceOnly：写access_log 留痕、凭证状态不动。
     */
    /** 兼容旧调用：不带终端 IP 的出场留痕。 */
    @Transactional(rollbackFor = Exception.class)
    public AccessVerifyResultVO checkout(Long orderId, Long gateId) {
        return checkout(orderId, gateId, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public AccessVerifyResultVO checkout(Long orderId, Long gateId, String deviceIp) {
        AccessVerifyCmd cmd = new AccessVerifyCmd();
        cmd.setGateId(gateId);
        cmd.setVerifyMode("qrcode");
        cmd.setTraceOnly(true);
        cmd.setDeviceIp(deviceIp);
        FeRsvCredential c = credentialRepository.selectByOrder(orderId);
        if (c != null) {
            cmd.setToken(c.getToken());
        }
        return accessVerify(cmd);
    }

    /** 撤销（取消/改约/人工）。幂等：已撤销直接成功 */
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long orderId, String reason, Long updateBy) {
        FeRsvCredential c = credentialRepository.selectByOrder(orderId);
        if (c != null && VERIFY_OK_STATUS.contains(c.getStatus())) {
            credentialRepository.revoke(c.getId(), reason == null ? "manual" : reason,
                    updateBy, c.getVersion());
        }
    }

    // ------------------------------------------------------------------ 内部

    /**
     * 按输入定位凭证。
     * 审计修复：核验端扫到的内容可能是二维码编码的完整落地页 URL
     * （{base}/reservation/qr/{dynamicToken}），不能直接当 token 查——
     * 先剥离 URL 取末段，再按 dynamicToken / token 双通道尝试。
     */
    private FeRsvCredential locate(AccessVerifyCmd cmd) {
        String dynamicToken = cmd.getDynamicToken();
        String token = cmd.getToken();
        String raw = dynamicToken == null || dynamicToken.isBlank() ? token : dynamicToken;
        if (raw == null || raw.isBlank()) {
            return null;
        }
        raw = raw.trim();
        if (raw.contains("/reservation/qr/")) {
            raw = raw.substring(raw.lastIndexOf('/') + 1);
            if (raw.isBlank()) {
                return null;
            }
        }
        FeRsvCredential byDynamic = credentialRepository.selectByDynamicToken(raw);
        return byDynamic != null ? byDynamic : credentialRepository.selectByToken(raw);
    }

    /**
     * 实时状态校验。返回 null 表示可放行，否则为机读原因码。
     * 注意顺序：先判状态（终态不可逆），再判时间窗，再判门禁绑定——
     * 拒绝原因取「最先命中」的，核验端展示最直接的原因。
     */
    private String rejectReason(FeRsvCredential c, Long gateId, LocalDateTime now) {
        if (!VERIFY_OK_STATUS.contains(c.getStatus())) {
            return switch (c.getStatus()) {
                case "revoked" -> "revoked";
                case "used" -> "reused";
                case "expired" -> "expired";
                default -> "invalid";
            };
        }
        if (c.getValidFrom() != null && now.isBefore(c.getValidFrom())) {
            return "not_active";
        }
        if (c.getValidTo() != null && now.isAfter(c.getValidTo())) {
            return "expired";
        }
        if (c.getBindGateId() != null && gateId != null && !c.getBindGateId().equals(gateId)) {
            return "wrong_gate";
        }
        return null;
    }

    /** 全量留痕：放行与拒绝都写 */
    private void logAccess(FeRsvCredential c, AccessVerifyCmd cmd, Long gateId, String mode,
                           String result, String reason, LocalDateTime now) {
        FeRsvAccessLog entry = new FeRsvAccessLog()
                .setCredentialId(c == null ? null : c.getId())
                .setOrderId(c == null ? null : c.getOrderId())
                .setVerifyMode(mode)
                .setGateId(gateId)
                .setVerifyTime(now)
                .setDeviceIp(cmd.getDeviceIp())
                .setResult(result)
                .setReason(reason);
        accessLogRepository.insert(entry);
    }

    /** 动态模式下生成新 dynamicToken 并编码 qrUrl */
    private void rotateFields(FeRsvCredential c, LocalDateTime now) {
        c.setDynamicToken(randomHex(32));
        c.setQrExpireAt(now.plusSeconds(DYNAMIC_TOKEN_TTL_SEC));
        c.setQrUrl(qrBaseUrl + "/reservation/qr/" + c.getDynamicToken());
    }

    private CredentialVO toVO(FeRsvCredential c) {
        CredentialVO vo = new CredentialVO();
        vo.setOrderId(String.valueOf(c.getOrderId()));
        vo.setCredentialType(c.getCredentialType());
        vo.setQrMode(c.getQrMode());
        vo.setQrUrl(c.getQrUrl());
        vo.setQrToken(c.getToken());
        vo.setQrExpireAt(c.getQrExpireAt() == null ? null : c.getQrExpireAt().format(DATETIME));
        vo.setDynamicRefreshSec(c.getDynamicRefreshSec());
        vo.setValidFrom(c.getValidFrom() == null ? null : c.getValidFrom().format(DATETIME));
        vo.setValidTo(c.getValidTo() == null ? null : c.getValidTo().format(DATETIME));
        vo.setStatus(c.getStatus());
        return vo;
    }

    private static String readable(String reason) {
        return switch (reason) {
            case "PASS" -> "放行";
            case "expired" -> "凭证已过期";
            case "revoked" -> "凭证已撤销";
            case "wrong_gate" -> "凭证不适用于该门禁点";
            case "reused" -> "一次性凭证已被使用";
            case "not_active" -> "凭证尚未生效";
            case "invalid" -> "凭证无效或不存在";
            case "conflict" -> "核验冲突，请重新扫码";
            default -> "核验未通过：" + reason;
        };
    }

    private static String payloadBase(String token, Long orderId, LocalDateTime validTo, String zones) {
        return token + "|" + orderId + "|" + (validTo == null ? "-" : validTo) + "|" + (zones == null ? "-" : zones);
    }

    /** HMAC-SHA256，十六进制小写。密钥来自配置 */
    private String hmac(String data) {
        if (hmacKey == null || hmacKey.isBlank()) {
            // 一次性告警：批量签发时每条都打会把真正的信息淹没
            if (WARNED_NO_HMAC_KEY.compareAndSet(false, true)) {
                log.warn("未配置 reservation.credential.hmac-key，静态码凭证将无法签发。"
                        + "动态码不受影响。请在部署配置中补上该项。");
            }
            throw new ServiceException("静态码凭证未配置签名密钥，无法签发；"
                    + "可改用动态码模式（qrMode=dynamic）");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new ServiceException("凭证签名失败", e);
        }
    }

    private static String randomHex(int bytes) {
        byte[] buf = new byte[bytes];
        RANDOM.nextBytes(buf);
        return HexFormat.of().formatHex(buf);
    }
}
