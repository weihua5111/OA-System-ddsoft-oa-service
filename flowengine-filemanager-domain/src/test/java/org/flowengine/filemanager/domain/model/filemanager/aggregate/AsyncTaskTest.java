package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AsyncTask 纯数据聚合行为锁定测试（构造/默认值/访问器往返/equals 现状）。
 */
@Tag("dev")
@Tag("local")
class AsyncTaskTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        AsyncTask a = AsyncTask.builder()
                .id(1L).taskId("task1").taskType("zip").taskName("打包")
                .status("running").totalCount(10).processedCount(5).failedCount(1)
                .params("{}").result("ok").errorMsg("e")
                .createBy("u1").createTime(t).startTime(t).endTime(t.plusHours(1))
                .tenantCode("t1").version(2)
                .build();
        assertEquals(1L, a.getId());
        assertEquals("task1", a.getTaskId());
        assertEquals("zip", a.getTaskType());
        assertEquals("打包", a.getTaskName());
        assertEquals("running", a.getStatus());
        assertEquals(10, a.getTotalCount());
        assertEquals(5, a.getProcessedCount());
        assertEquals(1, a.getFailedCount());
        assertEquals("{}", a.getParams());
        assertEquals("ok", a.getResult());
        assertEquals("e", a.getErrorMsg());
        assertEquals("u1", a.getCreateBy());
        assertEquals(t, a.getCreateTime());
        assertEquals(t, a.getStartTime());
        assertEquals(t.plusHours(1), a.getEndTime());
        assertEquals("t1", a.getTenantCode());
        assertEquals(2, a.getVersion());
        a.setProcessedCount(6);
        a.setStatus("done");
        assertEquals(6, a.getProcessedCount());
        assertEquals("done", a.getStatus());
    }

    @Test
    void 无参构造器_默认值全null() {
        AsyncTask a = new AsyncTask();
        assertNull(a.getId());
        assertNull(a.getTaskId());
        assertNull(a.getStatus());
        assertNull(a.getTotalCount());
        assertNull(a.getVersion());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        AsyncTask a = AsyncTask.builder().id(1L).taskId("t").status("s").build();
        AsyncTask b = AsyncTask.builder().id(1L).taskId("t").status("s").build();
        AsyncTask c = AsyncTask.builder().id(1L).taskId("t").status("x").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertNotEquals(a, null);
        assertTrue(a.toString().contains("taskId=t"));
    }
}