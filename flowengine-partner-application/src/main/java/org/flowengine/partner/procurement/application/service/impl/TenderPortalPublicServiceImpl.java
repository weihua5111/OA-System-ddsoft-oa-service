package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.TenderPortalPublicService;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.support.ProcurementPageSupport;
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
import org.flowengine.partner.procurement.domain.enums.TenderCategoryEnum;
import org.flowengine.partner.procurement.domain.enums.TenderNoticeTypeEnum;
import org.flowengine.partner.procurement.domain.model.TenderNoticeAttachment;
import org.flowengine.partner.procurement.domain.model.TenderObjection;
import org.flowengine.partner.procurement.domain.query.PublicNoticeFilter;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对外公开门户只读服务实现（契约 06 卷 §6.6）。20261117-chenweihua：只注入 Repository 端口；
 * 公告过滤照 demo publicNotices（published + resultOnly/type/types/keyword/category），publishAt 倒序 + limit；
 * registerDeadline 结果类置 null、有标段取标段口径；daysLeft 向上取整 ≥0。
 */
@Slf4j
@Service("tenderPortalPublicService")
@RequiredArgsConstructor
public class TenderPortalPublicServiceImpl implements TenderPortalPublicService {

    private final FeTenderNoticeRepository noticeRepository;
    private final FeTenderProjectRepository projectRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderAwardRepository awardRepository;

    @Override
    public PageResult<PublicNotice> pageNotices(int pageNum, int pageSize, PublicNoticeFilter filter) {
        PublicNoticeFilter f = filter == null ? new PublicNoticeFilter() : filter;
        Map<Long, FeTenderProject> projects = projectMap();
        Map<Long, FeTenderLot> lots = lotMap();
        String keyword = f.getKeyword() == null ? "" : f.getKeyword().trim();
        List<PublicNotice> list = new ArrayList<>();
        for (FeTenderNotice n : noticeRepository.selectAll()) {
            if (!"published".equals(n.getStatus())) {
                continue;
            }
            if (Boolean.TRUE.equals(f.getResultOnly()) && !isResultType(n.getType())) {
                continue;
            }
            if (StringUtils.isNotBlank(f.getType()) && !f.getType().equals(n.getType())) {
                continue;
            }
            if (f.getTypes() != null && !f.getTypes().isEmpty() && !f.getTypes().contains(n.getType())) {
                continue;
            }
            FeTenderProject project = projects.get(n.getProjectId());
            if (!keyword.isEmpty()) {
                String haystack = nz(n.getTitle()) + nz(n.getBody()) + (project == null ? "" : nz(project.getName()));
                if (!haystack.contains(keyword)) {
                    continue;
                }
            }
            if (StringUtils.isNotBlank(f.getCategory())
                    && (project == null || !f.getCategory().equals(project.getCategory()))) {
                continue;
            }
            list.add(toPublicNotice(n, project, n.getLotId() == null ? null : lots.get(n.getLotId())));
        }
        sortByPublishAtDesc(list);
        if (f.getLimit() != null && f.getLimit() > 0 && list.size() > f.getLimit()) {
            list = new ArrayList<>(list.subList(0, f.getLimit()));
        }
        return ProcurementPageSupport.paginate(list, pageNum, pageSize);
    }

    @Override
    public PublicNotice noticeDetail(Long id) {
        FeTenderNotice n = id == null ? null : noticeRepository.selectById(id);
        if (n == null) {
            return null;
        }
        FeTenderProject project = projectRepository.selectById(n.getProjectId());
        FeTenderLot lot = n.getLotId() == null ? null : lotRepository.selectById(n.getLotId());
        return toPublicNotice(n, project, lot);
    }

    @Override
    public PageResult<PublicNotice> projectNotices(int pageNum, int pageSize, Long projectId) {
        if (projectId == null) {
            return PageResult.empty(ProcurementPageSupport.normalizePageNum(pageNum),
                    ProcurementPageSupport.normalizePageSize(pageSize));
        }
        FeTenderProject project = projectRepository.selectById(projectId);
        Map<Long, FeTenderLot> lots = lotMap();
        List<PublicNotice> list = new ArrayList<>();
        for (FeTenderNotice n : noticeRepository.selectByProjectId(projectId)) {
            if (!"published".equals(n.getStatus())) {
                continue;
            }
            list.add(toPublicNotice(n, project, n.getLotId() == null ? null : lots.get(n.getLotId())));
        }
        sortByPublishAtDesc(list);
        return ProcurementPageSupport.paginate(list, pageNum, pageSize);
    }

    @Override
    public PageResult<PublicResult> pageResults(int pageNum, int pageSize) {
        Map<Long, FeTenderProject> projects = projectMap();
        Map<Long, FeTenderLot> lots = lotMap();
        List<PublicResult> list = new ArrayList<>();
        for (FeTenderAward a : awardRepository.selectAll()) {
            FeTenderProject project = projects.get(a.getProjectId());
            FeTenderLot lot = lots.get(a.getLotId());
            long left = ProcurementTime.daysBetween(ProcurementTime.today(), a.getPublicityEnd());
            list.add(new PublicResult()
                    .setAwardId(String.valueOf(a.getId()))
                    .setLotId(String.valueOf(a.getLotId()))
                    .setProjectName(project == null ? "" : nz(project.getName()))
                    .setLotTitle(lot == null ? "" : nz(lot.getTitle()))
                    .setCandidateName(a.getSupplierName())
                    .setAwardAmount(a.getAwardAmount() == null ? BigDecimal.ZERO : a.getAwardAmount())
                    .setPublicityStart(a.getPublicityStart())
                    .setPublicityEnd(a.getPublicityEnd())
                    .setStatus(a.getStatus())
                    .setDaysLeft((int) Math.max(0L, left))
                    .setObjectionCount(ProcurementJsonText.readList(a.getObjections(), TenderObjection[].class).size()));
        }
        return ProcurementPageSupport.paginate(list, pageNum, pageSize);
    }

    @Override
    public LotPublicInfo lotInfo(Long lotId) {
        FeTenderLot lot = lotId == null ? null : lotRepository.selectById(lotId);
        if (lot == null) {
            return null;
        }
        return new LotPublicInfo()
                .setLotNo(lot.getLotNo())
                .setTitle(lot.getTitle())
                .setItemCount(lot.getItemCount())
                .setRegisterDeadline(lot.getRegisterDeadline())
                .setBidDeadline(lot.getBidDeadline())
                .setBudgetHint(org.flowengine.partner.procurement.application.support.ProcurementCalc.budgetHint(lot.getBudget()));
    }

    @Override
    public ProjectPublicInfo projectInfo(Long projectId) {
        FeTenderProject project = projectId == null ? null : projectRepository.selectById(projectId);
        if (project == null) {
            return null;
        }
        return new ProjectPublicInfo()
                .setCode(project.getCode())
                .setName(project.getName())
                .setCategoryName(TenderCategoryEnum.labelOf(project.getCategory()));
    }

    @Override
    public AwardPublicInfo awardInfo(Long lotId) {
        FeTenderAward award = lotId == null ? null : awardRepository.selectByLotId(lotId);
        if (award == null) {
            return null;
        }
        return new AwardPublicInfo()
                .setSupplierName(award.getSupplierName())
                .setAwardAmount(award.getAwardAmount() == null ? BigDecimal.ZERO : award.getAwardAmount())
                .setPublicityEnd(award.getPublicityEnd())
                .setStatus(award.getStatus());
    }

    private PublicNotice toPublicNotice(FeTenderNotice n, FeTenderProject project, FeTenderLot lot) {
        return new PublicNotice()
                .setId(String.valueOf(n.getId()))
                .setType(n.getType())
                .setTypeName(TenderNoticeTypeEnum.labelOf(n.getType()))
                .setTitle(n.getTitle())
                .setBody(n.getBody())
                .setPublishAt(n.getPublishAt())
                .setPublicityUntil(n.getPublicityUntil())
                .setRegisterDeadline(isResultType(n.getType()) ? null
                        : (lot != null ? lot.getRegisterDeadline() : n.getRegisterDeadline()))
                .setProjectName(project == null ? "" : nz(project.getName()))
                .setProjectCode(project == null ? "" : nz(project.getCode()))
                .setCategory(project == null ? "goods_operating" : project.getCategory())
                .setCategoryName(project == null ? "" : TenderCategoryEnum.labelOf(project.getCategory()))
                .setLotTitle(lot == null ? "" : nz(lot.getTitle()))
                .setAttachments(ProcurementJsonText.readList(n.getAttachments(), TenderNoticeAttachment[].class))
                .setRelatedNoticeId(n.getRelatedNoticeId() == null ? null : String.valueOf(n.getRelatedNoticeId()));
    }

    private static void sortByPublishAtDesc(List<PublicNotice> list) {
        list.sort(Comparator.comparing(PublicNotice::getPublishAt, Comparator.nullsLast(Comparator.reverseOrder())));
    }

    private static boolean isResultType(String type) {
        return "candidate".equals(type) || "result".equals(type);
    }

    private Map<Long, FeTenderProject> projectMap() {
        Map<Long, FeTenderProject> map = new HashMap<>();
        for (FeTenderProject p : projectRepository.selectAll()) {
            map.put(p.getId(), p);
        }
        return map;
    }

    private Map<Long, FeTenderLot> lotMap() {
        Map<Long, FeTenderLot> map = new HashMap<>();
        for (FeTenderLot l : lotRepository.selectAll()) {
            map.put(l.getId(), l);
        }
        return map;
    }

    private static String nz(String value) {
        return value == null ? "" : value;
    }
}