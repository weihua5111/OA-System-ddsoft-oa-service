package org.flowengine.database.security;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.database.domain.dto.ColumnDefineDTO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 动态建表的租户列注入契约。
 *
 * <p>锁三件事：① 用户自行声明 tenant_id 必须报错而不是静默跳过；
 * ② 生成的 DDL 片段带非空默认值；③ 无 Spring 上下文时兜底到 000000，
 * 绝不能把 null 或空串拼进 DEFAULT —— 那会让新表默认租户与拦截器查询值不一致，
 * 表现为「数据写进去查不出来」。
 *
 * <p>{@code @Tag("local")} 必须打：根 pom 用 {@code <groups>${test.groups}</groups>}
 * 做标签过滤，无标签的测试任何 profile 下都不执行，绿灯会是假的。
 */
@Tag("local")
class TenantColumnDdlTest {

    private ColumnDefineDTO col(String name) {
        ColumnDefineDTO c = new ColumnDefineDTO();
        c.setColumnName(name);
        return c;
    }

    @Test
    void rejectUserDeclared_whenTenantColumnPresent_shouldThrow() {
        assertThrows(ServiceException.class,
                () -> TenantColumnDdl.rejectUserDeclared(List.of(col("id"), col("tenant_id"))));
    }

    @Test
    void rejectUserDeclared_whenTenantColumnUpperCase_shouldThrow() {
        // 列名大小写不敏感：PG 未加引号的标识符会折叠成小写，大写写法同样会撞上保留列
        assertThrows(ServiceException.class,
                () -> TenantColumnDdl.rejectUserDeclared(List.of(col("TENANT_ID"))));
    }

    @Test
    void rejectUserDeclared_whenNoTenantColumn_shouldPass() {
        // 显式断言而不是「调用没抛就算过」：无断言的用例会被 check_test_quality 门禁拦下，
        // 也无法在方法被改成静默跳过时给出区分度。
        assertDoesNotThrow(() -> TenantColumnDdl.rejectUserDeclared(List.of(col("id"), col("name"))));
    }

    @Test
    void appendFragment_shouldContainNotNullDefaultAndFallbackTenant() {
        String frag = TenantColumnDdl.appendFragment();
        // 单测无 Spring 上下文，SpringUtils.getProperty 会抛错或返回 null，
        // 必须走兜底而不是把 null 拼进 SQL
        assertTrue(frag.contains("\"tenant_id\""), "片段应含带引号的租户列名: " + frag);
        assertTrue(frag.contains("VARCHAR(20) NOT NULL DEFAULT '000000'"),
                "片段应是 VARCHAR(20) NOT NULL 且默认 000000: " + frag);
        assertTrue(frag.startsWith(",\n"), "片段应能直接追加到列定义末尾: " + frag);
        assertEquals(-1, frag.indexOf("null"), "片段不得含 null 字面量: " + frag);
    }
}
