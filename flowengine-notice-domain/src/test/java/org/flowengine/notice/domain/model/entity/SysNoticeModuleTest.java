package org.flowengine.notice.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261212-chenweihua
 * 通知模块实体规则测试：新增缺省、用户配置覆盖副本的字段边界、
 * 合并的顺序/原实例/同码后者胜口径。
 */
@Tag("dev")
class SysNoticeModuleTest {

    private SysNoticeModule module(String code, String name) {
        SysNoticeModule m = new SysNoticeModule();
        m.setId("id-" + code);
        m.setCode(code);
        m.setName(name);
        m.setType("1");
        m.setSortNo(3);
        m.setStatus("0");
        m.setPackupMode("1");
        m.setDisplayMode("1");
        m.setRing("1");
        m.setOptionType("1");
        return m;
    }

    private SysNoticeOptions option(String code, String status, String packup, String display, String ring) {
        SysNoticeOptions o = new SysNoticeOptions();
        o.setCode(code);
        o.setStatus(status);
        o.setPackupMode(packup);
        o.setDisplayMode(display);
        o.setRing(ring);
        return o;
    }

    @Test
    void 新增缺省_32位无横线ID与创建审计() {
        SysNoticeModule m = module("a", "审批");
        m.initForCreate("9001");
        assertNotNull(m.getId());
        assertEquals(32, m.getId().length());
        assertTrue(m.getId().matches("[0-9a-f]{32}"));
        assertEquals("9001", m.getCreateBy());
        assertEquals("0", m.getDelFlag());
        assertNotNull(m.getCreateTime());
    }

    @Test
    void 新增缺省不动业务字段() {
        SysNoticeModule m = module("a", "审批");
        m.initForCreate("9001");
        assertEquals("a", m.getCode());
        assertEquals("审批", m.getName());
        assertEquals("1", m.getType());
        assertEquals(3, m.getSortNo());
        assertEquals("0", m.getStatus());
        assertEquals("1", m.getOptionType());
    }

    @Test
    void 覆盖副本四字段取自用户配置() {
        SysNoticeModule m = module("a", "审批");
        SysNoticeModule r = m.withUserOverrides(option("a", "1", "2", "2", "0"));
        assertEquals("1", r.getStatus());
        assertEquals("2", r.getPackupMode());
        assertEquals("2", r.getDisplayMode());
        assertEquals("0", r.getRing());
    }

    @Test
    void 覆盖副本其余六字段沿用模块() {
        SysNoticeModule m = module("a", "审批");
        SysNoticeModule r = m.withUserOverrides(option("a", "1", "2", "2", "0"));
        assertEquals("id-a", r.getId());
        assertEquals("a", r.getCode());
        assertEquals("审批", r.getName());
        assertEquals("1", r.getType());
        assertEquals(3, r.getSortNo());
        assertEquals("1", r.getOptionType());
    }

    @Test
    void 覆盖副本不携带审计与统计字段() {
        SysNoticeModule m = module("a", "审批");
        m.setCreateBy("admin");
        m.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        m.setUpdateBy("editor");
        m.setUpdateTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        m.setDelFlag("0");
        m.setTenantCode("t1");
        m.setCount(9L);
        SysNoticeModule r = m.withUserOverrides(option("a", "1", "2", "2", "0"));
        assertNull(r.getCreateBy());
        assertNull(r.getCreateTime());
        assertNull(r.getUpdateBy());
        assertNull(r.getUpdateTime());
        assertNull(r.getDelFlag());
        assertNull(r.getTenantCode());
        assertNull(r.getCount());
    }

    @Test
    void 用户配置null值也照盖() {
        SysNoticeModule m = module("a", "审批");
        SysNoticeModule r = m.withUserOverrides(option("a", null, null, null, null));
        assertNull(r.getStatus());
        assertNull(r.getPackupMode());
        assertNull(r.getDisplayMode());
        assertNull(r.getRing());
    }

    @Test
    void 合并顺序跟随模块列表且未覆盖返回原实例() {
        SysNoticeModule m1 = module("a", "审批");
        SysNoticeModule m2 = module("b", "日程");
        List<SysNoticeModule> result = SysNoticeModule.mergeUserOptions(
                List.of(m1, m2), List.of(option("b", "1", "2", "2", "0")));
        assertEquals(2, result.size());
        assertSame(m1, result.get(0));
        assertEquals("b", result.get(1).getCode());
        assertEquals("1", result.get(1).getStatus());
    }

    @Test
    void 合并同码用户配置后者覆盖前者() {
        SysNoticeModule m = module("a", "审批");
        List<SysNoticeModule> result = SysNoticeModule.mergeUserOptions(List.of(m), List.of(
                option("a", "0", "1", "1", "1"),
                option("a", "1", "2", "2", "0")));
        assertEquals("1", result.get(0).getStatus());
        assertEquals("2", result.get(0).getPackupMode());
    }

    @Test
    void 合并空选项列表全部原样返回() {
        SysNoticeModule m1 = module("a", "审批");
        SysNoticeModule m2 = module("b", "日程");
        List<SysNoticeModule> result = SysNoticeModule.mergeUserOptions(List.of(m1, m2), List.of());
        assertEquals(2, result.size());
        assertSame(m1, result.get(0));
        assertSame(m2, result.get(1));
    }
}