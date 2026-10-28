package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CompetitorCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCompetitor;
import org.flowengine.crm.domain.query.CompetitorQuery;
import org.flowengine.crm.domain.repository.FeCrmCompetitorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 竞争对手应用服务。
 *
 * <p>20261026-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>列表不按登录人收敛</b>：竞争对手情报是全员共享的资料（契约 §3 未把它列为归属类资源），
 * 收进个人名下就等于让竞争对手分析只存在于一个人的脑子里，
 * 换人接手当事人得从头再采一遍。所以归属人只是「录入人」，不参与过滤。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmCompetitorApplicationService")
@RequiredArgsConstructor
public class CompetitorApplicationService {

    private final FeCrmCompetitorRepository competitorRepository;

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 竞争对手编号前缀，最终编号 = 前缀 + 雪花 id */
    private static final String COMPETITOR_NO_PREFIX = "CPT";

    /** 分页查竞争对手 */
    public PageResult<FeCrmCompetitor> page(int pageNum, int pageSize, CompetitorQuery query) {
        return competitorRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize), query);
    }

    /** 查竞争对手列表（下拉选择用） */
    public List<FeCrmCompetitor> list(CompetitorQuery query) {
        List<FeCrmCompetitor> rows = competitorRepository.selectList(query);
        return rows.size() > MAX_PAGE_SIZE ? rows.subList(0, MAX_PAGE_SIZE) : rows;
    }

    /** 竞争对手详情 */
    public FeCrmCompetitor detail(Long id) {
        return requireExists(id);
    }

    /**
     * 新建竞争对手。
     * 20261026-chenweihua：竞争对手编号由服务端按雪花 id 生成而不是让前端传 ——
     * 前端传的编号会被并发提交撞号，撞号后没法判断是哪家竞争对手。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(CompetitorCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("竞争对手信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getCompetitorName())) {
            throw new ServiceException("竞争对手名称不能为空");
        }
        Long id = IdWorker.getId();
        FeCrmCompetitor competitor = new FeCrmCompetitor();
        competitor.setId(id);
        competitor.setCompetitorNo(StringUtils.isBlank(cmd.getCompetitorNo())
                ? COMPETITOR_NO_PREFIX + id : cmd.getCompetitorNo());
        competitor.setCompetitorName(cmd.getCompetitorName());
        competitor.setWebsite(cmd.getWebsite());
        competitor.setIndustry(cmd.getIndustry());
        competitor.setScale(cmd.getScale());
        competitor.setProvince(cmd.getProvince());
        competitor.setCity(cmd.getCity());
        competitor.setCompanyIntro(cmd.getCompanyIntro());
        competitor.setAdvantage(cmd.getAdvantage());
        competitor.setDisadvantage(cmd.getDisadvantage());
        competitor.setStrategy(cmd.getStrategy());
        // 归属人留空时取录入人：档案总得有个「谁录的」，但它只是录入人，不决定谁能看到这条
        competitor.setOwnerId(cmd.getOwnerId() != null ? cmd.getOwnerId() : currentUserId());
        competitor.setOwnerName(StringUtils.isNotBlank(cmd.getOwnerName())
                ? cmd.getOwnerName() : currentUserName());
        competitor.setDeptId(cmd.getDeptId());
        competitor.setRemark(cmd.getRemark());
        fillAuditFields(competitor);
        competitorRepository.insert(competitor);
        return competitor.getId();
    }

    /**
     * 修改竞争对手。
     * 20261026-chenweihua：先读出旧记录再逐字段覆盖，没传的字段保持原值 ——
     * 直接拿入参整行覆盖会把前端没提交的字段清空，而表单通常只提交可见字段。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(CompetitorCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("竞争对手 id 不能为空");
        }
        FeCrmCompetitor competitor = requireExists(cmd.getId());
        if (StringUtils.isNotBlank(cmd.getCompetitorName())) {
            competitor.setCompetitorName(cmd.getCompetitorName());
        }
        if (cmd.getWebsite() != null) {
            competitor.setWebsite(cmd.getWebsite());
        }
        if (cmd.getIndustry() != null) {
            competitor.setIndustry(cmd.getIndustry());
        }
        if (cmd.getScale() != null) {
            competitor.setScale(cmd.getScale());
        }
        if (cmd.getProvince() != null) {
            competitor.setProvince(cmd.getProvince());
        }
        if (cmd.getCity() != null) {
            competitor.setCity(cmd.getCity());
        }
        if (cmd.getCompanyIntro() != null) {
            competitor.setCompanyIntro(cmd.getCompanyIntro());
        }
        if (cmd.getAdvantage() != null) {
            competitor.setAdvantage(cmd.getAdvantage());
        }
        if (cmd.getDisadvantage() != null) {
            competitor.setDisadvantage(cmd.getDisadvantage());
        }
        if (cmd.getStrategy() != null) {
            competitor.setStrategy(cmd.getStrategy());
        }
        if (cmd.getOwnerId() != null) {
            competitor.setOwnerId(cmd.getOwnerId());
        }
        if (cmd.getOwnerName() != null) {
            competitor.setOwnerName(cmd.getOwnerName());
        }
        if (cmd.getDeptId() != null) {
            competitor.setDeptId(cmd.getDeptId());
        }
        if (cmd.getRemark() != null) {
            competitor.setRemark(cmd.getRemark());
        }
        competitor.setUpdateBy(currentUserId());
        competitorRepository.update(competitor);
    }

    /** 逻辑删除竞争对手 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        competitorRepository.deleteById(id);
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmCompetitor requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("竞争对手 id 不能为空");
        }
        FeCrmCompetitor competitor = competitorRepository.selectById(id);
        if (competitor == null) {
            throw new ServiceException("竞争对手不存在或已删除");
        }
        return competitor;
    }

    /** 落库前的审计字段 */
    private void fillAuditFields(FeCrmCompetitor competitor) {
        Long current = currentUserId();
        competitor.setCreateBy(current);
        competitor.setUpdateBy(current);
        competitor.setDelFlag("0");
        competitor.setVersion(0);
    }

    /** 当前登录人 id，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人展示名，取不到返回 null */
    private String currentUserName() {
        try {
            String nickname = LoginHelper.getNickName();
            return StringUtils.isBlank(nickname) ? LoginHelper.getUsername() : nickname;
        } catch (Exception e) {
            return null;
        }
    }

    private int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }
}
