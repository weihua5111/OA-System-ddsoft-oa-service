package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.impl.TenderPortalPublicServiceImpl;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
import org.flowengine.partner.procurement.application.view.AwardPublicInfo;
import org.flowengine.partner.procurement.application.view.LotPublicInfo;
import org.flowengine.partner.procurement.application.view.ProjectPublicInfo;
import org.flowengine.partner.procurement.application.view.PublicNotice;
import org.flowengine.partner.procurement.application.view.PublicResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.query.PublicNoticeFilter;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 对外公开门户契约口径测试（契约 06 卷 §6.6）。
 * 20261117-chenweihua：钉住只暴露 published、publishAt 倒序、resultOnly/type/types/keyword/category/limit 过滤、
 * 结果类公告 registerDeadline 置 null、有标段取标段口径、daysLeft ≥0、budgetHint 四档、详情空安全。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class TenderPortalPublicServiceImplTest {

    private final FeTenderNoticeRepository noticeRepo = mock(FeTenderNoticeRepository.class);
    private final FeTenderProjectRepository projectRepo = mock(FeTenderProjectRepository.class);
    private final FeTenderLotRepository lotRepo = mock(FeTenderLotRepository.class);
    private final FeTenderAwardRepository awardRepo = mock(FeTenderAwardRepository.class);
    private final TenderPortalPublicServiceImpl service =
            new TenderPortalPublicServiceImpl(noticeRepo, projectRepo, lotRepo, awardRepo);

    @Test
    void 公告列表_只暴露已发布_倒序_形状() {
        stubCatalog();
        PageResult<PublicNotice> page = service.pageNotices(1, 10, null);
        assertEquals(3, page.getTotal());
        List<PublicNotice> rows = page.getRows();
        assertEquals("95203", rows.get(0).getId());
        assertEquals("95201", rows.get(1).getId());
        assertEquals("95204", rows.get(2).getId());
        PublicNotice tender = rows.get(1);
        assertEquals("tender", tender.getType());
        assertEquals("招标公告", tender.getTypeName());
        assertEquals("华东电气采购项目", tender.getProjectName());
        assertEquals("PRJ-001", tender.getProjectCode());
        assertEquals("goods_operating", tender.getCategory());
        assertEquals("经营货物", tender.getCategoryName());
        assertEquals("标段一", tender.getLotTitle());
        // 有标段取标段报名截止，而非公告自身
        assertEquals("2026-11-20 09:00:00", tender.getRegisterDeadline());
        assertEquals(1, tender.getAttachments().size());
        // 结果类公告 registerDeadline 置 null
        assertNull(rows.get(0).getRegisterDeadline());
        assertEquals("中标结果公告", rows.get(0).getTypeName());
    }

    @Test
    void 公告列表_六类过滤与截断分页() {
        stubCatalog();
        assertEquals(1, service.pageNotices(1, 10, new PublicNoticeFilter().setResultOnly(true)).getTotal());
        assertEquals("95203", service.pageNotices(1, 10, new PublicNoticeFilter().setResultOnly(true))
                .getRows().get(0).getId());
        assertEquals(1, service.pageNotices(1, 10, new PublicNoticeFilter().setType("tender")).getTotal());
        PageResult<PublicNotice> types = service.pageNotices(1, 10,
                new PublicNoticeFilter().setTypes(List.of("change", "result")));
        assertEquals(2, types.getTotal());
        assertEquals("95203", types.getRows().get(0).getId());
        assertEquals("95204", types.getRows().get(1).getId());
        // keyword 命中标题+正文+项目名
        assertEquals(2, service.pageNotices(1, 10, new PublicNoticeFilter().setKeyword("华东")).getTotal());
        assertEquals(1, service.pageNotices(1, 10, new PublicNoticeFilter().setCategory("service_operating")).getTotal());
        assertEquals(1, service.pageNotices(1, 10, new PublicNoticeFilter().setLimit(1)).getTotal());
        PageResult<PublicNotice> paged = service.pageNotices(1, 2, null);
        assertEquals(3, paged.getTotal());
        assertEquals(2, paged.getRows().size());
    }

    @Test
    void 公告详情_空安全() {
        assertNull(service.noticeDetail(null));
        when(noticeRepo.selectById(999L)).thenReturn(null);
        assertNull(service.noticeDetail(999L));
        when(noticeRepo.selectById(95201L)).thenReturn(notice(95201L, "published", "tender", "2026-11-01 09:00:00")
                .setProjectId(95001L).setLotId(95101L).setTitle("招标公告一"));
        when(projectRepo.selectById(95001L)).thenReturn(project(95001L, "华东电气采购项目", "goods_operating"));
        when(lotRepo.selectById(95101L)).thenReturn(lot(95101L, 95001L));
        PublicNotice detail = service.noticeDetail(95201L);
        assertEquals("95201", detail.getId());
        assertEquals("2026-11-20 09:00:00", detail.getRegisterDeadline());
        assertEquals("华东电气采购项目", detail.getProjectName());
    }

    @Test
    void 项目公告_空项目空页_只暴露已发布() {
        PageResult<PublicNotice> empty = service.projectNotices(0, 0, null);
        assertEquals(0, empty.getTotal());
        assertEquals(1, empty.getPageNum());
        assertEquals(10, empty.getPageSize());
        when(projectRepo.selectById(95001L)).thenReturn(project(95001L, "华东电气采购项目", "goods_operating"));
        when(noticeRepo.selectByProjectId(95001L)).thenReturn(List.of(
                notice(95201L, "published", "tender", "2026-11-01 09:00:00").setProjectId(95001L),
                notice(95202L, "draft", "tender", "2026-11-03 09:00:00").setProjectId(95001L)));
        when(lotRepo.selectAll()).thenReturn(List.of());
        PageResult<PublicNotice> page = service.projectNotices(1, 10, 95001L);
        assertEquals(1, page.getTotal());
        assertEquals("95201", page.getRows().get(0).getId());
    }

    @Test
    void 结果公示_daysLeft不小于零_异议计数() {
        when(projectRepo.selectAll()).thenReturn(List.of(project(95001L, "华东电气采购项目", "goods_operating")));
        when(lotRepo.selectAll()).thenReturn(List.of(lot(95101L, 95001L)));
        when(awardRepo.selectAll()).thenReturn(List.of(
                new FeTenderAward().setId(96001L).setProjectId(95001L).setLotId(95101L)
                        .setSupplierName("华东电气").setAwardAmount(new BigDecimal("750"))
                        .setPublicityStart(ProcurementTime.today()).setPublicityEnd(ProcurementTime.plusDays(5))
                        .setStatus("publicity").setObjections("[{\"id\":\"o1\"}]"),
                new FeTenderAward().setId(96002L).setProjectId(95001L).setLotId(95101L)
                        .setSupplierName("南方电缆").setAwardAmount(new BigDecimal("600"))
                        .setPublicityStart("2019-12-29").setPublicityEnd("2020-01-01")
                        .setStatus("archived").setObjections("[]")));
        PageResult<PublicResult> page = service.pageResults(1, 10);
        assertEquals(2, page.getTotal());
        PublicResult active = page.getRows().get(0);
        assertEquals("96001", active.getAwardId());
        assertEquals("华东电气", active.getCandidateName());
        assertEquals(5, active.getDaysLeft());
        assertEquals(1, active.getObjectionCount());
        assertEquals(0, new BigDecimal("750").compareTo(active.getAwardAmount()));
        PublicResult expired = page.getRows().get(1);
        assertEquals(0, expired.getDaysLeft());
        assertEquals(0, expired.getObjectionCount());
    }

    @Test
    void 标段信息_预算提示四档() {
        when(lotRepo.selectById(95101L)).thenReturn(lot(95101L, 95001L).setBudget(new BigDecimal("1200")));
        LotPublicInfo info = service.lotInfo(95101L);
        assertEquals("LOT-001", info.getLotNo());
        assertEquals("标段一", info.getTitle());
        assertEquals(3, info.getItemCount());
        assertEquals("2026-11-20 09:00:00", info.getRegisterDeadline());
        assertEquals("2026-11-25 09:00:00", info.getBidDeadline());
        assertEquals("1000 万元以上", info.getBudgetHint());
        when(lotRepo.selectById(95102L)).thenReturn(new FeTenderLot().setBudget(new BigDecimal("500")));
        assertEquals("300–1000 万元", service.lotInfo(95102L).getBudgetHint());
        when(lotRepo.selectById(95103L)).thenReturn(new FeTenderLot().setBudget(new BigDecimal("150")));
        assertEquals("100–300 万元", service.lotInfo(95103L).getBudgetHint());
        when(lotRepo.selectById(95104L)).thenReturn(new FeTenderLot().setBudget(new BigDecimal("50")));
        assertEquals("100 万元以下", service.lotInfo(95104L).getBudgetHint());
        assertNull(service.lotInfo(null));
        when(lotRepo.selectById(999L)).thenReturn(null);
        assertNull(service.lotInfo(999L));
    }

    @Test
    void 项目与定标信息_空安全() {
        assertNull(service.projectInfo(null));
        assertNull(service.awardInfo(null));
        when(projectRepo.selectById(95001L)).thenReturn(project(95001L, "华东电气采购项目", "goods_operating")
                .setCode("PRJ-001"));
        ProjectPublicInfo projectInfo = service.projectInfo(95001L);
        assertEquals("PRJ-001", projectInfo.getCode());
        assertEquals("华东电气采购项目", projectInfo.getName());
        assertEquals("经营货物", projectInfo.getCategoryName());
        when(awardRepo.selectByLotId(95101L)).thenReturn(new FeTenderAward()
                .setSupplierName("华东电气").setAwardAmount(new BigDecimal("750"))
                .setPublicityEnd("2026-09-14").setStatus("archived"));
        AwardPublicInfo awardInfo = service.awardInfo(95101L);
        assertEquals("华东电气", awardInfo.getSupplierName());
        assertEquals(0, new BigDecimal("750").compareTo(awardInfo.getAwardAmount()));
        assertEquals("2026-09-14", awardInfo.getPublicityEnd());
        assertEquals("archived", awardInfo.getStatus());
        when(awardRepo.selectByLotId(999L)).thenReturn(null);
        assertNull(service.awardInfo(999L));
    }

    private void stubCatalog() {
        when(projectRepo.selectAll()).thenReturn(List.of(
                project(95001L, "华东电气采购项目", "goods_operating"),
                project(95002L, "南方服务采购", "service_operating")));
        when(lotRepo.selectAll()).thenReturn(List.of(lot(95101L, 95001L)));
        when(noticeRepo.selectAll()).thenReturn(List.of(
                notice(95201L, "published", "tender", "2026-11-01 09:00:00")
                        .setProjectId(95001L).setLotId(95101L).setTitle("招标公告一").setBody("正文")
                        .setRegisterDeadline("2026-11-18 09:00:00").setAttachments("[{\"name\":\"附件.pdf\"}]"),
                notice(95202L, "draft", "tender", "2026-11-03 09:00:00").setProjectId(95001L),
                notice(95203L, "published", "result", "2026-11-02 09:00:00")
                        .setProjectId(95001L).setLotId(95101L).setTitle("中标结果")
                        .setRegisterDeadline("2026-11-18 09:00:00"),
                notice(95204L, "published", "change", "2026-10-01 09:00:00")
                        .setProjectId(95002L).setTitle("变更公告")));
    }

    private static FeTenderNotice notice(Long id, String status, String type, String publishAt) {
        return new FeTenderNotice().setId(id).setStatus(status).setType(type).setPublishAt(publishAt);
    }

    private static FeTenderProject project(Long id, String name, String category) {
        return new FeTenderProject().setId(id).setName(name).setCategory(category).setCode("PRJ-001");
    }

    private static FeTenderLot lot(Long id, Long projectId) {
        return new FeTenderLot().setId(id).setProjectId(projectId).setLotNo("LOT-001").setTitle("标段一")
                .setItemCount(3).setRegisterDeadline("2026-11-20 09:00:00").setBidDeadline("2026-11-25 09:00:00");
    }
}
