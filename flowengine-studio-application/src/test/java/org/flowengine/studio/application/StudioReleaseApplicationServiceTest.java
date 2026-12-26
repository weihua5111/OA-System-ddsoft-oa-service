package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.domain.model.entity.StudioMember;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioRelease;
import org.flowengine.studio.domain.model.entity.StudioShare;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioCommentRepository;
import org.flowengine.studio.domain.repository.StudioPageRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.flowengine.studio.domain.repository.StudioReleaseRepository;
import org.flowengine.studio.domain.repository.StudioViewSessionRepository;
import org.flowengine.studio.domain.model.entity.StudioComment;
import org.flowengine.studio.domain.model.entity.StudioViewSession;
import org.flowengine.studio.application.support.StudioPreviewCacheInvalidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Studio S5 协作/评论/视口/发布导出治理服务验收。 */
@Tag("local")
class StudioReleaseApplicationServiceTest {

    private static final String TENANT = "000001";
    private static final Long USER = 2001L;

    private StudioReleaseRepository releaseRepository;
    private StudioPageApplicationService pageService;
    private StudioVersionApplicationService versionService;
    private StudioAccessGuard accessGuard;
    private StudioReleaseApplicationService service;

    @BeforeEach
    void setUp() {
        releaseRepository = mock(StudioReleaseRepository.class);
        pageService = mock(StudioPageApplicationService.class);
        versionService = mock(StudioVersionApplicationService.class);
        accessGuard = mock(StudioAccessGuard.class);
        service = new StudioReleaseApplicationService(releaseRepository, pageService, versionService, accessGuard);
    }

    @Test
    void publishSnapshotsAllPagesSupersedesPreviousAndWritesDigest() {
        when(pageService.selectListWithContentByProject(7L)).thenReturn(List.of(
                page(11L, 7L, 3, "{\"nodes\":[1]}"), page(12L, 7L, 1, "{\"nodes\":[2]}")));

        Map<String, Object> out = service.createOwned(TENANT, USER, false, 7L, "publish", "v1 发布", null);

        verify(releaseRepository).supersedeActive(7L, "PUBLISH");
        ArgumentCaptor<StudioRelease> captor = ArgumentCaptor.forClass(StudioRelease.class);
        verify(releaseRepository).insert(captor.capture());
        StudioRelease saved = captor.getValue();
        assertEquals("PUBLISH", saved.getKind());
        assertEquals("ACTIVE", saved.getStatus());
        assertEquals(2, saved.getPageCount());
        assertEquals(16, saved.getContentDigest().length());
        assertTrue(saved.getSnapshotJson().contains("\"pageName\":\"页面11\""));
        assertEquals("PUBLISH", out.get("kind"));
        assertEquals("ACTIVE", out.get("status"));
    }

    @Test
    void exportDoesNotSupersedePublishAndUsesExportedStatus() {
        when(pageService.selectOwned(TENANT, USER, false, 11L)).thenReturn(page(11L, 7L, 3, "{\"nodes\":[]}"));

        Map<String, Object> out = service.createOwned(TENANT, USER, false, 7L, "EXPORT", null, 11L);

        verify(releaseRepository, never()).supersedeActive(anyLong(), anyString());
        verify(releaseRepository).insert(any(StudioRelease.class));
        assertEquals("EXPORT", out.get("kind"));
        assertEquals("EXPORTED", out.get("status"));
        assertEquals(1, out.get("pageCount"));
    }

    @Test
    void publishRejectsPageFromAnotherProjectAndEmptyProject() {
        when(pageService.selectOwned(TENANT, USER, false, 99L)).thenReturn(page(99L, 8L, 1, null));
        assertThrows(ServiceException.class,
                () -> service.createOwned(TENANT, USER, false, 7L, "PUBLISH", "v1", 99L));

        when(pageService.selectListWithContentByProject(7L)).thenReturn(List.of());
        assertThrows(ServiceException.class,
                () -> service.createOwned(TENANT, USER, false, 7L, "PUBLISH", "v1", null));
        verify(releaseRepository, never()).insert(any());
    }

    @Test
    void rollbackRestoresPagesWithPreSnapshotsAndAppendsAuditRecord() {
        String snapshot = "[{\"id\":11,\"content\":\"{\\\"nodes\\\":[1]}\"},{\"id\":12,\"content\":\"{\\\"nodes\\\":[2]}\"}]";
        StudioRelease target = new StudioRelease().setId(31L).setProjectId(7L).setKind("PUBLISH")
                .setReleaseLabel("v1 发布").setSnapshotJson(snapshot).setPageCount(2)
                .setStatus("ACTIVE").setContentDigest("abcdef0123456789");
        when(releaseRepository.selectById(31L)).thenReturn(target);
        when(pageService.selectOwned(TENANT, USER, false, 11L)).thenReturn(page(11L, 7L, 5, "{}"));
        when(pageService.selectOwned(TENANT, USER, false, 12L)).thenReturn(page(12L, 7L, 6, "{}"));

        Map<String, Object> out = service.rollbackOwned(TENANT, USER, false, 31L);

        assertEquals(2, out.get("restoredPages"));
        verify(versionService).createSnapshotOwned(TENANT, USER, false, 7L, 11L, "回滚前快照 · v1 发布");
        verify(versionService).createSnapshotOwned(TENANT, USER, false, 7L, 12L, "回滚前快照 · v1 发布");
        verify(pageService).updateOwned(TENANT, USER, false, 11L, 5, null, null, null, null, "{\"nodes\":[1]}");
        verify(pageService).updateOwned(TENANT, USER, false, 12L, 6, null, null, null, null, "{\"nodes\":[2]}");
        verify(releaseRepository).supersedeActive(7L, "PUBLISH");
        ArgumentCaptor<StudioRelease> captor = ArgumentCaptor.forClass(StudioRelease.class);
        verify(releaseRepository).insert(captor.capture());
        assertEquals("回滚至：v1 发布", captor.getValue().getReleaseLabel());
        assertEquals("ACTIVE", captor.getValue().getStatus());
    }

    @Test
    void rollbackRejectsExportAndInvalidSnapshot() {
        StudioRelease export = new StudioRelease().setId(41L).setProjectId(7L).setKind("EXPORT")
                .setSnapshotJson("[]");
        when(releaseRepository.selectById(41L)).thenReturn(export);
        assertThrows(ServiceException.class, () -> service.rollbackOwned(TENANT, USER, false, 41L));

        StudioRelease broken = new StudioRelease().setId(42L).setProjectId(7L).setKind("PUBLISH")
                .setSnapshotJson("not-json");
        when(releaseRepository.selectById(42L)).thenReturn(broken);
        assertThrows(ServiceException.class, () -> service.rollbackOwned(TENANT, USER, false, 42L));
        verify(pageService, never()).updateOwned(any(), any(), anyBoolean(), anyLong(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void listClampsLimitAndRejectsInvalidKind() {
        when(releaseRepository.selectListByProject(7L, "PUBLISH", 50)).thenReturn(List.of());
        service.listOwned(TENANT, USER, false, 7L, "publish", 500);
        verify(releaseRepository).selectListByProject(7L, "PUBLISH", 50);
        assertThrows(ServiceException.class, () -> service.listOwned(TENANT, USER, false, 7L, "DEL", 10));
    }

    @Test
    void commentUpdateAndDeleteValidateOwnershipForEveryComment() {
        StudioCommentRepository commentRepo = mock(StudioCommentRepository.class);
        StudioPageApplicationService pageSvc = mock(StudioPageApplicationService.class);
        StudioAccessGuard guard = mock(StudioAccessGuard.class);
        StudioCommentApplicationService commentService =
                new StudioCommentApplicationService(commentRepo, guard, pageSvc);
        StudioComment c1 = new StudioComment().setId(1L).setProjectId(8L);
        when(commentRepo.selectById(1L)).thenReturn(c1);
        doThrow(new ServiceException("无权访问该项目")).when(guard).assertAccessibleOwned(8L, USER, false);

        assertThrows(ServiceException.class, () -> commentService.updateOwned(TENANT, USER, false, 1L, "改", null));
        assertThrows(ServiceException.class, () -> commentService.deleteOwned(TENANT, USER, false, List.of(1L, 2L)));
        verify(commentRepo, never()).deleteByIds(any());

        doNothing().when(guard).assertAccessibleOwned(7L, USER, false);
        when(commentRepo.selectListByProject(7L, null)).thenReturn(List.of());
        assertEquals(List.of(), commentService.listOwned(TENANT, USER, false, 7L, null));
    }

    @Test
    void collabOwnerChecksAndShareNeverExposeHash() {
        StudioCollabRepository collabRepo = mock(StudioCollabRepository.class);
        StudioPageRepository pageRepo = mock(StudioPageRepository.class);
        StudioProjectRepository projectRepo = mock(StudioProjectRepository.class);
        StudioPreviewCacheInvalidator invalidator = mock(StudioPreviewCacheInvalidator.class);
        StudioCollabApplicationService collab =
                new StudioCollabApplicationService(collabRepo, pageRepo, projectRepo, invalidator);
        when(projectRepo.selectOwnersByIds(List.of(7L))).thenReturn(Map.of(7L, String.valueOf(USER)));
        StudioMember m = new StudioMember();
        m.setUserId("3001");
        m.setUserName("成员");
        m.setRole("viewer");
        m.setDelFlag(0);
        when(collabRepo.listMembers("7")).thenReturn(List.of(m));
        List<Map<String, Object>> members = collab.listMembersOwned(TENANT, USER, false, 7L);
        assertEquals("3001", members.get(0).get("userId"));
        assertFalse(members.get(0).containsKey("tokenHash"));

        when(collabRepo.findMember("7", "3001")).thenReturn(m);
        collab.setMemberRoleOwned(TENANT, USER, false, 7L, "3001", "editor");
        assertEquals("editor", m.getRole());

        when(collabRepo.findShareByProject("7")).thenReturn(null);
        Map<String, Object> share = collab.ensureShareLinkOwned(TENANT, USER, false, 7L, "commenter");
        assertTrue(String.valueOf(share.get("token")).length() >= 32);
        assertFalse(share.containsKey("tokenHash"));
        verify(collabRepo).insertShare(any(StudioShare.class));
    }

    @Test
    void viewSaveValidatesZoomCertificateAndPageOwnership() {
        StudioViewSessionRepository repo = mock(StudioViewSessionRepository.class);
        StudioPageApplicationService pageSvc = mock(StudioPageApplicationService.class);
        StudioViewSessionApplicationService view = new StudioViewSessionApplicationService(repo, pageSvc);
        when(pageSvc.selectOwned(TENANT, USER, false, 11L)).thenReturn(page(11L, 7L, 1, null));

        assertThrows(ServiceException.class,
                () -> view.saveOwned(TENANT, USER, false, 7L, 11L, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(ServiceException.class,
                () -> view.saveOwned(TENANT, USER, false, 7L, 11L, BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("100.01")));
        when(pageSvc.selectOwned(TENANT, USER, false, 12L)).thenReturn(page(12L, 8L, 1, null));
        assertThrows(ServiceException.class,
                () -> view.saveOwned(TENANT, USER, false, 7L, 12L, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));

        when(repo.selectByUserProjectPage(USER, 7L, 11L)).thenReturn(null);
        StudioViewSession got = view.getOwned(TENANT, USER, false, 7L, 11L);
        assertEquals(BigDecimal.ONE, got.getViewZoom());
        view.saveOwned(TENANT, USER, false, 7L, 11L, new BigDecimal("10"), new BigDecimal("20"), new BigDecimal("1.5"));
        ArgumentCaptor<StudioViewSession> captor = ArgumentCaptor.forClass(StudioViewSession.class);
        verify(repo).upsert(captor.capture());
        assertEquals(new BigDecimal("1.5"), captor.getValue().getViewZoom());
    }

    private static StudioPage page(Long id, Long projectId, int revision, String content) {
        StudioPage p = new StudioPage().setId(id).setProjectId(projectId).setRevision(revision).setContent(content);
        p.setPageName("页面" + id);
        p.setSortOrder(0);
        return p;
    }
}