package org.flowengine.filemanager.config;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * 20260405-OnlyOffice 配置启用类
 * <p>
 * 配置开关：flowengine.filemanager.onlyoffice.enabled（默认true）
 */
@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(OnlyOfficeProperties.class)
public class OnlyOfficeConfig {

    /**
     * 20261017-chenweihua-修复启动失败：原先这个监听方法写成
     * {@code logJwtPairingState(OnlyOfficeProperties properties)}，应用启动直接失败：
     * {@code IllegalStateException: argument type mismatch}。
     * <p>
     * <b>原因</b>：{@code @EventListener} 的方法参数是<b>按位置</b>接收事件负载的，不是按类型注入。
     * 方法只有一个参数时，Spring 会把触发的事件本身传进去 ——
     * 日志里写得很直白：{@code Resolved arguments: [0] [type=ApplicationReadyEvent]}，
     * 拿 {@code ApplicationReadyEvent} 去填 {@code OnlyOfficeProperties} 形参就必然类型不匹配。
     * <p>
     * <b>修法</b>：配置项改成构造器注入，监听方法不再声明参数。
     * {@code @Configuration/@AutoConfiguration} 类由 {@code ConfigurationClassBeanDefinitionReader}
     * 注册，其 {@code ConfigurationClassBeanDefinition} 内部设了 {@code AUTOWIRE_CONSTRUCTOR}，
     * 构造器注入可用。
     */
    private final OnlyOfficeProperties properties;
    private final Environment environment;

    /**
     * 20261115-chenweihua：P0-08 源码内公开兜底密钥。与 application.yml 的 jwt-secret 兜底值一致。
     * 该值随源码公开分发，能算出任意合法签名，生产环境绝不允许停留在它上面。
     */
    private static final String PUBLIC_FALLBACK_JWT_SECRET = "flowengine-onlyoffice-jwt-default-secret";

    public OnlyOfficeConfig(OnlyOfficeProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    /**
     * 20261115-chenweihua：P0-08 生产环境密钥硬化（fail-fast）。
     * prod profile 下若 jwt-secret 仍为空或停留在公开兜底值，直接让启动失败——
     * 把「配错密钥静默可用」改成「启动即报错」，避免生产带着公开密钥运行。
     * dev/test 不受影响（application-dev.yml 已对齐真源，本地零配置照旧能跑）。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void enforceProdSecret() {
        if (!properties.isEnabled()) {
            return;
        }
        if (!environment.acceptsProfiles(Profiles.of("prod"))) {
            return;
        }
        String secret = properties.getJwtSecret();
        if (StrUtil.isBlank(secret) || PUBLIC_FALLBACK_JWT_SECRET.equals(secret)) {
            throw new IllegalStateException(
                    "[OnlyOffice][安全] 生产环境禁止使用空或公开兜底 jwt-secret。"
                    + "请通过环境变量 JWT_SECRET（或 ONLYOFFICE_JWT_SECRET）注入与 Document Server 一致的真实密钥后重启。");
        }
    }

    /**
     * 20261017-chenweihua-安全加固（N-02 可观测性）；20261018 更新为配对开关模型：
     * 启动后显式播报 OnlyOffice 的 JWT 配对状态。
     *
     * <p><b>为什么需要</b>：入站回调的 JWT 校验（N-02）原先写成
     * {@code if (onlyOfficeUtil.isTokenEnabled()) ...}，
     * 而 {@code isTokenEnabled() = enabled && isNotBlank(jwtSecret)}。
     * 本项目从未在任何生效 profile 里配置过 {@code flowengine.onlyoffice.jwt-secret}
     * （只有 {@code config/onlyoffice-example.yml} 这个示例文件里有，而 Spring Boot 不加载它），
     * 于是该守卫在真实部署里<b>恒为 false、静默失效</b>：
     * 补的校验一行都不会执行，而从日志和行为上看不出任何异常。
     *
     * <p><b>20261018 的变化</b>：{@code application.yml} 已写入
     * {@code flowengine.onlyoffice} 配置块（含带默认值的 jwt-secret），
     * 并新增 {@code require-callback-token} 把「入站是否强制校验」单独拆出来。
     * 拆开的原因是两端开关的成立条件不同 —— 后端有密钥就能签发出站 token，
     * 但回调里有没有 token 可验取决于 <b>DS 侧自己是否开启 token</b>。
     * 若沿用旧写法「有密钥就强制校验」，在 DS 未开 token 的部署上会把所有保存回调拒掉，
     * 表现为「文档编辑后存不进去」，属于用安全修复换可用性事故。
     *
     * <p><b>残余风险（需部署侧配对，非代码层）</b>：{@code require-callback-token=false} 时，
     * {@code /fe/file/office/callback} 仍受全局 Sa-Token 登录保护
     * （该路径不在 {@code security.excludes} 内），因此不是匿名可打，
     * 但<b>任意已登录用户</b>仍可伪造 {@code status=2} + 任意 {@code url}，
     * 让服务端回源下载并落盘（SSRF → 任意文件写）。
     * 把该开关置为 true 之前，请先在 Document Server 侧用同一密钥开启 token。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void logJwtPairingState() {
        if (!properties.isEnabled()) {
            return;
        }
        // 20261114-chenweihua：打印密钥指纹（sha256 前 8 位十六进制），用于和 Document Server 侧比对。
        //
        // 【为什么必须打指纹，不能只打「已配置」】
        //   此前只有在 jwt-secret 为空时才告警，「非空」一律打 info。而 application.yml 的兜底值
        //   flowengine-onlyoffice-jwt-default-secret 本身就是非空 ⇒ 密钥配错时启动日志一片绿灯，
        //   故障要到用户点开预览才暴露，且现象只是「编辑器加载出来但打不开」，无任何报错线索。
        //   典型现场（2026-11-14 实测）：
        //     DS docservice/out.log: checkJwtForConnection refused: token:invalid signature
        //   本端默认值 vs DS 的 .env 值不一致，即为此。
        // 【指纹不是密钥】sha256 取前 4 字节（32 bit），仅用于「两端是否同一份」的相等性判断，
        //   无法反推密钥；指纹相同也不代表密钥强度合格，强度仍是部署侧的事。
        // 【怎么比】DS 侧执行：
        //   docker exec onlyoffice-document-server cat /etc/onlyoffice/documentserver/local.json
        //   取 secret.browser.string，本地算一次 sha256 前 8 位，与本行日志相等即为配对成功。
        String fingerprint = fingerprint(properties.getJwtSecret());
        if (StrUtil.isBlank(properties.getJwtSecret())) {
            log.warn("[OnlyOffice][安全] 已启用但 flowengine.onlyoffice.jwt-secret 为空，"
                    + "出站不会签发 config.token，入站回调的 JWT 校验也不会执行（N-02 防护静默失效）。"
                    + "当前残余风险：该回调路径受登录保护、非匿名可打，"
                    + "但任意已登录用户可伪造回调触发服务端回源下载落盘（SSRF → 任意文件写）。"
                    + "可用环境变量 ONLYOFFICE_JWT_SECRET 配置。");
        } else if (properties.isRequireCallbackToken()) {
            log.info("[OnlyOffice][安全] jwt-secret 已配置且 require-callback-token=true，"
                    + "入站回调将强制校验 JWT。若 Document Server 侧未用同一密钥开启 token，"
                    + "保存回调会被全部拒绝。密钥指纹(sha256前8位)={}", fingerprint);
        } else {
            log.warn("[OnlyOffice][安全] jwt-secret 已配置（出站签名生效），"
                    + "但 require-callback-token=false，入站回调不做 JWT 校验。"
                    + "残余风险：任意已登录用户可伪造回调触发回源下载落盘（SSRF → 任意文件写）。"
                    + "如需关闭该风险：在 Document Server 侧用同一密钥开启 token 后，"
                    + "将 ONLYOFFICE_REQUIRE_CALLBACK_TOKEN 设为 true。密钥指纹(sha256前8位)={}", fingerprint);
        }
    }

    /**
     * 20261114-chenweihua：密钥指纹（sha256 前 4 字节 = 8 位十六进制）。
     *
     * <p>只用于两端「是不是同一份密钥」的相等性比对：不可逆、不泄露密钥本身。
     * 空值返回 {@code (空)}，与「有值但不同」在日志上仍可区分。</p>
     *
     * @param secret 密钥原文
     * @return 指纹；计算异常时返回 {@code (计算失败)}，绝不影响启动
     */
    private static String fingerprint(String secret) {
        if (StrUtil.isBlank(secret)) {
            return "(空)";
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(secret.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 4);
        } catch (Exception e) {
            // 指纹只用于排障，取不到就不该拖垮启动
            return "(计算失败)";
        }
    }
}
