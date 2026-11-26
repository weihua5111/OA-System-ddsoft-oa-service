package org.flowengine.answer.api.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 控制器契约测试（Task 10）：端点总数对账 + 权限注解口径。
 * 20261126-chenweihua：设计书 §4.3 端点清单逐条落地后总数钉死 37
 * （Question 12 / Answer 7 / Comment 3 / Invite 2 / Bounty 1 / Admin 10 / Meta 2），多一少一都炸。
 *
 * <p>权限口径（控制器裁决）：菜单种子只含 answer:question:list / answer:question:publish /
 * answer:answer:publish / answer:admin:list / answer:admin:edit 五个 perms——
 * 仅这些端点允许挂 @SaCheckPermission，其余交互端点挂任何权限注解都会造成全员 403，此处钉死。
 */
@Tag("dev")
@DisplayName("问答控制器契约：端点对账与权限口径")
class AnswerControllerContractTest {

    private static final List<Class<?>> CONTROLLERS = List.of(
            QuestionController.class, AnswerController.class, CommentController.class,
            InviteController.class, BountyController.class, AnswerAdminController.class,
            MetaController.class);

    private static final List<Class<? extends Annotation>> MAPPINGS = List.of(
            GetMapping.class, PostMapping.class, PutMapping.class, DeleteMapping.class);

    /** 允许挂权限注解的方法白名单（控制器→方法名→perms） */
    private static final Map<Class<?>, Map<String, String>> SEEDED = Map.of(
            QuestionController.class, Map.of(
                    "list", "answer:question:list",
                    "publish", "answer:question:publish"),
            AnswerController.class, Map.of(
                    "publish", "answer:answer:publish"),
            AnswerAdminController.class, Map.of(
                    "listCategories", "answer:admin:list",
                    "pageTags", "answer:admin:list",
                    "pageQuestions", "answer:admin:list",
                    "createCategory", "answer:admin:edit",
                    "updateCategory", "answer:admin:edit",
                    "deleteCategory", "answer:admin:edit",
                    "deleteTag", "answer:admin:edit",
                    "markTop", "answer:admin:edit",
                    "closeQuestion", "answer:admin:edit",
                    "deleteQuestion", "answer:admin:edit"));

    private static boolean isEndpoint(Method m) {
        return MAPPINGS.stream().anyMatch(m::isAnnotationPresent);
    }

    private static long endpointCount(Class<?> controller) {
        return Arrays.stream(controller.getDeclaredMethods()).filter(AnswerControllerContractTest::isEndpoint).count();
    }

    @Test
    @DisplayName("端点总数 37：Question 12 / Answer 7 / Comment 3 / Invite 2 / Bounty 1 / Admin 10 / Meta 2")
    void endpointCountMatchesDesign() {
        assertEquals(12, endpointCount(QuestionController.class), "QuestionController");
        assertEquals(7, endpointCount(AnswerController.class), "AnswerController");
        assertEquals(3, endpointCount(CommentController.class), "CommentController");
        assertEquals(2, endpointCount(InviteController.class), "InviteController");
        assertEquals(1, endpointCount(BountyController.class), "BountyController");
        assertEquals(10, endpointCount(AnswerAdminController.class), "AnswerAdminController");
        assertEquals(2, endpointCount(MetaController.class), "MetaController");
        long total = CONTROLLERS.stream().mapToLong(AnswerControllerContractTest::endpointCount).sum();
        assertEquals(37, total, "设计书 §4.3 端点总数");
    }

    @Test
    @DisplayName("种子权限逐字挂对：5 个 perms 覆盖的端点一个不少、注解值一字不差")
    void seededPermissionsExact() {
        for (Map.Entry<Class<?>, Map<String, String>> entry : SEEDED.entrySet()) {
            for (Map.Entry<String, String> perm : entry.getValue().entrySet()) {
                Method method = findMethod(entry.getKey(), perm.getKey());
                SaCheckPermission annotation = method.getAnnotation(SaCheckPermission.class);
                assertNotNull(annotation, entry.getKey().getSimpleName() + "." + perm.getKey() + " 必须挂权限注解");
                assertTrue(Arrays.asList(annotation.value()).contains(perm.getValue()),
                        entry.getKey().getSimpleName() + "." + perm.getKey() + " perms 应为 " + perm.getValue());
            }
        }
    }

    @Test
    @DisplayName("交互端点零权限注解：like/collect/comment/invite/bounty/accept/detail/my/meta 靠全局登录校验")
    void interactionEndpointsHaveNoPermissionAnnotation() {
        for (Class<?> controller : CONTROLLERS) {
            Set<String> allowed = SEEDED.getOrDefault(controller, Map.of()).keySet();
            for (Method method : controller.getDeclaredMethods()) {
                if (isEndpoint(method) && !allowed.contains(method.getName())) {
                    assertNull(method.getAnnotation(SaCheckPermission.class),
                            controller.getSimpleName() + "." + method.getName()
                                    + " 挂了未种子权限注解，会造成全员 403");
                }
            }
        }
    }

    private static Method findMethod(Class<?> controller, String name) {
        return Arrays.stream(controller.getDeclaredMethods())
                .filter(m -> m.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError(controller.getSimpleName() + " 缺少端点方法 " + name));
    }
}
