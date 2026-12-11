package org.flowengine.dataquery.domain.value;

import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 次数主体值对象单元测试：登录用户优先，匿名按 IP，空 IP 落默认地址。
 */
@Tag("dev")
@Tag("local")
class QuerySubjectTest {

    @Test
    void 主体_登录用户优先于IP() {
        QuerySubject subject = QuerySubject.of(7L, "1.2.3.4");
        assertEquals(DataQueryCodes.SUBJECT_USER, subject.type());
        assertEquals("7", subject.key());
    }

    @Test
    void 主体_匿名按IP() {
        QuerySubject subject = QuerySubject.of(null, "1.2.3.4");
        assertEquals(DataQueryCodes.SUBJECT_IP, subject.type());
        assertEquals("1.2.3.4", subject.key());
    }

    @Test
    void 主体_null与空白IP落默认地址() {
        assertEquals("0.0.0.0", QuerySubject.of(null, null).key());
        assertEquals("0.0.0.0", QuerySubject.of(null, "  ").key());
    }
}