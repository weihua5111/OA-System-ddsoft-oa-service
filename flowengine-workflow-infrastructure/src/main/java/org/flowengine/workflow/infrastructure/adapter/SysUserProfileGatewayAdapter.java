package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.SqlIdentifierUtils;
import org.flowengine.workflow.domain.gateway.SysUserProfileGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * {@link SysUserProfileGateway} 的 infrastructure 实现。
 *
 * <p>把原先写在 {@code OpinionFrontendConverter}（application 层）里的 sys_user 查询
 * 整体收拢到这里：包括 key 形态解析、user_id / user_name 双列查找、部门名回落。
 * 这是纯搬迁，查询语义与参数绑定逐字保持一致，仅为消除 application → infrastructure
 * 的反向依赖（红线 R4）。
 *
 * <p>本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SysUserProfileGatewayAdapter implements SysUserProfileGateway {

    /** 批量 IN 查询的分片大小：控制单次 IN 列表长度，避免撑爆 PostgreSQL 的参数上限 */
    private static final int IN_BATCH_SIZE = 500;

    private final JdbcTemplate jdbcTemplate;

    @Override
    public SysUserProfile findProfile(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        // key 可能是数值 userId 或登录名。形如 "xxx:123" 的复合串先剥掉前缀再判数字。
        Long numericId = null;
        try {
            String raw = key;
            int colon = raw.indexOf(':');
            if (colon > 0 && colon < raw.length() - 1) {
                raw = raw.substring(colon + 1);
            }
            numericId = Long.parseLong(raw);
        } catch (NumberFormatException ignore) {
            // 非数字形态，下面走 user_name 列
        }

        // 数字 key：优先按 user_id 查，查不到再用 user_name 兜底（兼容 userId 实为登录名的情况）
        Map<String, Object> row = queryUserRow(numericId != null ? "user_id" : "user_name",
                numericId != null ? numericId : key);
        if (row == null && numericId != null) {
            row = queryUserRow("user_name", key);
        }
        if (row == null) {
            return null;
        }

        String deptName = strVal(row.get("department_name"));
        if (deptName == null || deptName.isBlank()) {
            deptName = strVal(row.get("dept_name"));
        }
        return new SysUserProfile(strVal(row.get("nick_name")), strVal(row.get("avatar")),
                deptName, strVal(row.get("user_name")));
    }

    @Override
    public String findNickName(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        // 1) 解析纯数字 userId（剥掉 "sys_user:" 前缀后再判数字形态）
        Long numericId = null;
        try {
            String raw = userId;
            int colon = raw.indexOf(':');
            if (colon > 0 && colon < raw.length() - 1) {
                raw = raw.substring(colon + 1);
            }
            numericId = Long.parseLong(raw);
        } catch (NumberFormatException ignore) {
            // userId 不是数字形态，跳过 user_id 匹配
        }

        try {
            // 优先用 user_id 查
            if (numericId != null) {
                String nick = querySingleString(
                        "SELECT nick_name FROM sys_user WHERE user_id = ? AND del_flag = 0", numericId);
                if (nick != null) {
                    return nick;
                }
            }
            // 再用 user_name 查（兼容 userId 实际是 loginName 的场景）。
            // 注意这里用原始入参 userId，不剥前缀 —— 与原实现一致。
            return querySingleString(
                    "SELECT nick_name FROM sys_user WHERE user_name = ? AND del_flag = 0", userId);
        } catch (Exception e) {
            log.warn("[SysUserProfileGateway] findNickName 查询失败: userId={}, err={}", userId, e.getMessage());
            return null;
        }
    }

    @Override
    public String findRealName(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        // 20261015-P1-7b：与 findNickName 共用同一套 key 形态解析与双列兜底策略，
        // 只多一步 nick_name → user_name 的字段回落。原实现在 Controller 里手写两段
        // 近乎重复的查询（selectUserDetailById + selectByLoginName），归一到这里。
        SysUserProfile profile = findProfile(userId);
        if (profile == null) {
            return null;
        }
        // 昵称为空时回落登录名：否则前端「申请人」列只能显示 userId 数字串。
        // 这一层回落必须保留 —— 迁移前 Controller 的 resolveUserRealName 就有。
        String realName = profile.nickName();
        if (realName == null || realName.isBlank()) {
            realName = profile.userName();
        }
        return (realName != null && !realName.isBlank()) ? realName : null;
    }

    @Override
    public Map<String, String> findRealNames(List<String> userIds) {
        Map<String, String> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        // 去重后再下发，避免同一用户重复出现在 IN 列表里
        List<String> distinct = userIds.stream()
                .filter(uid -> uid != null && !uid.isBlank())
                .distinct()
                .collect(Collectors.toList());
        if (distinct.isEmpty()) {
            return result;
        }
        // 20261015-P1-7b：user_id 是 bigint 列，非数值形态的入参（登录名、带前缀的复合串）
        // 拼进 IN 列表会让 PostgreSQL 直接抛 invalid input syntax，把整批 500 条一起带崩。
        // 这类值本来也命中不了 user_id 列（原实现同样查不到），提前过滤掉只是把
        // 「整批失败」收敛成「该 key 缺失」，调用方按原口径兜底，行为等价。
        List<String> numericKeys = distinct.stream()
                .filter(SysUserProfileGatewayAdapter::isNumeric)
                .collect(Collectors.toList());
        if (numericKeys.isEmpty()) {
            return result;
        }
        // 20261015-P1-7b：批量补姓名。只查 nick_name / user_name 两列，
        // 与 findRealName 的回落口径保持一致（nick_name 为空回落 user_name）。
        for (int from = 0; from < numericKeys.size(); from += IN_BATCH_SIZE) {
            int to = Math.min(from + IN_BATCH_SIZE, numericKeys.size());
            List<String> part = numericKeys.subList(from, to);
            try {
                List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                        "SELECT user_id, nick_name, user_name FROM sys_user " +
                                "WHERE user_id IN (" + placeholders(part.size()) + ") AND del_flag = 0",
                        part.toArray());
                for (Map<String, Object> row : rows) {
                    String key = strVal(row.get("user_id"));
                    if (key == null) {
                        continue;
                    }
                    String nick = strVal(row.get("nick_name"));
                    String login = strVal(row.get("user_name"));
                    String realName = (nick != null && !nick.isBlank()) ? nick : login;
                    if (realName != null && !realName.isBlank()) {
                        result.put(key, realName);
                    }
                    // IN 列表里可能传入的是登录名而非数值 userId，两种形态都登记一份，
                    // 保证调用方按原始入参取值时也能命中。
                    if (login != null && !login.isBlank() && !result.containsKey(login)) {
                        result.put(login, realName);
                    }
                }
            } catch (Exception e) {
                log.warn("[SysUserProfileGateway] findRealNames 批量查询失败: size={}, err={}",
                        part.size(), e.getMessage());
            }
        }
        return result;
    }

    /**
     * 生成 {@code ?,?,?} 形式的占位符串。
     * <p>列名/表名不可参数绑定，但 IN 列表的**值**必须走占位符，这里只拼占位符个数，
     * 不拼任何外部输入，因此不构成注入面。
     */
    private static String placeholders(int count) {
        StringBuilder sb = new StringBuilder(count * 2);
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('?');
        }
        return sb.toString();
    }

    /**
     * 判断是否为可安全下发到 bigint 列的数值形态。
     * <p>只放行纯数字（含前导负号），其余形态（登录名、{@code "sys_user:1"} 复合串）
     * 一律视为不可命中 user_id 列 —— 与迁移前「拼进 IN 列表后由数据库报错、调用方
     * catch 后按缺失处理」的最终结果一致，但不拖垮同批其它 key。
     */
    private static boolean isNumeric(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean isSign = (c == '-' || c == '+') && i == 0;
            if (!isSign && (c < '0' || c > '9')) {
                return false;
            }
        }
        return true;
    }

    /**
     * 按指定列查一行 sys_user。
     *
     * @param column 列名（仅允许 user_id / user_name，走白名单校验）
     * @param value  列值
     */
    private Map<String, Object> queryUserRow(String column, Object value) {
        if (jdbcTemplate == null) {
            return null;
        }
        // 安全加固（Semgrep SQL_INJECTION）：列名无法参数绑定，拼入前强制走标识符白名单，
        // 确保后续改动传入外部值时也不会形成注入点。
        SqlIdentifierUtils.requireSafeIdentifier(column, "column");
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT user_id, user_name, nick_name, avatar, " +
                            "COALESCE(department_name, dept_name) AS department_name " +
                            "FROM sys_user WHERE " + column + " = ? AND del_flag = 0 LIMIT 1",
                    value);
            if (rows == null || rows.isEmpty()) {
                return null;
            }
            return rows.get(0);
        } catch (Exception e) {
            log.warn("[SysUserProfileGateway] sys_user 查询失败: column={}, err={}", column, e.getMessage());
            return null;
        }
    }

    /**
     * 查单列字符串值（取首行，为空视为查不到）。
     */
    private String querySingleString(String sql, Object value) {
        List<String> names = jdbcTemplate.queryForList(sql, String.class, value);
        if (names == null || names.isEmpty()) {
            return null;
        }
        return names.get(0);
    }

    private static String strVal(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
