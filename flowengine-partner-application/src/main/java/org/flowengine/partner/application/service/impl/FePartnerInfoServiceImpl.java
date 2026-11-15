package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerCmd;
import org.flowengine.partner.application.service.FePartnerInfoService;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.enums.PartnerGradeEnum;
import org.flowengine.partner.domain.enums.PartnerRoleTypeEnum;
import org.flowengine.partner.domain.enums.PartnerSourceEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 伙伴主档应用服务（契约 01 卷资源 info）。
 * 20261115-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （契约 00 卷：应用服务出现任何 *Mapper 字段即违规）。
 *
 * <p><b>status 是状态机，不是可随意改的字段</b>：通用 update 不碰 status ——
 * 流转只能经 POST /partner/info/status（必带原因、写 change_log，后续增量实现）。
 * 否则「编辑伙伴资料」这条最普通的路径就能绕过状态机把潜在伙伴直接改成合格。
 *
 * <p><b>归属同理</b>：通用 update 不碰 owner_* / dept_*，归属变更走专用动作（后续增量）。
 *
 * <p><b>系统维护字段不接受客户端入参</b>：partnerNo 服务端生成、lastFollowTime 由跟进记录维护。
 *
 * <p><b>乐观锁</b>：update 必带 version（PO 挂 @Version，全局拦截器自动 WHERE version=原值），
 * 缺失或冲突一律报固定文案「数据已被其他会话修改，请刷新后重试」（契约 A.0）。
 */
@Slf4j
@Service("partnerInfoService")
@RequiredArgsConstructor
public class FePartnerInfoServiceImpl implements FePartnerInfoService {

    private final FePartnerRepository partnerRepository;

    /** JSON 文本列的序列化器：roles/tagIds/categoryIds 统一经它落库，键序固定（仓储 LIKE 筛选依赖这一点） */
    private static final ObjectMapper JSON = new ObjectMapper();

    /** 分页上限：契约 00 卷 §5 要求 pageSize 上限 ≥ 500（前端一次拉全量做本地筛选） */
    private static final int MAX_PAGE_SIZE = 500;

    /** 未指定 pageSize 时的默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 伙伴编号前缀 */
    private static final String PARTNER_NO_PREFIX = "HB";

    /** JSON 数组初始值：空数组而不是 null，前端无需判空 */
    private static final String EMPTY_ARRAY = "[]";

    private static final String FLAG_OFF = "0";

    private static final String ROLE_STATUS_ACTIVE = "active";
    private static final String ROLE_STATUS_SUSPENDED = "suspended";

    /** 乐观锁冲突固定文案（契约 A.0，前端原样弹用户） */
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private static final DateTimeFormatter ROLE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartner> page(int pageNum, int pageSize, FePartnerQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerQuery effective = query == null ? new FePartnerQuery() : query;
        validateQueryFilters(effective);
        PartnerDataScopeResolver.resolve(effective.getScope(),
                effective::getOwnerId, effective::setOwnerId,
                effective::getDeptId, effective::setDeptId);
        return partnerRepository.selectPage(num, size, effective);
    }

    @Override
    public FePartner detail(Long id) {
        FePartner exist = requireExists(id);
        PartnerScopeGuard.assertScope(exist);
        return exist;
    }

    /**
     * 新增伙伴。
     * 伙伴编号在服务端生成（「HB」+雪花）—— 让前端各自拼编号会撞号；
     * 信用代码写库前查重（部分唯一索引兜底，但冲突要翻译成中文业务文案而不是数据库异常）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("伙伴信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("伙伴名称不能为空");
        }
        if (StringUtils.isBlank(cmd.getCreditCode())) {
            throw new ServiceException("信用代码不能为空");
        }
        assertCreditCodeUnique(cmd.getCreditCode(), null);

        FePartner entity = new FePartner();
        entity.setPartnerNo(PARTNER_NO_PREFIX + SnowflakeIdUtils.nextIdStr());
        entity.setName(cmd.getName().trim());
        entity.setShortName(cmd.getShortName());
        entity.setCreditCode(cmd.getCreditCode().trim());
        entity.setLegalPerson(cmd.getLegalPerson());
        entity.setRegisterCapital(cmd.getRegisterCapital() == null ? BigDecimal.ZERO : cmd.getRegisterCapital());
        entity.setEstablishDate(cmd.getEstablishDate());
        entity.setIndustry(cmd.getIndustry());
        entity.setScale(cmd.getScale());
        entity.setProvince(cmd.getProvince());
        entity.setCity(cmd.getCity());
        entity.setAddress(cmd.getAddress());
        entity.setWebsite(cmd.getWebsite());
        entity.setStatus(StringUtils.isBlank(cmd.getStatus())
                ? PartnerStatusEnum.POTENTIAL.getCode() : cmd.getStatus());
        entity.setSource(StringUtils.isBlank(cmd.getSource())
                ? PartnerSourceEnum.MANUAL.getCode() : cmd.getSource());
        validateStatusAndSource(entity.getStatus(), entity.getSource());

        // 归属默认落到当前登录人；服务层强制非空（DDL 列可空，为后续归属转移等场景留余地）
        entity.setOwnerId(cmd.getOwnerId() == null ? currentUserId() : cmd.getOwnerId());
        entity.setOwnerName(StringUtils.isBlank(cmd.getOwnerName()) ? currentNickName() : cmd.getOwnerName());
        entity.setDeptId(cmd.getDeptId() == null ? currentDeptId() : cmd.getDeptId());
        entity.setDeptName(StringUtils.isBlank(cmd.getDeptName()) ? currentDeptName() : cmd.getDeptName());
        if (entity.getOwnerId() == null) {
            throw new ServiceException("伙伴归属人不能为空");
        }

        entity.setRoles(writeRoles(cmd.getRoles()));
        entity.setTagIds(writeIdArray(cmd.getTagIds()));
        entity.setCategoryIds(writeIdArray(cmd.getCategoryIds()));
        // 系统维护：新建伙伴还没有跟进记录
        entity.setLastFollowTime(null);
        entity.setAnnualAmount(cmd.getAnnualAmount() == null ? BigDecimal.ZERO : cmd.getAnnualAmount());
        entity.setRiskScore(normalizeRiskScore(cmd.getRiskScore(), 0));
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        // 契约 A.0：新建版本号置 1（不是 0 —— 前端拿到的第一版就是 1）
        entity.setVersion(1);
        String operator = currentUsername();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return partnerRepository.insert(entity);
    }

    /**
     * 修改伙伴资料。
     * 只改「资料」：不碰 status（状态机）、不碰 owner_*（归属动作）、不碰 partnerNo / lastFollowTime（系统维护）。
     * version 必带：缺失或冲突都报固定文案，前端据此刷新重试。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("伙伴 id 不能为空");
        }
        FePartner exist = requireExists(cmd.getId());
        PartnerScopeGuard.assertScope(exist);
        if (cmd.getVersion() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("伙伴名称不能为空");
        }
        if (StringUtils.isBlank(cmd.getCreditCode())) {
            throw new ServiceException("信用代码不能为空");
        }
        assertCreditCodeUnique(cmd.getCreditCode(), cmd.getId());

        exist.setName(cmd.getName().trim());
        exist.setShortName(cmd.getShortName());
        exist.setCreditCode(cmd.getCreditCode().trim());
        exist.setLegalPerson(cmd.getLegalPerson());
        if (cmd.getRegisterCapital() != null) {
            exist.setRegisterCapital(cmd.getRegisterCapital());
        }
        exist.setEstablishDate(cmd.getEstablishDate());
        exist.setIndustry(cmd.getIndustry());
        exist.setScale(cmd.getScale());
        exist.setProvince(cmd.getProvince());
        exist.setCity(cmd.getCity());
        exist.setAddress(cmd.getAddress());
        exist.setWebsite(cmd.getWebsite());
        if (StringUtils.isNotBlank(cmd.getSource())) {
            if (!PartnerSourceEnum.isValid(cmd.getSource())) {
                throw new ServiceException("来源取值非法：" + cmd.getSource());
            }
            exist.setSource(cmd.getSource());
        }
        // roles/tagIds/categoryIds：不传（null）保持原值，传了整体替换
        if (cmd.getRoles() != null) {
            exist.setRoles(writeRoles(cmd.getRoles()));
        }
        if (cmd.getTagIds() != null) {
            exist.setTagIds(writeIdArray(cmd.getTagIds()));
        }
        if (cmd.getCategoryIds() != null) {
            exist.setCategoryIds(writeIdArray(cmd.getCategoryIds()));
        }
        if (cmd.getAnnualAmount() != null) {
            exist.setAnnualAmount(cmd.getAnnualAmount());
        }
        if (cmd.getRiskScore() != null) {
            exist.setRiskScore(normalizeRiskScore(cmd.getRiskScore(), exist.getRiskScore()));
        }
        exist.setRemark(cmd.getRemark());
        exist.setVersion(cmd.getVersion());
        exist.setUpdateBy(currentUsername());
        exist.setUpdateTime(LocalDateTime.now());

        int rows = partnerRepository.update(exist);
        if (rows == 0) {
            // @Version 拦截器 WHERE version=原值 未命中：并发修改或记录已被删
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    /**
     * 批量逻辑删除。
     * 逐条校验存在性与数据范围后再批量删 —— 不能因为一条越权就把整批静默跳过，
     * 也不能让越权 id 混在合法 id 里被一并删掉。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的伙伴");
        }
        for (Long id : ids) {
            PartnerScopeGuard.assertScope(requireExists(id));
        }
        partnerRepository.deleteByIds(ids);
    }

    // ==================== 内部工具 ====================

    private FePartner requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("伙伴 id 不能为空");
        }
        FePartner exist = partnerRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("伙伴不存在或已删除");
        }
        return exist;
    }

    /** 信用代码查重（契约 01 卷验收 #2：重复报「信用代码已存在，请检查」） */
    private void assertCreditCodeUnique(String creditCode, Long excludeId) {
        if (partnerRepository.countByCreditCode(creditCode.trim(), excludeId) > 0) {
            throw new ServiceException("信用代码已存在，请检查");
        }
    }

    /** 列表筛选枚举校验：非法值直接报中文业务异常，而不是静默返回空集让用户以为没数据 */
    private void validateQueryFilters(FePartnerQuery query) {
        if (StringUtils.isNotBlank(query.getStatus()) && !PartnerStatusEnum.isValid(query.getStatus())) {
            throw new ServiceException("状态取值非法：" + query.getStatus());
        }
        if (StringUtils.isNotBlank(query.getRole()) && !PartnerRoleTypeEnum.isValid(query.getRole())) {
            throw new ServiceException("角色取值非法：" + query.getRole());
        }
        if (StringUtils.isNotBlank(query.getGrade()) && !PartnerGradeEnum.isValid(query.getGrade())) {
            throw new ServiceException("等级取值非法：" + query.getGrade());
        }
    }

    private void validateStatusAndSource(String status, String source) {
        if (!PartnerStatusEnum.isValid(status)) {
            throw new ServiceException("状态取值非法：" + status);
        }
        if (!PartnerSourceEnum.isValid(source)) {
            throw new ServiceException("来源取值非法：" + source);
        }
    }

    /** 角色数组 → JSON 文本；逐项校验枚举与日期格式，缺省 status 补 active */
    private String writeRoles(List<PartnerRoleItem> roles) {
        if (roles == null || roles.isEmpty()) {
            return EMPTY_ARRAY;
        }
        for (PartnerRoleItem item : roles) {
            if (item == null) {
                throw new ServiceException("角色项不能为空");
            }
            if (!PartnerRoleTypeEnum.isValid(item.getType())) {
                throw new ServiceException("伙伴角色取值非法：" + item.getType());
            }
            if (!PartnerGradeEnum.isValid(item.getGrade())) {
                throw new ServiceException("等级取值非法：" + item.getGrade());
            }
            if (StringUtils.isBlank(item.getStatus())) {
                item.setStatus(ROLE_STATUS_ACTIVE);
            }
            if (!ROLE_STATUS_ACTIVE.equals(item.getStatus()) && !ROLE_STATUS_SUSPENDED.equals(item.getStatus())) {
                throw new ServiceException("角色状态取值非法：" + item.getStatus());
            }
            validateRoleDate(item.getQualifiedDate(), "角色资格日期");
            validateRoleDate(item.getExpireDate(), "角色到期日");
        }
        return JSON.writeValueAsString(roles);
    }

    private void validateRoleDate(String value, String label) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        try {
            LocalDate.parse(value.trim(), ROLE_DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }

    /** id 数组 → JSON 文本 */
    private String writeIdArray(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return EMPTY_ARRAY;
        }
        return JSON.writeValueAsString(ids);
    }

    /** 风险评分归一：null 取默认值，越界报中文业务异常 */
    private Integer normalizeRiskScore(Integer score, Integer fallback) {
        if (score == null) {
            return fallback == null ? 0 : fallback;
        }
        if (score < 0 || score > 100) {
            throw new ServiceException("风险评分必须在 0 ~ 100 之间");
        }
        return score;
    }

    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    private String currentDeptName() {
        try {
            return LoginHelper.getDeptName();
        } catch (Exception e) {
            return null;
        }
    }

    /** 展示名优先昵称，回退登录账号 */
    private String currentNickName() {
        try {
            String nick = LoginHelper.getNickName();
            return StringUtils.isNotBlank(nick) ? nick : LoginHelper.getUsername();
        } catch (Exception e) {
            return null;
        }
    }

    /** 审计列 create_by/update_by 存登录账号；无登录态（理论上不会出现在写路径）兜底 system */
    private String currentUsername() {
        try {
            String username = LoginHelper.getUsername();
            return StringUtils.isNotBlank(username) ? username : "system";
        } catch (Exception e) {
            return "system";
        }
    }
}