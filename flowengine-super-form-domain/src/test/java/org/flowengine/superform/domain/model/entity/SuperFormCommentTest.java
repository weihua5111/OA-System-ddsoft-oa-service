package org.flowengine.superform.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 超级表单评论实体纯规则单元测试：内容准入、创建缺省、删除两段守卫、@人员列表拆分。
 */
@Tag("dev")
@Tag("local")
class SuperFormCommentTest {

    @Test
    void 内容准入_空白拒绝() {
        SuperFormComment.requireContent("说两句");
        assertEquals("评论内容不能为空",
                assertThrows(ServiceException.class, () -> SuperFormComment.requireContent(" ")).getMessage());
        assertEquals("评论内容不能为空",
                assertThrows(ServiceException.class, () -> SuperFormComment.requireContent(null)).getMessage());
    }

    @Test
    void 创建缺省_正文trim_标签空白落空串_名单拼接_删除标志0() {
        SuperFormComment comment = new SuperFormComment()
                .initForCreate(5L, " 说两句 ", Arrays.asList("3", "4"), List.of("李四", "4"),
                        "[{\"name\":\"a.txt\"}]", " ", "U1", "张三");
        assertEquals(5L, comment.getInstanceId());
        assertEquals("说两句", comment.getContent());
        assertEquals("3,4", comment.getMentionIds());
        assertEquals("李四,4", comment.getMentionNames());
        assertEquals("[{\"name\":\"a.txt\"}]", comment.getAttachments());
        assertEquals("", comment.getTag());
        assertEquals("U1", comment.getCreateBy());
        assertEquals("张三", comment.getCreateName());
        assertEquals("0", comment.getDelFlag());
    }

    @Test
    void 创建缺省_标签trim_空名单落空串() {
        SuperFormComment comment = new SuperFormComment()
                .initForCreate(5L, "内容", null, null, "", " bug ", "U1", "张三");
        assertEquals("bug", comment.getTag());
        assertEquals("", comment.getMentionIds());
        assertEquals("", comment.getMentionNames());
    }

    @Test
    void 删除守卫_不存在或跨实例先抛_非本人后抛() {
        assertEquals("评论不存在或已被删除",
                assertThrows(ServiceException.class,
                        () -> SuperFormComment.requireDeletable(null, 5L, "U1")).getMessage());
        assertEquals("评论不存在或已被删除",
                assertThrows(ServiceException.class,
                        () -> SuperFormComment.requireDeletable(
                                new SuperFormComment().setInstanceId(6L), 5L, "U1")).getMessage());
        assertEquals("只能删除自己的评论",
                assertThrows(ServiceException.class,
                        () -> SuperFormComment.requireDeletable(
                                new SuperFormComment().setInstanceId(5L).setCreateBy("U2"), 5L, "U1")).getMessage());
        // 本人本实例放行
        SuperFormComment.requireDeletable(
                new SuperFormComment().setInstanceId(5L).setCreateBy("U1"), 5L, "U1");
    }

    @Test
    void 提及列表_不去重() {
        SuperFormComment comment = new SuperFormComment().setMentionIds("3,3,4").setMentionNames("李四,李四,4");
        assertEquals(List.of("3", "3", "4"), comment.mentionIdList());
        assertEquals(List.of("李四", "李四", "4"), comment.mentionNameList());
        assertEquals(List.of(), new SuperFormComment().setMentionIds(" ").mentionIdList());
    }
}