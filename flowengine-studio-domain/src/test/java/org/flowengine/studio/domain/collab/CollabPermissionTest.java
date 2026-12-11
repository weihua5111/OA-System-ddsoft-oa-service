package org.flowengine.studio.domain.collab;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 协作权限值对象的领域规则测试。
 *
 * <p>这两条判定原先是 StudioCollabApplicationService 的私有方法
 * （isAssignable / allowed），入参只有角色与操作类别，收进本值对象后
 * 由本测试锁住搬迁前后行为逐字一致：白名单成员、前缀口径、拒绝取向。
 */
@Tag("dev")
class CollabPermissionTest {

    // ---------- isAssignable ----------

    @Test
    void 编辑评论查看三种角色可分配() {
        assertTrue(CollabPermission.isAssignable("editor"));
        assertTrue(CollabPermission.isAssignable("commenter"));
        assertTrue(CollabPermission.isAssignable("viewer"));
    }

    @Test
    void 所有者角色不可经分配接口转移() {
        assertFalse(CollabPermission.isAssignable("owner"));
    }

    @Test
    void 空值空串与未知角色一律不可分配() {
        assertFalse(CollabPermission.isAssignable(null));
        assertFalse(CollabPermission.isAssignable(""));
        assertFalse(CollabPermission.isAssignable("admin"));
        assertFalse(CollabPermission.isAssignable("guest"));
    }

    @Test
    void 角色判定区分大小写且不吞空白() {
        assertFalse(CollabPermission.isAssignable("Editor"));
        assertFalse(CollabPermission.isAssignable("EDITOR"));
        assertFalse(CollabPermission.isAssignable(" editor"));
        assertFalse(CollabPermission.isAssignable("editor "));
    }

    // ---------- allowed ----------

    @Test
    void 所有者与编辑对任意操作全放行() {
        for (String role : new String[]{"owner", "editor"}) {
            for (String kind : new String[]{"node.patch", "page.upsert", "page.delete",
                    "document.patch", "comment.create", ""}) {
                assertTrue(CollabPermission.allowed(role, kind));
            }
        }
    }

    @Test
    void 评论者只放行评论前缀操作() {
        assertTrue(CollabPermission.allowed("commenter", "comment.create"));
        assertTrue(CollabPermission.allowed("commenter", "comment.delete"));
        // 前缀本身（comment.）也命中 startsWith，口径与原实现一致
        assertTrue(CollabPermission.allowed("commenter", "comment."));
    }

    @Test
    void 评论者对非评论操作一律拒绝() {
        for (String kind : new String[]{"node.patch", "page.upsert", "page.delete",
                "document.patch", "", "xcomment.create", "Comment.create", " comment.create"}) {
            assertFalse(CollabPermission.allowed("commenter", kind));
        }
    }

    @Test
    void 查看者与未知角色对任意操作一律拒绝() {
        for (String role : new String[]{"viewer", "guest", "", null, "Owner", "EDITOR"}) {
            assertFalse(CollabPermission.allowed(role, "node.patch"));
            assertFalse(CollabPermission.allowed(role, "comment.create"));
        }
    }
}