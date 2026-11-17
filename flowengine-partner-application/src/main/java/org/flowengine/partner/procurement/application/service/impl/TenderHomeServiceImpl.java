package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.procurement.application.cmd.FeedbackInput;
import org.flowengine.partner.procurement.application.service.TenderHomeService;
import org.flowengine.partner.procurement.application.support.ProcurementTime;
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
import org.flowengine.partner.procurement.domain.enums.TenderFeedbackStatusEnum;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 首页内容与投诉建议实现（契约 06 §6.8）。列表按时间倒序、应用层内存排序（零裸 SQL）。
 */
@Service("tenderHomeService")
@RequiredArgsConstructor
public class TenderHomeServiceImpl implements TenderHomeService {

    private final FeTenderNewsRepository newsRepository;
    private final FeTenderDocumentRepository documentRepository;
    private final FeTenderHelpRepository helpRepository;
    private final FeTenderContactRepository contactRepository;
    private final FeTenderFeedbackRepository feedbackRepository;
    private final FeTenderProjectRepository projectRepository;
    private final FeTenderNoticeRepository noticeRepository;
    private final FeTenderSupplierRepository supplierRepository;
    private final FeTenderRegistrationRepository registrationRepository;
    private final FeTenderBidRepository bidRepository;
    private final FeTenderAwardRepository awardRepository;

    @Override
    public List<PortalNewsItem> news() {
        List<FeTenderNews> all = new ArrayList<>(newsRepository.selectAll());
        all.sort(Comparator.comparing((FeTenderNews n) -> nz(n.getPublishAt())).reversed());
        List<PortalNewsItem> rows = new ArrayList<>();
        for (FeTenderNews n : all) {
            rows.add(new PortalNewsItem()
                .setId(String.valueOf(n.getId()))
                .setTag(nz(n.getTag()))
                .setTitle(nz(n.getTitle()))
                .setSummary(nz(n.getSummary()))
                .setPublishAt(nz(n.getPublishAt())));
        }
        return rows;
    }

    @Override
    public List<PortalDocument> documents() {
        List<FeTenderDocument> all = new ArrayList<>(documentRepository.selectAll());
        all.sort(Comparator.comparing((FeTenderDocument d) -> nz(d.getNo())));
        List<PortalDocument> rows = new ArrayList<>();
        for (FeTenderDocument d : all) {
            rows.add(new PortalDocument()
                .setNo(nz(d.getNo()))
                .setName(nz(d.getName()))
                .setScope(nz(d.getScope()))
                .setEffective(nz(d.getEffective())));
        }
        return rows;
    }

    @Override
    public List<PortalHelpItem> help() {
        List<PortalHelpItem> rows = new ArrayList<>();
        for (FeTenderHelp h : helpRepository.selectAll()) {
            rows.add(new PortalHelpItem()
                .setLabel(nz(h.getLabel()))
                .setDesc(nz(h.getDesc()))
                .setLink(nz(h.getLink())));
        }
        return rows;
    }

    @Override
    public PortalContact contact() {
        FeTenderContact c = contactRepository.selectFirst();
        return new PortalContact()
            .setHotline(c == null ? "" : nz(c.getHotline()))
            .setEmail(c == null ? "" : nz(c.getEmail()))
            .setAddress(c == null ? "" : nz(c.getAddress()))
            .setHours(c == null ? "" : nz(c.getHours()))
            .setNote(c == null ? "" : nz(c.getNote()));
    }

    @Override
    public PortalStats stats() {
        int publishedNotices = 0;
        for (FeTenderNotice n : noticeRepository.selectAll()) {
            if ("published".equals(n.getStatus())) {
                publishedNotices++;
            }
        }
        return new PortalStats()
            .setProjects(projectRepository.selectAll().size())
            .setPublishedNotices(publishedNotices)
            .setSuppliers(supplierRepository.selectAll().size())
            .setRegistrations(registrationRepository.selectAll().size())
            .setBids(bidRepository.selectAll().size())
            .setAwards(awardRepository.selectAll().size());
    }

    @Override
    public List<FeedbackRecord> feedbackList() {
        List<FeTenderFeedback> all = new ArrayList<>(feedbackRepository.selectAll());
        all.sort(Comparator.comparing((FeTenderFeedback f) -> nz(f.getAt())).reversed());
        List<FeedbackRecord> rows = new ArrayList<>();
        for (FeTenderFeedback f : all) {
            rows.add(new FeedbackRecord()
                .setId(String.valueOf(f.getId()))
                .setKind(nz(f.getKind()))
                .setTitle(nz(f.getTitle()))
                .setContent(nz(f.getContent()))
                .setContact(nz(f.getContact()))
                .setProjectCode(nz(f.getProjectCode()))
                .setAt(nz(f.getAt()))
                .setStatus(nz(f.getStatus()))
                .setReply(f.getReply()));
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String submitFeedback(FeedbackInput input) {
        String title = input == null || input.getTitle() == null ? "" : input.getTitle().trim();
        String content = input == null || input.getContent() == null ? "" : input.getContent().trim();
        if (title.length() < 4 || title.length() > 50) {
            throw new ServiceException("标题需为 4–50 个字，请概括投诉或建议的核心内容");
        }
        if (content.length() < 10 || content.length() > 500) {
            throw new ServiceException("内容需为 10–500 个字，请说明事实、诉求与相关依据");
        }
        FeTenderFeedback fb = new FeTenderFeedback();
        fb.setId(SnowflakeIdUtils.nextId());
        fb.setKind(input.getKind());
        fb.setTitle(title);
        fb.setContent(content);
        fb.setContact(input.getContact() == null ? "" : input.getContact().trim());
        fb.setProjectCode(input.getProjectCode() == null ? "" : input.getProjectCode().trim());
        fb.setAt(ProcurementTime.nowTs());
        fb.setStatus(TenderFeedbackStatusEnum.ACCEPTED.getCode());
        fb.setReply(null);
        feedbackRepository.insert(fb);
        return String.valueOf(fb.getId());
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
