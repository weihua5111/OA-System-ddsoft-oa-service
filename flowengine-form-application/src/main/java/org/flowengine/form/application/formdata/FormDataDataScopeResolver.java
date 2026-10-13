package org.flowengine.form.application.formdata;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 20261013-chenweihua: 表单数据的数据权限解析器（应用层注入，非 MyBatis 拦截器）
 *
 * <p><b>为什么不做成 AOP 注解自动注入过滤条件</b>：表单数据的查询口径差异极大 ——
 * 管理员列表要 ALL、我的申请要 SELF、部门看板要 DEPT_AND_CHILD，
 * 同一个接口还可能按「是不是自己创建的」给不同档位。注解只能表达一种固定档位，
 * 反而会逼着人在注解上开各种例外，最后没人说得清某接口到底什么口径。
 * 显式调用 + 每个调用点都能被 grep 出来，对这个规模更合适。</p>
 *
 * <p><b>取不到登录人时的口径</b>：一律按最严处理，结果是<b>查不到任何数据</b>
 * （{@link FormDataScopeFilter#deniesAll()}）而不是查到全部。
 * 免登链路与定时任务不应走本方法；一旦被误用，宁可看到空列表也不要看到越权数据。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FormDataDataScopeResolver {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 按指定档位解析过滤条件。
     *
     * @param scope 数据权限档位；为 null 回落 DEPT（更严的方向）
     * @return 过滤条件；可能是 deniesAll 状态（调用方必须先判）
     */
    public FormDataScopeFilter resolve(FormDataScopeEnum scope) {
        FormDataScopeEnum effective = scope == null ? FormDataScopeEnum.DEPT : scope;
        Long userId = currentUserId();
        String userName = currentUsername();
        return switch (effective) {
            case ALL -> FormDataScopeFilter.all();
            case SELF -> FormDataScopeFilter.self(userId, userName);
            case DEPT -> FormDataScopeFilter.dept(
                resolveDeptIds(currentDeptId(), false), userId, userName);
            case DEPT_AND_CHILD -> FormDataScopeFilter.dept(
                resolveDeptIds(currentDeptId(), true), userId, userName);
        };
    }

    /** 默认档位：本部门（比 ALL 安全，比 SELF 贴近列表页语义） */
    public FormDataScopeFilter resolveDefault() {
        return resolve(FormDataScopeEnum.DEPT);
    }

    /** 本部门及下级（部门看板类页面用） */
    public FormDataScopeFilter resolveDeptAndChild() {
        return resolve(FormDataScopeEnum.DEPT_AND_CHILD);
    }

    /** 仅本人（我的申请 / 我创建的数据） */
    public FormDataScopeFilter resolveSelf() {
        return resolve(FormDataScopeEnum.SELF);
    }

    /**
     * 全表可见：<b>命名刻意啰嗦</b>。
     *
     * <p>ALL 是唯一会放开跨部门可见性的档位，每个调用点都应当在 code review 时被单独讨论；
     * 叫 {@code resolveAll()} 而不是让 {@code resolve(null)} 默认全放行，
     * 就是为了让调用点必须被 grep 出来。</p>
     */
    public FormDataScopeFilter resolveAll() {
        return resolve(FormDataScopeEnum.ALL);
    }

    /**
     * 解析可见部门列表。
     *
     * @param deptId          本部门 ID；为空时返回空列表（⇒ deniesAll）
     * @param includeChildren 是否含下级部门
     * @return 部门 ID 字符串列表（物理表 dept_id 列是 varchar，故用 String）
     */
    public List<String> resolveDeptIds(Long deptId, boolean includeChildren) {
        if (deptId == null) {
            // 拿不到部门 ⇒ 返回空列表（而不是 null）。返回 null 会让调用方
            // 误以为"不限部门"，从而绕过了权限。空列表是刻意的失败方向。
            return Collections.emptyList();
        }
        try {
            List<String> ids = new ArrayList<>();
            ids.add(String.valueOf(deptId));
            if (includeChildren) {
                // 递归取下级：sys_dept 是邻接表(parent_id)
                Set<String> seen = new LinkedHashSet<>();
                seen.add(String.valueOf(deptId));
                java.util.Deque<Long> queue = new java.util.ArrayDeque<>();
                queue.add(deptId);
                int guard = 0;
                while (!queue.isEmpty() && guard++ < 64) {
                    Long cur = queue.poll();
                    List<Long> children = jdbcTemplate.queryForList(
                        "SELECT dept_id FROM sys_dept WHERE parent_id = ? AND del_flag = '0'",
                        Long.class, cur);
                    for (Long child : children) {
                        if (child != null && seen.add(String.valueOf(child))) {
                            ids.add(String.valueOf(child));
                            queue.add(child);
                        }
                    }
                }
            }
            return ids;
        } catch (Exception e) {
            // 🔴 查部门树失败必须按 deniesAll 处理，绝不能退化成"不限部门"
            log.error("[FormDataDataScope] 查部门树失败，按查不到任何数据处理 deptId={}", deptId, e);
            return Collections.emptyList();
        }
    }

    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            // 免登 / 定时任务场景：拿不到就返回 null，由 Filter 判定为 deniesAll
            return null;
        }
    }

    private String currentUsername() {
        try {
            return LoginHelper.getUsername();
        } catch (Exception e) {
            return null;
        }
    }

    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }
}
