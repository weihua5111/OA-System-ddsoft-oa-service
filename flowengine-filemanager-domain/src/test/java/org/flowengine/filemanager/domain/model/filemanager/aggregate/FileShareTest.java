package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileShare 聚合根行为锁定测试（只锁现状）。
 */
@Tag("dev")
@Tag("local")
class FileShareTest {

    @Test
    void 私密分享工厂_默认值口径() {
        FileShare s = FileShare.createPrivateShare("code12", 1L, "pwd", 7, "u1", "t1");
        assertEquals("code12", s.getShareCode());
        assertEquals(1L, s.getFileId());
        assertEquals("private", s.getShareType());
        assertEquals("pwd", s.getPassword());
        assertEquals("self", s.getShareRange());
        assertEquals("1", s.getBtnDown());
        assertEquals("0", s.getBtnEdit());
        assertEquals("1", s.getBtnSaveas());
        assertEquals(0, s.getViewCount());
        assertEquals("0", s.getDelFlag());
        assertEquals("u1", s.getCreateBy());
        assertEquals("t1", s.getTenantCode());
        assertNotNull(s.getCreateTime());
        assertNotNull(s.getExpireTime());
        assertNull(s.getEffectiveTime());
        assertNull(s.getFileIds());
    }

    @Test
    void 私密分享_过期天数边界() {
        // >0 设置过期时间（约 now+N 天）
        FileShare s = FileShare.createPrivateShare("c", 1L, null, 7, "u", "t");
        assertTrue(s.getExpireTime().isAfter(LocalDateTime.now().plusDays(6)));
        assertTrue(s.getExpireTime().isBefore(LocalDateTime.now().plusDays(8)));
        // 0 表示永不过期
        assertNull(FileShare.createPrivateShare("c", 1L, null, 0, "u", "t").getExpireTime());
        // 现状：负数同样不设过期时间
        assertNull(FileShare.createPrivateShare("c", 1L, null, -3, "u", "t").getExpireTime());
    }

    @Test
    void 公共分享工厂_范围透传无密码() {
        FileShare s = FileShare.createPublicShare("c", 1L, "org", 3, "u", "t");
        assertEquals("public", s.getShareType());
        assertEquals("org", s.getShareRange());
        assertNull(s.getPassword());
        assertEquals("1", s.getBtnDown());
        assertEquals("0", s.getBtnEdit());
        assertEquals("1", s.getBtnSaveas());
        assertEquals(0, s.getViewCount());
        assertNotNull(s.getExpireTime());
        assertNull(FileShare.createPublicShare("c", 1L, "all", 0, "u", "t").getExpireTime());
    }

    @Test
    void 多文件分享工厂_类型为public且永不过期() {
        FileShare s = FileShare.createMultiFileShare("c", "1,2,3", "pwd", "u", "t");
        assertEquals("1,2,3", s.getFileIds());
        assertNull(s.getFileId());
        // 现状：多文件分享 shareType 固定为 public、范围 all、无过期时间
        assertEquals("public", s.getShareType());
        assertEquals("all", s.getShareRange());
        assertEquals("pwd", s.getPassword());
        assertNull(s.getExpireTime());
        assertEquals(0, s.getViewCount());
    }

    @Test
    void 有效性判定_删除与时间窗() {
        FileShare s = new FileShare();
        assertTrue(s.isValid()); // 全 null 视为有效
        s.setDelFlag("1");
        assertFalse(s.isValid());
        s.setDelFlag("0");
        s.setEffectiveTime(LocalDateTime.now().plusDays(1));
        assertFalse(s.isValid()); // 未生效
        s.setEffectiveTime(LocalDateTime.now().minusDays(1));
        assertTrue(s.isValid());
        s.setExpireTime(LocalDateTime.now().minusDays(1));
        assertFalse(s.isValid()); // 已过期
        s.setExpireTime(LocalDateTime.now().plusDays(1));
        assertTrue(s.isValid());
    }

    @Test
    void 过期判定_null永不过期() {
        FileShare s = new FileShare();
        assertFalse(s.isExpired());
        s.setExpireTime(LocalDateTime.now().minusSeconds(1));
        assertTrue(s.isExpired());
        s.setExpireTime(LocalDateTime.now().plusDays(1));
        assertFalse(s.isExpired());
    }

    @Test
    void 密码判定与校验() {
        FileShare s = new FileShare();
        assertFalse(s.requiresPassword());
        assertTrue(s.verifyPassword(null)); // 无密码时任意输入通过
        assertTrue(s.verifyPassword("any"));
        s.setPassword("");
        assertFalse(s.requiresPassword()); // 空串视为无密码
        assertTrue(s.verifyPassword("any"));
        s.setPassword("1234");
        assertTrue(s.requiresPassword());
        assertTrue(s.verifyPassword("1234"));
        assertFalse(s.verifyPassword("4321"));
        assertFalse(s.verifyPassword(null));
    }

    @Test
    void 操作许可_须同时满足标志与有效性() {
        FileShare s = new FileShare();
        s.setBtnDown("1");
        s.setBtnEdit("1");
        s.setBtnSaveas("1");
        assertTrue(s.canDownload());
        assertTrue(s.canEdit());
        assertTrue(s.canSaveAs());
        s.setExpireTime(LocalDateTime.now().minusDays(1));
        assertFalse(s.canDownload());
        assertFalse(s.canEdit());
        assertFalse(s.canSaveAs());
        s.setExpireTime(null);
        s.setBtnDown("0");
        assertFalse(s.canDownload());
        // null 标志视为否
        s.setBtnEdit(null);
        assertFalse(s.canEdit());
    }

    @Test
    void 浏览次数自增_null起步() {
        FileShare s = new FileShare();
        s.incrementViewCount();
        assertEquals(1, s.getViewCount());
        s.incrementViewCount();
        assertEquals(2, s.getViewCount());
    }

    @Test
    void 下载编辑开关() {
        FileShare s = new FileShare();
        s.enableDownload();
        assertEquals("1", s.getBtnDown());
        s.disableDownload();
        assertEquals("0", s.getBtnDown());
        s.enableEdit();
        assertEquals("1", s.getBtnEdit());
        s.disableEdit();
        assertEquals("0", s.getBtnEdit());
    }

    @Test
    void 延长过期_边界口径() {
        FileShare s = new FileShare();
        // 无过期时间 + 正天数：以当前时间为基准
        s.extendExpiration(3);
        assertTrue(s.getExpireTime().isAfter(LocalDateTime.now().plusDays(2)));
        // 已有过期时间：在其基础上顺延
        LocalDateTime base = LocalDateTime.of(2030, 1, 1, 0, 0);
        s.setExpireTime(base);
        s.extendExpiration(5);
        assertEquals(base.plusDays(5), s.getExpireTime());
        // 0 与负数：不动
        s.extendExpiration(0);
        assertEquals(base.plusDays(5), s.getExpireTime());
        s.extendExpiration(-2);
        assertEquals(base.plusDays(5), s.getExpireTime());
        // 无过期时间 + 非正数：仍永不过期
        FileShare n = new FileShare();
        n.extendExpiration(0);
        assertNull(n.getExpireTime());
    }

    @Test
    void 永不过期与标记删除() {
        FileShare s = new FileShare();
        s.setExpireTime(LocalDateTime.now().plusDays(1));
        s.setNeverExpire();
        assertNull(s.getExpireTime());
        s.markDeleted();
        assertEquals("1", s.getDelFlag());
        assertFalse(s.isValid());
    }

    @Test
    void 剩余天数_永不过期为负1已过期为0() {
        FileShare s = new FileShare();
        assertEquals(-1, s.getRemainingDays());
        s.setExpireTime(LocalDateTime.now().minusDays(3));
        assertEquals(0, s.getRemainingDays());
        s.setExpireTime(LocalDateTime.now().plusDays(5).plusMinutes(1));
        assertEquals(5, s.getRemainingDays());
        // 现状quirk：Duration.toDays 向下取整，剩 23 小时也返回 0（0 不等于已过期）
        s.setExpireTime(LocalDateTime.now().plusHours(23));
        assertEquals(0, s.getRemainingDays());
        assertFalse(s.isExpired());
    }

    @Test
    void 状态描述_优先级为删除大于过期大于未生效() {
        FileShare s = new FileShare();
        assertEquals("有效", s.getStatusDesc());
        s.setEffectiveTime(LocalDateTime.now().plusDays(1));
        assertEquals("未生效", s.getStatusDesc());
        s.setEffectiveTime(null);
        s.setExpireTime(LocalDateTime.now().minusDays(1));
        assertEquals("已过期", s.getStatusDesc());
        // 已删除优先于已过期
        s.setDelFlag("1");
        assertEquals("已删除", s.getStatusDesc());
        // 已过期优先于未生效
        FileShare t = new FileShare();
        t.setExpireTime(LocalDateTime.now().minusDays(1));
        t.setEffectiveTime(LocalDateTime.now().plusDays(1));
        assertEquals("已过期", t.getStatusDesc());
    }

    @Test
    void equals与hashCode_仅按id且null永不相等() {
        FileShare a = FileShare.builder().id(1L).shareCode("x").build();
        FileShare b = FileShare.builder().id(1L).shareCode("y").build();
        FileShare c = FileShare.builder().id(2L).build();
        assertEquals(a, b);
        assertNotEquals(a, c);
        assertNotEquals(a, null);
        assertNotEquals(new FileShare(), new FileShare());
        assertEquals(a.hashCode(), c.hashCode());
    }

    @Test
    void toString_形状锁定() {
        FileShare s = FileShare.builder().id(1L).shareCode("c").shareType("private").build();
        assertEquals("FileShare{id=1, shareCode='c', shareType='private'}", s.toString());
    }

    @Test
    void 常量口径() {
        assertEquals("private", FileShare.SHARE_TYPE_PRIVATE);
        assertEquals("public", FileShare.SHARE_TYPE_PUBLIC);
        assertEquals("specific", FileShare.SHARE_TYPE_SPECIFIC);
        assertEquals("self", FileShare.SHARE_RANGE_SELF);
        assertEquals("org", FileShare.SHARE_RANGE_ORG);
        assertEquals("all", FileShare.SHARE_RANGE_ALL);
        assertEquals("1", FileShare.FLAG_YES);
        assertEquals("0", FileShare.FLAG_NO);
    }
}