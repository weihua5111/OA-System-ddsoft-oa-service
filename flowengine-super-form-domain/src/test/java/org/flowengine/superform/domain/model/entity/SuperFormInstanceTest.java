package org.flowengine.superform.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 超级表单实例实体纯规则单元测试。
 * <p>
 * 锁住权限八键口径与键序、五个写守卫的判定条件与文案、创建缺省、
 * 成员补丁（校验新值）、协作人集合/列表两套口径、bizKey 派生。
 */
@Tag("dev")
@Tag("local")
class SuperFormInstanceTest {

    /** 创建人 U1、负责人 U2、协作人 U3/U4 */
    private static SuperFormInstance instance() {
        return new SuperFormInstance().setId(5L).setConfigId(1L).setBizKey("superform:5")
                .setTitle("采购实例").setCreateBy("U1").setOwnerId("U2").setCollaboratorIds("U3, U4");
    }

    // ==================== 权限谓词与八键 ====================

    @Test
    void 权限_创建人八键与键序() {
        Map<String, Object> p = instance().resolvePermissions("U1", false);
        assertEquals(List.of("isCreator", "isOwner", "isCollaborator", "isSharedTo",
                "canEdit", "canComment", "canShare", "onlyOwnData"), new ArrayList<>(p.keySet()));
        assertEquals(true, p.get("isCreator"));
        assertEquals(false, p.get("isOwner"));
        assertEquals(false, p.get("isCollaborator"));
        assertEquals(false, p.get("isSharedTo"));
        assertEquals(true, p.get("canEdit"));
        assertEquals(true, p.get("canComment"));
        assertEquals(true, p.get("canShare"));
        assertEquals(false, p.get("onlyOwnData"));
    }

    @Test
    void 权限_负责人与创建人同权() {
        Map<String, Object> p = instance().resolvePermissions("U2", false);
        assertEquals(true, p.get("isOwner"));
        assertEquals(true, p.get("canEdit"));
        assertEquals(false, p.get("onlyOwnData"));
    }

    @Test
    void 权限_协作人只可评论且只看自己数据() {
        Map<String, Object> p = instance().resolvePermissions("U3", false);
        assertEquals(true, p.get("isCollaborator"));
        assertEquals(false, p.get("canEdit"));
        assertEquals(true, p.get("canComment"));
        assertEquals(false, p.get("canShare"));
        assertEquals(true, p.get("onlyOwnData"));
    }

    @Test
    void 权限_被分享人只读() {
        Map<String, Object> p = instance().resolvePermissions("U8", true);
        assertEquals(true, p.get("isSharedTo"));
        assertEquals(false, p.get("canEdit"));
        assertEquals(false, p.get("canComment"));
        assertEquals(false, p.get("canShare"));
        assertEquals(false, p.get("onlyOwnData"));
    }

    @Test
    void 权限_陌生人全false() {
        Map<String, Object> p = instance().resolvePermissions("U9", false);
        assertEquals(false, p.get("isCreator"));
        assertEquals(false, p.get("isCollaborator"));
        assertEquals(false, p.get("canComment"));
    }

    @Test
    void 权限_未登录且无协作人时NPE为存量语义() {
        SuperFormInstance instance = instance().setCollaboratorIds(" ");
        assertThrows(NullPointerException.class, () -> instance.resolvePermissions(null, false));
    }

    @Test
    void 权限_未登录但有协作人时不抛() {
        Map<String, Object> p = instance().resolvePermissions(null, false);
        assertEquals(false, p.get("isCreator"));
        assertEquals(false, p.get("isCollaborator"));
    }

    @Test
    void 谓词_isCreator_isOwner_isCollaborator() {
        SuperFormInstance instance = instance();
        assertTrue(instance.isCreator("U1"));
        assertFalse(instance.isCreator("U2"));
        assertFalse(instance.isCreator(null));
        assertTrue(instance.isOwner("U2"));
        assertFalse(instance.isOwner(null));
        assertTrue(instance.isCollaborator("U3"));
        assertFalse(instance.isCollaborator("U9"));
    }

    // ==================== 写守卫 ====================

    @Test
    void 编辑守卫_创建人负责人放行_其余拒绝文案() {
        SuperFormInstance instance = instance();
        instance.requireEditable("U1", false);
        instance.requireEditable("U2", false);
        assertEquals("只有创建人或负责人可以编辑主表表单",
                assertThrows(ServiceException.class, () -> instance.requireEditable("U3", false)).getMessage());
        assertEquals("只有创建人或负责人可以编辑主表表单",
                assertThrows(ServiceException.class, () -> instance.requireEditable("U8", true)).getMessage());
    }

    @Test
    void 评论守卫_协作人放行_被分享人拒绝文案() {
        SuperFormInstance instance = instance();
        instance.requireCommentable("U3", false);
        assertEquals("你没有该超级表单实例的评论权限",
                assertThrows(ServiceException.class, () -> instance.requireCommentable("U8", true)).getMessage());
    }

    @Test
    void 管理守卫_协作人拒绝文案() {
        SuperFormInstance instance = instance();
        instance.requireManageable("U1", false);
        assertEquals("只有创建人或负责人可以分享或修改协作人",
                assertThrows(ServiceException.class, () -> instance.requireManageable("U3", false)).getMessage());
    }

    @Test
    void 行新增守卫_协作人放行_被分享人拒绝文案() {
        SuperFormInstance instance = instance();
        instance.requireRowCreatable("U3", false);
        assertEquals("你没有该超级表单实例的数据操作权限",
                assertThrows(ServiceException.class, () -> instance.requireRowCreatable("U8", true)).getMessage());
    }

    @Test
    void 行写守卫_创建人改任意行_协作人只改自己_其余拒绝() {
        SuperFormInstance instance = instance();
        instance.requireRowWritable("U1", false, "别人");
        instance.requireRowWritable("U1", false, null);
        instance.requireRowWritable("U3", false, "U3");
        assertEquals("协作人只能修改自己创建的数据",
                assertThrows(ServiceException.class, () -> instance.requireRowWritable("U3", false, "U4")).getMessage());
        assertEquals("协作人只能修改自己创建的数据",
                assertThrows(ServiceException.class, () -> instance.requireRowWritable("U3", false, null)).getMessage());
        assertEquals("你没有该超级表单实例的数据操作权限",
                assertThrows(ServiceException.class, () -> instance.requireRowWritable("U9", false, "U9")).getMessage());
    }

    // ==================== 创建缺省 ====================

    @Test
    void 创建缺省_状态删除标志负责人默认创建人() {
        SuperFormInstance instance = new SuperFormInstance()
                .initForCreate(9L, 1L, "标题", "  ", "U3,U4", "U1");
        assertEquals(9L, instance.getId());
        assertEquals("superform:9", instance.getBizKey());
        assertEquals("0", instance.getStatus());
        assertEquals("0", instance.getDelFlag());
        assertEquals("U1", instance.getOwnerId());
        assertEquals("U3,U4", instance.getCollaboratorIds());
        assertEquals("U1", instance.getCreateBy());
        assertEquals("U1", instance.getUpdateBy());
        assertEquals("标题", instance.getTitle());
    }

    @Test
    void 创建缺省_配置默认负责人trim优先() {
        SuperFormInstance instance = new SuperFormInstance()
                .initForCreate(9L, 1L, "标题", " U9 ", null, "U1");
        assertEquals("U9", instance.getOwnerId());
    }

    @Test
    void bizKeyOf_前缀派生() {
        assertEquals("superform:123", SuperFormInstance.bizKeyOf(123L));
    }

    // ==================== 成员补丁 ====================

    @Test
    void 成员补丁_空白负责人不改_null协作人不改() {
        SuperFormInstance instance = instance();
        instance.applyMembers("  ", null, "U1");
        assertEquals("U2", instance.getOwnerId());
        assertEquals("U3, U4", instance.getCollaboratorIds());
        assertEquals("U1", instance.getUpdateBy());
    }

    @Test
    void 成员补丁_负责人trim_协作人去空白去重拼接() {
        SuperFormInstance instance = instance();
        instance.applyMembers(" U9 ", Arrays.asList(" U3 ", null, "", "U4", "U3"), "U1");
        assertEquals("U9", instance.getOwnerId());
        assertEquals("U3,U4", instance.getCollaboratorIds());
    }

    @Test
    void 成员补丁_空协作人列表清空() {
        SuperFormInstance instance = instance();
        instance.applyMembers(null, List.of(), "U1");
        assertEquals("", instance.getCollaboratorIds());
    }

    @Test
    void 主表编辑落数_标题与更新人() {
        SuperFormInstance instance = instance();
        instance.applyMainFormUpdate("新标题", "U7");
        assertEquals("新标题", instance.getTitle());
        assertEquals("U7", instance.getUpdateBy());
    }

    // ==================== 协作人集合/列表 ====================

    @Test
    void 协作人集合_去空白去重保序() {
        SuperFormInstance instance = instance().setCollaboratorIds(" U3 , U4 ,, U3 , ");
        assertEquals(List.of("U3", "U4"), new ArrayList<>(instance.collaboratorIds()));
        assertEquals(Set.of(), instance().setCollaboratorIds(" ").collaboratorIds());
    }

    @Test
    void 协作人列表_与集合同口径() {
        SuperFormInstance instance = instance().setCollaboratorIds(" U3 , U4 ,, U3 ");
        assertEquals(List.of("U3", "U4"), instance.collaboratorIdList());
        assertEquals(List.of(), instance().setCollaboratorIds(null).collaboratorIdList());
    }
}