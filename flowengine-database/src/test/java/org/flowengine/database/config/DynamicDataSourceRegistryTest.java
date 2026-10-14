package org.flowengine.database.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * 20261014-chenweihua: 数据源标识格式的回归护栏（FE5.4）。
 *
 * <p>为什么单独为一行字符串拼接写测试：FE5.4 的缺陷不是「忘了关连接池」，
 * 而是 {@code "db_conn_" + connectionId} 这行拼接散落在 5 个类里各写一遍，
 * 而 {@link DynamicDataSourceRegistry#removeDataSource(String)} 全项目零调用 ——
 * 拼接方与移除方没有共同出处，就必然出现只拼不删。
 * 收口成 {@link DynamicDataSourceRegistry#keyOf(long)} 之后，
 * 本测试负责钉死「单一出处产出的格式 == 存量 5 处手写字面量」，
 * 谁改了格式而不改存量调用点，这里立刻红。</p>
 */
@Tag("dev")
class DynamicDataSourceRegistryTest {

    @Nested
    @DisplayName("① keyOf 格式")
    class KeyFormat {

        @Test
        @DisplayName("拼接结果为 db_conn_<id>")
        void basicFormat() {
            assertEquals("db_conn_1", DynamicDataSourceRegistry.keyOf(1L));
            assertEquals("db_conn_2109975688404418561", DynamicDataSourceRegistry.keyOf(2109975688404418561L));
        }

        @Test
        @DisplayName("🔴 与存量 5 处手写字面量必须逐字一致（改格式不改调用点 ⇒ 缓存全失效）")
        void matchesLegacyLiteral() {
            long id = 42L;
            // 存量调用点（SqlEditor / TableObject / TableData / CsvImport / StreamingExport）的写法
            String legacyLiteral = "db_conn_" + id;
            assertEquals(legacyLiteral, DynamicDataSourceRegistry.keyOf(id),
                    "🔴 keyOf 与存量字面量不一致会让新旧 key 指向两个不同的缓存条目");
        }

        @Test
        @DisplayName("不同连接 ID 不得碰撞")
        void noCollision() {
            assertNotEquals(DynamicDataSourceRegistry.keyOf(1L), DynamicDataSourceRegistry.keyOf(11L));
            assertFalse(DynamicDataSourceRegistry.keyOf(1L).equals(DynamicDataSourceRegistry.keyOf(11L)));
        }
    }
}
