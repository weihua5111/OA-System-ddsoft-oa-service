package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerQbrItemCmd;
import org.flowengine.partner.application.cmd.PartnerQbrPublishCmd;
import org.flowengine.partner.application.cmd.PartnerQbrReviewCmd;
import org.flowengine.partner.application.service.FePartnerQbrReviewService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerQbrReview;
import org.flowengine.partner.domain.entity.PartnerQbrItem;
import org.flowengine.partner.domain.enums.PartnerQbrItemStatusEnum;
import org.flowengine.partner.domain.enums.PartnerQbrStatusEnum;
import org.flowengine.partner.domain.query.FePartnerQbrReviewQuery;
import org.flowengine.partner.domain.repository.FePartnerQbrReviewRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 伙伴 QBR 季度业务评审应用服务（契约 01 卷资源 qbrReview，owner 档子资源）。
 * 20261116-chenweihua：只注入 Repository 端口（QBR 端口 + 主档端口）。
 *
 * <p>create 强制 status='draft' / items=[]（demo addQbr 逐字）；item 动作按 item.id upsert
 * （存在整项替换、不存在追加，demo saveQbrItem 逐字）；publish 置 published 无守卫（demo publishQbr 逐字）。
 * 未闭环口径 = open|doing（清单/页面/侧边栏徽标共用）。
 *
 * <p>通用 PUT 接受 items（demo 现行经通用 PUT 桥接保存改进项，接线阶段改调 item 动作端点，
 * 契约 §1.8 注 6），仅枚举校验、无状态机守卫。items 落 text JSON，出参经 JsonTextSerializer 输出数组。
 */
@Slf4j
@Service("partnerQbrReviewService")
@RequiredArgsConstructor
public class FePartnerQbrReviewServiceImpl implements FePartnerQbrReviewService {

    private final FePartnerQbrReviewRepository qbrReviewRepository;
    private final FePartnerRepository partnerRepository;

    /** items JSON 文本的序列化器（自有实例，不依赖 Spring 上下文，单测可用） */
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String EMPTY_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "QBR 评审不存在或已删除";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartnerQbrReview> page(int pageNum, int pageSize, FePartnerQbrReviewQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerQbrReviewQuery effective = query == null ? new FePartnerQbrReviewQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return qbrReviewRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerQbrReview detail(Long id) {
        FePartnerQbrReview exist = requireExists(id);
        assertParentScope(exist.getPartnerId());
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerQbrReviewCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("QBR 评审信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("所属伙伴不能为空");
        }
        if (StringUtils.isBlank(cmd.getPeriod())) {
            throw new ServiceException("评审期间不能为空");
        }
        validateDate(cmd.getReviewDate(), "评审日期");
        validateScore(cmd.getScore());
        assertParentScope(cmd.getPartnerId());

        FePartnerQbrReview entity = new FePartnerQbrReview();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setReviewDate(cmd.getReviewDate());
        entity.setAttendees(cmd.getAttendees());
        entity.setScore(cmd.getScore());
        entity.setSummary(cmd.getSummary());
        // 后端强制初始化（demo addQbr 逐字，入参携带也覆盖）
        entity.setStatus(PartnerQbrStatusEnum.DRAFT.getCode());
        entity.setItems(EMPTY_ARRAY);
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return qbrReviewRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerQbrReviewCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("QBR 评审 id 不能为空");
        }
        FePartnerQbrReview exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        assertParentScope(exist.getPartnerId());
        // 仅枚举校验、无状态机守卫；partnerId 不可迁移
        if (StringUtils.isNotBlank(cmd.getStatus()) && !PartnerQbrStatusEnum.isValid(cmd.getStatus())) {
            throw new ServiceException("评审状态取值非法：" + cmd.getStatus());
        }
        validateDate(cmd.getReviewDate(), "评审日期");
        validateScore(cmd.getScore());
        if (cmd.getItems() != null) {
            for (PartnerQbrItem item : cmd.getItems()) {
                validateItem(item);
            }
        }

        if (StringUtils.isNotBlank(cmd.getPeriod())) {
            exist.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getReviewDate() != null) {
            exist.setReviewDate(cmd.getReviewDate());
        }
        if (cmd.getAttendees() != null) {
            exist.setAttendees(cmd.getAttendees());
        }
        if (cmd.getScore() != null) {
            exist.setScore(cmd.getScore());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            exist.setStatus(cmd.getStatus());
        }
        if (cmd.getSummary() != null) {
            exist.setSummary(cmd.getSummary());
        }
        if (cmd.getItems() != null) {
            exist.setItems(JSON.writeValueAsString(cmd.getItems()));
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (qbrReviewRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的 QBR 评审");
        }
        for (Long id : ids) {
            FePartnerQbrReview exist = requireExists(id);
            assertParentScope(exist.getPartnerId());
        }
        qbrReviewRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveItem(PartnerQbrItemCmd cmd) {
        if (cmd == null || cmd.getQbrId() == null) {
            throw new ServiceException("QBR 评审 id 不能为空");
        }
        FePartnerQbrReview exist = requireExists(cmd.getQbrId());
        assertParentScope(exist.getPartnerId());
        PartnerQbrItem item = cmd.getItem();
        validateItem(item);
        if (StringUtils.isBlank(item.getTitle())) {
            throw new ServiceException("请填写改进项标题");
        }
        validateDate(item.getDue(), "到期日");
        if (StringUtils.isBlank(item.getStatus())) {
            item.setStatus(PartnerQbrItemStatusEnum.OPEN.getCode());
        }

        // 按 item.id upsert（demo saveQbrItem 逐字：存在整项替换、不存在追加）
        List<PartnerQbrItem> items = readItems(exist.getItems());
        int index = -1;
        for (int i = 0; i < items.size(); i++) {
            PartnerQbrItem current = items.get(i);
            if (current != null && item.getId().equals(current.getId())) {
                index = i;
                break;
            }
        }
        if (index >= 0) {
            items.set(index, item);
        } else {
            items.add(item);
        }
        exist.setItems(JSON.writeValueAsString(items));
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (qbrReviewRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(PartnerQbrPublishCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("QBR 评审 id 不能为空");
        }
        FePartnerQbrReview exist = requireExists(cmd.getId());
        assertParentScope(exist.getPartnerId());
        // 无状态守卫（忠实 demo publishQbr）；P0 仅置状态，门户同步后续接入
        exist.setStatus(PartnerQbrStatusEnum.PUBLISHED.getCode());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (qbrReviewRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 内部工具 ====================

    private FePartnerQbrReview requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("QBR 评审 id 不能为空");
        }
        FePartnerQbrReview exist = qbrReviewRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    /** 改进项校验：id 必填（upsert 键）、status 枚举（缺省补 open 在 saveItem 里做） */
    private void validateItem(PartnerQbrItem item) {
        if (item == null) {
            throw new ServiceException("改进项不能为空");
        }
        if (StringUtils.isBlank(item.getId())) {
            throw new ServiceException("改进项 id 不能为空");
        }
        if (StringUtils.isNotBlank(item.getStatus()) && !PartnerQbrItemStatusEnum.isValid(item.getStatus())) {
            throw new ServiceException("改进项状态取值非法：" + item.getStatus());
        }
    }

    private List<PartnerQbrItem> readItems(String itemsJson) {
        if (StringUtils.isBlank(itemsJson)) {
            return new ArrayList<>();
        }
        try {
            PartnerQbrItem[] items = JSON.readValue(itemsJson, PartnerQbrItem[].class);
            return items == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(items));
        } catch (Exception e) {
            log.warn("[伙伴·QBR] items JSON 解析失败，按空改进项处理: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    private void validateDate(String value, String label) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        try {
            LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }

    private void validateScore(BigDecimal score) {
        if (score != null && (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new ServiceException("得分必须在 0 ~ 100 之间");
        }
    }
}