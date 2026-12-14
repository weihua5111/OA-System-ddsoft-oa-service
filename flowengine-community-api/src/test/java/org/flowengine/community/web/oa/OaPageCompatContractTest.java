package org.flowengine.community.web.oa;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * M4 community 批响应外形契约锁：端口纯化后控制器出口的 OaPageCompat.toMpPage
 * 重建 Page，与「实现侧同配方构造并经 selectPage 填充的 Page」Jackson 序列化
 * 结果必须逐字节相等——records/total/size/current/pages 等对外 JSON 键一字不变。
 */
@Tag("dev")
@DisplayName("community OA 出口 Page 重建序列化逐字等价")
class OaPageCompatContractTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void 重建Page与原版Page序列化键值逐字一致() throws Exception {
        List<Object> rows = List.of(Map.of("id", "1", "name", "甲"), Map.of("id", "2"));
        // 实现侧配方：new Page<>(pageNo, pageSize) + MP 填充 total/records
        Page<Object> original = new Page<>(3, 20);
        original.setRecords(rows);
        original.setTotal(57);

        PageResult<Object> pr = PageResult.of(rows, 57L, 3, 20);

        assertEquals(mapper.writeValueAsString(original),
                mapper.writeValueAsString(OaPageCompat.toMpPage(pr)));
    }

    @Test
    void 空页与总数为零时序列化外形一致() throws Exception {
        Page<Object> original = new Page<>(1, 10);
        original.setRecords(List.of());
        original.setTotal(0);

        PageResult<Object> pr = PageResult.of(List.of(), 0L, 1, 10);

        assertEquals(mapper.writeValueAsString(original),
                mapper.writeValueAsString(OaPageCompat.toMpPage(pr)));
    }
}
