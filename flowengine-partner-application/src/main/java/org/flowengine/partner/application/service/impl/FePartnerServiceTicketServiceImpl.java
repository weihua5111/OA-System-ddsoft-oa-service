package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerServiceTicketCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketLinkKnowledgeCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketRateCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketReopenCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketResolveCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketRespondCmd;
import org.flowengine.partner.application.service.FePartnerServiceTicketService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerJsonText;
import org.flowengine.partner.application.support.ServiceCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.flowengine.partner.domain.entity.PartnerTicketSatisfaction;
import org.flowengine.partner.domain.enums.PartnerServiceTicketCategoryEnum;
import org.flowengine.partner.domain.enums.PartnerServiceTicketPriorityEnum;
import org.flowengine.partner.domain.enums.PartnerServiceTicketStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerKnowledgeRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerServiceTicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 服务工单应用服务（契约 05 卷 §5.4 专项族 service）。
 * 20261116-chenweihua：只注入 Repository 端口（工单端口 + 知识库端口 + 主档端口）。
 *
 * <p>create issues 收集序＝伙伴存在 → 分类枚举 → 优先级枚举 → 标题 → 描述，
 * 外壳「工单创建被拦截：{逐条原因}」（demo checkTicket 三条逐字；分类/优先级防御性
 * 枚举校验为后端补充——priority 驱动 SLA 必需合法，§5.13）。
 * 缺省 status=open、createdAt=当前分钟、kbIds=[]、ticketNo=TK-{年}-{雪花 id}。
 *
 * <p>八个动作守卫序与成功文案逐字搬 demo/service.ts；时间戳精确到分钟；
 * reopen 清空 resolvedAt/closedAt、保留 resolution；rate 低分（≤3）原因必填、
 * score 用 BigDecimal 严格校验整数性；动作冲突 update==0 → 乐观锁文案。
 *
 * <p>无归属列、不做 owner 收敛：服务工单流转天然跨部门，契约 §5.4 未要求归属裁剪（§5.13）。
 * SLA 派生字段（responseDue/resolveDue/超时旗标/剩余小时/sla）由 {@link ServiceCalc}
 * 按 demo 同套时限计算，page 出参填充，不落库。
 */
@Slf4j
@Service("partnerServiceTicketService")
@RequiredArgsConstructor
public class FePartnerServiceTicketServiceImpl implements FePartnerServiceTicketService {

    private final FePartnerServiceTicketRepository ticketRepository;
    private final FePartnerKnowledgeRepository knowledgeRepository;
    private final FePartnerRepository partnerRepository;

    /** JSON 文本的序列化器（自有实例，不依赖 Spring 上下文，单测可用） */
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String EMPTY_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "工单不存在或已删除";
    private static final String ID_REQUIRED = "工单 id 不能为空";
    private static final BigDecimal SCORE_MIN = BigDecimal.ONE;
    private static final BigDecimal SCORE_MAX = new BigDecimal("5");

    @Override
    public PageResult<FePartnerServiceTicket> page(int pageNum, int pageSize) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        PageResult<FePartnerServiceTicket> result = ticketRepository.selectPage(num, size);
        LocalDateTime now = LocalDateTime.now();
        result.getRows().forEach(t -> fillDerived(t, now));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerServiceTicketCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("工单信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        FePartner partner = cmd.getPartnerId() == null ? null : partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            issues.add("请选择伙伴");
        }
        if (!PartnerServiceTicketCategoryEnum.isValid(cmd.getCategory())) {
            issues.add("请选择工单分类");
        }
        if (!PartnerServiceTicketPriorityEnum.isValid(cmd.getPriority())) {
            issues.add("请选择工单优先级");
        }
        if (StringUtils.isBlank(cmd.getTitle())) {
            issues.add("请填写工单标题");
        }
        if (StringUtils.isBlank(cmd.getDesc())) {
            issues.add("请填写问题描述");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("工单创建被拦截：" + String.join("；", issues));
        }
        FePartnerServiceTicket entity = new FePartnerServiceTicket()
                .setTicketNo("TK-" + LocalDate.now().getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(cmd.getPartnerId())
                .setCategory(cmd.getCategory())
                .setPriority(cmd.getPriority())
                .setTitle(cmd.getTitle().trim())
                .setDesc(cmd.getDesc().trim())
                .setStatus(PartnerServiceTicketStatusEnum.OPEN.getCode())
                .setCreatedAt(nowMinute())
                .setKbIds(EMPTY_ARRAY)
                .setVersion(1);
        stampCreate(entity);
        return ticketRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String respond(PartnerServiceTicketRespondCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerServiceTicket t = requireTicket(cmd.getId());
        if (!PartnerServiceTicketStatusEnum.OPEN.getCode().equals(t.getStatus())) {
            throw new ServiceException("只有待受理的工单可以受理");
        }
        if (StringUtils.isBlank(cmd.getAssignee())) {
            throw new ServiceException("请填写处理人，责任到人才能追溯");
        }
        t.setStatus(PartnerServiceTicketStatusEnum.PROCESSING.getCode());
        t.setAssignee(cmd.getAssignee().trim());
        t.setRespondedAt(nowMinute());
        stampUpdate(t);
        if (ticketRepository.update(t) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "工单 " + t.getTicketNo() + " 已受理，处理人 " + t.getAssignee();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String feedback(Long id) {
        FePartnerServiceTicket t = requireTicket(id);
        if (!PartnerServiceTicketStatusEnum.PROCESSING.getCode().equals(t.getStatus())) {
            throw new ServiceException("只有处理中的工单可以转待伙伴反馈");
        }
        t.setStatus(PartnerServiceTicketStatusEnum.PENDING.getCode());
        stampUpdate(t);
        if (ticketRepository.update(t) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "工单 " + t.getTicketNo() + " 已转待伙伴反馈（解决计时不暂停）";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resume(Long id) {
        FePartnerServiceTicket t = requireTicket(id);
        if (!PartnerServiceTicketStatusEnum.PENDING.getCode().equals(t.getStatus())) {
            throw new ServiceException("只有待伙伴反馈的工单可以恢复处理");
        }
        t.setStatus(PartnerServiceTicketStatusEnum.PROCESSING.getCode());
        stampUpdate(t);
        if (ticketRepository.update(t) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "工单 " + t.getTicketNo() + " 已恢复处理";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resolve(PartnerServiceTicketResolveCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerServiceTicket t = requireTicket(cmd.getId());
        if (!PartnerServiceTicketStatusEnum.PROCESSING.getCode().equals(t.getStatus())
                && !PartnerServiceTicketStatusEnum.PENDING.getCode().equals(t.getStatus())) {
            throw new ServiceException("只有处理中或待反馈的工单可以标记解决");
        }
        if (StringUtils.isBlank(cmd.getResolution())) {
            throw new ServiceException("请填写解决方案，没有方案的解决无法回访");
        }
        t.setStatus(PartnerServiceTicketStatusEnum.RESOLVED.getCode());
        t.setResolution(cmd.getResolution().trim());
        t.setResolvedAt(nowMinute());
        stampUpdate(t);
        if (ticketRepository.update(t) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "工单 " + t.getTicketNo() + " 已解决，等待伙伴回访评价";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String close(Long id) {
        FePartnerServiceTicket t = requireTicket(id);
        if (!PartnerServiceTicketStatusEnum.RESOLVED.getCode().equals(t.getStatus())) {
            throw new ServiceException("只有已解决的工单可以关闭");
        }
        t.setStatus(PartnerServiceTicketStatusEnum.CLOSED.getCode());
        t.setClosedAt(nowMinute());
        stampUpdate(t);
        if (ticketRepository.update(t) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "工单 " + t.getTicketNo() + " 已关闭";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reopen(PartnerServiceTicketReopenCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerServiceTicket t = requireTicket(cmd.getId());
        if (!PartnerServiceTicketStatusEnum.CLOSED.getCode().equals(t.getStatus())) {
            throw new ServiceException("只有已关闭的工单可以重开");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写重开原因");
        }
        t.setStatus(PartnerServiceTicketStatusEnum.PROCESSING.getCode());
        t.setReopenNote(cmd.getReason().trim());
        t.setResolvedAt(null);
        t.setClosedAt(null);
        stampUpdate(t);
        if (ticketRepository.update(t) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "工单 " + t.getTicketNo() + " 已重开，继续处理";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String rate(PartnerServiceTicketRateCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerServiceTicket t = requireTicket(cmd.getId());
        if (!PartnerServiceTicketStatusEnum.RESOLVED.getCode().equals(t.getStatus())
                && !PartnerServiceTicketStatusEnum.CLOSED.getCode().equals(t.getStatus())) {
            throw new ServiceException("只有已解决或已关闭的工单可以回访评价");
        }
        if (StringUtils.isNotBlank(t.getSatisfaction())) {
            throw new ServiceException("该工单已完成回访，不能重复评价");
        }
        BigDecimal score = cmd.getScore();
        if (score == null || score.compareTo(SCORE_MIN) < 0 || score.compareTo(SCORE_MAX) > 0
                || score.stripTrailingZeros().scale() > 0) {
            throw new ServiceException("满意度评分必须是 1–5 的整数");
        }
        if (score.intValue() <= ServiceCalc.LOW_SCORE_MAX && StringUtils.isBlank(cmd.getComment())) {
            throw new ServiceException("低分回访（≤" + ServiceCalc.LOW_SCORE_MAX + " 分）必须填写原因，便于改进");
        }
        PartnerTicketSatisfaction satisfaction = new PartnerTicketSatisfaction()
                .setScore(score.intValue())
                .setComment(cmd.getComment() == null ? "" : cmd.getComment().trim())
                .setAt(nowMinute());
        t.setSatisfaction(JSON.writeValueAsString(satisfaction));
        stampUpdate(t);
        if (ticketRepository.update(t) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "工单 " + t.getTicketNo() + " 回访完成：" + score.intValue() + " 分";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String linkKnowledge(PartnerServiceTicketLinkKnowledgeCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerServiceTicket t = ticketRepository.selectById(cmd.getId());
        FePartnerKnowledge kb = cmd.getKbId() == null ? null : knowledgeRepository.selectById(cmd.getKbId());
        if (t == null || kb == null) {
            throw new ServiceException("工单或知识条目不存在");
        }
        List<String> kbIds = PartnerJsonText.readStringList(t.getKbIds());
        String kbIdStr = String.valueOf(kb.getId());
        if (kbIds.contains(kbIdStr)) {
            throw new ServiceException("已引用 " + kb.getCode() + "，请勿重复引用");
        }
        kbIds.add(kbIdStr);
        t.setKbIds(PartnerJsonText.writeStringList(kbIds));
        stampUpdate(t);
        if (ticketRepository.update(t) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "已引用知识库 " + kb.getCode();
    }

    // ==================== 派生口径 ====================

    /** 填充 SLA 派生字段（时限/超时/剩余小时/sla 三态，阈值见 ServiceCalc） */
    private void fillDerived(FePartnerServiceTicket t, LocalDateTime now) {
        t.setResponseDue(ServiceCalc.formatMinute(ServiceCalc.responseDue(t)));
        t.setResolveDue(ServiceCalc.formatMinute(ServiceCalc.resolveDue(t)));
        t.setIsResponseOverdue(ServiceCalc.isResponseOverdue(t, now));
        t.setIsResolveOverdue(ServiceCalc.isResolveOverdue(t, now));
        t.setWasResolveOverdue(ServiceCalc.wasResolveOverdue(t));
        t.setResponseRemainHours(ServiceCalc.responseRemainHours(t, now));
        t.setResolveRemainHours(ServiceCalc.resolveRemainHours(t, now));
        t.setSla(ServiceCalc.sla(t, now));
    }

    // ==================== 内部工具 ====================

    private FePartnerServiceTicket requireTicket(Long id) {
        if (id == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerServiceTicket t = ticketRepository.selectById(id);
        if (t == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return t;
    }

    /** 当前时刻（精确到分钟，demo now() 同口径） */
    private static String nowMinute() {
        return ServiceCalc.formatMinute(LocalDateTime.now());
    }

    private void stampCreate(FePartnerServiceTicket e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerServiceTicket e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}