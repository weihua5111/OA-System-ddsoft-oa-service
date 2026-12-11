package org.flowengine.web.form;

import org.flowengine.application.form.dto.FormPermissionDTO;
import org.flowengine.application.form.service.FormPermissionApplicationService;
import org.flowengine.common.core.domain.R;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * FormTablePermissionController 契约锁定测试。
 *
 * <p>2026-12-12 M3 存量债务解除：Controller 原直连 FormTablePermissionMapper，
 * 数据访问下沉 FormPermissionApplicationService。本测试锁住对外表现逐字不变：
 * 成功路径 code=200 / msg=「操作成功」/ data 原样组装，失败路径 code=500 且
 * 文案为「前缀 + 异常消息」逐字拼接（前端可能按文案提示，改字等于改对外表现）。
 *
 * <p>用可记录参数的桩子类替代应用服务（form-api 测试 classpath 只有 JUnit，
 * 不引 Mockito）；checkUser / savePermission 依赖 LoginHelper 的 sa-token 上下文，
 * 其判定口径由应用层 FormPermissionApplicationServiceTableUserTest 锁定。
 */
@Tag("dev")
class FormTablePermissionControllerContractTest {

    /** 记录转发参数、可注入故障的应用服务桩。 */
    private static final class StubService extends FormPermissionApplicationService {
        private RuntimeException failure;
        private List<Map<String, Object>> userListResult;
        private FormPermissionDTO permissionResult;
        private Map<String, Object> pageResult;

        private Integer lastFormId;
        private String lastUserId;
        private List<String> lastUserIds;
        private String lastFormName;
        private String lastFormGroup;
        private Integer lastType;
        private Integer lastPageNo;
        private Integer lastPageSize;

        StubService() {
            super(null, null);
        }

        private void boom() {
            if (failure != null) {
                throw failure;
            }
        }

        @Override
        public List<Map<String, Object>> getTableUserList(Integer formId) {
            lastFormId = formId;
            boom();
            return userListResult;
        }

        @Override
        public void saveTableUser(Integer formId, String userId) {
            lastFormId = formId;
            lastUserId = userId;
            boom();
        }

        @Override
        public void batchSaveTableUser(Integer formId, List<String> userIds) {
            lastFormId = formId;
            lastUserIds = userIds;
            boom();
        }

        @Override
        public void deleteTableUser(Integer formId, String userId) {
            lastFormId = formId;
            lastUserId = userId;
            boom();
        }

        @Override
        public void deleteAllTableUser(Integer formId) {
            lastFormId = formId;
            boom();
        }

        @Override
        public FormPermissionDTO getPermission(Integer formId) {
            lastFormId = formId;
            boom();
            return permissionResult;
        }

        @Override
        public Map<String, Object> findFormPage(String formName, String formGroup, Integer type,
                                                Integer pageNo, Integer pageSize) {
            lastFormName = formName;
            lastFormGroup = formGroup;
            lastType = type;
            lastPageNo = pageNo;
            lastPageSize = pageSize;
            boom();
            return pageResult;
        }
    }

    // ==================== 获取人员列表 ====================

    @Test
    void 获取人员列表成功时参数透传且数据原样组装() {
        StubService stub = new StubService();
        List<Map<String, Object>> rows = List.of(new LinkedHashMap<>(Map.of("userId", "1")));
        stub.userListResult = rows;
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<List<Map<String, Object>>> r = controller.getTableUserList(7);

        assertEquals(200, r.getCode());
        assertEquals("操作成功", r.getMsg());
        assertSame(rows, r.getData());
        assertEquals(7, stub.lastFormId);
    }

    @Test
    void 获取人员列表失败文案逐字不变() {
        StubService stub = new StubService();
        stub.failure = new RuntimeException("数据库超时");
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<List<Map<String, Object>>> r = controller.getTableUserList(7);

        assertEquals(500, r.getCode());
        assertEquals("获取失败: 数据库超时", r.getMsg());
        assertNull(r.getData());
    }

    // ==================== 保存 / 批量保存 ====================

    @Test
    void 保存用户参数原样转发且成功返回操作成功() {
        StubService stub = new StubService();
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<Void> r = controller.saveUser(7, "1001");

        assertEquals(200, r.getCode());
        assertEquals("操作成功", r.getMsg());
        assertEquals(7, stub.lastFormId);
        assertEquals("1001", stub.lastUserId);
    }

    @Test
    void 保存用户失败文案逐字不变() {
        StubService stub = new StubService();
        stub.failure = new RuntimeException("数据库超时");
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<Void> r = controller.saveUser(7, "1001");

        assertEquals(500, r.getCode());
        assertEquals("保存失败: 数据库超时", r.getMsg());
    }

    @Test
    void 批量保存名单顺序与内容原样转发() {
        StubService stub = new StubService();
        FormTablePermissionController controller = new FormTablePermissionController(stub);
        List<String> userIds = List.of("3", "1", "2");

        R<Void> r = controller.batchSaveUsers(7, userIds);

        assertEquals(200, r.getCode());
        assertEquals(7, stub.lastFormId);
        assertSame(userIds, stub.lastUserIds);
    }

    @Test
    void 批量保存失败文案逐字不变() {
        StubService stub = new StubService();
        stub.failure = new RuntimeException("数据库超时");
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<Void> r = controller.batchSaveUsers(7, List.of("1001"));

        assertEquals(500, r.getCode());
        assertEquals("保存失败: 数据库超时", r.getMsg());
    }

    // ==================== 删除 ====================

    @Test
    void 删除用户参数原样转发且失败文案逐字不变() {
        StubService stub = new StubService();
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<Void> ok = controller.deleteUser(7, "1001");
        assertEquals(200, ok.getCode());
        assertEquals(7, stub.lastFormId);
        assertEquals("1001", stub.lastUserId);

        stub.failure = new RuntimeException("数据库超时");
        R<Void> fail = controller.deleteUser(7, "1001");
        assertEquals(500, fail.getCode());
        assertEquals("删除失败: 数据库超时", fail.getMsg());
    }

    @Test
    void 删除全部用户仅按formId转发且失败文案逐字不变() {
        StubService stub = new StubService();
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<Void> ok = controller.deleteAllUser(7);
        assertEquals(200, ok.getCode());
        assertEquals(7, stub.lastFormId);

        stub.failure = new RuntimeException("数据库超时");
        R<Void> fail = controller.deleteAllUser(7);
        assertEquals(500, fail.getCode());
        assertEquals("删除失败: 数据库超时", fail.getMsg());
    }

    // ==================== 设计权限 / 分页 ====================

    @Test
    void 获取设计权限失败文案逐字不变() {
        StubService stub = new StubService();
        stub.failure = new RuntimeException("表单不存在");
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<FormPermissionDTO> r = controller.getPermission(7);

        assertEquals(500, r.getCode());
        assertEquals("获取失败: 表单不存在", r.getMsg());
    }

    @Test
    void 分页查询参数含null原样转发且结果原样组装() {
        StubService stub = new StubService();
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("list", List.of());
        page.put("total", 0L);
        stub.pageResult = page;
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<Map<String, Object>> r = controller.findPage(null, null, null, 1, 10);

        assertEquals(200, r.getCode());
        assertSame(page, r.getData());
        assertNull(stub.lastFormName);
        assertNull(stub.lastFormGroup);
        assertNull(stub.lastType);
        assertEquals(1, stub.lastPageNo);
        assertEquals(10, stub.lastPageSize);
    }

    @Test
    void 分页查询失败文案逐字不变() {
        StubService stub = new StubService();
        stub.failure = new RuntimeException("数据库超时");
        FormTablePermissionController controller = new FormTablePermissionController(stub);

        R<Map<String, Object>> r = controller.findPage("名称", "分类", 2, 3, 20);

        assertEquals(500, r.getCode());
        assertEquals("查询失败: 数据库超时", r.getMsg());
        assertEquals("名称", stub.lastFormName);
        assertEquals("分类", stub.lastFormGroup);
        assertEquals(2, stub.lastType);
        assertEquals(3, stub.lastPageNo);
        assertEquals(20, stub.lastPageSize);
    }
}