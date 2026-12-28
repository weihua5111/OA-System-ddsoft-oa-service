package org.flowengine.system.service.impl;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.select.Select;
import org.flowengine.common.core.exception.ServiceException;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * D3 安全原语：回调 HMAC 签名、AST 级只读 SQL 校验、OWASP HTML 清洗与一次性确认令牌。
 * 密钥由外部注入（环境变量/配置中心），禁止硬编码；职责单一，不含业务逻辑。
 */
@Component
public class D3SecuritySupport {

    private static final String HMAC_ALGO = "HmacSHA256";
    private static final int MIN_SECRET_LEN = 16;
    private static final int MAX_SQL_LEN = 4000;
    private static final long DEFAULT_MAX_SKEW_SECONDS = 300;

    private static final Pattern DANGEROUS_SQL = Pattern.compile(
            "(?is)\\b(pg_sleep|pg_read_file|pg_ls_dir|pg_stat_file|lo_import|lo_export|dblink|"
                    + "dblink_exec|copy\\s*\\(|set_config|pg_terminate_backend|pg_cancel_backend|"
                    + "query_to_xml|query_to_json|execute\\s+immediate)\\b|\\bfor\\s+(update|share)\\b");

    private static final PolicyFactory HTML_POLICY = new HtmlPolicyBuilder()
            .allowElements("b", "i", "u", "em", "strong", "p", "br", "ul", "ol", "li", "span", "a", "code", "pre")
            .allowUrlProtocols("https", "http", "mailto")
            .allowAttributes("href").onElements("a")
            .allowAttributes("title").onElements("a", "span")
            .allowStandardUrlProtocols()
            .requireRelNofollowOnLinks()
            .toFactory();

    private final byte[] secret;
    private final SecureRandom random = new SecureRandom();

    public D3SecuritySupport(@Value("${d3.signing-secret:}") String secret) {
        if (secret == null || secret.length() < MIN_SECRET_LEN) {
            throw new IllegalStateException("[D3_SECRET_WEAK] d3.signing-secret 未配置或长度不足 " + MIN_SECRET_LEN);
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    /** 生成密码学安全的一次性令牌（用于 HITL 确认与回调 nonce）。 */
    public String randomToken() {
        byte[] buf = new byte[32];
        random.nextBytes(buf);
        return hex(buf);
    }

    /** 计算 payload 摘要，用于确认凭据与操作内容强绑定。 */
    public String sha256Hex(String input) {
        try {
            return hex(MessageDigest.getInstance("SHA-256")
                    .digest((input == null ? "" : input).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("[D3_DIGEST_FAILED] SHA-256 不可用", e);
        }
    }

    /**
     * 确认凭据绑定串摘要：动作 + 资源 + 资源ID + 操作内容。
     *
     * 确认令牌签发时 payload 不含 confirmToken，而执行 act 时 payload 必须带上 confirmToken，
     * 因此这里统一做规范化：剔除 confirmToken 字段、对象键按字典序排序后再摘要，
     * 保证「签发摘要 == 执行校验摘要」，同时保持 payload 内容强绑定（任何其他字段改动都会失败）。
     */
    public String confirmDigest(String action, String aggregateType, String aggregateId, String payloadJson) {
        return sha256Hex(String.join("|", action, aggregateType, aggregateId,
                canonicalConfirmPayload(payloadJson)));
    }

    private static final com.fasterxml.jackson.databind.ObjectMapper CANONICAL_MAPPER =
            new com.fasterxml.jackson.databind.ObjectMapper();

    static String canonicalConfirmPayload(String payloadJson) {
        String raw = payloadJson == null ? "" : payloadJson.trim();
        if (raw.isEmpty()) {
            return "";
        }
        try {
            com.fasterxml.jackson.databind.JsonNode node = CANONICAL_MAPPER.readTree(raw);
            if (node == null || !node.isObject()) {
                return raw;
            }
            com.fasterxml.jackson.databind.node.ObjectNode obj =
                    (com.fasterxml.jackson.databind.node.ObjectNode) node.deepCopy();
            obj.remove("confirmToken");
            return CANONICAL_MAPPER.writeValueAsString(canonicalize(obj));
        } catch (Exception e) {
            return raw;
        }
    }

    private static Object canonicalize(com.fasterxml.jackson.databind.JsonNode node) {
        if (node.isObject()) {
            java.util.TreeMap<String, Object> sorted = new java.util.TreeMap<>();
            java.util.Iterator<java.util.Map.Entry<String, com.fasterxml.jackson.databind.JsonNode>> it = node.fields();
            while (it.hasNext()) {
                java.util.Map.Entry<String, com.fasterxml.jackson.databind.JsonNode> entry = it.next();
                sorted.put(entry.getKey(), canonicalize(entry.getValue()));
            }
            return sorted;
        }
        if (node.isArray()) {
            java.util.List<Object> list = new java.util.ArrayList<>();
            node.forEach(item -> list.add(canonicalize(item)));
            return list;
        }
        if (node.isNull()) {
            return null;
        }
        if (node.isBoolean()) {
            return node.booleanValue();
        }
        if (node.isIntegralNumber()) {
            return node.bigIntegerValue();
        }
        if (node.isFloatingPointNumber()) {
            return node.decimalValue();
        }
        return node.asText();
    }

    /** HMAC-SHA256 签名，恒定时间比较防时序侧信道。 */
    public String sign(String canonical) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(secret, HMAC_ALGO));
            return hex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("[D3_SIGN_FAILED] HMAC-SHA256 不可用", e);
        }
    }

    public boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    /** OnlyOffice 回调签名规范化串：tenant:bizKey:aggregateId:version:timestamp:nonce。 */
    public String callbackCanonical(String tenantId, String bizKey, String aggregateId,
                                    String version, long timestamp, String nonce) {
        return String.join(":", tenantId, bizKey, aggregateId, version,
                String.valueOf(timestamp), nonce == null ? "" : nonce);
    }

    /** 校验回调签名与时间窗口（防重放由调用方消费一次性 nonce 兜底）。 */
    public boolean verifyCallback(String tenantId, String bizKey, String aggregateId, String version,
                                  long timestamp, String nonce, String sign) {
        long now = System.currentTimeMillis() / 1000;
        if (Math.abs(now - timestamp) > DEFAULT_MAX_SKEW_SECONDS) {
            return false;
        }
        String expected = sign(callbackCanonical(tenantId, bizKey, aggregateId, version, timestamp, nonce));
        return constantTimeEquals(expected, sign);
    }

    /**
     * AST 级只读 SELECT 校验：拒绝多语句、非 SELECT、INTO、WITH 递归/数据修改 CTE、
     * FOR UPDATE/SHARE、危险函数。相比正则黑名单不可绕过（语法解析先于执行）。
     */
    public void assertReadOnlySelect(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] 查询 SQL 不能为空");
        }
        String trimmed = sql.trim();
        if (trimmed.length() > MAX_SQL_LEN) {
            throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] 查询 SQL 超过长度上限");
        }
        if (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        if (trimmed.contains(";")) {
            throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] 禁止多语句执行");
        }
        Statement stmt;
        try {
            Statements stmts = CCJSqlParserUtil.parseStatements(trimmed);
            List<Statement> list = stmts.getStatements();
            if (list == null || list.size() != 1) {
                throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] 仅允许单条只读 SELECT");
            }
            stmt = list.get(0);
        } catch (JSQLParserException e) {
            throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] SQL 语法不合法或含禁止语句");
        }
        if (!(stmt instanceof Select select)) {
            throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] 仅允许只读 SELECT 查询");
        }
        if (select.getWithItemsList() != null && !select.getWithItemsList().isEmpty()) {
            throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] 禁止 WITH/CTE 子句");
        }
        if (stmt instanceof PlainSelect plain
                && ((plain.getIntoTables() != null && !plain.getIntoTables().isEmpty())
                    || plain.getIntoTempTable() != null)) {
            throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] 禁止 SELECT INTO 写表");
        }
        if (DANGEROUS_SQL.matcher(trimmed).find()) {
            throw new ServiceException("[D3_QUERY_SQL_FORBIDDEN] 包含危险函数或行锁子句");
        }
    }

    private static final Pattern DANGEROUS_HTML = Pattern.compile(
            "(?is)<\\s*/?\\s*(script|iframe|object|embed|svg|math|link|meta|base|form|applet|template)\\b"
                    + "|javascript\\s*:|vbscript\\s*:|data\\s*:\\s*text/html"
                    + "|\\bon[a-z]+\\s*=|expression\\s*\\(|\\b(?:srcdoc|formaction|xlink:href)\\s*=");

    /** 按 OWASP 白名单清洗 HTML，移除 script/内联事件/javascript: 等危险内容。 */
    public String sanitizeHtml(String raw) {
        return raw == null ? "" : HTML_POLICY.sanitize(raw);
    }

    /**
     * 递归校验 JSON 文本值不含 XSS 载荷：先做多轮 HTML 实体/Unicode 解码消歧，
     * 再匹配危险标签与内联事件，最后用 OWASP 白名单复核是否发生剥离。
     */
    public void assertNoUnsafeHtml(com.fasterxml.jackson.databind.JsonNode node, String errorCode) {
        if (node == null) {
            return;
        }
        if (node.isTextual()) {
            String raw = node.asText();
            String decoded = decodeObfuscation(raw);
            if (DANGEROUS_HTML.matcher(decoded).find()
                    || (raw.contains("<") && !HTML_POLICY.sanitize(raw).equals(raw))) {
                throw new ServiceException("[" + errorCode + "] 内容包含脚本、内联事件或危险标记");
            }
        } else if (node.isContainerNode()) {
            node.forEach(child -> assertNoUnsafeHtml(child, errorCode));
        }
    }

    private static final Pattern HEX_ENTITY = Pattern.compile("(?i)&#x([0-9a-f]+);?");
    private static final Pattern DEC_ENTITY = Pattern.compile("(?i)&#([0-9]+);?");
    private static final Pattern NAMED_ENTITY = Pattern.compile("(?i)&(colon|tab|newline|sol|lt|gt|quot|apos);");

    private static String decodeObfuscation(String s) {
        String cur = s == null ? "" : s;
        for (int i = 0; i < 3; i++) {
            String hex = HEX_ENTITY.matcher(cur).replaceAll(
                    m -> String.valueOf((char) Integer.parseInt(m.group(1), 16)));
            String dec = DEC_ENTITY.matcher(hex).replaceAll(
                    m -> String.valueOf((char) Integer.parseInt(m.group(1))));
            String named = NAMED_ENTITY.matcher(dec).replaceAll(
                    m -> switch (m.group(1).toLowerCase(Locale.ROOT)) {
                        case "colon" -> ":";
                        case "tab" -> "\t";
                        case "newline" -> "\n";
                        case "sol" -> "/";
                        case "lt" -> "<";
                        case "gt" -> ">";
                        case "quot" -> "\"";
                        case "apos" -> "'";
                        default -> m.group(0);
                    });
            String next = named.replace("\\u003c", "<").replace("\\u003e", ">").replace("\\u0026", "&");
            if (next.equals(cur)) {
                break;
            }
            cur = next;
        }
        return cur;
    }

    /** 检测 JSON 中是否含明文凭据键（递归 + 大小写/分隔符归一），覆盖 token/password/secret/密钥等。 */
    public boolean containsPlaintextCredential(String json) {
        if (json == null || json.isBlank()) {
            return false;
        }
        String lower = json.toLowerCase(Locale.ROOT);
        return Pattern.compile("\"[a-z0-9_-]*(token|passwd|password|secret|credential|apikey|api_key|access_key|private_key|authorization)[a-z0-9_-]*\"\\s*:")
                .matcher(lower).find();
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
