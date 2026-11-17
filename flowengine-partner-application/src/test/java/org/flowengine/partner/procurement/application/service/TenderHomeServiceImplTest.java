package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.procurement.application.cmd.FeedbackInput;
import org.flowengine.partner.procurement.application.service.impl.TenderHomeServiceImpl;
import org.flowengine.partner.procurement.application.view.FeedbackRecord;
import org.flowengine.partner.procurement.application.view.PortalContact;
import org.flowengine.partner.procurement.application.view.PortalDocument;
import org.flowengine.partner.procurement.application.view.PortalHelpItem;
import org.flowengine.partner.procurement.application.view.PortalNewsItem;
import org.flowengine.partner.procurement.application.view.PortalStats;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.entity.FeTenderContact;
import org.flowengine.partner.procurement.domain.entity.FeTenderDocument;
import org.flowengine.partner.procurement.domain.entity.FeTenderFeedback;
import org.flowengine.partner.procurement.domain.entity.FeTenderHelp;
import org.flowengine.partner.procurement.domain.entity.FeTenderNews;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderBidRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderContactRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderDocumentRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderFeedbackRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderHelpRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNewsRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 首页内容与投诉建议契约口径测试（契约 06 卷 §6.8）。
 * 20261117-chenweihua：钉住资讯/投诉倒序、制度升序、help 形状 desc、contact 空安全、stats 实时计数、
 * 投诉标题 4–50 / 内容 10–500 两条文案逐字、成功受理回雪花 id 且状态 accepted。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class TenderHomeServiceImplTest {

    private final FeTenderNewsRepository newsRepo = mock(FeTenderNewsRepository.class);
    private final FeTenderDocumentRepository documentRepo = mock(FeTenderDocumentRepository.class);
    private final FeTenderHelpRepository helpRepo = mock(FeTenderHelpRepository.class);
    private final FeTenderContactRepository contactRepo = mock(FeTenderContactRepository.class);
    private final FeTenderFeedbackRepository feedbackRepo = mock(FeTenderFeedbackRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderNoticeRepository noticeRepo = mock(FeTenderNoticeRepository.class);
    private final FeTenderSupplierRepository supplierRepo = mock(FeTenderSupplierRepository.class);
    private final FeTenderRegistrationRepository registrationRepo = mock(FeTenderRegistrationRepository.class);
    private final FeTenderBidRepository bidRepo = mock(FeTenderBidRepository.class);
    private final FeTenderAwardRepository awardRepo = mock(FeTenderAwardRepository.class);
    private final TenderHomeServiceImpl service = new TenderHomeServiceImpl(
            newsRepo, documentRepo, helpRepo, contactRepo, feedbackRepo,
            projectRepo, noticeRepo, supplierRepo, registrationRepo, bidRepo, awardRepo);

    @Test
    void 资讯_publishAt倒序_空值垫底() {
        FeTenderNews older = new FeTenderNews().setId(96201L).setTag("policy").setTitle("旧闻")
                .setSummary("摘要").setPublishAt("2026-10-01");
        FeTenderNews newer = new FeTenderNews().setId(96202L).setTag("platform").setTitle("新闻")
                .setPublishAt("2026-11-01");
        FeTenderNews undated = new FeTenderNews().setId(96203L).setTitle("无日期");
        when(newsRepo.selectAll()).thenReturn(List.of(older, undated, newer));
        List<PortalNewsItem> rows = service.news();
        assertEquals(3, rows.size());
        assertEquals("96202", rows.get(0).getId());
        assertEquals("96201", rows.get(1).getId());
        assertEquals("96203", rows.get(2).getId());
        assertEquals("", rows.get(2).getPublishAt());
        assertEquals("", rows.get(0).getSummary());
        assertEquals("platform", rows.get(0).getTag());
    }

    @Test
    void 制度_按编号升序() {
        when(documentRepo.selectAll()).thenReturn(List.of(
                new FeTenderDocument().setNo("Z-002").setName("乙制度").setScope("全平台").setEffective("2026-02-01"),
                new FeTenderDocument().setNo("A-001").setName("甲制度").setScope("供应商").setEffective("2026-01-01")));
        List<PortalDocument> rows = service.documents();
        assertEquals("A-001", rows.get(0).getNo());
        assertEquals("甲制度", rows.get(0).getName());
        assertEquals("供应商", rows.get(0).getScope());
        assertEquals("2026-01-01", rows.get(0).getEffective());
        assertEquals("Z-002", rows.get(1).getNo());
    }

    @Test
    void 帮助_形状为label_desc_link() {
        when(helpRepo.selectAll()).thenReturn(List.of(
                new FeTenderHelp().setLabel("如何报名").setDesc("先注册再报名").setLink("/help/apply")));
        List<PortalHelpItem> rows = service.help();
        assertEquals(1, rows.size());
        assertEquals("如何报名", rows.get(0).getLabel());
        assertEquals("先注册再报名", rows.get(0).getDesc());
        assertEquals("/help/apply", rows.get(0).getLink());
    }

    @Test
    void 联系方式_单行空安全() {
        when(contactRepo.selectFirst()).thenReturn(null);
        PortalContact empty = service.contact();
        assertNotNull(empty);
        assertEquals("", empty.getHotline());
        assertEquals("", empty.getEmail());

        when(contactRepo.selectFirst()).thenReturn(new FeTenderContact()
                .setHotline("400-000-0000").setEmail("service@example.com")
                .setAddress("示例市示例路 1 号").setHours("工作日 9:00–18:00").setNote("节假日除外"));
        PortalContact full = service.contact();
        assertEquals("400-000-0000", full.getHotline());
        assertEquals("service@example.com", full.getEmail());
        assertEquals("示例市示例路 1 号", full.getAddress());
        assertEquals("工作日 9:00–18:00", full.getHours());
        assertEquals("节假日除外", full.getNote());
    }

    @Test
    void 统计_实时计数_公告只数已发布() {
        when(projectRepo.selectAll()).thenReturn(List.of(new FeTenderProject(), new FeTenderProject()));
        when(noticeRepo.selectAll()).thenReturn(List.of(
                new FeTenderNotice().setStatus("published"),
                new FeTenderNotice().setStatus("draft"),
                new FeTenderNotice().setStatus("published")));
        when(supplierRepo.selectAll()).thenReturn(List.of(new FeTenderSupplier(), new FeTenderSupplier(), new FeTenderSupplier()));
        when(registrationRepo.selectAll()).thenReturn(List.of(new FeTenderRegistration(), new FeTenderRegistration(),
                new FeTenderRegistration(), new FeTenderRegistration()));
        when(bidRepo.selectAll()).thenReturn(List.of(new FeTenderBid(), new FeTenderBid(), new FeTenderBid(),
                new FeTenderBid(), new FeTenderBid()));
        when(awardRepo.selectAll()).thenReturn(List.of(new FeTenderAward()));
        PortalStats stats = service.stats();
        assertEquals(2, stats.getProjects());
        assertEquals(2, stats.getPublishedNotices());
        assertEquals(3, stats.getSuppliers());
        assertEquals(4, stats.getRegistrations());
        assertEquals(5, stats.getBids());
        assertEquals(1, stats.getAwards());
    }

    @Test
    void 投诉列表_at倒序() {
        when(feedbackRepo.selectAll()).thenReturn(List.of(
                new FeTenderFeedback().setId(96501L).setKind("complaint").setTitle("旧投诉")
                        .setContent("内容一").setAt("2026-10-01 10:00:00").setStatus("replied").setReply("已处理"),
                new FeTenderFeedback().setId(96502L).setKind("suggestion").setTitle("新建议")
                        .setContent("内容二").setAt("2026-11-01 10:00:00").setStatus("accepted")));
        List<FeedbackRecord> rows = service.feedbackList();
        assertEquals("96502", rows.get(0).getId());
        assertEquals("accepted", rows.get(0).getStatus());
        assertNull(rows.get(0).getReply());
        assertEquals("96501", rows.get(1).getId());
        assertEquals("已处理", rows.get(1).getReply());
    }

    @Test
    void 投诉_标题边界文案逐字() {
        String msg = "标题需为 4–50 个字，请概括投诉或建议的核心内容";
        assertEquals(msg, assertThrows(ServiceException.class, () -> service.submitFeedback(null)).getMessage());
        assertEquals(msg, assertThrows(ServiceException.class,
                () -> service.submitFeedback(input("短", "这是一段足够长的投诉内容描述"))).getMessage());
        assertEquals(msg, assertThrows(ServiceException.class,
                () -> service.submitFeedback(input("标".repeat(51), "这是一段足够长的投诉内容描述"))).getMessage());
    }

    @Test
    void 投诉_内容边界文案逐字() {
        String msg = "内容需为 10–500 个字，请说明事实、诉求与相关依据";
        assertEquals(msg, assertThrows(ServiceException.class,
                () -> service.submitFeedback(input("合规投诉标题", "太短了"))).getMessage());
        assertEquals(msg, assertThrows(ServiceException.class,
                () -> service.submitFeedback(input("合规投诉标题", "内".repeat(501)))).getMessage());
    }

    @Test
    void 投诉_成功受理_雪花id与审计字段() {
        String id = service.submitFeedback(new FeedbackInput()
                .setKind("complaint").setTitle("  合规投诉标题  ").setContent("  这是一段足够长的投诉内容描述  ")
                .setContact(" 13800000000 ").setProjectCode(" PRJ-001 "));
        assertNotNull(id);
        assertTrue(id.matches("\\d+"));
        ArgumentCaptor<FeTenderFeedback> captor = ArgumentCaptor.forClass(FeTenderFeedback.class);
        verify(feedbackRepo).insert(captor.capture());
        FeTenderFeedback saved = captor.getValue();
        assertEquals(id, String.valueOf(saved.getId()));
        assertEquals("complaint", saved.getKind());
        assertEquals("合规投诉标题", saved.getTitle());
        assertEquals("这是一段足够长的投诉内容描述", saved.getContent());
        assertEquals("13800000000", saved.getContact());
        assertEquals("PRJ-001", saved.getProjectCode());
        assertEquals("accepted", saved.getStatus());
        assertNull(saved.getReply());
        assertTrue(saved.getAt().matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"));
    }

    @Test
    void 投诉_恰好边界长度受理() {
        String id = service.submitFeedback(input("四个字啊", "十个字的内容刚好够啊"));
        assertNotNull(id);
        verify(feedbackRepo).insert(any(FeTenderFeedback.class));
    }

    private static FeedbackInput input(String title, String content) {
        return new FeedbackInput().setKind("complaint").setTitle(title).setContent(content);
    }
}
