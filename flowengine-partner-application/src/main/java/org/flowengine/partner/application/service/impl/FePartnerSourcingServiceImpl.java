package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerQuoteShortlistCmd;
import org.flowengine.partner.application.cmd.PartnerRfqAwardCmd;
import org.flowengine.partner.application.cmd.PartnerRfqCancelCmd;
import org.flowengine.partner.application.cmd.PartnerRfqCmd;
import org.flowengine.partner.application.cmd.PartnerRfqInviteCmd;
import org.flowengine.partner.application.cmd.PartnerRfqQuoteCmd;
import org.flowengine.partner.application.dto.PartnerRfqBriefDTO;
import org.flowengine.partner.application.service.FePartnerSourcingService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.application.support.SourcingCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAward;
import org.flowengine.partner.domain.entity.FePartnerRfq;
import org.flowengine.partner.domain.entity.FePartnerRfqQuote;
import org.flowengine.partner.domain.enums.PartnerQuoteStatusEnum;
import org.flowengine.partner.domain.enums.PartnerRfqStatusEnum;
import org.flowengine.partner.domain.enums.PartnerRfqStrategyEnum;
import org.flowengine.partner.domain.query.FePartnerAwardQuery;
import org.flowengine.partner.domain.query.FePartnerRfqQuery;
import org.flowengine.partner.domain.query.FePartnerRfqQuoteQuery;
import org.flowengine.partner.domain.repository.FePartnerAwardRepository;
import org.flowengine.partner.domain.repository.FePartnerRfqQuoteRepository;
import org.flowengine.partner.domain.repository.FePartnerRfqRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 寻源域应用服务实现（契约 02 卷 §2.2/§2.3/§2.4）。
 *
 * <p>20261115-chenweihua：业务规则精确复刻前端 demo/sourcing.ts 真源 ——
 * 询价草稿→邀请报价→提交报价（同伙伴去重覆盖）→评分→定标（份额合计=1、理由必填、
 * 旧授标整体替换、中标 quote→awarded 其余→rejected）→取消（已定标禁止）。
 * 派生口径（总价/节约/评分）统一走 {@link SourcingCalc}，页面不得自算。
 *
 * <p>只注入 Repository 端口；单据为独立 owner 档，列表经 PartnerDataScopeResolver 收敛、
 * 单条经 PartnerDocScopeGuard 守卫。乐观锁 update 必带 version，冲突报固定文案。
 */
@Slf4j
@Service("partnerSourcingService")
@RequiredArgsConstructor
public class FePartnerSourcingServiceImpl implements FePartnerSourcingService {

    private final FePartnerRfqRepository rfqRepository;
    private final FePartnerRfqQuoteRepository quoteRepository;
    private final FePartnerAwardRepository awardRepository;
    /** 仅用于通用桥接投影解析中标供应商名（awardedTo） */
    private final FePartnerRepository partnerRepository;

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String EMPTY_ARRAY = "[]";
    private static final String RFQ_NO_PREFIX = "RFQ";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_RFQ = "询价单不存在或已删除";
    private static final String NOT_FOUND_QUOTE = "报价不存在或已删除";
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final BigDecimal WAN = BigDecimal.valueOf(10000);
    private static final BigDecimal SHARE_TOLERANCE = new BigDecimal("0.0001");

    // ==================== 询价单 ====================

    @Override
    public PageResult<FePartnerRfq> pageRfq(int pageNum, int pageSize, FePartnerRfqQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerRfqQuery q = query == null ? new FePartnerRfqQuery() : query;
        if (StringUtils.isNotBlank(q.getStatus()) && !PartnerRfqStatusEnum.isValid(q.getStatus())) {
            throw new ServiceException("询价单状态取值非法：" + q.getStatus());
        }
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId, q::getDeptId, q::setDeptId);
        return rfqRepository.page(num, size, q.getOwnerId(), q.getDeptId(),
                q.getTitle(), q.getRfqNo(), q.getStatus(), q.getCategory(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public PageResult<PartnerRfqBriefDTO> pageRfqBrief(int pageNum, int pageSize, FePartnerRfqQuery query) {
        PageResult<FePartnerRfq> page = pageRfq(pageNum, pageSize, query);
        Map<Long, String> nameCache = new HashMap<>();
        List<PartnerRfqBriefDTO> rows = new ArrayList<>();
        for (FePartnerRfq rfq : page.getRows()) {
            PartnerRfqBriefDTO dto = new PartnerRfqBriefDTO();
            dto.setId(String.valueOf(rfq.getId()));
            dto.setRfqNo(rfq.getRfqNo());
            dto.setTitle(rfq.getTitle());
            dto.setCategory(rfq.getCategory());
            dto.setDeadline(rfq.getDeadline());
            dto.setStatus(rfq.getStatus());
            dto.setQuotes(quoteRepository.selectByRfqId(rfq.getId()).size());
            List<String> names = new ArrayList<>();
            for (FePartnerAward a : awardRepository.selectByRfqId(rfq.getId())) {
                names.add(resolvePartnerName(a.getPartnerId(), nameCache));
            }
            dto.setAwardedTo(String.join("、", names));
            rows.add(dto);
        }
        return PageResult.of(rows, page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    @Override
    public FePartnerRfq detailRfq(Long id) {
        FePartnerRfq exist = requireRfq(id);
        PartnerDocScopeGuard.assertScope(exist.getId(), exist.getOwnerId(), exist.getDeptId(), "询价单");
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRfq(PartnerRfqCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("询价单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getTitle())) {
            throw new ServiceException("请填写询价单标题");
        }
        if (StringUtils.isBlank(cmd.getDeadline())) {
            throw new ServiceException("请填写报价截止日期");
        }
        String strategy = StringUtils.isBlank(cmd.getStrategy())
                ? PartnerRfqStrategyEnum.SINGLE.getCode() : cmd.getStrategy().trim();
        if (!PartnerRfqStrategyEnum.isValid(strategy)) {
            throw new ServiceException("寻源策略取值非法：" + strategy);
        }
        List<Map<String, Object>> items = buildItems(cmd);
        String itemsJson = writeJson(items);
        BigDecimal estAmount = calcEstAmount(items);

        boolean inviteNow = cmd.getSuppliers() != null && !cmd.getSuppliers().isEmpty();
        FePartnerRfq entity = new FePartnerRfq();
        entity.setRfqNo(RFQ_NO_PREFIX + SnowflakeIdUtils.nextIdStr());
        entity.setTitle(cmd.getTitle().trim());
        entity.setCategory(cmd.getCategory());
        entity.setItems(itemsJson);
        entity.setStatus(inviteNow ? PartnerRfqStatusEnum.QUOTING.getCode() : PartnerRfqStatusEnum.DRAFT.getCode());
        entity.setStrategy(strategy);
        entity.setInvitedCount(inviteNow ? cmd.getSuppliers().size() : 0);
        entity.setDeadline(cmd.getDeadline().trim());
        entity.setCreatedAt(LocalDateTime.now().format(TS));
        entity.setBuyer(StringUtils.isBlank(cmd.getBuyer()) ? PartnerAudit.nickName() : cmd.getBuyer().trim());
        entity.setEstAmount(estAmount);
        fillOwner(entity, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        if (entity.getOwnerId() == null) {
            throw new ServiceException("询价单归属人不能为空");
        }
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        stampCreate(entity);
        return rfqRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRfq(PartnerRfqCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("询价单 id 不能为空");
        }
        FePartnerRfq exist = requireRfq(cmd.getId());
        PartnerDocScopeGuard.assertScope(exist.getId(), exist.getOwnerId(), exist.getDeptId(), "询价单");
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (StringUtils.isBlank(cmd.getTitle())) {
            throw new ServiceException("请填写询价单标题");
        }
        exist.setTitle(cmd.getTitle().trim());
        if (cmd.getCategory() != null) {
            exist.setCategory(cmd.getCategory());
        }
        if (StringUtils.isNotBlank(cmd.getDeadline())) {
            exist.setDeadline(cmd.getDeadline().trim());
        }
        if (StringUtils.isNotBlank(cmd.getStrategy())) {
            if (!PartnerRfqStrategyEnum.isValid(cmd.getStrategy().trim())) {
                throw new ServiceException("寻源策略取值非法：" + cmd.getStrategy());
            }
            exist.setStrategy(cmd.getStrategy().trim());
        }
        if (cmd.getBuyer() != null) {
            exist.setBuyer(cmd.getBuyer().trim());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 明细只在草稿态可改：报价开始后改明细会让既有报价行失配（quoteTotalAmount 归零）
        boolean hasItems = (cmd.getItems() != null && !cmd.getItems().isEmpty())
                || cmd.getQty() != null || cmd.getTargetPrice() != null;
        if (hasItems) {
            if (!PartnerRfqStatusEnum.DRAFT.getCode().equals(exist.getStatus())) {
                throw new ServiceException("报价开始后不能修改询价明细");
            }
            List<Map<String, Object>> items = buildItems(cmd);
            exist.setItems(writeJson(items));
            exist.setEstAmount(calcEstAmount(items));
        }
        exist.setVersion(cmd.getVersion());
        stampUpdate(exist);
        if (rfqRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeRfq(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的询价单");
        }
        for (Long id : ids) {
            FePartnerRfq exist = requireRfq(id);
            PartnerDocScopeGuard.assertScope(exist.getId(), exist.getOwnerId(), exist.getDeptId(), "询价单");
            // 级联逻辑删报价与授标，避免孤儿数据
            quoteRepository.deleteByRfqId(id);
            awardRepository.deleteByRfqId(id);
        }
        rfqRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void invite(PartnerRfqInviteCmd cmd) {
        if (cmd == null || cmd.getRfqId() == null) {
            throw new ServiceException("询价单 id 不能为空");
        }
        FePartnerRfq exist = requireRfq(cmd.getRfqId());
        PartnerDocScopeGuard.assertScope(exist.getId(), exist.getOwnerId(), exist.getDeptId(), "询价单");
        if (cmd.getPartnerIds() == null || cmd.getPartnerIds().isEmpty()) {
            throw new ServiceException("请至少选择一家供应商");
        }
        exist.setInvitedCount(cmd.getPartnerIds().size());
        exist.setStatus(PartnerRfqStatusEnum.QUOTING.getCode());
        stampUpdate(exist);
        if (rfqRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(PartnerRfqCancelCmd cmd) {
        if (cmd == null || cmd.getRfqId() == null) {
            throw new ServiceException("询价单 id 不能为空");
        }
        FePartnerRfq exist = requireRfq(cmd.getRfqId());
        PartnerDocScopeGuard.assertScope(exist.getId(), exist.getOwnerId(), exist.getDeptId(), "询价单");
        if (PartnerRfqStatusEnum.AWARDED.getCode().equals(exist.getStatus())) {
            throw new ServiceException("已定标的询价单不能直接取消，请先撤标");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写取消原因");
        }
        exist.setStatus(PartnerRfqStatusEnum.CANCELLED.getCode());
        String base = exist.getRemark() == null ? "" : exist.getRemark();
        exist.setRemark(base + "｜取消原因：" + cmd.getReason().trim());
        stampUpdate(exist);
        if (rfqRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 报价 ====================

    @Override
    public PageResult<FePartnerRfqQuote> pageQuote(int pageNum, int pageSize, FePartnerRfqQuoteQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerRfqQuoteQuery q = query == null ? new FePartnerRfqQuoteQuery() : query;
        if (StringUtils.isNotBlank(q.getStatus()) && !PartnerQuoteStatusEnum.isValid(q.getStatus())) {
            throw new ServiceException("报价状态取值非法：" + q.getStatus());
        }
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId, q::getDeptId, q::setDeptId);
        return quoteRepository.page(num, size, q.getOwnerId(), q.getDeptId(),
                q.getRfqId(), q.getPartnerId(), q.getStatus(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public List<FePartnerRfqQuote> quotesByRfq(Long rfqId) {
        FePartnerRfq rfq = requireRfq(rfqId);
        PartnerDocScopeGuard.assertScope(rfq.getId(), rfq.getOwnerId(), rfq.getDeptId(), "询价单");
        return quoteRepository.selectByRfqId(rfqId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitQuote(PartnerRfqQuoteCmd cmd) {
        if (cmd == null || cmd.getRfqId() == null) {
            throw new ServiceException("询价单 id 不能为空");
        }
        FePartnerRfq rfq = requireRfq(cmd.getRfqId());
        PartnerDocScopeGuard.assertScope(rfq.getId(), rfq.getOwnerId(), rfq.getDeptId(), "询价单");
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择报价供应商");
        }
        if (cmd.getLeadDays() == null || cmd.getLeadDays() <= 0) {
            throw new ServiceException("交期必须大于 0 天");
        }
        String linesJson = buildLinesJson(cmd, rfq);
        String now = LocalDateTime.now().format(TS);
        String validUntil = LocalDate.now().plusDays(SourcingCalc.QUOTE_VALID_DAYS).format(DATE);

        FePartnerRfqQuote exist = quoteRepository.selectActiveByRfqAndPartner(cmd.getRfqId(), cmd.getPartnerId());
        if (exist != null) {
            exist.setLines(linesJson);
            exist.setTaxRate(cmd.getTaxRate());
            exist.setLeadDays(cmd.getLeadDays());
            exist.setPaymentTerm(cmd.getPaymentTerm());
            exist.setQuotedAt(now);
            exist.setValidUntil(validUntil);
            exist.setStatus(PartnerQuoteStatusEnum.QUOTED.getCode());
            exist.setNote(cmd.getNote());
            stampUpdate(exist);
            if (quoteRepository.update(exist) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
        } else {
            FePartnerRfqQuote quote = new FePartnerRfqQuote();
            quote.setRfqId(cmd.getRfqId());
            quote.setPartnerId(cmd.getPartnerId());
            quote.setQuotedAt(now);
            quote.setLines(linesJson);
            quote.setTaxRate(cmd.getTaxRate());
            quote.setLeadDays(cmd.getLeadDays());
            quote.setPaymentTerm(cmd.getPaymentTerm());
            quote.setValidUntil(validUntil);
            quote.setStatus(PartnerQuoteStatusEnum.QUOTED.getCode());
            quote.setScore(BigDecimal.ZERO);
            quote.setNote(cmd.getNote());
            // 报价归属随询价单，保证比价矩阵与询价单同范围可见
            quote.setOwnerId(rfq.getOwnerId());
            quote.setOwnerName(rfq.getOwnerName());
            quote.setDeptId(rfq.getDeptId());
            quote.setDeptName(rfq.getDeptName());
            quote.setDelFlag(FLAG_OFF);
            quote.setVersion(1);
            stampCreate(quote);
            quoteRepository.insert(quote);
        }
        rescore(rfq);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void shortlist(PartnerQuoteShortlistCmd cmd) {
        if (cmd == null || cmd.getQuoteId() == null) {
            throw new ServiceException("报价 id 不能为空");
        }
        FePartnerRfqQuote quote = quoteRepository.selectById(cmd.getQuoteId());
        if (quote == null) {
            throw new ServiceException(NOT_FOUND_QUOTE);
        }
        PartnerDocScopeGuard.assertScope(quote.getId(), quote.getOwnerId(), quote.getDeptId(), "报价");
        boolean shortlisted = Boolean.TRUE.equals(cmd.getShortlisted());
        quote.setStatus(shortlisted ? PartnerQuoteStatusEnum.SHORTLISTED.getCode() : PartnerQuoteStatusEnum.REJECTED.getCode());
        stampUpdate(quote);
        if (quoteRepository.update(quote) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeQuote(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的报价");
        }
        for (Long id : ids) {
            FePartnerRfqQuote quote = quoteRepository.selectById(id);
            if (quote == null) {
                throw new ServiceException(NOT_FOUND_QUOTE);
            }
            PartnerDocScopeGuard.assertScope(quote.getId(), quote.getOwnerId(), quote.getDeptId(), "报价");
        }
        quoteRepository.deleteByIds(ids);
    }

    // ==================== 授标 ====================

    @Override
    public PageResult<FePartnerAward> pageAward(int pageNum, int pageSize, FePartnerAwardQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerAwardQuery q = query == null ? new FePartnerAwardQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId, q::getDeptId, q::setDeptId);
        return awardRepository.page(num, size, q.getOwnerId(), q.getDeptId(),
                q.getRfqId(), q.getPartnerId(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public List<FePartnerAward> awardsByRfq(Long rfqId) {
        FePartnerRfq rfq = requireRfq(rfqId);
        PartnerDocScopeGuard.assertScope(rfq.getId(), rfq.getOwnerId(), rfq.getDeptId(), "询价单");
        return awardRepository.selectByRfqId(rfqId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void award(PartnerRfqAwardCmd cmd) {
        if (cmd == null || cmd.getRfqId() == null) {
            throw new ServiceException("询价单 id 不能为空");
        }
        FePartnerRfq rfq = requireRfq(cmd.getRfqId());
        PartnerDocScopeGuard.assertScope(rfq.getId(), rfq.getOwnerId(), rfq.getDeptId(), "询价单");
        List<PartnerRfqAwardCmd.Award> inputs = cmd.getAwards();
        if (inputs == null || inputs.isEmpty()) {
            throw new ServiceException("请选择授标对象");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (PartnerRfqAwardCmd.Award a : inputs) {
            if (a.getPartnerId() == null) {
                throw new ServiceException("请选择授标对象");
            }
            if (a.getShare() == null || a.getShare().signum() <= 0) {
                throw new ServiceException("授标份额必须大于 0");
            }
            total = total.add(a.getShare());
        }
        total = total.setScale(4, RoundingMode.HALF_UP);
        if (total.subtract(BigDecimal.ONE).abs().compareTo(SHARE_TOLERANCE) > 0) {
            BigDecimal percent = total.multiply(BigDecimal.valueOf(100)).setScale(1, RoundingMode.HALF_UP);
            throw new ServiceException("授标份额合计为 " + percent + "%，必须等于 100%");
        }
        for (PartnerRfqAwardCmd.Award a : inputs) {
            if (StringUtils.isBlank(a.getReason())) {
                throw new ServiceException("每个授标对象都必须填写定标理由");
            }
        }

        // 旧授标整体替换
        awardRepository.deleteByRfqId(cmd.getRfqId());
        List<FePartnerRfqQuote> quotes = quoteRepository.selectByRfqId(cmd.getRfqId());
        String now = LocalDateTime.now().format(TS);
        String awardedBy = StringUtils.isBlank(PartnerAudit.nickName()) ? "system" : PartnerAudit.nickName();

        Set<Long> awardedPartnerIds = new HashSet<>();
        for (PartnerRfqAwardCmd.Award a : inputs) {
            FePartnerRfqQuote quote = findQuote(quotes, a.getPartnerId());
            BigDecimal amount = quote == null ? BigDecimal.ZERO
                    : SourcingCalc.quoteTotalAmount(rfq.getItems(), quote.getLines())
                        .multiply(a.getShare()).setScale(2, RoundingMode.HALF_UP);
            FePartnerAward award = new FePartnerAward();
            award.setRfqId(cmd.getRfqId());
            award.setPartnerId(a.getPartnerId());
            award.setShare(a.getShare());
            award.setAmount(amount);
            award.setReason(a.getReason().trim());
            award.setAwardedBy(awardedBy);
            award.setAwardedAt(now);
            award.setOwnerId(rfq.getOwnerId());
            award.setOwnerName(rfq.getOwnerName());
            award.setDeptId(rfq.getDeptId());
            award.setDeptName(rfq.getDeptName());
            award.setDelFlag(FLAG_OFF);
            award.setVersion(1);
            stampCreate(award);
            awardRepository.insert(award);
            awardedPartnerIds.add(a.getPartnerId());
        }
        // 按本轮中标集合判定：中标→awarded，其余（含上轮中标本轮落选）一律淘汰。
        // 不能用「当前状态≠awarded」判淘汰——重新定标时旧中标者在库里已是 awarded，会漏淘汰。
        for (FePartnerRfqQuote q : quotes) {
            q.setStatus(awardedPartnerIds.contains(q.getPartnerId())
                    ? PartnerQuoteStatusEnum.AWARDED.getCode()
                    : PartnerQuoteStatusEnum.REJECTED.getCode());
            stampUpdate(q);
            if (quoteRepository.update(q) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
        }
        rfq.setStatus(PartnerRfqStatusEnum.AWARDED.getCode());
        stampUpdate(rfq);
        if (rfqRepository.update(rfq) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 内部工具 ====================

    private FePartnerRfq requireRfq(Long id) {
        if (id == null) {
            throw new ServiceException("询价单 id 不能为空");
        }
        FePartnerRfq exist = rfqRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND_RFQ);
        }
        return exist;
    }

    /** 提交报价后重算同 RFQ 全部有效报价的评分并落库 */
    private void rescore(FePartnerRfq rfq) {
        List<FePartnerRfqQuote> quotes = quoteRepository.selectByRfqId(rfq.getId());
        SourcingCalc.scoreQuotes(rfq.getItems(), quotes);
        for (FePartnerRfqQuote q : quotes) {
            stampUpdate(q);
            if (quoteRepository.update(q) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
        }
    }

    private FePartnerRfqQuote findQuote(List<FePartnerRfqQuote> quotes, Long partnerId) {
        for (FePartnerRfqQuote q : quotes) {
            if (partnerId.equals(q.getPartnerId())) {
                return q;
            }
        }
        return null;
    }

    /** 解析供应商展示名（页内缓存去重，避免同页重复查主档）；查不到回退 id 字符串 */
    private String resolvePartnerName(Long partnerId, Map<Long, String> cache) {
        if (partnerId == null) {
            return "";
        }
        return cache.computeIfAbsent(partnerId, id -> {
            FePartner p = partnerRepository.selectById(id);
            if (p == null) {
                return String.valueOf(id);
            }
            return StringUtils.isNotBlank(p.getShortName()) ? p.getShortName() : p.getName();
        });
    }

    /** 构建询价明细（兼容 items 数组与单条 qty/targetPrice），逐行校验需求量与目标单价 > 0 */
    private List<Map<String, Object>> buildItems(PartnerRfqCmd cmd) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (cmd.getItems() != null && !cmd.getItems().isEmpty()) {
            for (PartnerRfqCmd.Item it : cmd.getItems()) {
                BigDecimal qty = it.getQty();
                BigDecimal tp = it.getTargetPrice();
                assertPositive(qty, tp);
                String product = StringUtils.isNotBlank(it.getProduct()) ? it.getProduct()
                        : (StringUtils.isNotBlank(it.getName()) ? it.getName() : cmd.getTitle().trim());
                result.add(itemMap(it.getId(), product, it.getSku(), qty, it.getUnit(), tp));
            }
        } else {
            assertPositive(cmd.getQty(), cmd.getTargetPrice());
            result.add(itemMap(null, cmd.getTitle().trim(), null, cmd.getQty(), null, cmd.getTargetPrice()));
        }
        return result;
    }

    private void assertPositive(BigDecimal qty, BigDecimal targetPrice) {
        if (qty == null || qty.signum() <= 0 || targetPrice == null || targetPrice.signum() <= 0) {
            throw new ServiceException("需求量与目标单价必须大于 0");
        }
    }

    private Map<String, Object> itemMap(String id, String product, String sku, BigDecimal qty, String unit, BigDecimal targetPrice) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", StringUtils.isBlank(id) ? SnowflakeIdUtils.nextIdStr() : id);
        m.put("product", product);
        m.put("sku", sku);
        m.put("qty", qty);
        m.put("unit", StringUtils.isBlank(unit) ? (qty.compareTo(BigDecimal.valueOf(1000)) > 0 ? "件" : "项") : unit);
        m.put("targetPrice", targetPrice);
        return m;
    }

    private BigDecimal calcEstAmount(List<Map<String, Object>> items) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Map<String, Object> m : items) {
            BigDecimal qty = (BigDecimal) m.get("qty");
            BigDecimal tp = (BigDecimal) m.get("targetPrice");
            sum = sum.add(qty.multiply(tp));
        }
        return sum.divide(WAN, 2, RoundingMode.HALF_UP);
    }

    /** 构建报价行（兼容 lines 数组与单条 price 铺全部明细），逐行校验报价单价 > 0 */
    private String buildLinesJson(PartnerRfqQuoteCmd cmd, FePartnerRfq rfq) {
        List<Map<String, Object>> lines = new ArrayList<>();
        if (cmd.getLines() != null && !cmd.getLines().isEmpty()) {
            List<JsonNode> items = parseArray(rfq.getItems());
            for (PartnerRfqQuoteCmd.Line l : cmd.getLines()) {
                if (l.getPrice() == null || l.getPrice().signum() <= 0) {
                    throw new ServiceException("报价单价必须大于 0");
                }
                String itemId = l.getItemId();
                if (StringUtils.isBlank(itemId) && StringUtils.isNotBlank(l.getSku())) {
                    itemId = findItemIdBySku(items, l.getSku());
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("itemId", itemId);
                m.put("price", l.getPrice());
                lines.add(m);
            }
        } else {
            if (cmd.getPrice() == null || cmd.getPrice().signum() <= 0) {
                throw new ServiceException("报价单价必须大于 0");
            }
            for (JsonNode item : parseArray(rfq.getItems())) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("itemId", item.path("id").asText(""));
                m.put("price", cmd.getPrice());
                lines.add(m);
            }
        }
        return writeJson(lines);
    }

    private String findItemIdBySku(List<JsonNode> items, String sku) {
        for (JsonNode item : items) {
            if (sku.equals(item.path("sku").asText(""))) {
                return item.path("id").asText("");
            }
        }
        return null;
    }

    private void fillOwner(FePartnerRfq entity, Long ownerId, String ownerName, Long deptId, String deptName) {
        entity.setOwnerId(ownerId == null ? PartnerAudit.userId() : ownerId);
        entity.setOwnerName(StringUtils.isBlank(ownerName) ? PartnerAudit.nickName() : ownerName);
        entity.setDeptId(deptId == null ? PartnerAudit.deptId() : deptId);
        entity.setDeptName(StringUtils.isBlank(deptName) ? PartnerAudit.deptName() : deptName);
    }

    private void stampCreate(FePartnerRfq entity) {
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
    }

    private void stampUpdate(FePartnerRfq entity) {
        entity.setUpdateBy(PartnerAudit.username());
        entity.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerRfqQuote entity) {
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
    }

    private void stampUpdate(FePartnerRfqQuote entity) {
        entity.setUpdateBy(PartnerAudit.username());
        entity.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerAward entity) {
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
    }

    private String writeJson(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception e) {
            throw new ServiceException("明细数据序列化失败");
        }
    }

    private List<JsonNode> parseArray(String json) {
        List<JsonNode> list = new ArrayList<>();
        if (StringUtils.isBlank(json)) {
            return list;
        }
        try {
            JsonNode node = JSON.readTree(json);
            if (node != null && node.isArray()) {
                node.forEach(list::add);
            }
        } catch (Exception e) {
            // 非法 JSON 按空数组兜底
        }
        return list;
    }
}