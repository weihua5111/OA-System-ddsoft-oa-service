package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CampaignLogCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCampaignLog;
import org.flowengine.crm.domain.query.CampaignLogQuery;
import org.flowengine.crm.domain.repository.FeCrmCampaignLogRepository;
import org.flowengine.crm.domain.repository.FeCrmCampaignRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 营销活动日志应用服务。
 *
 * <p>20261030-chenweihua：编排日志读写与事务边界，<b>只注入 Repository 端口</b>（规范 R4）。
 *
 * <p>日志发布前先确认活动存在：活动已被删除还允许往里写日志的话，
 * 这些日志永远没有入口被读到，等于把脏数据静默留在库里。
 */
@Slf4j
/**
 * 20261030-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀，
 * 避免与其它模块同名类抢名导致启动失败。
 */
@Service("crmCampaignLogApplicationService")
@RequiredArgsConstructor
public class CampaignLogApplicationService {

    private final FeCrmCampaignLogRepository logRepository;

    private final FeCrmCampaignRepository campaignRepository;

    /** 分页上限：超过这个条数一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 单条日志最大长度，与表定义 varchar(2000) 对齐 */
    private static final int MAX_CONTENT_LENGTH = 2000;

    /** 分页查某活动的日志 */
    public PageResult<FeCrmCampaignLog> page(int pageNum, int pageSize, CampaignLogQuery query) {
        if (query == null || query.getCampaignId() == null) {
            throw new ServiceException("活动 id 不能为空");
        }
        return logRepository.selectPage(pageNum <= 0 ? 1 : pageNum,
                pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE), query);
    }

    /** 发布一条日志 */
    @Transactional(rollbackFor = Exception.class)
    public Long create(CampaignLogCmd cmd) {
        if (cmd == null || cmd.getCampaignId() == null) {
            throw new ServiceException("活动 id 不能为空");
        }
        if (StringUtils.isBlank(cmd.getContent())) {
            throw new ServiceException("日志内容不能为空");
        }
        if (cmd.getContent().length() > MAX_CONTENT_LENGTH) {
            throw new ServiceException("日志内容不能超过 " + MAX_CONTENT_LENGTH + " 个字符");
        }
        if (campaignRepository.selectById(cmd.getCampaignId()) == null) {
            throw new ServiceException("营销活动不存在或已删除");
        }
        FeCrmCampaignLog entity = new FeCrmCampaignLog();
        entity.setId(IdWorker.getId());
        entity.setCampaignId(cmd.getCampaignId());
        entity.setContent(cmd.getContent().trim());
        entity.setCreatorId(currentUserId());
        entity.setCreatorName(currentUserName());
        entity.setDelFlag("0");
        entity.setVersion(0);
        entity.setCreateBy(currentUserId());
        logRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 删除一条日志。
     * 20261030-chenweihua：只有发布人自己能删 ——
     * 活动日志是复盘的原始记录，允许别人删会让「复盘结论为什么变了」无从追溯。
     */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        if (id == null) {
            throw new ServiceException("日志 id 不能为空");
        }
        FeCrmCampaignLog existing = logRepository.selectById(id);
        if (existing == null) {
            throw new ServiceException("活动日志不存在或已删除");
        }
        Long current = currentUserId();
        if (!LoginHelper.isSuperAdmin() && current != null && !current.equals(existing.getCreatorId())) {
            throw new ServiceException("只能删除自己发布的日志");
        }
        int affected = logRepository.deleteById(id);
        if (affected == 0) {
            throw new ServiceException("活动日志不存在或已删除");
        }
    }

    /** 当前登录人 id，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人姓名：优先昵称（详情页展示的是人名），没有昵称时退回账号 */
    private String currentUserName() {
        String nickname = LoginHelper.getNickName();
        return StringUtils.isBlank(nickname) ? LoginHelper.getUsername() : nickname;
    }
}
