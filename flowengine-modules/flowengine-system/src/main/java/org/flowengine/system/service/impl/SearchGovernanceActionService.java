package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysMenu;
import org.flowengine.system.mapper.SysMenuMapper;
import org.flowengine.system.service.SearchGovernanceActionPort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 权限感知全局搜索：菜单/旧路由/意图 Action 统一映射，越权结果不出现在响应中。 */
@Service
@RequiredArgsConstructor
public class SearchGovernanceActionService implements SearchGovernanceActionPort {

    private static final Map<String, List<String>> SYNONYMS = Map.of(
        "请假", List.of("休假", "假条", "假期申请"),
        "报销", List.of("费用", "发票", "财务"),
        "审批", List.of("待办", "审核", "流程"),
        "组织", List.of("部门", "员工", "人员", "岗位"),
        "设置", List.of("配置", "参数", "系统"),
        "日志", List.of("审计", "操作记录")
    );

    private final SysMenuMapper menuMapper;

    @Override
    public Map<String, Object> search(String query, String route, String source) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[SEARCH_AUTH_REQUIRED] 未登录");
        }
        TenantIsolationGuard.requireTenantId();
        String q = query == null ? "" : query.trim();
        boolean admin = LoginHelper.isSuperAdmin(user.getUserId());
        java.util.Set<String> permissions = user.getMenuPermission() == null
            ? java.util.Set.of() : user.getMenuPermission();
        List<String> terms = expand(q);
        List<Map<String, Object>> results = new ArrayList<>();
        for (SysMenu menu : menuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getStatus, "0").orderByAsc(SysMenu::getOrderNum))) {
            if (!admin && menu.getPerms() != null && !menu.getPerms().isBlank()) {
                boolean allowed = false;
                for (String perm : menu.getPerms().split(",")) {
                    if (permissions.contains(perm.trim())) {
                        allowed = true;
                        break;
                    }
                }
                if (!allowed) {
                    continue;
                }
            }
            String text = join(menu.getMenuName(), menu.getPath(), menu.getPerms(), menu.getRemark());
            int score = score(text, q, terms);
            if (route != null && !route.isBlank() && menu.getPath() != null
                    && menu.getPath().equals(route)) {
                score += 50;
            }
            if (score <= 0) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("menuId", menu.getMenuId());
            item.put("title", menu.getMenuName());
            item.put("route", menu.getPath());
            item.put("action", "navigate");
            item.put("compatLegacyUrl", menu.getPath());
            item.put("breadcrumb", buildBreadcrumb(menu));
            item.put("score", score);
            item.put("permission", menu.getPerms());
            results.add(item);
        }
        results.sort(Comparator.comparingInt((Map<String, Object> m) -> (Integer) m.get("score")).reversed());
        if (results.size() > 30) {
            results = new ArrayList<>(results.subList(0, 30));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("query", q);
        out.put("source", source == null ? "classic" : source);
        out.put("permissionFiltered", true);
        out.put("count", results.size());
        out.put("results", results);
        return out;
    }

    private List<String> expand(String q) {
        List<String> list = new ArrayList<>();
        if (!q.isBlank()) {
            list.add(q);
        }
        for (Map.Entry<String, List<String>> e : SYNONYMS.entrySet()) {
            if (q.contains(e.getKey())) {
                list.addAll(e.getValue());
            }
        }
        return list;
    }

    private int score(String text, String q, List<String> terms) {
        if (q.isBlank()) {
            return 1;
        }
        int score = 0;
        if (text.contains(q)) {
            score += 100;
        }
        for (String t : terms) {
            if (!t.equals(q) && text.contains(t)) {
                score += 40;
            }
        }
        for (int i = 0; i < q.length() - 1; i++) {
            if (text.contains(q.substring(i, i + 2))) {
                score += 5;
            }
        }
        return score;
    }

    private String buildBreadcrumb(SysMenu menu) {
        StringBuilder sb = new StringBuilder();
        if (menu.getParentName() != null && !menu.getParentName().isBlank()) {
            sb.append(menu.getParentName()).append(" / ");
        }
        sb.append(menu.getMenuName());
        return sb.toString();
    }

    private String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p != null) {
                sb.append(p).append(' ');
            }
        }
        return sb.toString();
    }
}