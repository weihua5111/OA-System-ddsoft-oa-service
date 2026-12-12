package org.flowengine.filemanager.domain.service.filemanager;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileShare;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileShareRepository;
import org.flowengine.filemanager.domain.model.filemanager.value.FileType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * FileManagerDomainService 行为锁定测试（mock 仓储，锁编排顺序/异常语义/结果口径）。
 */
@Tag("dev")
@Tag("local")
class FileManagerDomainServiceTest {

    private final FileRecordRepository recordRepo = mock(FileRecordRepository.class);
    private final FileShareRepository shareRepo = mock(FileShareRepository.class);
    private final org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository managerRepo =
            mock(org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository.class);
    private final FileManagerDomainService service = new FileManagerDomainService(recordRepo, shareRepo, managerRepo);

    // ==================== 构造校验 ====================

    @Test
    void 构造器_null仓储抛NPE且文案逐字() {
        NullPointerException e1 = assertThrows(NullPointerException.class,
                () -> new FileManagerDomainService(null, shareRepo, managerRepo));
        assertEquals("fileRecordRepository不能为null", e1.getMessage());
        NullPointerException e2 = assertThrows(NullPointerException.class,
                () -> new FileManagerDomainService(recordRepo, null, managerRepo));
        assertEquals("fileShareRepository不能为null", e2.getMessage());
        NullPointerException e3 = assertThrows(NullPointerException.class,
                () -> new FileManagerDomainService(recordRepo, shareRepo, null));
        assertEquals("fileManagerRepository不能为null", e3.getMessage());
    }

    // ==================== 移动许可（含子孙环检测） ====================

    @Test
    void 移动许可_文件不存在或fileId为null返回false() {
        assertFalse(service.canMoveTo(null, 2L));
        when(managerRepo.findById(1L)).thenReturn(Optional.empty());
        assertFalse(service.canMoveTo(1L, 2L));
        verify(managerRepo, never()).selectDescendantIds(anyLong());
    }

    @Test
    void 移动许可_移动到自身返回false() {
        org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary folder =
                org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary.builder()
                        .id(1L).fileType("folder").build();
        when(managerRepo.findById(1L)).thenReturn(Optional.of(folder));
        assertFalse(service.canMoveTo(1L, 1L));
        verify(managerRepo, never()).selectDescendantIds(anyLong());
    }

    @Test
    void 移动许可_文件夹移入子孙目录形成环返回false() {
        org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary folder =
                org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary.builder()
                        .id(1L).fileType("folder").build();
        when(managerRepo.findById(1L)).thenReturn(Optional.of(folder));
        when(managerRepo.selectDescendantIds(1L)).thenReturn(List.of(1L, 2L, 3L));
        assertFalse(service.canMoveTo(1L, 3L));
    }

    @Test
    void 移动许可_文件夹移入无关目录或根目录返回true() {
        org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary folder =
                org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary.builder()
                        .id(1L).fileType("folder").build();
        when(managerRepo.findById(1L)).thenReturn(Optional.of(folder));
        when(managerRepo.selectDescendantIds(1L)).thenReturn(List.of(1L, 2L));
        assertTrue(service.canMoveTo(1L, 9L));
        // null 目标=根目录，不做环检测
        assertTrue(service.canMoveTo(1L, null));
        verify(managerRepo, times(1)).selectDescendantIds(1L);
    }

    @Test
    void 移动许可_普通文件无需环检测() {
        org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary file =
                org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary.builder()
                        .id(1L).fileType("file").build();
        when(managerRepo.findById(1L)).thenReturn(Optional.of(file));
        assertTrue(service.canMoveTo(1L, 9L));
        verify(managerRepo, never()).selectDescendantIds(anyLong());
    }

    // ==================== 操作记录编排 ====================

    @Test
    void 记录访问_先建访问记录再保存并返回仓储结果() {
        FileRecord saved = new FileRecord();
        when(recordRepo.save(any(FileRecord.class))).thenReturn(saved);
        FileRecord result = service.recordFileAccess(1L, "a.txt", "file", "u1", "张三", "ip", "pc", "t");
        assertSame(saved, result);
        ArgumentCaptor<FileRecord> cap = ArgumentCaptor.forClass(FileRecord.class);
        verify(recordRepo).save(cap.capture());
        assertEquals("1", cap.getValue().getRecordType());
        assertEquals("1", cap.getValue().getOpenLogType());
        assertEquals("pc", cap.getValue().getDevice());
        verifyNoMoreInteractions(recordRepo);
        verifyNoInteractions(shareRepo);
    }

    @Test
    void 记录下载_下载类型口径() {
        when(recordRepo.save(any(FileRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        FileRecord r = service.recordFileDownload(1L, "a.txt", "file", "u1", "张三", "ip", "t");
        assertEquals("2", r.getRecordType());
        assertNull(r.getOpenLogType());
        verify(recordRepo).save(r);
    }

    @Test
    void 记录编辑_编辑类型口径() {
        when(recordRepo.save(any(FileRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        FileRecord r = service.recordFileEdit(1L, "a.txt", "u1", "张三", "info", "t");
        assertEquals("4", r.getRecordType());
        assertEquals("1", r.getEditLogType());
        assertEquals("info", r.getRecordInfo());
    }

    @Test
    void 记录删除_删除类型口径() {
        when(recordRepo.save(any(FileRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        FileRecord r = service.recordFileDelete(1L, "a.txt", 9L, "u1", "张三", "t");
        assertEquals("7", r.getRecordType());
        assertEquals("1", r.getDelLogType());
        assertEquals(9L, r.getFileParentId());
    }

    @Test
    void 记录权限更新_类型口径() {
        when(recordRepo.save(any(FileRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        FileRecord r = service.recordAuthUpdate(1L, "a.txt", "u1", "张三", "auth", "t");
        assertEquals("5", r.getRecordType());
        assertEquals("auth", r.getRecordInfo());
    }

    @Test
    void 查询类操作_仓储直通透传() {
        List<FileRecord> records = List.of(new FileRecord());
        when(recordRepo.findRecentByFileId(1L, 10)).thenReturn(records);
        assertSame(records, service.getFileOperationRecords(1L, 10));
        when(recordRepo.findUnreadByUserId("u1")).thenReturn(records);
        assertSame(records, service.getUnreadNotifications("u1"));
        when(recordRepo.countUnreadByUserId("u1")).thenReturn(7L);
        assertEquals(7L, service.countUnreadNotifications("u1"));
        List<Long> ids = List.of(1L, 2L);
        when(recordRepo.batchMarkAsRead(ids)).thenReturn(2);
        assertEquals(2, service.markNotificationsAsRead(ids));
        verifyNoInteractions(shareRepo);
    }

    // ==================== 分享创建 ====================

    @Test
    void 创建私密分享_生成12位分享码并保存() {
        when(shareRepo.existsByShareCode(anyString())).thenReturn(false);
        when(shareRepo.save(any(FileShare.class))).thenAnswer(inv -> inv.getArgument(0));
        FileShare s = service.createPrivateShare(1L, "pwd", 7, "u1", "t");
        assertEquals("private", s.getShareType());
        assertNotNull(s.getShareCode());
        assertEquals(12, s.getShareCode().length());
        assertTrue(s.getShareCode().matches("[0-9a-f]{12}"));
        assertNotNull(s.getExpireTime());
        verify(shareRepo).existsByShareCode(s.getShareCode());
        verify(shareRepo).save(s);
        verifyNoInteractions(recordRepo);
    }

    @Test
    void 创建分享_分享码冲突时重试直到不冲突() {
        when(shareRepo.existsByShareCode(anyString())).thenReturn(true, false);
        when(shareRepo.save(any(FileShare.class))).thenAnswer(inv -> inv.getArgument(0));
        service.createPublicShare(1L, "org", 0, "u1", "t");
        verify(shareRepo, times(2)).existsByShareCode(anyString());
        verify(shareRepo).save(any(FileShare.class));
    }

    @Test
    void 创建公共分享_范围透传() {
        when(shareRepo.existsByShareCode(anyString())).thenReturn(false);
        when(shareRepo.save(any(FileShare.class))).thenAnswer(inv -> inv.getArgument(0));
        FileShare s = service.createPublicShare(1L, "all", 0, "u1", "t");
        assertEquals("public", s.getShareType());
        assertEquals("all", s.getShareRange());
        assertNull(s.getExpireTime());
    }

    @Test
    void 创建多文件分享_文件列表透传() {
        when(shareRepo.existsByShareCode(anyString())).thenReturn(false);
        when(shareRepo.save(any(FileShare.class))).thenAnswer(inv -> inv.getArgument(0));
        FileShare s = service.createMultiFileShare("1,2,3", "pwd", "u1", "t");
        assertEquals("1,2,3", s.getFileIds());
        assertEquals("public", s.getShareType());
        assertEquals("all", s.getShareRange());
    }

    // ==================== 分享访问 ====================

    @Test
    void 访问分享_不存在返回NOT_FOUND且不落库() {
        when(shareRepo.findByShareCode("none")).thenReturn(Optional.empty());
        FileManagerDomainService.ShareAccessResult r = service.accessShare("none", null);
        assertFalse(r.isSuccess());
        assertEquals("NOT_FOUND", r.getErrorCode());
        assertEquals("分享不存在或已删除", r.getErrorMessage());
        assertNull(r.getShare());
        verify(shareRepo, never()).save(any());
    }

    @Test
    void 访问分享_已过期返回EXPIRED() {
        FileShare s = FileShare.builder().shareCode("c").delFlag("0")
                .expireTime(LocalDateTime.now().minusDays(1)).build();
        when(shareRepo.findByShareCode("c")).thenReturn(Optional.of(s));
        FileManagerDomainService.ShareAccessResult r = service.accessShare("c", null);
        assertFalse(r.isSuccess());
        assertEquals("EXPIRED", r.getErrorCode());
        assertEquals("分享已过期", r.getErrorMessage());
        verify(shareRepo, never()).save(any());
    }

    @Test
    void 访问分享_已删除报DELETED未生效报NOT_EFFECTIVE() {
        // 修复后：不再与已过期共用 EXPIRED，按 ShareStatus 各自报错。
        FileShare deleted = FileShare.builder().shareCode("c").delFlag("1").build();
        when(shareRepo.findByShareCode("c")).thenReturn(Optional.of(deleted));
        FileManagerDomainService.ShareAccessResult rd = service.accessShare("c", null);
        assertEquals("DELETED", rd.getErrorCode());
        assertEquals("分享已删除", rd.getErrorMessage());

        FileShare notEffective = FileShare.builder().shareCode("c").delFlag("0")
                .effectiveTime(LocalDateTime.now().plusDays(1)).build();
        when(shareRepo.findByShareCode("c")).thenReturn(Optional.of(notEffective));
        FileManagerDomainService.ShareAccessResult rn = service.accessShare("c", null);
        assertEquals("NOT_EFFECTIVE", rn.getErrorCode());
        assertEquals("分享未生效", rn.getErrorMessage());
        verify(shareRepo, never()).save(any());
    }

    @Test
    void 访问分享_密码错误报PASSWORD_ERROR未输密码报PASSWORD_REQUIRED() {
        // 修复后：输了但错走 passwordError() 工厂；未输（null/空）才走 passwordRequired()。
        FileShare s = FileShare.builder().shareCode("c").delFlag("0").password("1234").build();
        when(shareRepo.findByShareCode("c")).thenReturn(Optional.of(s));
        FileManagerDomainService.ShareAccessResult r = service.accessShare("c", "wrong");
        assertFalse(r.isSuccess());
        assertEquals("PASSWORD_ERROR", r.getErrorCode());
        assertEquals("提取密码错误", r.getErrorMessage());
        FileManagerDomainService.ShareAccessResult rNull = service.accessShare("c", null);
        assertEquals("PASSWORD_REQUIRED", rNull.getErrorCode());
        assertEquals("请输入提取密码", rNull.getErrorMessage());
        FileManagerDomainService.ShareAccessResult rEmpty = service.accessShare("c", "");
        assertEquals("PASSWORD_REQUIRED", rEmpty.getErrorCode());
        verify(shareRepo, never()).save(any());
    }

    @Test
    void 访问分享_无密码成功时浏览次数加一并保存() {
        FileShare s = FileShare.builder().shareCode("c").delFlag("0").viewCount(5).build();
        when(shareRepo.findByShareCode("c")).thenReturn(Optional.of(s));
        FileManagerDomainService.ShareAccessResult r = service.accessShare("c", null);
        assertTrue(r.isSuccess());
        assertNull(r.getErrorCode());
        assertNull(r.getErrorMessage());
        assertSame(s, r.getShare());
        assertEquals(6, s.getViewCount());
        verify(shareRepo).save(s);
    }

    @Test
    void 访问分享_密码正确成功() {
        FileShare s = FileShare.builder().shareCode("c").delFlag("0").password("1234").build();
        when(shareRepo.findByShareCode("c")).thenReturn(Optional.of(s));
        FileManagerDomainService.ShareAccessResult r = service.accessShare("c", "1234");
        assertTrue(r.isSuccess());
        assertEquals(1, s.getViewCount());
        verify(shareRepo).save(s);
    }

    // ==================== 分享维护 ====================

    @Test
    void 取消分享_不存在返回false不落库() {
        when(shareRepo.findById(1L)).thenReturn(Optional.empty());
        assertFalse(service.cancelShare(1L));
        verify(shareRepo, never()).save(any());
    }

    @Test
    void 取消分享_标记删除后保存() {
        FileShare s = FileShare.builder().id(1L).delFlag("0").build();
        when(shareRepo.findById(1L)).thenReturn(Optional.of(s));
        assertTrue(service.cancelShare(1L));
        assertEquals("1", s.getDelFlag());
        verify(shareRepo).save(s);
    }

    @Test
    void 更新分享权限_不存在返回false() {
        when(shareRepo.findById(1L)).thenReturn(Optional.empty());
        assertFalse(service.updateSharePermissions(1L, true, true, true));
        verify(shareRepo, never()).updatePermissions(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    void 更新分享权限_参数槽位错位现状锁定() {
        // 现状quirk：btnDown/btnEdit/btnSaveas 依次传给 updatePermissions 的
        // readAuth/downloadAuth/editAuth 三个形参槽位，语义错位由基础设施层同样错位承接。
        FileShare s = FileShare.builder().id(1L).build();
        when(shareRepo.findById(1L)).thenReturn(Optional.of(s));
        when(shareRepo.updatePermissions(1L, "1", "0", "1")).thenReturn(1);
        assertTrue(service.updateSharePermissions(1L, true, false, true));
        verify(shareRepo).updatePermissions(1L, "1", "0", "1");
        // 不走 save，内存态 share 的按钮字段不被修改
        assertNull(s.getBtnDown());
        verify(shareRepo, never()).save(any());
    }

    @Test
    void 更新分享权限_更新行数为0返回false() {
        FileShare s = FileShare.builder().id(1L).build();
        when(shareRepo.findById(1L)).thenReturn(Optional.of(s));
        when(shareRepo.updatePermissions(anyLong(), anyString(), anyString(), anyString())).thenReturn(0);
        assertFalse(service.updateSharePermissions(1L, false, false, false));
        verify(shareRepo).updatePermissions(1L, "0", "0", "0");
    }

    @Test
    void 延长分享过期_不存在返回false() {
        when(shareRepo.findById(1L)).thenReturn(Optional.empty());
        assertFalse(service.extendShareExpiration(1L, 3));
        verify(shareRepo, never()).save(any());
    }

    @Test
    void 延长分享过期_顺延后保存() {
        LocalDateTime base = LocalDateTime.of(2030, 1, 1, 0, 0);
        FileShare s = FileShare.builder().id(1L).expireTime(base).build();
        when(shareRepo.findById(1L)).thenReturn(Optional.of(s));
        assertTrue(service.extendShareExpiration(1L, 5));
        assertEquals(base.plusDays(5), s.getExpireTime());
        verify(shareRepo).save(s);
    }

    @Test
    void 延长分享过期_天数为0仍保存并返回true_现状锁定() {
        // 现状：extendExpiration(0) 是无操作，但服务仍 save 并返回 true
        FileShare s = FileShare.builder().id(1L).build();
        when(shareRepo.findById(1L)).thenReturn(Optional.of(s));
        assertTrue(service.extendShareExpiration(1L, 0));
        assertNull(s.getExpireTime());
        verify(shareRepo).save(s);
    }

    @Test
    void 分享查询_仓储直通透传() {
        List<FileShare> shares = List.of(new FileShare());
        when(shareRepo.findRecentByCreateBy("u1", 10)).thenReturn(shares);
        assertSame(shares, service.getUserShares("u1", 10));
        when(shareRepo.findValidByFileId(1L)).thenReturn(shares);
        assertSame(shares, service.getValidShares(1L));
        verifyNoInteractions(recordRepo);
    }

    // ==================== 统计 ====================

    @Test
    void 文件访问统计_三计数按序取值() {
        when(recordRepo.countAccessByFileId(1L)).thenReturn(3L);
        when(recordRepo.countDownloadByFileId(1L)).thenReturn(2L);
        when(recordRepo.countByFileId(1L)).thenReturn(9L);
        FileManagerDomainService.FileAccessStatistics st = service.getFileAccessStatistics(1L);
        assertEquals(1L, st.getFileId());
        assertEquals(3L, st.getAccessCount());
        assertEquals(2L, st.getDownloadCount());
        assertEquals(9L, st.getTotalRecords());
        var order = inOrder(recordRepo);
        order.verify(recordRepo).countAccessByFileId(1L);
        order.verify(recordRepo).countDownloadByFileId(1L);
        order.verify(recordRepo).countByFileId(1L);
    }

    @Test
    void 用户操作统计_按类型过滤计数() {
        FileRecord down = FileRecord.builder().recordType("2").build();
        FileRecord edit = FileRecord.builder().recordType("4").build();
        FileRecord access = FileRecord.builder().recordType("1").build();
        when(recordRepo.findRecentDays("u1", 7)).thenReturn(List.of(down, down, edit, access));
        FileManagerDomainService.UserFileStatistics st = service.getUserFileStatistics("u1", 7);
        assertEquals("u1", st.getUserId());
        assertEquals(7, st.getDays());
        assertEquals(4, st.getTotalOperations());
        assertEquals(2, st.getDownloadCount());
        assertEquals(1, st.getEditCount());
    }

    // ==================== 文件类型辅助 ====================

    @Test
    void 文件类型判定_委托值对象() {
        assertEquals(FileType.PDF, service.getFileType("a.pdf"));
        assertEquals(FileType.OTHER, service.getFileType("noext"));
        assertTrue(service.isPreviewable("a.pdf"));
        assertFalse(service.isPreviewable("a.mp3"));
    }

    @Test
    void 可预览判定_未知类型抛数组越界_疑似缺陷锁定() {
        // 疑似缺陷：isPreviewable 取 type.getExtensions()[0]，OTHER 的扩展名数组为空，
        // 未知扩展名/无扩展名文件名直接 ArrayIndexOutOfBoundsException。只锁现状不修。
        assertThrows(ArrayIndexOutOfBoundsException.class, () -> service.isPreviewable("noext"));
        assertThrows(ArrayIndexOutOfBoundsException.class, () -> service.isPreviewable("a.unknownext"));
        assertThrows(ArrayIndexOutOfBoundsException.class, () -> service.isPreviewable(null));
        // 现状quirk：判定用类型首扩展名而非真实扩展名（csv 归 Excel 后按 xls 判定）
        assertTrue(service.isPreviewable("a.csv"));
    }
}