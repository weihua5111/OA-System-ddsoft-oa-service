package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.application.cmd.PartnerMessageReadAllCmd;
import org.flowengine.partner.application.cmd.PartnerMessageReadCmd;
import org.flowengine.partner.application.service.FePartnerNotifyService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMessage;
import org.flowengine.partner.domain.query.FePartnerMessageQuery;
import org.flowengine.partner.domain.repository.FePartnerMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 站内信应用服务实现（契约 05 卷 §5.9 专项族 notify / 附录 A.100.18，真源 demo/notify.ts）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律）。站内信只追加不修改、已读态只翻转不删除。
 * markRead null/空 ids 静默 no-op；markAllRead 返回含影响行数的成功文案（partnerId 非空仅该伙伴未读，null 全局）。
 * 已读翻转经仓储 LambdaUpdateWrapper 直接 set read/update_time，服务层不再 stamp（无 version，不做乐观锁）。</p>
 */
@Slf4j
@Service("partnerNotifyService")
@RequiredArgsConstructor
public class FePartnerNotifyServiceImpl implements FePartnerNotifyService {

    private final FePartnerMessageRepository messageRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FePartnerMessage> pageMessage(int pageNum, int pageSize, FePartnerMessageQuery query) {
        return messageRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FePartnerMessageQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(PartnerMessageReadCmd cmd) {
        if (cmd == null || cmd.getIds() == null || cmd.getIds().isEmpty()) {
            return;
        }
        messageRepository.markRead(cmd.getIds());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String markAllRead(PartnerMessageReadAllCmd cmd) {
        Long partnerId = cmd == null ? null : cmd.getPartnerId();
        int count = messageRepository.markAllRead(partnerId);
        return "已标记 " + count + " 条消息为已读";
    }

    // ==================== 内部工具 ====================

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}
