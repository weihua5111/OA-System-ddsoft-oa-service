package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.FeTenderProjectService;
import org.flowengine.partner.procurement.application.support.ProcurementJsonText;
import org.flowengine.partner.procurement.application.view.ProjectDetail;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.model.TenderMilestone;
import org.flowengine.partner.procurement.domain.query.FeTenderProjectQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderLotRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 招标项目应用服务实现（契约 06 卷 §6.5.1/§6.5.3）。20261117-chenweihua：只注入 Repository 端口。
 * 详情聚合项目 + 标段 + 公告 + 里程碑；主档 CRUD 预留（无 version）；删除逻辑删。
 */
@Slf4j
@Service("tenderProjectService")
@RequiredArgsConstructor
public class FeTenderProjectServiceImpl implements FeTenderProjectService {

    private final FeTenderProjectRepository projectRepository;
    private final FeTenderLotRepository lotRepository;
    private final FeTenderNoticeRepository noticeRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderProject> pageProject(int pageNum, int pageSize, FeTenderProjectQuery query) {
        return projectRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderProjectQuery() : query);
    }

    @Override
    public ProjectDetail detail(Long id) {
        FeTenderProject project = projectRepository.selectById(id);
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        return new ProjectDetail()
                .setProject(project)
                .setLots(lotRepository.selectByProjectId(id))
                .setNotices(noticeRepository.selectByProjectId(id))
                .setMilestones(ProcurementJsonText.readList(project.getMilestones(), TenderMilestone[].class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createProject(FeTenderProject entity) {
        if (entity == null) {
            throw new ServiceException("项目数据不能为空");
        }
        entity.setCreateBy(PartnerAudit.username());
        entity.setCreateTime(LocalDateTime.now());
        projectRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProject(FeTenderProject entity) {
        if (entity == null || entity.getId() == null) {
            throw new ServiceException("项目数据不能为空");
        }
        entity.setUpdateBy(PartnerAudit.username());
        entity.setUpdateTime(LocalDateTime.now());
        projectRepository.update(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        projectRepository.deleteByIds(ids);
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}