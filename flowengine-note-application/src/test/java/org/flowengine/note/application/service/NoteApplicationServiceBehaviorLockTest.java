package org.flowengine.note.application.service;

import org.flowengine.note.application.dto.NoteAuthDTO;
import org.flowengine.note.application.dto.NoteAuthResponseDTO;
import org.flowengine.note.application.dto.NoteDTO;
import org.flowengine.note.application.dto.NoteLabelDTO;
import org.flowengine.note.application.dto.NoteLabelSaveDTO;
import org.flowengine.note.application.dto.NoteRecordDTO;
import org.flowengine.note.application.dto.NoteSaveDTO;
import org.flowengine.note.application.dto.NoteShareDTO;
import org.flowengine.note.application.dto.NoteShareResponseDTO;
import org.flowengine.note.domain.model.note.entity.NoteAuth;
import org.flowengine.note.domain.model.note.entity.NoteLabel;
import org.flowengine.note.domain.model.note.entity.NoteRecord;
import org.flowengine.note.domain.model.note.entity.NoteShare;
import org.flowengine.note.domain.model.note.entity.NoteTotal;
import org.flowengine.note.domain.model.note.repository.NoteAuthRepository;
import org.flowengine.note.domain.model.note.repository.NoteLabelRepository;
import org.flowengine.note.domain.model.note.repository.NoteRecordRepository;
import org.flowengine.note.domain.model.note.repository.NoteShareRepository;
import org.flowengine.note.domain.model.note.repository.NoteTotalRepository;
import org.flowengine.note.domain.service.NoteDomainService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 便签应用服务行为锁定测试（重构前先写先绿，note 域首批测试）。
 *
 * <p>应用服务经真实 NoteDomainService 接到 Mockito 仓储桩上，锁定公共入口的
 * <b>当前</b>行为：异常文案与抛出顺序（归属先于删除态）、创建/分享/授权缺省值、
 * 归属与授权判定（谁能看/谁能改）、null 覆盖更新、DTO 全字段映射。
 * 规则搬进实体后本文件一行不改，仍须全绿。
 *
 * <p>看似 bug 的存量语义一律锁住不修：创建忽略 DTO 的标签/父级/排序/分享字段、
 * 分享不落 DTO 的两个 URL、更新 null 入参直接覆盖旧值、已删除便签创建人仍可读、
 * 恢复不校验删除态、撤销授权不校验归属。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class NoteApplicationServiceBehaviorLockTest {

    private static final Long OWNER = 1L;
    private static final Long OTHER = 2L;
    private static final Long NOTE_ID = 9L;

    @Mock
    private NoteTotalRepository totalRepository;
    @Mock
    private NoteLabelRepository labelRepository;
    @Mock
    private NoteShareRepository shareRepository;
    @Mock
    private NoteAuthRepository authRepository;
    @Mock
    private NoteRecordRepository recordRepository;

    private NoteApplicationService service() {
        return new NoteApplicationService(new NoteDomainService(
                totalRepository, labelRepository, shareRepository, authRepository, recordRepository));
    }

    private NoteTotal note(Long id, Long ownerId) {
        NoteTotal n = new NoteTotal();
        n.setId(id);
        n.setUserId(ownerId);
        n.setDelFlag(0);
        return n;
    }

    private void stubFind(NoteTotal n) {
        when(totalRepository.findById(n.getId())).thenReturn(Optional.of(n));
    }

    private void stubSaveEcho() {
        when(totalRepository.save(any(NoteTotal.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private NoteSaveDTO saveDto(Long id, String title, String content, String directory) {
        return new NoteSaveDTO(id, title, content, directory, null, null, null, null, null);
    }

    // ==================== 便签创建/更新 ====================

    @Test
    void 创建便签_缺省私有类型未删除并记录创建更新时间() {
        stubSaveEcho();
        NoteDTO dto = service().createNote(saveDto(null, "标题", "内容", "目录"), OWNER);
        ArgumentCaptor<NoteTotal> captor = ArgumentCaptor.forClass(NoteTotal.class);
        verify(totalRepository).save(captor.capture());
        NoteTotal saved = captor.getValue();
        assertEquals(OWNER, saved.getUserId());
        assertEquals("标题", saved.getNoteTitle());
        assertEquals("内容", saved.getNoteContent());
        assertEquals("目录", saved.getNoteDirectory());
        assertEquals("0", saved.getNoteLabelType());
        assertEquals(0, saved.getDelFlag());
        assertNotNull(saved.getCreateTime());
        assertNotNull(saved.getUpdateTime());
        assertEquals("标题", dto.noteTitle());
        assertEquals(OWNER, dto.userId());
    }

    @Test
    void 创建便签_忽略DTO携带的标签父级排序分享字段() {
        stubSaveEcho();
        NoteSaveDTO dto = new NoteSaveDTO(null, "t", "c", "d", "[1]", "1", 3L, "5", "[2]");
        service().createNote(dto, OWNER);
        ArgumentCaptor<NoteTotal> captor = ArgumentCaptor.forClass(NoteTotal.class);
        verify(totalRepository).save(captor.capture());
        NoteTotal saved = captor.getValue();
        assertNull(saved.getNoteLabel());
        assertNull(saved.getNoteParentId());
        assertNull(saved.getNoteSort());
        assertNull(saved.getNoteShareUser());
        assertEquals("0", saved.getNoteLabelType());
    }

    @Test
    void 创建便签_DTO映射全字段() {
        NoteTotal full = note(NOTE_ID, OWNER);
        full.setNoteContent("c");
        full.setNoteDirectory("d");
        full.setNoteLabel("[1]");
        full.setNoteTitle("t");
        full.setNoteLabelType("1");
        full.setNoteParentId(3L);
        full.setNoteSort("5");
        full.setNoteShareUser("[2]");
        full.setCreateBy(4L);
        full.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        full.setUpdateBy(5L);
        full.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        full.setIsTop(1);
        full.setIsStar(0);
        when(totalRepository.save(any(NoteTotal.class))).thenReturn(full);
        NoteDTO dto = service().createNote(saveDto(null, "t", "c", "d"), OWNER);
        assertEquals(new NoteDTO(NOTE_ID, OWNER, "c", "d", "[1]", "t", "1", 3L, "5", "[2]",
                4L, LocalDateTime.of(2026, 1, 1, 0, 0), 5L, LocalDateTime.of(2026, 1, 2, 0, 0), 1, 0), dto);
    }

    @Test
    void 更新便签_不存在按id报文案() {
        when(totalRepository.findById(NOTE_ID)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().updateNote(saveDto(NOTE_ID, "t", "c", "d"), OWNER));
        assertEquals("Note not found, id=9", ex.getMessage());
        verify(totalRepository, never()).save(any());
    }

    @Test
    void 更新便签_非创建人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().updateNote(saveDto(NOTE_ID, "t", "c", "d"), OTHER));
        assertEquals("无权修改他人便签", ex.getMessage());
        verify(totalRepository, never()).save(any());
    }

    @Test
    void 更新便签_创建人为null同样拒绝() {
        stubFind(note(NOTE_ID, null));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().updateNote(saveDto(NOTE_ID, "t", "c", "d"), OWNER));
        assertEquals("无权修改他人便签", ex.getMessage());
    }

    @Test
    void 更新便签_覆盖三字段并记录更新人与时间() {
        NoteTotal existing = note(NOTE_ID, OWNER);
        existing.setNoteTitle("旧");
        existing.setNoteContent("旧容");
        existing.setNoteDirectory("旧目");
        existing.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        stubFind(existing);
        stubSaveEcho();
        service().updateNote(saveDto(NOTE_ID, "新", "新容", "新目"), OWNER);
        ArgumentCaptor<NoteTotal> captor = ArgumentCaptor.forClass(NoteTotal.class);
        verify(totalRepository).save(captor.capture());
        NoteTotal saved = captor.getValue();
        assertEquals("新", saved.getNoteTitle());
        assertEquals("新容", saved.getNoteContent());
        assertEquals("新目", saved.getNoteDirectory());
        assertEquals(OWNER, saved.getUpdateBy());
        assertNotNull(saved.getUpdateTime());
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), saved.getCreateTime());
    }

    @Test
    void 更新便签_null入参同样覆盖旧值() {
        NoteTotal existing = note(NOTE_ID, OWNER);
        existing.setNoteTitle("旧");
        existing.setNoteContent("旧容");
        existing.setNoteDirectory("旧目");
        stubFind(existing);
        stubSaveEcho();
        service().updateNote(saveDto(NOTE_ID, null, null, null), OWNER);
        ArgumentCaptor<NoteTotal> captor = ArgumentCaptor.forClass(NoteTotal.class);
        verify(totalRepository).save(captor.capture());
        assertNull(captor.getValue().getNoteTitle());
        assertNull(captor.getValue().getNoteContent());
        assertNull(captor.getValue().getNoteDirectory());
    }

    // ==================== 便签删除/查看 ====================

    @Test
    void 删除便签_不存在按id报文案() {
        when(totalRepository.findById(NOTE_ID)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().deleteNote(NOTE_ID, OWNER));
        assertEquals("Note not found, id=9", ex.getMessage());
    }

    @Test
    void 删除便签_非创建人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().deleteNote(NOTE_ID, OTHER));
        assertEquals("无权删除他人便签", ex.getMessage());
        verify(totalRepository, never()).logicalDeleteById(any());
    }

    @Test
    void 删除便签_创建人走逻辑删除() {
        stubFind(note(NOTE_ID, OWNER));
        service().deleteNote(NOTE_ID, OWNER);
        verify(totalRepository).logicalDeleteById(NOTE_ID);
        verify(totalRepository, never()).save(any());
    }

    @Test
    void 查看便签_不存在按id报文案() {
        when(totalRepository.findById(NOTE_ID)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().getNote(NOTE_ID, OWNER));
        assertEquals("Note not found, id=9", ex.getMessage());
    }

    @Test
    void 查看便签_创建人可读() {
        stubFind(note(NOTE_ID, OWNER));
        NoteDTO dto = service().getNote(NOTE_ID, OWNER);
        assertEquals(NOTE_ID, dto.id());
        verifyNoInteractions(authRepository);
    }

    @Test
    void 查看便签_被授权人可读() {
        stubFind(note(NOTE_ID, OWNER));
        when(authRepository.findByNoteIdAndAccUserId(NOTE_ID, OTHER)).thenReturn(List.of(new NoteAuth()));
        assertEquals(NOTE_ID, service().getNote(NOTE_ID, OTHER).id());
    }

    @Test
    void 查看便签_陌生人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        when(authRepository.findByNoteIdAndAccUserId(NOTE_ID, OTHER)).thenReturn(List.of());
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().getNote(NOTE_ID, OTHER));
        assertEquals("无权查看该便签", ex.getMessage());
    }

    @Test
    void 查看便签_登录用户为null拒绝() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().getNote(NOTE_ID, null));
        assertEquals("无权查看该便签", ex.getMessage());
        verifyNoInteractions(authRepository);
    }

    @Test
    void 查看便签_已删除便签创建人仍可读() {
        NoteTotal deleted = note(NOTE_ID, OWNER);
        deleted.setDelFlag(1);
        stubFind(deleted);
        assertEquals(NOTE_ID, service().getNote(NOTE_ID, OWNER).id());
    }

    @Test
    void 列表与回收站_按删除标记查询() {
        when(totalRepository.findByUserIdAndDelFlag(OWNER, 0)).thenReturn(List.of(note(NOTE_ID, OWNER)));
        when(totalRepository.findByUserIdAndDelFlag(OWNER, 1)).thenReturn(List.of());
        assertEquals(1, service().getUserNotes(OWNER).size());
        assertEquals(0, service().getDeletedNotes(OWNER).size());
    }

    @Test
    void 搜索_委托关键字查询() {
        when(totalRepository.searchByKeyword(OWNER, "关键字")).thenReturn(List.of(note(NOTE_ID, OWNER)));
        List<NoteDTO> result = service().searchNotes(OWNER, "关键字");
        assertEquals(1, result.size());
        assertEquals(NOTE_ID, result.get(0).id());
    }

    // ==================== 置顶/星标 ====================

    @Test
    void 置顶_不存在按id报文案() {
        when(totalRepository.findById(NOTE_ID)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().toggleTop(NOTE_ID, OWNER));
        assertEquals("Note not found, id=9", ex.getMessage());
    }

    @Test
    void 置顶_非创建人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().toggleTop(NOTE_ID, OTHER));
        assertEquals("无权置顶他人便签", ex.getMessage());
        verify(totalRepository, never()).toggleTop(any(), any());
    }

    @Test
    void 置顶_已删除便签报已删除文案() {
        NoteTotal deleted = note(NOTE_ID, OWNER);
        deleted.setDelFlag(1);
        stubFind(deleted);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().toggleTop(NOTE_ID, OWNER));
        assertEquals("Note already deleted, id=9", ex.getMessage());
    }

    @Test
    void 置顶_非创建人且已删除先报归属文案() {
        NoteTotal deleted = note(NOTE_ID, OWNER);
        deleted.setDelFlag(1);
        stubFind(deleted);
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().toggleTop(NOTE_ID, OTHER));
        assertEquals("无权置顶他人便签", ex.getMessage());
    }

    @Test
    void 置顶_创建人正常切换() {
        stubFind(note(NOTE_ID, OWNER));
        service().toggleTop(NOTE_ID, OWNER);
        verify(totalRepository).toggleTop(NOTE_ID, OWNER);
    }

    @Test
    void 星标_非创建人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().toggleStar(NOTE_ID, OTHER));
        assertEquals("无权星标他人便签", ex.getMessage());
        verify(totalRepository, never()).toggleStar(any(), any());
    }

    @Test
    void 星标_已删除便签报已删除文案() {
        NoteTotal deleted = note(NOTE_ID, OWNER);
        deleted.setDelFlag(1);
        stubFind(deleted);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().toggleStar(NOTE_ID, OWNER));
        assertEquals("Note already deleted, id=9", ex.getMessage());
    }

    @Test
    void 星标_创建人正常切换() {
        stubFind(note(NOTE_ID, OWNER));
        service().toggleStar(NOTE_ID, OWNER);
        verify(totalRepository).toggleStar(NOTE_ID, OWNER);
    }

    // ==================== 恢复/彻底删除 ====================

    @Test
    void 恢复_非创建人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().restoreNote(NOTE_ID, OTHER));
        assertEquals("无权恢复他人便签", ex.getMessage());
        verify(totalRepository, never()).restoreById(any(), any());
    }

    @Test
    void 恢复_不校验删除态直接委托() {
        stubFind(note(NOTE_ID, OWNER));
        service().restoreNote(NOTE_ID, OWNER);
        verify(totalRepository).restoreById(NOTE_ID, OWNER);
    }

    @Test
    void 彻底删除_非创建人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().permanentDeleteNote(NOTE_ID, OTHER));
        assertEquals("无权彻底删除他人便签", ex.getMessage());
        verify(totalRepository, never()).permanentDeleteById(any(), any());
    }

    @Test
    void 彻底删除_创建人委托() {
        stubFind(note(NOTE_ID, OWNER));
        service().permanentDeleteNote(NOTE_ID, OWNER);
        verify(totalRepository).permanentDeleteById(NOTE_ID, OWNER);
    }

    // ==================== 标签 ====================

    @Test
    void 创建标签_名称null拒绝文案且不触仓储() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().createLabel(new NoteLabelSaveDTO(null, null, null), OWNER));
        assertEquals("Label name cannot be blank", ex.getMessage());
        verifyNoInteractions(labelRepository);
    }

    @Test
    void 创建标签_名称空白拒绝文案() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().createLabel(new NoteLabelSaveDTO(null, "   ", null), OWNER));
        assertEquals("Label name cannot be blank", ex.getMessage());
    }

    @Test
    void 创建标签_名称超100拒绝文案() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().createLabel(new NoteLabelSaveDTO(null, "A".repeat(101), null), OWNER));
        assertEquals("Label name cannot exceed 100 characters", ex.getMessage());
    }

    @Test
    void 创建标签_空白超长先报空白文案() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().createLabel(new NoteLabelSaveDTO(null, " ".repeat(101), null), OWNER));
        assertEquals("Label name cannot be blank", ex.getMessage());
    }

    @Test
    void 创建标签_恰100字符通过并缺省私有类型() {
        String name = "A".repeat(100);
        when(labelRepository.save(any(NoteLabel.class))).thenAnswer(inv -> inv.getArgument(0));
        NoteLabelDTO dto = service().createLabel(new NoteLabelSaveDTO(null, name, null), OWNER);
        ArgumentCaptor<NoteLabel> captor = ArgumentCaptor.forClass(NoteLabel.class);
        verify(labelRepository).save(captor.capture());
        assertEquals(name, captor.getValue().getNoteLabel());
        assertEquals("0", captor.getValue().getNoteLabelType());
        assertEquals(OWNER, captor.getValue().getUserId());
        assertNotNull(captor.getValue().getCreateTime());
        assertEquals("0", dto.noteLabelType());
    }

    @Test
    void 创建标签_显式类型原样保留无白名单() {
        when(labelRepository.save(any(NoteLabel.class))).thenAnswer(inv -> inv.getArgument(0));
        service().createLabel(new NoteLabelSaveDTO(null, "名", "9"), OWNER);
        ArgumentCaptor<NoteLabel> captor = ArgumentCaptor.forClass(NoteLabel.class);
        verify(labelRepository).save(captor.capture());
        assertEquals("9", captor.getValue().getNoteLabelType());
    }

    @Test
    void 删除标签_不存在按id报文案() {
        when(labelRepository.findById(NOTE_ID)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().deleteLabel(NOTE_ID, OWNER));
        assertEquals("Label not found, id=9", ex.getMessage());
    }

    @Test
    void 删除标签_非创建人拒绝文案() {
        NoteLabel label = new NoteLabel();
        label.setId(NOTE_ID);
        label.setUserId(OWNER);
        when(labelRepository.findById(NOTE_ID)).thenReturn(Optional.of(label));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().deleteLabel(NOTE_ID, OTHER));
        assertEquals("无权删除他人标签", ex.getMessage());
        verify(labelRepository, never()).deleteById(any());
    }

    @Test
    void 删除标签_创建人为null同样拒绝() {
        NoteLabel label = new NoteLabel();
        label.setId(NOTE_ID);
        when(labelRepository.findById(NOTE_ID)).thenReturn(Optional.of(label));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().deleteLabel(NOTE_ID, OWNER));
        assertEquals("无权删除他人标签", ex.getMessage());
    }

    @Test
    void 删除标签_创建人删除() {
        NoteLabel label = new NoteLabel();
        label.setId(NOTE_ID);
        label.setUserId(OWNER);
        when(labelRepository.findById(NOTE_ID)).thenReturn(Optional.of(label));
        service().deleteLabel(NOTE_ID, OWNER);
        verify(labelRepository).deleteById(NOTE_ID);
    }

    @Test
    void 标签列表_DTO映射全字段() {
        NoteLabel label = new NoteLabel();
        label.setId(NOTE_ID);
        label.setUserId(OWNER);
        label.setNoteLabel("名");
        label.setNoteLabelType("1");
        label.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(labelRepository.findByUserId(OWNER)).thenReturn(List.of(label));
        List<NoteLabelDTO> result = service().getUserLabels(OWNER);
        assertEquals(List.of(new NoteLabelDTO(NOTE_ID, OWNER, "名", "1",
                LocalDateTime.of(2026, 1, 1, 0, 0))), result);
    }

    // ==================== 分享 ====================

    @Test
    void 分享_不存在按id报文案() {
        when(totalRepository.findById(NOTE_ID)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().shareNote(new NoteShareDTO(NOTE_ID, "3", null, null, null, null), OWNER));
        assertEquals("Note not found, id=9", ex.getMessage());
    }

    @Test
    void 分享_非创建人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().shareNote(new NoteShareDTO(NOTE_ID, "3", null, null, null, null), OTHER));
        assertEquals("无权分享他人便签", ex.getMessage());
        verify(shareRepository, never()).save(any());
    }

    @Test
    void 分享_权限与对象类型缺省并生成令牌() {
        stubFind(note(NOTE_ID, OWNER));
        when(shareRepository.save(any(NoteShare.class))).thenAnswer(inv -> inv.getArgument(0));
        NoteShareResponseDTO dto = service().shareNote(
                new NoteShareDTO(NOTE_ID, "3", null, null, null, null), OWNER);
        ArgumentCaptor<NoteShare> captor = ArgumentCaptor.forClass(NoteShare.class);
        verify(shareRepository).save(captor.capture());
        NoteShare saved = captor.getValue();
        assertEquals(NOTE_ID, saved.getNoteId());
        assertEquals("3", saved.getNoteSharePeople());
        assertEquals("0", saved.getNoteShareAuth());
        assertEquals("0", saved.getNoteShareObjType());
        assertEquals(0, saved.getViewCount());
        assertNotNull(saved.getCreateTime());
        assertTrue(saved.getShareToken().matches("[0-9a-f]{32}"));
        assertEquals(saved.getShareToken(), dto.shareToken());
        assertEquals(0, dto.viewCount());
    }

    @Test
    void 分享_显式权限与对象类型原样保留() {
        stubFind(note(NOTE_ID, OWNER));
        when(shareRepository.save(any(NoteShare.class))).thenAnswer(inv -> inv.getArgument(0));
        service().shareNote(new NoteShareDTO(NOTE_ID, "3", "9", "8", null, null), OWNER);
        ArgumentCaptor<NoteShare> captor = ArgumentCaptor.forClass(NoteShare.class);
        verify(shareRepository).save(captor.capture());
        assertEquals("9", captor.getValue().getNoteShareAuth());
        assertEquals("8", captor.getValue().getNoteShareObjType());
    }

    @Test
    void 分享_DTO携带的两个URL不落库() {
        stubFind(note(NOTE_ID, OWNER));
        when(shareRepository.save(any(NoteShare.class))).thenAnswer(inv -> inv.getArgument(0));
        service().shareNote(new NoteShareDTO(NOTE_ID, "3", null, null, "app://x", "pc://x"), OWNER);
        ArgumentCaptor<NoteShare> captor = ArgumentCaptor.forClass(NoteShare.class);
        verify(shareRepository).save(captor.capture());
        assertNull(captor.getValue().getNoteAccAppUrl());
        assertNull(captor.getValue().getNoteAccPcUrl());
        assertNull(captor.getValue().getExpireTime());
    }

    @Test
    void 令牌查分享_不存在按令牌报文案() {
        when(shareRepository.findByShareToken("abc")).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().getShareByToken("abc"));
        assertEquals("Share not found, token=abc", ex.getMessage());
        verify(shareRepository, never()).incrementViewCount(any());
    }

    @Test
    void 令牌查分享_返回自增前浏览数并自增一次() {
        NoteShare share = new NoteShare();
        share.setId(NOTE_ID);
        share.setNoteId(8L);
        share.setNoteSharePeople("3");
        share.setNoteShareAuth("1");
        share.setNoteShareObjType("0");
        share.setNoteAccAppUrl("app://x");
        share.setNoteAccPcUrl("pc://x");
        share.setShareToken("abc");
        share.setExpireTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        share.setViewCount(5);
        share.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(shareRepository.findByShareToken("abc")).thenReturn(Optional.of(share));
        NoteShareResponseDTO dto = service().getShareByToken("abc");
        assertEquals(new NoteShareResponseDTO(NOTE_ID, 8L, "3", "1", "0", "app://x", "pc://x",
                "abc", LocalDateTime.of(2026, 2, 1, 0, 0), 5, LocalDateTime.of(2026, 1, 1, 0, 0)), dto);
        verify(shareRepository).incrementViewCount("abc");
    }

    // ==================== 授权 ====================

    @Test
    void 授权_不存在按id报文案() {
        when(totalRepository.findById(NOTE_ID)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().grantPermission(new NoteAuthDTO(NOTE_ID, OTHER, "0"), OWNER));
        assertEquals("Note not found, id=9", ex.getMessage());
    }

    @Test
    void 授权_非创建人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().grantPermission(new NoteAuthDTO(NOTE_ID, OTHER, "0"), OTHER));
        assertEquals("无权为他人便签授权", ex.getMessage());
        verify(authRepository, never()).save(any());
    }

    @Test
    void 授权_缺省授权类型0并映射全字段() {
        stubFind(note(NOTE_ID, OWNER));
        when(authRepository.save(any(NoteAuth.class))).thenAnswer(inv -> inv.getArgument(0));
        NoteAuthResponseDTO dto = service().grantPermission(new NoteAuthDTO(NOTE_ID, OTHER, "1"), OWNER);
        ArgumentCaptor<NoteAuth> captor = ArgumentCaptor.forClass(NoteAuth.class);
        verify(authRepository).save(captor.capture());
        NoteAuth saved = captor.getValue();
        assertEquals(NOTE_ID, saved.getNoteId());
        assertEquals(OTHER, saved.getAccUserId());
        assertEquals("1", saved.getAccType());
        assertEquals(OWNER, saved.getAuthUserId());
        assertEquals("0", saved.getAuthType());
        assertNotNull(saved.getCreateTime());
        assertEquals("0", dto.authType());
        assertEquals(OTHER, dto.accUserId());
    }

    @Test
    void 授权_accType为null原样落库() {
        stubFind(note(NOTE_ID, OWNER));
        when(authRepository.save(any(NoteAuth.class))).thenAnswer(inv -> inv.getArgument(0));
        service().grantPermission(new NoteAuthDTO(NOTE_ID, OTHER, null), OWNER);
        ArgumentCaptor<NoteAuth> captor = ArgumentCaptor.forClass(NoteAuth.class);
        verify(authRepository).save(captor.capture());
        assertNull(captor.getValue().getAccType());
    }

    @Test
    void 撤销授权_不查便签直接按便签与用户删除() {
        service().revokePermission(NOTE_ID, OTHER);
        verify(authRepository).deleteByNoteIdAndAccUserId(NOTE_ID, OTHER);
        verifyNoInteractions(totalRepository);
    }

    @Test
    void 授权名单_陌生人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        when(authRepository.findByNoteIdAndAccUserId(NOTE_ID, OTHER)).thenReturn(List.of());
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().getNotePermissions(NOTE_ID, OTHER));
        assertEquals("无权查看该便签的授权名单", ex.getMessage());
        verify(authRepository, never()).findByNoteId(any());
    }

    @Test
    void 授权名单_创建人可读并映射全字段() {
        stubFind(note(NOTE_ID, OWNER));
        NoteAuth auth = new NoteAuth();
        auth.setId(7L);
        auth.setNoteId(NOTE_ID);
        auth.setAccUserId(OTHER);
        auth.setAccType("1");
        auth.setAuthUserId(OWNER);
        auth.setAuthType("0");
        auth.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(authRepository.findByNoteId(NOTE_ID)).thenReturn(List.of(auth));
        List<NoteAuthResponseDTO> result = service().getNotePermissions(NOTE_ID, OWNER);
        assertEquals(List.of(new NoteAuthResponseDTO(7L, NOTE_ID, OTHER, "1", OWNER, "0",
                LocalDateTime.of(2026, 1, 1, 0, 0))), result);
    }

    @Test
    void 授权名单_被授权人可读() {
        stubFind(note(NOTE_ID, OWNER));
        when(authRepository.findByNoteIdAndAccUserId(NOTE_ID, OTHER)).thenReturn(List.of(new NoteAuth()));
        when(authRepository.findByNoteId(NOTE_ID)).thenReturn(List.of());
        assertEquals(0, service().getNotePermissions(NOTE_ID, OTHER).size());
    }

    // ==================== 操作记录 ====================

    @Test
    void 操作记录_陌生人拒绝文案() {
        stubFind(note(NOTE_ID, OWNER));
        when(authRepository.findByNoteIdAndAccUserId(NOTE_ID, OTHER)).thenReturn(List.of());
        SecurityException ex = assertThrows(SecurityException.class,
                () -> service().getNoteRecords(NOTE_ID, OTHER));
        assertEquals("无权查看该便签的操作记录", ex.getMessage());
        verifyNoInteractions(recordRepository);
    }

    @Test
    void 操作记录_创建人按时间倒序查询并映射全字段() {
        stubFind(note(NOTE_ID, OWNER));
        NoteRecord record = new NoteRecord();
        record.setId(7L);
        record.setNoteId(NOTE_ID);
        record.setAccDriver("pc");
        record.setAccIp("127.0.0.1");
        record.setRecordType("2");
        record.setRecordInfo("View note");
        record.setUserId(OWNER);
        record.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(recordRepository.findByNoteIdOrderByCreateTimeDesc(NOTE_ID)).thenReturn(List.of(record));
        List<NoteRecordDTO> result = service().getNoteRecords(NOTE_ID, OWNER);
        assertEquals(List.of(new NoteRecordDTO(7L, NOTE_ID, "pc", "127.0.0.1", "2", "View note",
                OWNER, LocalDateTime.of(2026, 1, 1, 0, 0))), result);
    }
}