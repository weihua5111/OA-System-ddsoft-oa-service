package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerAdmissionCmd;
import org.flowengine.partner.application.cmd.PartnerAdmissionReviewCmd;
import org.flowengine.partner.application.service.FePartnerAdmissionService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerChangeLogs;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.enums.PartnerAdmissionStatusEnum;
import org.flowengine.partner.domain.enums.PartnerGradeEnum;
import org.flowengine.partner.domain.enums.PartnerRoleTypeEnum;
import org.flowengine.partner.domain.enums.PartnerSourceEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.query.FePartnerAdmissionQuery;
import org.flowengine.partner.domain.repository.FePartnerAdmissionRepository;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 伙伴准入申请应用服务（契约 01 卷资源 admission，owner 档子资源）。
 * 20261115-chenweihua：只注入 Repository 端口（准入端口 + 主档端口 + 流水端口）。
 *
 * <p><b>归属借父伙伴推导</b>：准入表无 owner_id/dept_id 列。
 * 列表经 {@link PartnerSubResourceScope} 收敛；partnerId 为空的孤儿申请（邀请转正前）
 * 仅超管可见/可操作 —— 非超管列表按 partner_id IN 收敛自然排除，单条操作显式拒绝。
 *
 * <p><b>status 是状态机</b>：通用 update 不碰 status；审核走 POST /partner/admission/review。
 * 通过 → 申请 approved + 主档 qualified + 对应角色 active（无该角色则按 demo 口径补 C 级）+ 写流水；
 * 驳回 → 申请 rejected（契约未要求改主档状态，不改）。
 *
 * <p><b>admissionNo 服务端生成</b>（「ADM」+雪花），不接受客户端入参。
 */
@Slf4j
@Service("partnerAdmissionService")
@RequiredArgsConstructor
public class FePartnerAdmissionServiceImpl implements FePartnerAdmissionService {

    private final FePartnerAdmissionRepository admissionRepository;
    private final FePartnerRepository partnerRepository;
    private final FePartnerChangeLogRepository changeLogRepository;

    /** roles JSON 文本的序列化器：与主档服务同口径（自有实例，不依赖 Spring 上下文，单测可用） */
    private static final ObjectMapper JSON = new ObjectMapper();

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "准入申请不存在或已删除";
    private static final String ADMISSION_NO_PREFIX = "ADM";
    private static final String ROLE_STATUS_ACTIVE = "active";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public PageResult<FePartnerAdmission> page(int pageNum, int pageSize, FePartnerAdmissionQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerAdmissionQuery effective = query == null ? new FePartnerAdmissionQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return admissionRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public FePartnerAdmission detail(Long id) {
        FePartnerAdmission exist = requireExists(id);
        assertAdmissionScope(exist);
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerAdmissionCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("准入申请信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getPartnerName())) {
            throw new ServiceException("伙伴名称不能为空");
        }
        if (StringUtils.isBlank(cmd.getRoleType())) {
            throw new ServiceException("申请角色不能为空");
        }
        if (!PartnerRoleTypeEnum.isValid(cmd.getRoleType())) {
            throw new ServiceException("申请角色取值非法：" + cmd.getRoleType());
        }
        String source = StringUtils.isBlank(cmd.getSource())
                ? PartnerSourceEnum.MANUAL.getCode() : cmd.getSource();
        if (!PartnerSourceEnum.isValid(source)) {
            throw new ServiceException("来源取值非法：" + source);
        }
        String status = StringUtils.isBlank(cmd.getStatus())
                ? PartnerAdmissionStatusEnum.DRAFT.getCode() : cmd.getStatus();
        if (!PartnerAdmissionStatusEnum.DRAFT.getCode().equals(status)
                && !PartnerAdmissionStatusEnum.SUBMITTED.getCode().equals(status)) {
            throw new ServiceException("准入状态取值非法：" + status);
        }
        FePartner parent = null;
        if (cmd.getPartnerId() != null) {
            parent = loadParentInScope(cmd.getPartnerId());
        } else {
            requireSuperAdmin();
        }

        FePartnerAdmission entity = new FePartnerAdmission();
        entity.setAdmissionNo(ADMISSION_NO_PREFIX + SnowflakeIdUtils.nextIdStr());
        entity.setPartnerId(cmd.getPartnerId());
        entity.setPartnerName(cmd.getPartnerName().trim());
        entity.setRoleType(cmd.getRoleType());
        entity.setSource(source);
        entity.setStatus(status);
        if (PartnerAdmissionStatusEnum.SUBMITTED.getCode().equals(status)) {
            entity.setSubmitDate(StringUtils.isBlank(cmd.getSubmitDate())
                    ? LocalDate.now().format(DATE) : cmd.getSubmitDate());
        } else {
            entity.setSubmitDate(cmd.getSubmitDate());
        }
        entity.setScore(cmd.getScore());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return admissionRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerAdmissionCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("准入申请 id 不能为空");
        }
        FePartnerAdmission exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        assertAdmissionScope(exist);
        if (StringUtils.isNotBlank(cmd.getRoleType()) && !PartnerRoleTypeEnum.isValid(cmd.getRoleType())) {
            throw new ServiceException("申请角色取值非法：" + cmd.getRoleType());
        }
        if (StringUtils.isNotBlank(cmd.getSource()) && !PartnerSourceEnum.isValid(cmd.getSource())) {
            throw new ServiceException("来源取值非法：" + cmd.getSource());
        }

        // 只改资料：不碰 status（状态机）/ admissionNo（系统生成）/ partnerId（不可迁移）/ 审核留痕列
        if (StringUtils.isNotBlank(cmd.getPartnerName())) {
            exist.setPartnerName(cmd.getPartnerName().trim());
        }
        if (StringUtils.isNotBlank(cmd.getRoleType())) {
            exist.setRoleType(cmd.getRoleType());
        }
        if (StringUtils.isNotBlank(cmd.getSource())) {
            exist.setSource(cmd.getSource());
        }
        if (StringUtils.isNotBlank(cmd.getSubmitDate())) {
            exist.setSubmitDate(cmd.getSubmitDate());
        }
        if (cmd.getScore() != null) {
            exist.setScore(cmd.getScore());
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (admissionRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的准入申请");
        }
        for (Long id : ids) {
            FePartnerAdmission exist = requireExists(id);
            assertAdmissionScope(exist);
        }
        admissionRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void review(PartnerAdmissionReviewCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("准入申请 id 不能为空");
        }
        FePartnerAdmission exist = requireExists(cmd.getId());
        assertAdmissionScope(exist);
        if (!PartnerAdmissionStatusEnum.SUBMITTED.getCode().equals(exist.getStatus())) {
            throw new ServiceException("只有已提交的准入申请可以审核");
        }
        boolean approved = Boolean.TRUE.equals(cmd.getApproved());
        if (StringUtils.isBlank(cmd.getOpinion())) {
            throw new ServiceException(approved ? "请填写审核意见" : "驳回准入申请必须填写意见");
        }

        LocalDateTime now = LocalDateTime.now();
        String oldPartnerStatus = null;
        if (approved && exist.getPartnerId() != null) {
            FePartner parent = loadParentInScope(exist.getPartnerId());
            oldPartnerStatus = parent.getStatus();
            parent.setStatus(PartnerStatusEnum.QUALIFIED.getCode());
            parent.setRoles(activateRole(parent.getRoles(), exist.getRoleType()));
            parent.setUpdateBy(PartnerAudit.username());
            parent.setUpdateTime(now);
            if (partnerRepository.update(parent) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
        }

        exist.setStatus(approved ? PartnerAdmissionStatusEnum.APPROVED.getCode()
                : PartnerAdmissionStatusEnum.REJECTED.getCode());
        exist.setReviewBy(PartnerAudit.nickName());
        exist.setReviewTime(now.format(DATETIME));
        exist.setReviewOpinion(cmd.getOpinion().trim());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(now);
        if (admissionRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }

        // 通过且关联了伙伴：主档状态流转必须留痕（契约 §1.7.3）；驳回不改主档，不写流水
        if (approved && exist.getPartnerId() != null) {
            changeLogRepository.insert(PartnerChangeLogs.of(exist.getPartnerId(), "准入", "准入审核",
                    oldPartnerStatus, "通过（" + exist.getRoleType() + "）", null));
        }
    }

    // ==================== 内部工具 ====================

    private FePartnerAdmission requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("准入申请 id 不能为空");
        }
        FePartnerAdmission exist = admissionRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 单条范围：有关联伙伴走父伙伴守卫；孤儿申请仅超管 */
    private void assertAdmissionScope(FePartnerAdmission admission) {
        if (admission.getPartnerId() != null) {
            loadParentInScope(admission.getPartnerId());
        } else {
            requireSuperAdmin();
        }
    }

    private FePartner loadParentInScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
        return parent;
    }

    private void requireSuperAdmin() {
        boolean superAdmin;
        try {
            superAdmin = LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            superAdmin = false;
        }
        if (!superAdmin) {
            throw new ServiceException("没有权限操作该伙伴", 403);
        }
    }

    /**
     * 把指定角色置 active；伙伴尚无该角色时按前端 demo 口径补一条 C 级 active 角色
     * （store.ts reviewAdmission：roles.push({type, grade:'C', status:'active', qualifiedDate:today})）。
     */
    private String activateRole(String rolesJson, String roleType) {
        List<PartnerRoleItem> roles = readRoles(rolesJson);
        boolean found = false;
        for (PartnerRoleItem item : roles) {
            if (item != null && item.getType() != null && item.getType().equals(roleType)) {
                item.setStatus(ROLE_STATUS_ACTIVE);
                found = true;
            }
        }
        if (!found) {
            PartnerRoleItem item = new PartnerRoleItem();
            item.setType(roleType);
            item.setGrade(PartnerGradeEnum.C.getCode());
            item.setStatus(ROLE_STATUS_ACTIVE);
            item.setQualifiedDate(LocalDate.now().format(DATE));
            roles.add(item);
        }
        return JSON.writeValueAsString(roles);
    }

    private List<PartnerRoleItem> readRoles(String rolesJson) {
        if (StringUtils.isBlank(rolesJson)) {
            return new ArrayList<>();
        }
        try {
            PartnerRoleItem[] items = JSON.readValue(rolesJson, PartnerRoleItem[].class);
            return items == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(items));
        } catch (Exception e) {
            log.warn("[伙伴·准入] 主档 roles JSON 解析失败，按空角色处理: {}", e.getMessage());
            return new ArrayList<>();
        }
    }
}