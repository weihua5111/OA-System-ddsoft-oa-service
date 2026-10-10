package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * M11 越权测试：OKR 全部 Controller 的权限点覆盖检查。
 *
 * <p>20261010-chenweihua：<b>这个测试的形态是「穷举 + 断言」而不是「抽查」</b>，
 * 因为越权的失败方式是「漏了一个端点」，而抽查永远发现不了漏掉的那个。
 *
 * <p><b>为什么用反射扫注解，而不是起 MockMvc 打请求</b>：
 * ① 本项目 sa-token 的权限校验发生在拦截器/AOP 层，MockMvc 若不装载完整安全链，
 * 打出来的 200 是假绿——它会让人误以为权限生效了，比没有测试更危险；
 * ② 起完整上下文要连 Redis/DB，慢且脆。
 * 反射扫 @SaCheckPermission 恰恰直击本测试要守的事实：<b>每个对外端点是否声明了权限</b>。
 *
 * <p>本测试同时守护 S5 的一条设计约束：<b>链接域里不能出现任何「同步进度」类端点</b>。
 * 若有人为了看板好看加上 /okr/link/syncProgress，下面 linkDomainMustNotExposeProgressSync
 * 会立刻变红——这是红线在 API 表面的最后一道防线。
 */
@Tag("dev")
@DisplayName("OKR 端点权限覆盖（越权）")
class OkrPermissionCoverageTest {

    /**
     * 全部 OKR Controller。
     *
     * <p>20261010-chenweihua：<b>改为目录扫描而不是手写清单</b>。
     * 原来手写 List.of(...) 时漏登记了 ChangeLogController 与 InterventionController，
     * 也就是说「防止新增控制器绕过本测试」的那道断言本身就在漏——典型的假绿。
     * 扫描源码目录后，新增 Controller 会被自动纳入，无需人工登记。
     */
    private static final List<Class<?>> CONTROLLERS = discoverControllers();

    /** 扫描 okr-api 的 controller 包，反射加载全部 @RestController */
    private static List<Class<?>> discoverControllers() {
        java.io.File dir = new java.io.File(
                "src/main/java/org/flowengine/okr/api/controller");
        if (!dir.isDirectory()) {
            throw new IllegalStateException(
                    "找不到 controller 源码目录，工作目录应为 flowengine-okr-api：" + dir.getAbsolutePath());
        }
        List<Class<?>> found = new ArrayList<>();
        for (java.io.File f : java.util.Objects.requireNonNull(
                dir.listFiles((d, n) -> n.endsWith(".java")))) {
            String simple = f.getName().replace(".java", "");
            try {
                Class<?> c = Class.forName("org.flowengine.okr.api.controller." + simple);
                if (c.getAnnotation(RestController.class) != null) {
                    found.add(c);
                }
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException("控制器源码存在但类未编译：" + simple, e);
            }
        }
        if (found.isEmpty()) {
            throw new IllegalStateException("未扫描到任何 Controller，扫描逻辑已失效");
        }
        return List.copyOf(found);
    }

    @Test
    @Tag("dev")
    @DisplayName("必须至少扫到 10 个控制器（防止扫描逻辑失效导致本测试空转）")
    void discoveryMustNotBeEmpty() {
        assertTrue(CONTROLLERS.size() >= 10,
                "只扫到 " + CONTROLLERS.size() + " 个控制器，扫描逻辑可能已失效");
    }

    @Test
    @Tag("dev")
    @DisplayName("每个对外端点都必须声明 @SaCheckPermission")
    void everyEndpointMustDeclarePermission() {
        List<String> missing = new ArrayList<>();
        for (Class<?> c : CONTROLLERS) {
            for (Method m : endpointMethods(c)) {
                if (m.getAnnotation(SaCheckPermission.class) == null) {
                    missing.add(c.getSimpleName() + "#" + m.getName());
                }
            }
        }
        if (!missing.isEmpty()) {
            fail("以下端点缺少 @SaCheckPermission，等于任何人可访问：\n  " + String.join("\n  ", missing));
        }
    }

    @Test
    @Tag("dev")
    @DisplayName("权限码必须落在 okr: 命名空间内，且形如 okr:域:动作")
    void permissionCodesMustBeWellFormed() {
        List<String> bad = new ArrayList<>();
        for (Class<?> c : CONTROLLERS) {
            for (Method m : endpointMethods(c)) {
                SaCheckPermission a = m.getAnnotation(SaCheckPermission.class);
                if (a == null) {
                    continue;
                }
                for (String perm : a.value()) {
                    String[] parts = perm.split(":");
                    boolean ok = parts.length == 3 && "okr".equals(parts[0])
                            && !parts[1].isBlank() && !parts[2].isBlank();
                    if (!ok) {
                        bad.add(c.getSimpleName() + "#" + m.getName() + " -> " + perm);
                    }
                }
            }
        }
        if (!bad.isEmpty()) {
            fail("权限码格式不合规（应为 okr:域:动作）：\n  " + String.join("\n  ", bad));
        }
    }

    @Test
    @Tag("dev")
    @DisplayName("写操作（POST/PUT/DELETE）必须用 :link / :add / :edit / :remove 类权限，不得复用 :list")
    void writeEndpointsMustNotUseListPermission() {
        List<String> bad = new ArrayList<>();
        for (Class<?> c : CONTROLLERS) {
            for (Method m : endpointMethods(c)) {
                if (!isWriteMethod(m)) {
                    continue;
                }
                SaCheckPermission a = m.getAnnotation(SaCheckPermission.class);
                if (a == null) {
                    continue;
                }
                for (String perm : a.value()) {
                    if (perm.endsWith(":list") || perm.endsWith(":query")) {
                        bad.add(c.getSimpleName() + "#" + m.getName() + " (" + perm + ")");
                    }
                }
            }
        }
        if (!bad.isEmpty()) {
            fail("写操作复用了只读权限，等于「能看的人就能改」：\n  " + String.join("\n  ", bad));
        }
    }

    @Test
    @Tag("dev")
    @DisplayName("🔴 任务关联域不得存在任何「把任务完成度同步到 KR」的端点")
    void linkDomainMustNotExposeProgressSync() {
        List<String> offenders = new ArrayList<>();
        for (Method m : endpointMethods(TaskLinkController.class)) {
            String path = requestPath(TaskLinkController.class, m).toLowerCase();
            String name = m.getName().toLowerCase();
            // 关键词覆盖中英文两种可能的命名方式：sync/apply/auto 与 同步/回填/推进
            for (String kw : List.of("sync", "apply", "auto", "progress", "rollup",
                    "consolidate", "synchronize")) {
                if (path.contains(kw) || name.contains(kw)) {
                    offenders.add(TaskLinkController.class.getSimpleName() + "#" + m.getName()
                            + " -> " + path);
                }
            }
        }
        if (!offenders.isEmpty()) {
            fail("任务关联域出现了疑似「同步进度」的端点，这违反「任务完成 ≠ KR 达成」红线：\n  "
                    + String.join("\n  ", offenders));
        }
    }

    // ---------- 反射工具 ----------

    /** 取该 Controller 的对外端点方法（带任一路由注解的 public 方法） */
    private List<Method> endpointMethods(Class<?> controller) {
        List<Method> result = new ArrayList<>();
        for (Method m : controller.getDeclaredMethods()) {
            if (m.getAnnotation(GetMapping.class) != null
                    || m.getAnnotation(PostMapping.class) != null
                    || m.getAnnotation(PutMapping.class) != null
                    || m.getAnnotation(DeleteMapping.class) != null) {
                result.add(m);
            }
        }
        assertNotNull(result, controller.getSimpleName());
        return result;
    }

    private boolean isWriteMethod(Method m) {
        return m.getAnnotation(PostMapping.class) != null
                || m.getAnnotation(PutMapping.class) != null
                || m.getAnnotation(DeleteMapping.class) != null;
    }

    /** 拼出完整请求路径（类级 @RequestMapping + 方法级映射的第一个值） */
    private String requestPath(Class<?> controller, Method m) {
        StringBuilder sb = new StringBuilder();
        RequestMapping base = controller.getAnnotation(RequestMapping.class);
        if (base != null && base.value().length > 0) {
            sb.append(base.value()[0]);
        }
        for (var a : Arrays.asList(
                m.getAnnotation(GetMapping.class),
                m.getAnnotation(PostMapping.class),
                m.getAnnotation(PutMapping.class),
                m.getAnnotation(DeleteMapping.class))) {
            if (a == null) {
                continue;
            }
            String[] values = mappingValues(a);
            if (values.length > 0) {
                sb.append(values[0]);
            }
        }
        return sb.toString();
    }

    private String[] mappingValues(Object mapping) {
        if (mapping instanceof GetMapping g) {
            return g.value().length > 0 ? g.value() : g.path();
        }
        if (mapping instanceof PostMapping p) {
            return p.value().length > 0 ? p.value() : p.path();
        }
        if (mapping instanceof PutMapping p) {
            return p.value().length > 0 ? p.value() : p.path();
        }
        if (mapping instanceof DeleteMapping d) {
            return d.value().length > 0 ? d.value() : d.path();
        }
        return new String[0];
    }
}
