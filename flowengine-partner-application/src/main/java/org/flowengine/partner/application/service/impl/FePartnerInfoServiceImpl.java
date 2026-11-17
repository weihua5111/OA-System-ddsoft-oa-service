package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerCmd;
import org.flowengine.partner.application.cmd.PartnerDuplicateCheckCmd;
import org.flowengine.partner.application.cmd.PartnerMergeCmd;
import org.flowengine.partner.application.cmd.PartnerRoleGradeCmd;
import org.flowengine.partner.application.cmd.PartnerStatusCmd;
import org.flowengine.partner.application.dto.Partner360VO;
import org.flowengine.partner.application.dto.PartnerDuplicateCheckVO;
import org.flowengine.partner.application.dto.PartnerHealthRowDTO;
import org.flowengine.partner.application.dto.PartnerStatsVO;
import org.flowengine.partner.application.service.FePartnerInfoService;
import org.flowengine.partner.application.support.PartnerChangeLogs;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerHealthCalc;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.entity.FePartnerGradeLog;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.entity.FePartnerRelation;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.enums.PartnerAdmissionStatusEnum;
import org.flowengine.partner.domain.enums.PartnerGradeEnum;
import org.flowengine.partner.domain.enums.PartnerQualificationStatusEnum;
import org.flowengine.partner.domain.enums.PartnerRelationTypeEnum;
import org.flowengine.partner.domain.enums.PartnerRoleTypeEnum;
import org.flowengine.partner.domain.enums.PartnerSourceEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.enums.PartnerTransitionReasonEnum;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerAdmissionRepository;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerContractRelRepository;
import org.flowengine.partner.domain.repository.FePartnerEngagementMetricRepository;
import org.flowengine.partner.domain.repository.FePartnerFollowRepository;
import org.flowengine.partner.domain.repository.FePartnerGradeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerQualificationRepository;
import org.flowengine.partner.domain.repository.FePartnerRelationRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerSensitiveChangeRepository;
import org.flowengine.partner.domain.repository.FePartnerTierRepository;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 伙伴主档应用服务（契约 01 卷资源 info）。
 * 20261115-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （契约 00 卷：应用服务出现任何 *Mapper 字段即违规）。
 *
 * <p><b>status 是状态机，不是可随意改的字段</b>：通用 update 不碰 status ——
 * 流转只能经 POST /partner/info/status（必带原因、写 change_log、角色启停联动）。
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
    private final FePartnerQualificationRepository qualificationRepository;
    private final FePartnerContractRelRepository contractRelRepository;
    private final FePartnerFollowRepository followRepository;
    private final FePartnerChangeLogRepository changeLogRepository;
    private final FePartnerRelationRepository relationRepository;
    private final FePartnerAdmissionRepository admissionRepository;
    private final FePartnerGradeLogRepository gradeLogRepository;
    private final FePartnerTierRepository tierRepository;
    private final FePartnerReviewPlanRepository reviewPlanRepository;
    private final FePartnerSensitiveChangeRepository sensitiveChangeRepository;
    private final FePartnerEngagementMetricRepository engagementMetricRepository;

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

    /** 调级时间格式（grade_log.createTime 是业务 String 字段，yyyy-MM-dd HH:mm:ss） */
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 生命周期状态机（契约 01 卷 §1.5）：key=当前状态，value=允许的目标状态；exited 是终态 */
    private static final Map<String, List<String>> STATUS_FLOW = Map.of(
            PartnerStatusEnum.POTENTIAL.getCode(), List.of(PartnerStatusEnum.REGISTERED.getCode()),
            PartnerStatusEnum.REGISTERED.getCode(), List.of(PartnerStatusEnum.AUDITING.getCode()),
            PartnerStatusEnum.AUDITING.getCode(), List.of(PartnerStatusEnum.QUALIFIED.getCode(), PartnerStatusEnum.POTENTIAL.getCode()),
            PartnerStatusEnum.QUALIFIED.getCode(), List.of(PartnerStatusEnum.FROZEN.getCode(), PartnerStatusEnum.EXITED.getCode()),
            PartnerStatusEnum.FROZEN.getCode(), List.of(PartnerStatusEnum.QUALIFIED.getCode(), PartnerStatusEnum.EXITED.getCode()),
            PartnerStatusEnum.BLACKLISTED.getCode(), List.of(PartnerStatusEnum.QUALIFIED.getCode()),
            PartnerStatusEnum.EXITED.getCode(), List.of());

    /** contractRel 关联类型：contract 合同 / customer 客户关联（360 视图靠它拆分） */
    private static final String CONTRACT_TYPE_CONTRACT = "contract";
    private static final String CONTRACT_TYPE_CUSTOMER = "customer";

    /** 档案合并策略：merge 转移+逻辑删 / keep_separate 仅建 relation */
    private static final String MERGE_STRATEGY_MERGE = "merge";
    private static final String MERGE_STRATEGY_KEEP_SEPARATE = "keep_separate";

    /** 查重名称相似度阈值（契约收敛：归一化编辑距离 ≥ 0.8 命中） */
    private static final double DUPLICATE_NAME_THRESHOLD = 0.8;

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

    // ==================== 专用端点（契约 01 卷 §1.2–§1.4） ====================

    /**
     * 360 视图：每表一次 selectByPartnerId 聚合（常数次查询，禁止 N+1）。
     * contracts / customers 共用 contractRel 资源，靠 contractType 区分；
     * srm / drm / prm 为 P1/P2 域空数组占位（前端装配层显示「暂无」）。
     */
    @Override
    public Partner360VO view360(Long id) {
        FePartner partner = requireExists(id);
        PartnerScopeGuard.assertScope(partner);
        List<FePartnerContractRel> contracts = new ArrayList<>();
        List<FePartnerContractRel> customers = new ArrayList<>();
        for (FePartnerContractRel rel : contractRelRepository.selectByPartnerId(id)) {
            if (rel == null) {
                continue;
            }
            if (CONTRACT_TYPE_CONTRACT.equals(rel.getContractType())) {
                contracts.add(rel);
            } else if (CONTRACT_TYPE_CUSTOMER.equals(rel.getContractType())) {
                customers.add(rel);
            }
        }
        Partner360VO vo = new Partner360VO();
        vo.setPartner(partner);
        vo.setQualifications(qualificationRepository.selectByPartnerId(id));
        vo.setContracts(contracts);
        vo.setCustomers(customers);
        vo.setFollows(followRepository.selectByPartnerId(id));
        vo.setChangelogs(changeLogRepository.selectByPartnerId(id));
        vo.setRelations(relationRepository.selectByPartnerId(id));
        vo.setSrm(List.of());
        vo.setDrm(List.of());
        vo.setPrm(List.of());
        return vo;
    }

    /**
     * 统计卡片（demo store.ts 口径逐字）：total=伙伴数；qualified=主档合格数；
     * pending=准入申请 submitted 数（不是伙伴状态）；expiring=资质 expiring|expired 记录数；
     * amount=Σ annualAmount（万元）。默认 scope=mine 收敛，子资源按 scope 内伙伴 id 集合收敛。
     */
    @Override
    public PartnerStatsVO stats(String scope) {
        List<Long> scopeIds = PartnerSubResourceScope.accessiblePartnerIds(scope, partnerRepository);
        List<FePartner> partners = scopeIds == null
                ? partnerRepository.selectByScope(null, null)
                : partnerRepository.selectByIds(scopeIds);
        // scopeIds 非 null 且空 = 无可访问伙伴：子资源直接空结果，不打库（避免非法 IN ()）
        boolean emptyScope = scopeIds != null && scopeIds.isEmpty();
        List<FePartnerAdmission> admissions = emptyScope
                ? List.of() : admissionRepository.selectByPartnerIds(scopeIds);
        List<FePartnerQualification> quals = emptyScope
                ? List.of() : qualificationRepository.selectByPartnerIds(scopeIds);

        long qualified = partners.stream()
                .filter(p -> p != null && PartnerStatusEnum.QUALIFIED.getCode().equals(p.getStatus()))
                .count();
        long pending = admissions.stream()
                .filter(a -> a != null && PartnerAdmissionStatusEnum.SUBMITTED.getCode().equals(a.getStatus()))
                .count();
        long expiring = quals.stream()
                .filter(q -> q != null && (PartnerQualificationStatusEnum.EXPIRING.getCode().equals(q.getStatus())
                        || PartnerQualificationStatusEnum.EXPIRED.getCode().equals(q.getStatus())))
                .count();
        BigDecimal amount = partners.stream()
                .map(p -> p == null || p.getAnnualAmount() == null ? BigDecimal.ZERO : p.getAnnualAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        PartnerStatsVO vo = new PartnerStatsVO();
        vo.setTotal(partners.size());
        vo.setQualified(qualified);
        vo.setPending(pending);
        vo.setExpiring(expiring);
        vo.setAmount(amount);
        return vo;
    }

    /**
     * 状态流转（状态机，不是可随意改的字段）。
     * 校验序：存在+scope → reason 必填 → 状态枚举 → 状态机 → 原因码（frozen/exited/blacklisted 必填）。
     * 副作用：写 change_log（reason 拼进 newValue）+ 角色启停联动
     * （frozen/blacklisted → 全部 suspended；qualified → 全部 active；其余目标状态不动角色）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transitionStatus(PartnerStatusCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("伙伴 id 不能为空");
        }
        FePartner exist = requireExists(cmd.getId());
        PartnerScopeGuard.assertScope(exist);
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写状态流转原因");
        }
        String target = cmd.getStatus();
        if (!PartnerStatusEnum.isValid(target)) {
            throw new ServiceException("状态取值非法：" + target);
        }
        String from = exist.getStatus();
        if (!STATUS_FLOW.getOrDefault(from, List.of()).contains(target)) {
            throw new ServiceException("不允许从「" + PartnerStatusEnum.labelOf(from)
                    + "」流转到「" + PartnerStatusEnum.labelOf(target) + "」");
        }
        boolean needReasonCode = PartnerStatusEnum.FROZEN.getCode().equals(target)
                || PartnerStatusEnum.EXITED.getCode().equals(target)
                || PartnerStatusEnum.BLACKLISTED.getCode().equals(target);
        if (needReasonCode && !PartnerTransitionReasonEnum.isValid(cmd.getReasonCode())) {
            throw new ServiceException("请选择状态流转原因码");
        }

        exist.setStatus(target);
        String roleStatus = null;
        if (PartnerStatusEnum.FROZEN.getCode().equals(target) || PartnerStatusEnum.BLACKLISTED.getCode().equals(target)) {
            roleStatus = ROLE_STATUS_SUSPENDED;
        } else if (PartnerStatusEnum.QUALIFIED.getCode().equals(target)) {
            roleStatus = ROLE_STATUS_ACTIVE;
        }
        if (roleStatus != null) {
            List<PartnerRoleItem> roles = readRoles(exist.getRoles());
            for (PartnerRoleItem item : roles) {
                if (item != null) {
                    item.setStatus(roleStatus);
                }
            }
            exist.setRoles(JSON.writeValueAsString(roles));
        }
        exist.setUpdateBy(currentUsername());
        exist.setUpdateTime(LocalDateTime.now());
        int rows = partnerRepository.update(exist);
        if (rows == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        changeLogRepository.insert(PartnerChangeLogs.of(exist.getId(), "状态", "生命周期",
                from, target + "（" + cmd.getReason().trim() + "）", cmd.getReasonCode()));
    }

    /**
     * 查重：全局不做 owner scope 收敛（唯一性是全局约束，跨部门也要查得到）。
     * creditCode 精确命中 similarity=1.0 且 exact=true；name 归一化编辑距离相似度 ≥0.8 命中；
     * 两者都传取并集按 id 去重（精确命中先入映射，相似度命中不覆盖）。
     */
    @Override
    public PartnerDuplicateCheckVO duplicateCheck(PartnerDuplicateCheckCmd cmd) {
        PartnerDuplicateCheckVO vo = new PartnerDuplicateCheckVO();
        vo.setHits(new ArrayList<>());
        if (cmd == null) {
            return vo;
        }
        String creditCode = StringUtils.isBlank(cmd.getCreditCode()) ? null : cmd.getCreditCode().trim();
        String name = StringUtils.isBlank(cmd.getName()) ? null : cmd.getName().trim();
        if (creditCode == null && name == null) {
            return vo;
        }
        List<FePartner> all = partnerRepository.selectByScope(null, null);
        Map<Long, PartnerDuplicateCheckVO.Hit> hits = new LinkedHashMap<>();
        boolean exact = false;
        if (creditCode != null) {
            for (FePartner p : all) {
                if (p == null || p.getId() == null || !creditCode.equals(p.getCreditCode())) {
                    continue;
                }
                exact = true;
                hits.putIfAbsent(p.getId(), toHit(p, 1.0));
            }
        }
        if (name != null) {
            for (FePartner p : all) {
                if (p == null || p.getId() == null || p.getName() == null) {
                    continue;
                }
                double similarity = nameSimilarity(name, p.getName());
                if (similarity >= DUPLICATE_NAME_THRESHOLD) {
                    hits.putIfAbsent(p.getId(), toHit(p, similarity));
                }
            }
        }
        vo.setHits(new ArrayList<>(hits.values()));
        vo.setExact(exact);
        return vo;
    }

    /**
     * 档案合并：strategy=merge 保留主档（被合并方逻辑删 + 资质/合同/跟进转移）；
     * keep_separate 仅建 relation（relationType=other），不删档不转移。两种策略都按被合并方各写 2 条流水。
     * 合格状态的被合并方必须显式 confirmQualified 确认后才允许合并。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void merge(PartnerMergeCmd cmd) {
        if (cmd == null || cmd.getMasterId() == null) {
            throw new ServiceException("主档伙伴 id 不能为空");
        }
        if (cmd.getMergedIds() == null || cmd.getMergedIds().isEmpty()) {
            throw new ServiceException("请选择要合并的伙伴");
        }
        if (cmd.getMergedIds().contains(cmd.getMasterId())) {
            throw new ServiceException("待合并伙伴不能包含主档本身");
        }
        String strategy = cmd.getStrategy();
        if (!MERGE_STRATEGY_MERGE.equals(strategy) && !MERGE_STRATEGY_KEEP_SEPARATE.equals(strategy)) {
            throw new ServiceException("合并策略取值非法：" + strategy);
        }
        FePartner master = requireExists(cmd.getMasterId());
        PartnerScopeGuard.assertScope(master);
        List<FePartner> mergedList = new ArrayList<>();
        for (Long mergedId : new LinkedHashSet<>(cmd.getMergedIds())) {
            FePartner merged = requireExists(mergedId);
            PartnerScopeGuard.assertScope(merged);
            if (PartnerStatusEnum.QUALIFIED.getCode().equals(merged.getStatus())
                    && !Boolean.TRUE.equals(cmd.getConfirmQualified())) {
                throw new ServiceException("伙伴「" + merged.getName() + "」为合格状态，合并前请先确认");
            }
            mergedList.add(merged);
        }

        boolean keepSeparate = MERGE_STRATEGY_KEEP_SEPARATE.equals(strategy);
        String operator = currentUsername();
        LocalDateTime now = LocalDateTime.now();
        for (FePartner merged : mergedList) {
            if (keepSeparate) {
                FePartnerRelation relation = new FePartnerRelation();
                relation.setPartnerId(master.getId());
                relation.setRelatedPartnerId(merged.getId());
                relation.setRelatedName(merged.getName());
                relation.setRelationType(PartnerRelationTypeEnum.OTHER.getCode());
                relation.setDesc("档案合并：保留独立档案");
                relation.setVersion(1);
                relation.setDelFlag(FLAG_OFF);
                relation.setCreateBy(operator);
                relation.setCreateTime(now);
                relation.setUpdateBy(operator);
                relation.setUpdateTime(now);
                relationRepository.insert(relation);
            } else {
                qualificationRepository.reassignPartnerId(merged.getId(), master.getId());
                contractRelRepository.reassignPartnerId(merged.getId(), master.getId());
                followRepository.reassignPartnerId(merged.getId(), master.getId());
                partnerRepository.deleteByIds(List.of(merged.getId()));
            }
            String masterNewValue = keepSeparate
                    ? "关联伙伴「" + merged.getName() + "」"
                    : "并入伙伴「" + merged.getName() + "」";
            changeLogRepository.insert(PartnerChangeLogs.of(master.getId(), "合并", "档案合并",
                    null, masterNewValue, null));
            changeLogRepository.insert(PartnerChangeLogs.of(merged.getId(), "合并", "档案合并",
                    null, "并入主档「" + master.getName() + "」", null));
        }
    }

    /**
     * 按角色调级：grade 必须 A~E、reason 必填、伙伴必须拥有该 roleType 角色。
     * 副作用：roles[].grade 同步回写 + grade_log（只写不改，roleId 存角色代码）+ 分级流水。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adjustRoleGrade(PartnerRoleGradeCmd cmd) {
        if (cmd == null || cmd.getPartnerId() == null) {
            throw new ServiceException("伙伴 id 不能为空");
        }
        FePartner exist = requireExists(cmd.getPartnerId());
        PartnerScopeGuard.assertScope(exist);
        if (!PartnerGradeEnum.isValid(cmd.getGrade())) {
            throw new ServiceException("等级取值非法：" + cmd.getGrade());
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写调级原因");
        }
        if (!PartnerRoleTypeEnum.isValid(cmd.getRoleType())) {
            throw new ServiceException("角色取值非法：" + cmd.getRoleType());
        }
        List<PartnerRoleItem> roles = readRoles(exist.getRoles());
        PartnerRoleItem target = null;
        for (PartnerRoleItem item : roles) {
            if (item != null && cmd.getRoleType().equals(item.getType())) {
                target = item;
                break;
            }
        }
        if (target == null) {
            throw new ServiceException("伙伴「" + exist.getName() + "」没有「"
                    + PartnerRoleTypeEnum.labelOf(cmd.getRoleType()) + "」角色，无法调级");
        }
        String oldGrade = target.getGrade();
        target.setGrade(cmd.getGrade());
        exist.setRoles(JSON.writeValueAsString(roles));
        exist.setUpdateBy(currentUsername());
        exist.setUpdateTime(LocalDateTime.now());
        int rows = partnerRepository.update(exist);
        if (rows == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }

        LocalDateTime now = LocalDateTime.now();
        String operator = currentUsername();
        FePartnerGradeLog gradeLog = new FePartnerGradeLog();
        gradeLog.setPartnerId(exist.getId());
        gradeLog.setRoleId(cmd.getRoleType());
        gradeLog.setOldGrade(oldGrade);
        gradeLog.setNewGrade(cmd.getGrade());
        gradeLog.setReason(cmd.getReason().trim());
        gradeLog.setCreateTime(now.format(DATETIME));
        gradeLog.setVersion(1);
        gradeLog.setDelFlag(FLAG_OFF);
        gradeLog.setCreateBy(operator);
        gradeLog.setUpdateBy(operator);
        gradeLog.setUpdateTime(now);
        gradeLogRepository.insert(gradeLog);
        changeLogRepository.insert(PartnerChangeLogs.of(exist.getId(), "分级", cmd.getRoleType() + " 等级",
                oldGrade, cmd.getGrade() + "（" + cmd.getReason().trim() + "）", null));
    }

    /**
     * 健康度行：以 scope 内 engagementMetric 记录为键（id=指标 id），
     * 批量加载主档/分层/资质/复审/敏感变更后内存合成（demo 公式逐字，见 {@link PartnerHealthCalc}）。
     */
    @Override
    public List<PartnerHealthRowDTO> health(String scope) {
        List<Long> scopeIds = PartnerSubResourceScope.accessiblePartnerIds(scope, partnerRepository);
        List<FePartnerEngagementMetric> metrics = scopeIds != null && scopeIds.isEmpty()
                ? List.of() : engagementMetricRepository.selectByPartnerIds(scopeIds);
        if (metrics.isEmpty()) {
            return List.of();
        }
        List<Long> partnerIds = metrics.stream()
                .map(FePartnerEngagementMetric::getPartnerId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        // 端口契约：selectByIds / selectByPartnerIds 对空列表返回空结果（实现短路，不打库）
        Map<Long, FePartner> partners = partnerRepository.selectByIds(partnerIds).stream()
                .filter(p -> p != null && p.getId() != null)
                .collect(Collectors.toMap(FePartner::getId, p -> p, (a, b) -> a));
        return PartnerHealthCalc.buildRows(metrics, partners,
                groupByPartner(tierRepository.selectByPartnerIds(partnerIds), FePartnerTier::getPartnerId),
                groupByPartner(qualificationRepository.selectByPartnerIds(partnerIds), FePartnerQualification::getPartnerId),
                groupByPartner(reviewPlanRepository.selectByPartnerIds(partnerIds), FePartnerReviewPlan::getPartnerId),
                groupByPartner(sensitiveChangeRepository.selectByPartnerIds(partnerIds), FePartnerSensitiveChange::getPartnerId));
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

    /** 主档 roles JSON 解析：空白/解析失败按空角色处理（脏数据不阻断动作路径，与准入服务同口径） */
    private List<PartnerRoleItem> readRoles(String rolesJson) {
        if (StringUtils.isBlank(rolesJson)) {
            return new ArrayList<>();
        }
        try {
            PartnerRoleItem[] items = JSON.readValue(rolesJson, PartnerRoleItem[].class);
            return items == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(items));
        } catch (Exception e) {
            log.warn("[伙伴·主档] roles JSON 解析失败，按空角色处理: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** 查重命中项构造 */
    private static PartnerDuplicateCheckVO.Hit toHit(FePartner partner, double similarity) {
        PartnerDuplicateCheckVO.Hit hit = new PartnerDuplicateCheckVO.Hit();
        hit.setId(partner.getId());
        hit.setName(partner.getName());
        hit.setCreditCode(partner.getCreditCode());
        hit.setSimilarity(similarity);
        return hit;
    }

    /** 名称相似度 = 1 − levenshtein/maxLen（归一化编辑距离，契约收敛口径） */
    private static double nameSimilarity(String a, String b) {
        int maxLen = Math.max(a.length(), b.length());
        if (maxLen == 0) {
            return 1.0;
        }
        return 1.0 - (double) levenshtein(a, b) / maxLen;
    }

    /** 标准编辑距离 DP（名称长度有限，全矩阵即可） */
    private static int levenshtein(String a, String b) {
        int[][] dp = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            dp[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
            }
        }
        return dp[a.length()][b.length()];
    }

    /** 子资源行按 partnerId 分组（跳过 null 行与 null partnerId），供 health 批量合成 */
    private static <T> Map<Long, List<T>> groupByPartner(List<T> items, Function<T, Long> partnerIdOf) {
        Map<Long, List<T>> grouped = new LinkedHashMap<>();
        if (items == null) {
            return grouped;
        }
        for (T item : items) {
            if (item == null) {
                continue;
            }
            Long partnerId = partnerIdOf.apply(item);
            if (partnerId == null) {
                continue;
            }
            grouped.computeIfAbsent(partnerId, k -> new ArrayList<>()).add(item);
        }
        return grouped;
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