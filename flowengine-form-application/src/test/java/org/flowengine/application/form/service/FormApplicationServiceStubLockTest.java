package org.flowengine.application.form.service;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 业务应用门面服务的桩行为锁定。
 *
 * <p>该服务全部方法为「功能待实现」占位桩：写路径抛固定文案 ServiceException，
 * 读路径返回空集合/零值。桩也是对外行为（前端按文案提示），逐字锁住，
 * 后续接入 AppModule 时本测试作为变更检测器。
 */
@Tag("dev")
class FormApplicationServiceStubLockTest {

    private final FormApplicationService service = new FormApplicationService();

    @Test
    void 保存应用_抛待实现文案逐字() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.save(Map.of()));
        assertEquals("应用保存功能待实现，请联系开发者", e.getMessage());
    }

    @Test
    void 删除应用_抛待实现文案逐字() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete("a1"));
        assertEquals("应用删除功能待实现，请联系开发者", e.getMessage());
    }

    @Test
    void 更新排序_抛待实现文案逐字() {
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.updateSortNo(new String[]{"a1"}, new Integer[]{1}));
        assertEquals("应用排序更新功能待实现，请联系开发者", e.getMessage());
    }

    @Test
    void 保存我的应用_抛待实现文案逐字() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.saveMyApp("u1", "a1"));
        assertEquals("保存我的应用功能待实现，请联系开发者", e.getMessage());
    }

    @Test
    void 删除我的应用_抛待实现文案逐字() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.deleteMyApp("u1", "a1"));
        assertEquals("删除我的应用功能待实现，请联系开发者", e.getMessage());
    }

    @Test
    void 应用列表查询_返回空集合() {
        assertTrue(service.findByIds(List.of("a1")).isEmpty());
        assertTrue(service.findList(null, null, null, null, null).isEmpty());
        assertTrue(service.getTopAppList(null, null, null, null, null).isEmpty());
        assertTrue(service.findMyAppList("u1").isEmpty());
        assertTrue(service.findAppSubscriptAppList(null, null, null, null, null).isEmpty());
    }

    @Test
    void 分页查询_返回空数据与零总数() {
        Map<String, Object> result = service.findPage(null, null, null, null, null, 2, 20,
                null, null, null, null, null);
        assertEquals(List.of(), result.get("data"));
        assertEquals(0, result.get("totalCount"));
        assertEquals(2, result.get("pageNo"));
        assertEquals(20, result.get("pageSize"));
    }

    @Test
    void 应用详情_仅回显id() {
        Map<String, Object> result = service.findOne("a1");
        assertEquals("a1", result.get("id"));
        assertEquals(1, result.size());
    }

    @Test
    void 角标数量_恒零() {
        assertEquals(0, service.findSubscriptAppNumById("a1"));
        assertTrue(service.getBatchBadgeCount("a1").isEmpty());
    }

    @Test
    void 最近使用_返回空数据与零总数() {
        Map<String, Object> result = service.findUsedApplication("u1");
        assertEquals(List.of(), result.get("data"));
        assertEquals(0, result.get("totalCount"));
    }
}