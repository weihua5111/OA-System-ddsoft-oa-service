package org.flowengine.admin.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 弱默认密钥自检（启动期执行）。
 *
 * <p>【检查什么】仓库里所有敏感项都写成 {@code ${ENV:默认值}}：本地开箱即用是对的，
 * 但默认值随源码公开分发，等于「已经泄露的密钥」。其中三项的后果不是信息泄露而是直接接管：
 * <ul>
 *   <li>{@code sa-token.jwt-secret-key} —— 登录态 JWT 的签名密钥。拿到它可离线签发
 *       任意 loginId（含超管）的合法 token，属<b>完全认证绕过</b>；</li>
 *   <li>{@code flowengine.preview.token-secret} —— 文件下载通道的 HMAC 验签密钥，
 *       且该通道有 sign 即优先验签、不查登录态，拿到它可<b>匿名下载文件中心内任意文件</b>；</li>
 *   <li>{@code oss.access-secret} —— 临时访问 URL 的签名密钥，可伪造任意文件的下载签名。</li>
 *   <li>{@code flowengine.workai.embed-token-secret} —— 页面嵌入令牌的 HMAC 签名密钥，
 *       而 {@code AiOpenAppService.verifyEmbedToken} 直接信任载荷里的 userId / tenantId，
 *       拿到它可<b>冒充任意用户与租户</b>调用 AI 能力，同属认证绕过。</li>
 * </ul>
 *
 * <p>【口令类为什么不再比对字面量】数据库与 Actuator 口令的旧默认值曾被硬编码在本类里，
 * 而配置侧的默认值后来改成了真实口令，导致自检清单与实际配置漂移——即使开启严格模式也检测不到。
 * 因此这两项改为检测「运维是否注入了环境变量」：环境变量存在即视为已接管，
 * 既消除漂移，也避免把真实口令再抄进源码。
 *
 * <p>【默认 fail-fast，按配置显式区分而非 profile】{@code OfficeDownloadSigner} 遇到公开兜底密钥会直接拒启，
 * 本类与之保持一致（开关见 application.yml 的 {@code flowengine.security.enforce-secrets}）。
 * prod 与其他 profile 默认 true，自检不通过就拒绝启动；dev profile 在 application-dev.yml
 * 显式覆盖为 false，用公开兜底密钥开箱即用。上次审计的问题在于「按 profile 名推断是否生产」
 * 会把照上手文档用 dev 部署的实例放过，故改为显式开关：是否强制由配置决定，dev 的例外写在本类能读到的配置里。
 * 隔离演示环境可设 {@code FLOWENGINE_ENFORCE_SECRETS=false} 降级为日志留痕。
 *
 * <p>【为什么放在启动期而不是首次请求】全局开了 {@code spring.main.lazy-initialization=true}，
 * 若把自检挂在业务 bean 上会退化成「跑起来才发现」；配合下面的 {@code @Lazy(false)}，
 * 自检固定在启动阶段执行一次，运维翻启动日志即可看到全部弱配置项。
 */
@Configuration
// 懒加载下 @PostConstruct 会推迟到「首次有人注入本 bean」才执行——而没有任何业务代码依赖它，
// 等于自检永远不触发。显式 @Lazy(false) 强制启动期实例化。
@Lazy(false)
public class ProdSecretGuard {

    private static final Logger log = LoggerFactory.getLogger(ProdSecretGuard.class);

    /** Sa-Token JWT 签名密钥在仓库中的默认值（application.yml / application-prod.yml 各一份，都要认） */
    private static final List<String> DEFAULT_JWT_SECRETS = List.of(
            "flowengine-dev-secret-key-2026-at-least-32-chars-long",
            "prod-jwt-secret-key-change-in-production");

    /** 文件下载签名密钥在仓库中的默认值 */
    private static final String DEFAULT_PREVIEW_TOKEN_SECRET = "flowengine-preview-local-dev-only";

    /** OSS 临时 URL 签名密钥在仓库中的默认值 */
    private static final String DEFAULT_OSS_ACCESS_SECRET = "flowengine-default-oss-secret";

    /** 数据库口令：只认运维是否注入环境变量，不再比对随配置漂移的字面默认值 */
    private static final List<String> DB_PASSWORD_ENV_KEYS =
            List.of("SPRING_DATASOURCE_PASSWORD", "DB_PASSWORD");

    /** Actuator BasicAuth 口令：dev 与 prod 使用不同环境变量名，两者任一注入即可 */
    private static final List<String> ACTUATOR_PASSWORD_ENV_KEYS =
            List.of("ACTUATOR_BASIC_PASSWORD", "SPRING_BOOT_ADMIN_PASSWORD", "MONITOR_PASSWORD");

    /** Actuator 口令的配置兜底值：环境变量检查之外再比对字面量，防止两处口径漂移 */
    private static final List<String> DEFAULT_ACTUATOR_PASSWORDS =
            List.of("flowengine-actuator-local-dev-only");

    /** OnlyOffice 回调验签密钥在仓库中的默认值：通用段与 prod 段各有一份 */
    private static final List<String> DEFAULT_ONLYOFFICE_JWT_SECRETS = List.of(
            "flowengine-onlyoffice-jwt-default-secret",
            "FlowEngine-OA-OnlyOffice-JWT-2026");

    /**
     * 页面嵌入令牌签名密钥在仓库中的默认值（application.yml 的
     * {@code flowengine.workai.embed-token-secret}）。
     *
     * <p>后果等级与 jwt 同级：{@code AiOpenAppService.verifyEmbedToken} 直接信任令牌载荷里的
     * userId / tenantId 并据此构造 {@code AiContext}，拿到该默认值即可冒充任意用户、任意租户
     * 调用 AI 能力，等同认证绕过。注意它与 {@code flowengine.workai.ai-secret} 是两回事——
     * 后者用于 API Key 落库加密，刻意不给默认值（未配置即拒绝加密），因此不在本自检范围内。
     */
    private static final String DEFAULT_WORKAI_EMBED_TOKEN_SECRET = "flowengine-workai-embed-default-secret";

    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @Value("${sa-token.jwt-secret-key:}")
    private String jwtSecretKey;

    @Value("${flowengine.preview.token-secret:}")
    private String previewTokenSecret;

    @Value("${oss.access-secret:}")
    private String ossAccessSecret;

    @Value("${flowengine.onlyoffice.jwt-secret:}")
    private String onlyofficeJwtSecret;

    @Value("${flowengine.workai.embed-token-secret:}")
    private String workaiEmbedTokenSecret;

    @Value("${spring.boot.admin.client.password:}")
    private String actuatorPassword;

    /** 用于判断口令类配置是否由运维通过环境变量显式接管 */
    private final Environment environment;

    public ProdSecretGuard(Environment environment) {
        this.environment = environment;
    }

    /**
     * fail-fast 开关：默认 true（prod 等），dev 在配置里覆盖为 false；false 时只留日志。
     *
     * <p>主键是 {@code flowengine.security.enforce-secrets}，由 application.yml 接住
     * {@code FLOWENGINE_ENFORCE_SECRETS}。嵌套的默认值是旧键
     * {@code flowengine.security.strict-prod-secrets}（接住 {@code SECURITY_STRICT_PROD_SECRETS}），
     * 保证已有部署只设置旧环境变量时行为不变；新键显式设置时优先。
     * （这里刻意不用嵌套占位符去直接读环境变量：本类用的是 {@code @Value}，
     * relaxed binding 只对 {@code @ConfigurationProperties} 生效，
     * 环境变量必须由 yml 显式接住才可靠。）
     *
     * <p>键前缀刻意用 {@code flowengine.security.*} 而不是 {@code security.*}：
     * 后者已被 {@code SecurityProperties}（{@code @ConfigurationProperties(prefix="security")}）绑定，
     * 且该类只声明 {@code excludes} 字段——把无关配置塞进同一段会让人误以为它属于排除列表体系。
     */
    @Value("${flowengine.security.enforce-secrets:${flowengine.security.strict-prod-secrets:false}}")
    private boolean enforceSecrets;

    @PostConstruct
    public void checkProdSecrets() {
        List<String> violations = new ArrayList<>();
        collectIfDefault(violations, jwtSecretKey, DEFAULT_JWT_SECRETS,
                "sa-token.jwt-secret-key", "SA_TOKEN_JWT_SECRET_KEY",
                "可离线签发任意用户（含超管）的合法 JWT，等同认证绕过");
        collectIfDefault(violations, previewTokenSecret, List.of(DEFAULT_PREVIEW_TOKEN_SECRET),
                "flowengine.preview.token-secret", "FLOWENGINE_PREVIEW_TOKEN_SECRET",
                "文件下载通道凭 sign 免登录验签，可匿名下载文件中心内任意文件");
        collectIfDefault(violations, ossAccessSecret, List.of(DEFAULT_OSS_ACCESS_SECRET),
                "oss.access-secret", "OSS_ACCESS_SECRET",
                "可伪造任意文件的临时访问 URL 签名");
        collectIfEnvMissing(violations, DB_PASSWORD_ENV_KEYS,
                "spring.datasource.dynamic.datasource.master.password", "SPRING_DATASOURCE_PASSWORD",
                "未通过环境变量注入数据库口令，启动仍在使用 yml 内的默认值");
        collectIfEnvMissing(violations, ACTUATOR_PASSWORD_ENV_KEYS,
                "spring.boot.admin.client.password", "ACTUATOR_BASIC_PASSWORD",
                "未通过环境变量注入 Actuator BasicAuth 口令");
        collectIfDefault(violations, actuatorPassword, DEFAULT_ACTUATOR_PASSWORDS,
                "spring.boot.admin.client.password", "ACTUATOR_BASIC_PASSWORD",
                "Actuator BasicAuth 口令为源码内默认值");
        // OnlyOffice 回调验签密钥默认值随源码公开。
        // 入站回调 Sx 校验开启（require-callback-token=true）时，攻击者拿到该默认值即可对
        // status=2 + url 的历史载荷重新签名，等价于"服务端信任的下载源"被接管，须纳入自检。
        collectIfDefault(violations, onlyofficeJwtSecret, DEFAULT_ONLYOFFICE_JWT_SECRETS,
                "flowengine.onlyoffice.jwt-secret", "ONLYOFFICE_JWT_SECRET",
                "OnlyOffice 回调验签密钥为源码内默认值");
        // 页面嵌入令牌签名密钥默认值随源码公开，而 AiOpenAppService.verifyEmbedToken 直接信任
        // 载荷里的 userId / tenantId —— 拿到该默认值即可冒充任意用户与租户调用 AI 能力。
        collectIfDefault(violations, workaiEmbedTokenSecret, List.of(DEFAULT_WORKAI_EMBED_TOKEN_SECRET),
                "flowengine.workai.embed-token-secret", "WORKAI_AI_EMBED_SECRET",
                "可伪造任意 userId/tenantId 的页面嵌入令牌，等同认证绕过");

        boolean prod = isProdProfile(activeProfiles);

        if (violations.isEmpty()) {
            log.info("[安全自检] 密钥配置检查通过：jwt / preview-token / oss / datasource / actuator / onlyoffice / workai-embed-token 均已注入非默认值");
            return;
        }

        String detail = String.join(System.lineSeparator() + "  - ", violations);
        String message = "[安全自检] 有 " + violations.size() + " 项敏感配置仍在使用随源码分发的默认值，"
                + "这些值应视为已泄露：" + System.lineSeparator() + "  - " + detail
                + System.lineSeparator()
                + "注入对应环境变量后重启即可消除本提示；密钥生成方式见 docs/20261017-生产部署安全指南.md。";

        if (!enforceSecrets) {
            // dev profile 默认即此分支；prod 若走到这里说明有人显式降级，用 ERROR 级别便于告警规则命中
            String downgraded = prod
                    ? "[安全自检] prod 已显式关闭 fail-fast（FLOWENGINE_ENFORCE_SECRETS=false），"
                            + "本实例继续启动，运行在已知弱密钥状态下 —— 该状态不会阻断服务，但上述风险真实存在。"
                    : "[安全自检] 当前 profile 未强制密钥自检（dev 默认放行），以公开兜底密钥继续启动；"
                            + "注入环境变量消除上述告警，若要本地验证严格模式设 FLOWENGINE_ENFORCE_SECRETS=true。";
            if (prod) {
                log.error(message);
                log.error(downgraded);
            } else {
                log.warn(message);
                log.warn(downgraded);
            }
            return;
        }

        log.error(message);
        log.error("[安全自检] 默认密钥拒绝启动（flowengine.security.enforce-secrets=true）。"
                + "dev 默认放行；本地要验证严格模式请设 FLOWENGINE_ENFORCE_SECRETS=true；生产必须注入全部密钥环境变量。");
        throw new IllegalStateException(message);
    }

    /**
     * 口令类配置不比对字面量，只检查运维是否注入了环境变量。
     * 这样配置默认值怎么调整都不会让自检清单漂移，也不会把真实口令写回源码。
     */
    private void collectIfEnvMissing(List<String> violations, List<String> envKeys,
                                     String configKey, String primaryEnvKey, String impact) {
        boolean injected = envKeys.stream()
                .map(environment::getProperty)
                .anyMatch(value -> value != null && !value.isBlank());
        if (!injected) {
            violations.add(configKey + "（设 " + primaryEnvKey + " 覆盖）—— " + impact);
        }
    }

    private void collectIfDefault(List<String> violations, String value, List<String> defaults,
                                  String configKey, String envKey, String impact) {
        if (isDefault(value, defaults)) {
            violations.add(configKey + "（设 " + envKey + " 覆盖）—— " + impact);
        }
    }

    /**
     * 空值也计入：把密钥配成空串会让验签逻辑退化为「任何签名都通过」或直接 NPE，
     * 与弱默认值同样需要提示。
     */
    private boolean isDefault(String value, List<String> defaults) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String trimmed = value.trim();
        return defaults.stream().anyMatch(trimmed::equalsIgnoreCase);
    }

    private boolean isProdProfile(String profiles) {
        if (profiles == null || profiles.isBlank()) {
            return false;
        }
        return Arrays.stream(profiles.split(","))
                .map(String::trim)
                .anyMatch(p -> p.equalsIgnoreCase("prod") || p.equalsIgnoreCase("production"));
    }
}
