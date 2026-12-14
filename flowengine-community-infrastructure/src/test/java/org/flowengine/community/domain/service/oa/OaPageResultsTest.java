package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * M4 community 批端口纯化适配器契约锁：
 * IPage→PageResult 转换必须逐字携带 records 引用、total 与"实际生效"的
 * current/size（合同台账 clampSize 后 size≠入参 pageSize 的场景），
 * 这是 api 侧重建同外形 Page、响应 JSON 契约不变的前提。
 */
@Tag("dev")
@DisplayName("community OA 端口分页适配器取值锁定")
class OaPageResultsTest {

    @Test
    void 转换后记录引用总数与实际分页参数逐字保持() {
        Page<Object> page = new Page<>(3, 15);
        List<Object> rows = List.of("a", "b");
        page.setRecords(rows);
        page.setTotal(57);

        PageResult<Object> pr = OaPageResults.from(page);

        assertSame(rows, pr.getRows());
        assertEquals(57L, pr.getTotal());
        assertEquals(3, pr.getPageNum());
        assertEquals(15, pr.getPageSize());
    }

    @Test
    void size被实现侧钳制时按钳制后取值回传() {
        // 模拟 clampSize(5000)->100 的实际生效值
        Page<Object> page = new Page<>(2, 100);
        page.setRecords(List.of());
        page.setTotal(0);

        PageResult<Object> pr = OaPageResults.from(page);

        assertEquals(100, pr.getPageSize(), "必须回传 Page 实例上的生效 size，而不是调用方入参");
        assertEquals(2, pr.getPageNum());
    }

    @Test
    void 泛型版同样逐字携带() {
        Page<String> page = new Page<>(1, 20);
        page.setRecords(List.of("x"));
        page.setTotal(1);

        PageResult<String> pr = OaPageResults.fromTyped(page);

        assertEquals(List.of("x"), pr.getRows());
        assertEquals(1L, pr.getTotal());
    }
}
