package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * R3 真库只读能力层核对（非 admin 真实账号）：直接用编译后的 R3 版 capability 类对真实 PG 只读执行。
 *
 * <p>连接串携带 {@code options=-c default_transaction_read_only=on}，无法写库；不调用任何写 Action。
 * 用于补齐「非 admin 真实账号（陈小俊 / testwf / test）无法完成 HTTP 登录（密码不可用）」的空白：
 * 打印每个账号 todo.list / done.list / initiated.list 的 count、returned、items 长度，
 * 并用 陈小俊 的首条待办验证 inst.detail（本人放行 / 陌生人拒绝）与 task.brief（桥表办理人放行 / 陌生人拒绝）。
 */
public class R3RealDbScopeCheck {

    private static CapabilityContext ctx(long uid, boolean admin) {
        return new CapabilityContext("000000", uid, null, admin, "127.0.0.1", null, null, null);
    }

    private static Map<String, Object> args(int limit) {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("limit", limit);
        return a;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> out, String key) {
        Object v = out == null ? null : out.get(key);
        return v instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
    }

    public static void main(String[] argv) {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.postgresql.Driver");
        ds.setUrl("jdbc:postgresql://127.0.0.1:5432/postgres?sslmode=disable&options=-c%20default_transaction_read_only%3Don");
        ds.setUsername("postgres");
        ds.setPassword("1258zaq");
        NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(ds);
        System.out.println("readOnly=" + jdbc.queryForList("SHOW transaction_read_only", new MapSqlParameterSource()));

        WaCapabilityHandler todo = new WorkflowTodoCapability(jdbc);
        WaCapabilityHandler done = new WorkflowDoneCapability(jdbc);
        WaCapabilityHandler brief = new WorkflowTaskBriefCapability(jdbc);
        OaWorkflowCapabilities oa = new OaWorkflowCapabilities();
        WaCapabilityHandler init = oa.workflowInitiatedList(jdbc);
        WaCapabilityHandler detail = oa.workflowInstDetail(jdbc);

        long[][] users = {{1L, 1}, {2126550245974179842L, 0}, {2124125530114437121L, 0}, {3L, 0}, {4L, 0}};
        String[] names = {"admin", "陈小俊", "testwf", "test", "test1"};

        Map<String, Object> chenTodo = null;
        for (int i = 0; i < users.length; i++) {
            long uid = users[i][0];
            boolean admin = users[i][1] == 1;
            CapabilityContext c = ctx(uid, admin);
            Map<String, Object> t = todo.execute(c, args(30));
            Map<String, Object> d = done.execute(c, args(30));
            Map<String, Object> in = init.execute(c, args(10));
            if (i == 1) {
                chenTodo = t;
            }
            System.out.println("ROW|" + names[i] + "|" + uid + "|todo count=" + t.get("count") + " returned=" + t.get("returned")
                    + " items=" + list(t, "todos").size()
                    + "|done count=" + d.get("count") + " returned=" + d.get("returned") + " items=" + list(d, "items").size()
                    + "|init count=" + in.get("count") + " returned=" + in.get("returned") + " items=" + list(in, "items").size());
        }

        // ---- 归属校验：以 陈小俊 的首条待办为例 ----
        List<Map<String, Object>> todos = list(chenTodo, "todos");
        if (!todos.isEmpty()) {
            String instId = String.valueOf(todos.get(0).get("instId"));
            String taskId = String.valueOf(todos.get(0).get("taskId"));
            System.out.println("PROBE instId=" + instId + " taskId=" + taskId);
            for (int i = 1; i < users.length; i++) {
                long uid = users[i][0];
                CapabilityContext c = ctx(uid, false);
                String detailRes;
                try {
                    Map<String, Object> out = detail.execute(c, new LinkedHashMap<>(Map.of("instId", instId)));
                    detailRes = "OK dataReady=" + out.get("dataReady") + " steps=" + list(out, "steps").size();
                } catch (RuntimeException e) {
                    detailRes = "REJECT " + e.getMessage();
                }
                String briefRes;
                try {
                    Map<String, Object> out = brief.execute(c, new LinkedHashMap<>(Map.of("taskId", taskId)));
                    briefRes = "OK keys=" + out.keySet();
                } catch (RuntimeException e) {
                    briefRes = "REJECT " + e.getMessage();
                }
                System.out.println("PROBE|" + names[i] + "|" + uid + "|detail=" + detailRes + "|brief=" + briefRes);
            }
        } else {
            System.out.println("PROBE skipped: 陈小俊 todo empty");
        }
    }
}