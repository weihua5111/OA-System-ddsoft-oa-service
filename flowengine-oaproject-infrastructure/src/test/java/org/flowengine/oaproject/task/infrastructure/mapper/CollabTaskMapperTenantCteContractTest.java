package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.oaproject.task.infrastructure.repository.CollabTaskStorePortImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 回归（D1-03-02）：collab.task.delete 执行期 SQL 报 {@code column s.tenant_id does not exist}——
 * CollabTaskMapper 的递归 CTE 语句被 MyBatis-Plus 租户行拦截器自动改写给 CTE 别名 {@code s} 追加了
 * {@code s.tenant_id}（subtree 只产出 id 列）。
 *
 * <p>本测试锁定修复契约：① 递归 CTE 方法声明 {@code @InterceptorIgnore(tenantLine = "true")} 跳过自动改写；
 * ② SQL 里显式绑定 {@code tenant_id = #{tenantId}}（两段递归 + 最终语句），租户隔离不丢；
 * ③ 经端口调用时 tenantId 原样透传到 mapper。
 */
@Tag("dev")
@Tag("local")
@DisplayName("协同任务递归 CTE 租户隔离契约")
class CollabTaskMapperTenantCteContractTest {

    private static final String TENANT_PREDICATE = "tenant_id = #{tenantId}";

    @Test
    void recursiveCteMethodsMustIgnoreTenantInterceptorAndBindTenantExplicitly() throws Exception {
        // selectSubtreeIds：锚点 + 递归成员两处显式租户条件
        assertTenantCte("selectSubtreeIds", new Class<?>[] {Long.class, String.class}, Select.class, 2);
        // softDeleteSubtree：锚点 + 递归成员 + 最终 UPDATE 三处
        assertTenantCte("softDeleteSubtree", new Class<?>[] {Long.class, Long.class, String.class}, Update.class, 3);
        // restoreSubtree：同上
        assertTenantCte("restoreSubtree", new Class<?>[] {Long.class, String.class}, Update.class, 3);
        // deleteForeverSubtree：同上
        assertTenantCte("deleteForeverSubtree", new Class<?>[] {Long.class, String.class}, Delete.class, 3);
    }

    @Test
    void storePortMustPassTenantIdThroughToMapper() {
        CollabTaskMapper mapper = mock(CollabTaskMapper.class);
        CollabTaskStorePortImpl port = new CollabTaskStorePortImpl(mapper);

        port.selectSubtreeIds(7L, "000000");
        verify(mapper).selectSubtreeIds(7L, "000000");

        port.softDeleteSubtree(7L, 9L, "000000");
        verify(mapper).softDeleteSubtree(7L, 9L, "000000");

        port.restoreSubtree(7L, "000000");
        verify(mapper).restoreSubtree(7L, "000000");

        port.deleteForeverSubtree(7L, "000000");
        verify(mapper).deleteForeverSubtree(7L, "000000");
    }

    private static void assertTenantCte(String methodName, Class<?>[] paramTypes,
                                        Class<? extends Annotation> sqlAnnotation, int expectedTenantPredicates)
            throws Exception {
        Method m = CollabTaskMapper.class.getMethod(methodName, paramTypes);

        // ① 跳过租户拦截器自动改写（否则 PostgreSQL 报 column s.tenant_id does not exist）
        InterceptorIgnore ignore = m.getAnnotation(InterceptorIgnore.class);
        assertNotNull(ignore, methodName + " 必须声明 @InterceptorIgnore");
        assertEquals("true", ignore.tenantLine(), methodName + " 必须跳过 tenantLine 自动改写");

        // ② SQL 显式绑定 tenant_id（锚点/递归成员/最终语句），不允许出现被注入的 s.tenant_id
        Annotation ann = m.getAnnotation(sqlAnnotation);
        assertNotNull(ann, methodName + " 缺少 SQL 注解");
        String sql = String.join("\n", sqlValue(sqlAnnotation, ann));
        long predicateCount = Arrays.stream(sql.split("\\R"))
            .filter(line -> line.contains(TENANT_PREDICATE))
            .count();
        assertEquals(expectedTenantPredicates, predicateCount,
            methodName + " 必须在锚点/递归成员/最终语句里显式绑定 tenant_id:\n" + sql);
        assertTrue(!sql.contains("s.tenant_id"), methodName + " 不得依赖/出现 CTE 别名 s 的 tenant_id");
        assertTrue(sql.contains("t.tenant_id = #{tenantId}"), methodName + " 递归步骤必须限制 t.tenant_id");

        // ③ 方法签名必须声明 @Param("tenantId") 的 String 参数
        boolean hasTenantParam = false;
        for (Parameter p : m.getParameters()) {
            Param param = p.getAnnotation(Param.class);
            if (param != null && "tenantId".equals(param.value()) && p.getType() == String.class) {
                hasTenantParam = true;
            }
        }
        assertTrue(hasTenantParam, methodName + " 必须声明 @Param(\"tenantId\") String tenantId");
    }

    private static String[] sqlValue(Class<? extends Annotation> sqlAnnotation, Annotation ann) throws Exception {
        if (sqlAnnotation == Select.class) {
            return ((Select) ann).value();
        }
        if (sqlAnnotation == Update.class) {
            return ((Update) ann).value();
        }
        if (sqlAnnotation == Delete.class) {
            return ((Delete) ann).value();
        }
        throw new IllegalStateException("unsupported SQL annotation: " + sqlAnnotation);
    }
}
