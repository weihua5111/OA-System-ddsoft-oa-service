package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerInvitationCmd;
import org.flowengine.partner.application.service.FePartnerInvitationService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerInvitation;
import org.flowengine.partner.domain.enums.PartnerInvitationStatusEnum;
import org.flowengine.partner.domain.enums.PartnerRoleTypeEnum;
import org.flowengine.partner.domain.query.FePartnerInvitationQuery;
import org.flowengine.partner.domain.repository.FePartnerInvitationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 伙伴邀请应用服务（契约 01 卷资源 invitation，owner 档）。
 * 20261115-chenweihua：只注入 Repository 端口（邀请表无 partner_id，不借父伙伴推导）。
 *
 * <p><b>归属收敛依据 inviter_id</b>（内部列）：超管 scope=all 不收敛；
 * 其余情形（含非超管的 dept/all）一律收敛到当前 userId。单条守卫同口径。
 *
 * <p><b>发送副作用</b>（契约 §1.3）：后端生成 token 与 inviteNo，设置有效期（默认 7 天，
 * 入参显式给了 expireTime 则尊重入参 —— 前端表单支持 1~90 天）。
 *
 * <p><b>DELETE 语义是取消</b>：仅 pending 可取消，置 cancelled，记录保留（不做逻辑删）。
 * status 是状态机：通用 PUT 不碰 status/token/inviteNo/expireTime/inviterId/inviterName。
 */
@Slf4j
@Service("partnerInvitationService")
@RequiredArgsConstructor
public class FePartnerInvitationServiceImpl implements FePartnerInvitationService {

    private final FePartnerInvitationRepository invitationRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "邀请不存在或已删除";
    private static final String CONTACT_INVALID = "联系方式格式不正确";
    private static final String INVITE_NO_PREFIX = "INV";
    private static final int DEFAULT_EXPIRE_DAYS = 7;

    /** 邮箱格式（inviteeContact 含 @ 时按邮箱校验；纯联系人姓名不校验格式） */
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    /** 手机号格式（11 位大陆手机号） */
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartnerInvitation> page(int pageNum, int pageSize, FePartnerInvitationQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerInvitationQuery effective = query == null ? new FePartnerInvitationQuery() : query;
        return invitationRepository.selectPage(num, size, effective, resolveScopeInviterId(effective.getScope()));
    }

    @Override
    public FePartnerInvitation detail(Long id) {
        FePartnerInvitation exist = requireExists(id);
        assertInvitationScope(exist);
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerInvitationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("邀请信息不能为空");
        }
        validateFields(cmd);
        String contact = trimToNull(cmd.getInviteeContact());
        String phone = trimToNull(cmd.getInviteePhone());

        Long inviterId = PartnerAudit.userId();
        if (inviterId == null) {
            throw new ServiceException("没有权限操作该邀请", 403);
        }
        LocalDateTime now = LocalDateTime.now();
        FePartnerInvitation pending = invitationRepository.selectPendingByContact(contact, phone, now);
        if (pending != null) {
            throw new ServiceException("该联系人已有待接受的邀请，请勿重复发送");
        }

        FePartnerInvitation entity = new FePartnerInvitation();
        entity.setInviteNo(INVITE_NO_PREFIX + SnowflakeIdUtils.nextIdStr());
        entity.setPartnerName(cmd.getPartnerName().trim());
        entity.setRoleType(cmd.getRoleType());
        entity.setInviteeContact(contact);
        entity.setInviteePhone(phone);
        entity.setToken(UUID.randomUUID().toString().replace("-", ""));
        entity.setExpireTime(resolveExpireTime(cmd.getExpireTime(), now).format(DATETIME));
        entity.setStatus(PartnerInvitationStatusEnum.PENDING.getCode());
        entity.setInviterId(inviterId);
        String inviterName = PartnerAudit.nickName();
        entity.setInviterName(inviterName != null ? inviterName : PartnerAudit.username());
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        String operator = PartnerAudit.username();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return invitationRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerInvitationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("邀请 id 不能为空");
        }
        FePartnerInvitation exist = requireExists(cmd.getId());
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        assertInvitationScope(exist);
        validateFields(cmd);

        // 只改资料：不碰 status（状态机）/ token / inviteNo / expireTime / inviterId / inviterName
        exist.setPartnerName(cmd.getPartnerName().trim());
        exist.setRoleType(cmd.getRoleType());
        String contact = trimToNull(cmd.getInviteeContact());
        if (contact != null) {
            exist.setInviteeContact(contact);
        }
        String phone = trimToNull(cmd.getInviteePhone());
        if (phone != null) {
            exist.setInviteePhone(phone);
        }
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(PartnerAudit.username());
        exist.setUpdateTime(LocalDateTime.now());
        if (invitationRepository.update(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要取消的邀请");
        }
        for (Long id : ids) {
            FePartnerInvitation exist = requireExists(id);
            assertInvitationScope(exist);
            if (!PartnerInvitationStatusEnum.PENDING.getCode().equals(exist.getStatus())) {
                throw new ServiceException("只有待接受的邀请可以取消");
            }
            exist.setStatus(PartnerInvitationStatusEnum.CANCELLED.getCode());
            exist.setUpdateBy(PartnerAudit.username());
            exist.setUpdateTime(LocalDateTime.now());
            if (invitationRepository.update(exist) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
        }
    }

    // ==================== 内部工具 ====================

    /** 列表收敛：超管 all 不收敛（null）；其余一律当前 userId；无登录态收敛到不可能值防泄漏 */
    private Long resolveScopeInviterId(String scope) {
        if ("all".equals(scope) && isSuperAdmin()) {
            return null;
        }
        Long userId = PartnerAudit.userId();
        return userId == null ? Long.valueOf(-1L) : userId;
    }

    /** 单条范围：超管放行，否则仅本人邀请可操作 */
    private void assertInvitationScope(FePartnerInvitation invitation) {
        if (isSuperAdmin()) {
            return;
        }
        Long userId = PartnerAudit.userId();
        if (userId == null || !userId.equals(invitation.getInviterId())) {
            log.warn("邀请越权访问被拒绝：invitationId={}, inviterId={}, currentUserId={}",
                    invitation.getId(), invitation.getInviterId(), userId);
            throw new ServiceException("没有权限操作该邀请", 403);
        }
    }

    private boolean isSuperAdmin() {
        try {
            return LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            return false;
        }
    }

    private FePartnerInvitation requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("邀请 id 不能为空");
        }
        FePartnerInvitation exist = invitationRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 名称/角色/联系方式校验（创建与修改同口径） */
    private void validateFields(PartnerInvitationCmd cmd) {
        if (StringUtils.isBlank(cmd.getPartnerName())) {
            throw new ServiceException("伙伴名称不能为空");
        }
        if (StringUtils.isBlank(cmd.getRoleType())) {
            throw new ServiceException("邀请角色不能为空");
        }
        if (!PartnerRoleTypeEnum.isValid(cmd.getRoleType())) {
            throw new ServiceException("邀请角色取值非法：" + cmd.getRoleType());
        }
        String contact = trimToNull(cmd.getInviteeContact());
        String phone = trimToNull(cmd.getInviteePhone());
        if (contact == null && phone == null) {
            throw new ServiceException(CONTACT_INVALID);
        }
        if (contact != null && contact.contains("@") && !EMAIL.matcher(contact).matches()) {
            throw new ServiceException(CONTACT_INVALID);
        }
        if (phone != null && !PHONE.matcher(phone).matches()) {
            throw new ServiceException(CONTACT_INVALID);
        }
    }

    /** 有效期：入参给了就尊重（前端表单 1~90 天），缺省创建后 7 天；兼容 yyyy-MM-dd 与完整时间戳 */
    private LocalDateTime resolveExpireTime(String value, LocalDateTime now) {
        if (StringUtils.isBlank(value)) {
            return now.plusDays(DEFAULT_EXPIRE_DAYS);
        }
        String trimmed = value.trim();
        try {
            return LocalDateTime.parse(trimmed, DATETIME);
        } catch (DateTimeParseException ignored) {
            // 继续尝试日期口径
        }
        try {
            return LocalDate.parse(trimmed, DATE).atStartOfDay();
        } catch (DateTimeParseException e) {
            throw new ServiceException("过期时间格式不正确，应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}