package org.flowengine.superform.domain.rule;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 逗号分隔 ID 名单纯规则单元测试。
 * <p>
 * 锁住两套刻意并存的口径：去重（join/splitDistinct/splitDistinctSet）与不去重（split），
 * 以及空白输入落空串/空集、null 元素剔除、trim 与保序。
 */
@Tag("dev")
@Tag("local")
class SuperFormIdRulesTest {

    @Test
    void join_去空白去空项去重保序() {
        assertEquals("U3,U4", SuperFormIdRules.join(Arrays.asList(" U3 ", null, "", "U4", "U3", "  ")));
    }

    @Test
    void join_null与空列表落空串() {
        assertEquals("", SuperFormIdRules.join(null));
        assertEquals("", SuperFormIdRules.join(List.of()));
        assertEquals("", SuperFormIdRules.join(Arrays.asList(null, " ")));
    }

    @Test
    void split_不去重() {
        assertEquals(List.of("3", "3", "4"), SuperFormIdRules.split("3,3,4"));
        assertEquals(List.of("a", "b"), SuperFormIdRules.split(" a , b ,, "));
    }

    @Test
    void split_空白落空列表() {
        assertEquals(List.of(), SuperFormIdRules.split(null));
        assertEquals(List.of(), SuperFormIdRules.split(" "));
    }

    @Test
    void splitDistinct_去重保序() {
        assertEquals(List.of("a", "b"), SuperFormIdRules.splitDistinct(" a , b ,, a "));
        assertEquals(List.of(), SuperFormIdRules.splitDistinct(null));
    }

    @Test
    void splitDistinctSet_去重保序且为LinkedHashSet() {
        Set<String> set = SuperFormIdRules.splitDistinctSet(" U3 , U4 ,, U3 , ");
        assertEquals(List.of("U3", "U4"), new ArrayList<>(set));
    }

    @Test
    void splitDistinctSet_空白落不可变空集_null查询NPE为存量语义() {
        Set<String> empty = SuperFormIdRules.splitDistinctSet(" ");
        assertEquals(Set.of(), empty);
        // Set.of().contains(null) 抛 NPE——未登录且无协作人时的存量口径，刻意保持
        assertThrows(NullPointerException.class, () -> empty.contains(null));
    }

    @Test
    void splitDistinctSet_非空白集合允许null查询不抛() {
        Set<String> set = SuperFormIdRules.splitDistinctSet("U3");
        assertEquals(false, set.contains(null));
    }
}