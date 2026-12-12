package org.flowengine.superform.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 超级表单操作日志实体纯规则单元测试：创建缺省（对象类型回落 instance）、
 * 操作类型/对象类型显示名映射（含未知码与 null 口径）。
 */
@Tag("dev")
@Tag("local")
class SuperFormInstanceLogTest {

    @Test
    void 创建缺省_对象类型null回落instance() {
        SuperFormInstanceLog log = new SuperFormInstanceLog()
                .initForCreate(5L, "view", null, "5", "标题", null, "U1", "张三");
        assertEquals("instance", log.getTargetType());
        assertEquals("U1", log.getOperatorId());
        assertEquals("张三", log.getOperatorName());
        assertEquals(5L, log.getInstanceId());
    }

    @Test
    void 创建缺省_对象类型非空原样() {
        SuperFormInstanceLog log = new SuperFormInstanceLog()
                .initForCreate(5L, "create", "comment", "9", null, "发表评论", "U1", "张三");
        assertEquals("comment", log.getTargetType());
    }

    @Test
    void 操作类型显示名_全映射() {
        assertEquals("新建", SuperFormInstanceLog.resolveActionName("create"));
        assertEquals("编辑", SuperFormInstanceLog.resolveActionName("update"));
        assertEquals("删除", SuperFormInstanceLog.resolveActionName("delete"));
        assertEquals("访问", SuperFormInstanceLog.resolveActionName("view"));
        assertEquals("分享", SuperFormInstanceLog.resolveActionName("share"));
        assertEquals("通知失败", SuperFormInstanceLog.resolveActionName("share_notice_failed"));
        assertEquals("custom", SuperFormInstanceLog.resolveActionName("custom"));
        assertEquals("操作", SuperFormInstanceLog.resolveActionName(null));
    }

    @Test
    void 对象类型显示名_全映射() {
        assertEquals("主表表单", SuperFormInstanceLog.resolveTargetTypeName("main"));
        assertEquals("业务记录", SuperFormInstanceLog.resolveTargetTypeName("record"));
        assertEquals("表格数据", SuperFormInstanceLog.resolveTargetTypeName("table"));
        assertEquals("评论", SuperFormInstanceLog.resolveTargetTypeName("comment"));
        assertEquals("实例", SuperFormInstanceLog.resolveTargetTypeName("other"));
        assertEquals("实例", SuperFormInstanceLog.resolveTargetTypeName(null));
    }
}