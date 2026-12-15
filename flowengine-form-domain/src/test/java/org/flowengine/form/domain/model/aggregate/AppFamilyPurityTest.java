package org.flowengine.form.domain.model.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M4（ADR-0006）F1 批锁定测试：App 族 5 个聚合根剥离 MyBatis-Plus 注解后
 * 域层纯净且字段契约逐字不变。
 *
 * <p>剥离前提：App/AppClassify/AppClassifyPermission/AppRecentlyUsed/AppQuickly 的
 * Mapper 泛型早已挂在 infrastructure 侧 PO（{@code org.flowengine.infrastructure.form.persistence.*PO}），
 * 聚合根上的 {@code @TableName}/{@code @TableId}/{@code @TableLogic}/{@code @TableField}
 * 是归位批次遗留死注解，删除不改变任何 SQL 与 Jackson 序列化形状。
 * AppQuickly 为 F1 批缓收项（当时另一工作线正做其字段对库重构），该重构未落 main，
 * 本波按现 HEAD 旧字段集补收，五类全集恢复。
 *
 * <p>本测试锁两件事：① 类与字段上不再出现任何 {@code com.baomidou} 注解；
 * ② 声明字段名集合与剥离前逐字一致（含 updateTime 审计列与非库字段 num 等），
 * 差分必须为 0——防止后续波次顺手增删字段。
 */
@Tag("dev")
class AppFamilyPurityTest {

    private static List<Class<?>> targets() {
        return List.of(App.class, AppClassify.class, AppClassifyPermission.class,
                AppRecentlyUsed.class, AppQuickly.class);
    }

    private static List<String> declaredFieldNames(Class<?> clazz) {
        return Arrays.stream(clazz.getDeclaredFields())
                .filter(f -> !f.isSynthetic() && !java.lang.reflect.Modifier.isStatic(f.getModifiers()))
                .map(Field::getName)
                .collect(Collectors.toList());
    }

    @Test
    void App族五个聚合根类与字段上均无MyBatisPlus注解() {
        for (Class<?> clazz : targets()) {
            assertNoBaomidouAnnotations(clazz, clazz.getDeclaredAnnotations());
            for (Field f : clazz.getDeclaredFields()) {
                assertNoBaomidouAnnotations(clazz, f.getDeclaredAnnotations());
            }
        }
    }

    @Test
    void App聚合根字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "uuid", "appName", "appNoun", "source", "linkType", "linkUrl",
                "openMode", "tableFormId", "dataSelectorId", "busFlowId", "busFlowStepId",
                "webIcon", "appIcon", "appGroup", "subscriptUrl", "appShowStatus", "sortNo",
                "menuId", "modelId", "oaOpenType", "appDescription", "price", "isTrial",
                "trialDay", "trialVesion", "computerIcon", "phoneIcon", "tableIcon",
                "popUpHeight", "popUpWidth", "createBy", "createTime", "updateBy",
                "updateTime", "delFlag", "remark", "num"),
                declaredFieldNames(App.class));
    }

    @Test
    void AppClassify聚合根字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "groupName", "parentId", "icon", "appIcon", "displayDiagram",
                "backgroundImage", "sort", "topping", "listStyle", "pcShow", "appShow",
                "briefIntroduction", "titleColour", "briefIntroductionColour", "agencyWork",
                "workDone", "groupParameter", "title", "createBy", "createTime", "updateBy",
                "updateTime", "delFlag", "remark"),
                declaredFieldNames(AppClassify.class));
    }

    @Test
    void AppClassifyPermission值对象字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "classifyId", "permissionType", "targetId", "targetName", "createTime"),
                declaredFieldNames(AppClassifyPermission.class));
    }


    @Test
    void AppRecentlyUsed值对象字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "appId", "source", "userId", "clickNums", "createTime", "updateTime",
                "num", "appName", "appIcon", "linkType", "linkUrl"),
                declaredFieldNames(AppRecentlyUsed.class));
    }

    @Test
    void AppQuickly聚合根字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "title", "appList", "img", "sortNo", "status",
                "createBy", "createTime", "updateBy", "updateTime", "delFlag"),
                declaredFieldNames(AppQuickly.class));
    }

    private static void assertNoBaomidouAnnotations(Class<?> owner, Annotation[] annotations) {
        for (Annotation a : annotations) {
            assertTrue(!a.annotationType().getName().startsWith("com.baomidou"),
                    owner.getSimpleName() + " 上残留禁用注解: " + a.annotationType().getName());
        }
    }
}
