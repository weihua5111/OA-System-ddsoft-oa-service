package org.flowengine.reservation.application.service;

import cn.dev33.satoken.SaManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.ExternalOrderVO;
import org.flowengine.reservation.application.cmd.ExternalApplyCmd;
import org.flowengine.reservation.application.cmd.OrderSubmitCmd;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvExternalApplicant;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.repository.FeRsvExternalApplicantRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.valueobject.DataScopeFilter;
import org.flowengine.reservation.domain.valueobject.OrderPageQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 外部人员应用服务（P3-4）。
 * 20261007-chenweihua：非员工用「手机号 + 短信验证码」免登进入预约门户，
 * 这条链路与内部员工的登录态完全隔离。
 *
 * <p><b>为什么外部人员绝不进 sys_user</b>：一旦进组织架构，他会出现在通讯录、可被派单、
 * 可被加入工作流，清理成本极高且会产生数据泄漏。手机号就是他在这套系统里的唯一身份，
 * 因此查询、归属校验、限制名单全部以 mobile 为键。
 *
 * <p><b>验证码存哪里</b>：存 Sa-Token 的 Dao（项目已配 Redis 或本地缓存，随部署方式自动选择），
 * 不新建一张验证码表——验证码的生命周期是分钟级，落库既无查询价值又会产生大量垃圾行，
 * 且过期清理还得另写定时任务。
 *
 * <p><b>本期不接短信通道</b>：通道选择与签名属配置域，重复实现会让「短信签名用哪个」
 * 出现两个答案。验证码以 INFO 日志输出，联调期从日志取；上线前由通知通道接管。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExternalApplicationService {

    /** 验证码有效期：5 分钟，与业界通行口径一致（足够输入，又不足以被暴力枚举） */
    private static final long CODE_TTL_SECONDS = 300L;

    /** 免登令牌有效期：7 天，覆盖外部人员「约一次、几天后来看凭证」的完整周期 */
    private static final long TOKEN_TTL_SECONDS = 7 * 24 * 3600L;

    private static final String CODE_KEY_PREFIX = "rsv:ext:code:";
    /** 发码频控：同手机号 60 秒内只允许发一次（匿名接口，防短信成本被刷） */
    private static final String CODE_SEND_LIMIT_PREFIX = "rsv:ext:code-limit:";
    private static final long CODE_SEND_INTERVAL_SECONDS = 60L;
    /** 验证码最大尝试次数：6 位码在 5 分钟 TTL 内可被暴力枚举，超过即作废 */
    private static final String CODE_ATTEMPT_PREFIX = "rsv:ext:code-attempt:";
    private static final int CODE_MAX_ATTEMPTS = 5;
    private static final String TOKEN_KEY_PREFIX = "rsv:ext:token:";

    /** 中国大陆手机号：1 开头 11 位。不做更细的号段校验，避免新号段上线后把真实用户挡在门外 */
    private static final Pattern MOBILE_PATTERN = Pattern.compile("^1\\d{10}$");

    /**
     * 20261018-chenweihua-安全整改（L-7）：验证码属一次性凭据，必须用密码学安全的随机源。
     *
     * <p>{@code Math.random()} 是线性同余发生器：拿到若干次输出即可推算后续值，
     * 而发码接口 {@code /reservation/external/send-code} 是 {@code @SaIgnore} 匿名可达的，
     * 攻击者可以自由采样自行生成的码，把输出序列凑成攻击者侧的观测样本。
     * 用 {@link SecureRandom} 后不存在可推算性。</p>
     */
    private static final SecureRandom CODE_RANDOM = new SecureRandom();

    private final FeRsvExternalApplicantRepository applicantRepository;
    private final FeRsvOrderRepository orderRepository;
    private final OrderApplicationService orderApplicationService;

    /**
     * 发送验证码。
     *
     * @param mobile 手机号
     */
    public void sendCode(String mobile) {
        String normalized = requireMobile(mobile);
        // 20261007-chenweihua 审计修复：匿名发码接口原先无频控，可被脚本刷爆
        //（本期无短信通道只是日志刷屏，接通通道后就是真金白银的短信费）。
        String recent = SaManager.getSaTokenDao().get(CODE_SEND_LIMIT_PREFIX + normalized);
        if (recent != null) {
            throw new ServiceException("发送太频繁，请 1 分钟后再试");
        }
        SaManager.getSaTokenDao().set(CODE_SEND_LIMIT_PREFIX + normalized, "1",
            CODE_SEND_INTERVAL_SECONDS);
        String code = String.valueOf(CODE_RANDOM.nextInt(900_000) + 100_000);
        SaManager.getSaTokenDao().set(CODE_KEY_PREFIX + normalized, code, CODE_TTL_SECONDS);
        // 20261018-chenweihua-安全整改：验证码属一次性凭据，此前明文入日志，
        // 任何有日志读权限的人可直接拿去调 /reservation/external/login 冒用身份。
        // 联调期确需取值时走 debug + 手机号脱敏，生产默认 info 不会落盘明文。
        log.debug("外部人员验证码已生成 mobile={} codeLen={}（未接短信通道，接通后本行应删除）",
            maskMobile(normalized), code.length());
    }

    /**
     * 验证码登录。
     *
     * @param mobile 手机号
     * @param code   验证码
     * @return 免登令牌
     */
    @Transactional(rollbackFor = Exception.class)
    public String login(String mobile, String code) {
        String normalized = requireMobile(mobile);
        if (StringUtils.isBlank(code)) {
            throw new ServiceException("请输入验证码");
        }
        String cached = SaManager.getSaTokenDao().get(CODE_KEY_PREFIX + normalized);
        if (StringUtils.isBlank(cached)) {
            throw new ServiceException("验证码已过期，请重新获取");
        }
        if (!cached.equals(code.trim())) {
            // 校验失败不立即删除验证码：删掉会让输错一次的用户必须重新发短信，
            // 而短信有成本且可能被运营商限流。20261007-chenweihua 审计修复：
            // 但「不删除」叠加无尝试上限时，6 位码在 TTL 内可被纯暴力枚举
            //（10^5~10^6 空间，匿名接口可脚本化），故加失败计数，超限即作废。
            String attemptRaw = SaManager.getSaTokenDao().get(CODE_ATTEMPT_PREFIX + normalized);
            int attempts = attemptRaw == null ? 1 : Integer.parseInt(attemptRaw) + 1;
            if (attempts >= CODE_MAX_ATTEMPTS) {
                SaManager.getSaTokenDao().delete(CODE_KEY_PREFIX + normalized);
                SaManager.getSaTokenDao().delete(CODE_ATTEMPT_PREFIX + normalized);
                throw new ServiceException("错误次数过多，验证码已失效，请重新获取");
            }
            SaManager.getSaTokenDao().set(CODE_ATTEMPT_PREFIX + normalized,
                String.valueOf(attempts), CODE_TTL_SECONDS);
            throw new ServiceException("验证码不正确，请重新输入");
        }
        SaManager.getSaTokenDao().delete(CODE_KEY_PREFIX + normalized);
        SaManager.getSaTokenDao().delete(CODE_ATTEMPT_PREFIX + normalized);

        upsertApplicant(normalized);
        String token = UUID.randomUUID().toString().replace("-", "");
        SaManager.getSaTokenDao().set(TOKEN_KEY_PREFIX + token, normalized, TOKEN_TTL_SECONDS);
        log.info("外部人员登录成功 mobile={}", maskMobile(normalized));
        return token;
    }

    /**
     * 外部人员提交预约。
     *
     * @param cmd 外部预约入参
     * @return 订单主键
     */
    @Transactional(rollbackFor = Exception.class)
    public String apply(ExternalApplyCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("预约信息不能为空");
        }
        String normalized = requireMobile(cmd.mobile());
        verifyCode(normalized, cmd.code());
        FeRsvExternalApplicant applicant = upsertApplicant(normalized);
        if (StringUtils.isNotBlank(cmd.name())) {
            applicant.setName(cmd.name());
        }
        if (StringUtils.isNotBlank(cmd.company())) {
            applicant.setCompany(cmd.company());
        }
        applicantRepository.update(applicant);

        OrderSubmitCmd submit = new OrderSubmitCmd(cmd.serviceId(), null, cmd.slotId(), null, null,
            cmd.startTime(), cmd.endTime(), cmd.quantity(), cmd.applyData(), normalized,
            StringUtils.isBlank(applicant.getName()) ? cmd.name() : applicant.getName(),
            applicant.getId(), "portal");
        return orderApplicationService.submit(submit);
    }

    /**
     * 外部人员查自己的单。
     *
     * <p><b>20261007-chenweihua 修正（安全）</b>：令牌由「可选」改为「必填」。
     * 原实现只在调用方主动带 token 时才校验，而前端调本接口时并不带 token，
     * 等于把「输入任意手机号即可拉到该号码名下全部预约」暴露成公开接口——
     * 手机号是有限枚举空间（11 位数字），可被批量探测，属于典型的越权遍历（IDOR/BOLA）。
     * 「只返回该手机号名下的单」不能算归属校验，它只是过滤条件，过滤条件本身不证明身份。
     *
     * <p>改必填不增加联调成本：{@link #login} 已经把 token 返回给调用方，
     * 前端在登录成功时留存、查询时回传即可。这是对冻结契约的收紧，
     * 手册 §1.4 的入参列写的是 {@code mobile}，token 作为「登录态」属于同一入口的既有语义。
     *
     * @param mobile 手机号
     * @param token  登录令牌，必填
     * @return 订单列表
     */
    public List<ExternalOrderVO> orders(String mobile, String token) {
        String normalized = requireMobile(mobile);
        if (StringUtils.isBlank(token)) {
            throw new ServiceException("登录状态已失效，请重新验证手机号");
        }
        String bound = SaManager.getSaTokenDao().get(TOKEN_KEY_PREFIX + token.trim());
        if (StringUtils.isBlank(bound) || !bound.equals(normalized)) {
            // 令牌不存在 / 已过期 / 属于另一个手机号，三种情况给同一提示：
            // 区分提示会让攻击者据此判断「这个号有没有单」
            throw new ServiceException("登录状态已失效，请重新验证手机号");
        }
        OrderPageQuery query = OrderPageQuery.builder()
            .applicantPhone(normalized)
            .dataScope(DataScopeFilter.all())
            .build();
        PageResult<FeRsvOrder> result = orderRepository.selectPage(query, 1, 100);
        List<ExternalOrderVO> rows = new ArrayList<>(result.getRows().size());
        for (FeRsvOrder order : result.getRows()) {
            rows.add(toExternalVO(order));
        }
        return rows;
    }

    // ================================================================== 内部

    private FeRsvExternalApplicant upsertApplicant(String mobile) {
        FeRsvExternalApplicant applicant = applicantRepository.selectByMobile(mobile);
        if (applicant != null) {
            return applicant;
        }
        applicant = new FeRsvExternalApplicant()
            .setMobile(mobile)
            .setIdType("id_card")
            .setSource("portal")
            .setStatus("0")
            .setDelFlag("0")
            .setCreateTime(LocalDateTime.now());
        applicantRepository.insert(applicant);
        log.info("外部申请人已建档 mobile={} id={}", maskMobile(mobile), applicant.getId());
        return applicant;
    }

    private void verifyCode(String mobile, String code) {
        if (StringUtils.isBlank(code)) {
            throw new ServiceException("请输入验证码");
        }
        String cached = SaManager.getSaTokenDao().get(CODE_KEY_PREFIX + mobile);
        if (StringUtils.isBlank(cached) || !cached.equals(code.trim())) {
            throw new ServiceException("验证码不正确或已过期，请重新获取");
        }
        SaManager.getSaTokenDao().delete(CODE_KEY_PREFIX + mobile);
    }

    /**
     * 只返回外部人员该看的信息。
     * 20261007-chenweihua：免登接口没有登录态可依据做字段级裁剪，
     * 只能靠「返回结构本身就不含内部信息」来保证不越权——因此这里刻意不返回
     * 部门、派单人、内部备注、轨迹与操作人。
     */
    private ExternalOrderVO toExternalVO(FeRsvOrder order) {
        ExternalOrderVO vo = new ExternalOrderVO();
        vo.setId(String.valueOf(order.getId()));
        vo.setOrderNo(order.getOrderNo());
        vo.setBizForm(order.getBizForm());
        vo.setStatus(order.getStatus());
        vo.setServiceName(order.getServiceNameSnapshot());
        vo.setSlotTime(order.getStartTime());
        return vo;
    }

    private String requireMobile(String mobile) {
        String normalized = StringUtils.trim(mobile);
        if (StringUtils.isBlank(normalized) || !MOBILE_PATTERN.matcher(normalized).matches()) {
            throw new ServiceException("请输入正确的手机号");
        }
        return normalized;
    }

    /** 日志脱敏：验证码日志必须能定位到人，但不能把完整手机号写进日志 */
    private String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 7) {
            return "***";
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }
}
