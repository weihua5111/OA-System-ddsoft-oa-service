package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerSampleCancelCmd;
import org.flowengine.partner.application.cmd.PartnerSampleConcludeCmd;
import org.flowengine.partner.application.cmd.PartnerSampleStartCmd;
import org.flowengine.partner.application.cmd.PartnerSampleSubmitCmd;
import org.flowengine.partner.application.dto.PartnerSampleMetricsDTO;
import org.flowengine.partner.application.dto.PartnerSampleRankDTO;
import org.flowengine.partner.application.dto.PartnerSampleStatsDTO;
import org.flowengine.partner.application.service.FePartnerSampleCheckService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.application.support.SampleCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.enums.PartnerSampleCategoryEnum;
import org.flowengine.partner.domain.enums.PartnerSampleStatusEnum;
import org.flowengine.partner.domain.enums.PartnerRoleTypeEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.query.FePartnerSampleCheckQuery;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerSampleCheckRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 样品验证应用服务实现（契约 02 卷 §2.5 / 附录 A.57、A.100.13）。
 *
 * <p>只注入 Repository 端口（00 卷分层铁律）；业务规则逐条复刻前端 demo/sample.ts，
 * 派生口径集中在 {@link SampleCalc}。校验失败按 demo 顺序收集原因，join「；」后
 * 分别前缀「送检被拦截：」「启动验收被拦截：」「验收结论被拦截：」「取消被拦截：」。</p>
 *
 * <p>与 demo 的后端守卫差异（均已记录契约回填）：
 * ① category 非法取值拦截「样品类别不正确」（demo 为类型联合，无运行期校验）；
 * ② conclude 结论双命名兼容 pass(Boolean)/result(passed|failed)，两者皆无追加「请填写验收结论」；
 * ③ 动作端点带单据范围守卫（owner/dept），demo 无登录态概念。</p>
 *
 * @author flowengine
 */
@Slf4j
@Service("partnerSampleCheckService")
@RequiredArgsConstructor
public class FePartnerSampleCheckServiceImpl implements FePartnerSampleCheckService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "送检记录不存在或已删除";
    private static final String SCOPE_LABEL = "送检记录";

    private final FePartnerSampleCheckRepository sampleRepository;
    private final FePartnerRepository partnerRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== 查询 ====================

    @Override
    public PageResult<FePartnerSampleCheck> page(int pageNum, int pageSize, FePartnerSampleCheckQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerSampleCheckQuery q = query == null ? new FePartnerSampleCheckQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return sampleRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getSampleNo(), q.getPartnerId(), q.getCategory(), q.getStatus(),
                q.getKeyword(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerSampleCheck detail(Long id) {
        return requireExists(id);
    }

    // ==================== 动作：送检 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submit(PartnerSampleSubmitCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("送检信息不能为空");
        }
        List<String> errors = new ArrayList<>();
        if (cmd.getPartnerId() == null) {
            errors.add("请选择送检伙伴");
        } else if (!canSubmitSample(cmd.getPartnerId())) {
            errors.add("该伙伴无供应商角色或已被黑名单/退出，不可送检");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            errors.add("请填写样品名称");
        }
        if (StringUtils.isBlank(cmd.getSpec())) {
            errors.add("请填写规格型号");
        }
        if (cmd.getQuantity() == null || cmd.getQuantity().compareTo(BigDecimal.ONE) < 0) {
            errors.add("送检数量须≥1");
        }
        if (StringUtils.isBlank(cmd.getProcessNote())) {
            errors.add("请填写工艺说明");
        }
        if (StringUtils.isBlank(cmd.getSubmittedBy())) {
            errors.add("请填写送检人");
        }
        String category = StringUtils.isBlank(cmd.getCategory())
                ? PartnerSampleCategoryEnum.MATERIAL.getCode() : cmd.getCategory().trim();
        if (!PartnerSampleCategoryEnum.isValid(category)) {
            errors.add("样品类别不正确");
        }
        int round = 1;
        if (cmd.getPrevId() != null) {
            FePartnerSampleCheck prev = sampleRepository.selectById(cmd.getPrevId());
            if (prev == null) {
                errors.add("上一轮送检记录不存在");
            } else if (!PartnerSampleStatusEnum.FAILED.getCode().equals(prev.getStatus())) {
                errors.add("仅不合格记录可重新送检");
            } else if (!prev.getPartnerId().equals(cmd.getPartnerId())) {
                errors.add("重新送检须与原记录同一伙伴");
            } else {
                round = (prev.getRound() == null ? 1 : prev.getRound()) + 1;
            }
        }
        if (!errors.isEmpty()) {
            throw new ServiceException("送检被拦截：" + String.join("；", errors));
        }

        String sampleNo = String.format("SP-2026-%04d", sampleRepository.countBySampleNo(null) + 1);
        if (sampleRepository.countBySampleNo(sampleNo) > 0) {
            throw new ServiceException("送检单号 " + sampleNo + " 已存在");
        }
        FePartnerSampleCheck entity = new FePartnerSampleCheck();
        entity.setId(SnowflakeIdUtils.nextId());
        entity.setSampleNo(sampleNo);
        entity.setPartnerId(cmd.getPartnerId());
        entity.setName(cmd.getName().trim());
        entity.setCategory(category);
        entity.setSpec(cmd.getSpec().trim());
        entity.setQuantity(cmd.getQuantity());
        entity.setProcessNote(cmd.getProcessNote().trim());
        entity.setSubmittedBy(cmd.getSubmittedBy().trim());
        entity.setSubmittedAt(LocalDate.now().toString());
        entity.setRound(round);
        entity.setPrevId(cmd.getPrevId());
        entity.setStatus(PartnerSampleStatusEnum.SUBMITTED.getCode());
        entity.setVersion(1);
        fillOwner(entity, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        stampCreate(entity);
        sampleRepository.insert(entity);
        return entity.getId();
    }

    // ==================== 动作：启动验收 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String start(PartnerSampleStartCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("送检记录 id 不能为空");
        }
        FePartnerSampleCheck s = requireExists(cmd.getId());
        List<String> errors = new ArrayList<>();
        if (!PartnerSampleStatusEnum.SUBMITTED.getCode().equals(s.getStatus())) {
            errors.add("仅待验收记录可启动验收");
        }
        if (StringUtils.isBlank(cmd.getInspector())) {
            errors.add("请填写验收人");
        } else if (cmd.getInspector().trim().equals(s.getSubmittedBy())) {
            errors.add("验收人不能与送检人相同（不相容职务分离）");
        }
        if (!errors.isEmpty()) {
            throw new ServiceException("启动验收被拦截：" + String.join("；", errors));
        }
        s.setStatus(PartnerSampleStatusEnum.TESTING.getCode());
        s.setInspector(cmd.getInspector().trim());
        s.setStartedAt(LocalDate.now().toString());
        stampUpdate(s);
        if (sampleRepository.update(s) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "样品 " + s.getSampleNo() + " 已进入验证：" + s.getName();
    }

    // ==================== 动作：出具结论 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String conclude(PartnerSampleConcludeCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("送检记录 id 不能为空");
        }
        FePartnerSampleCheck s = requireExists(cmd.getId());
        Boolean pass = resolvePass(cmd);
        List<String> errors = new ArrayList<>();
        if (!PartnerSampleStatusEnum.TESTING.getCode().equals(s.getStatus())) {
            errors.add("仅验证中记录可出具结论");
        }
        if (StringUtils.isBlank(cmd.getInspector())) {
            errors.add("请填写验收人");
        } else if (cmd.getInspector().trim().equals(s.getSubmittedBy())) {
            errors.add("验收人不能与送检人相同（不相容职务分离）");
        }
        if (StringUtils.isBlank(cmd.getReportUrl())) {
            errors.add("请上传验收报告附件");
        }
        if (Boolean.FALSE.equals(pass) && StringUtils.isBlank(cmd.getFailReason())) {
            errors.add("不合格必须填写原因");
        }
        if (cmd.getScore() != null
                && (cmd.getScore().compareTo(BigDecimal.ZERO) < 0
                || cmd.getScore().compareTo(new BigDecimal("100")) > 0)) {
            errors.add("评分须在 0–100 之间");
        }
        if (pass == null) {
            errors.add("请填写验收结论");
        }
        if (!errors.isEmpty()) {
            throw new ServiceException("验收结论被拦截：" + String.join("；", errors));
        }
        boolean passed = Boolean.TRUE.equals(pass);
        s.setStatus(passed ? PartnerSampleStatusEnum.PASSED.getCode() : PartnerSampleStatusEnum.FAILED.getCode());
        s.setInspector(cmd.getInspector().trim());
        s.setConcludedAt(LocalDate.now().toString());
        s.setReportUrl(cmd.getReportUrl().trim());
        s.setFailReason(passed ? null : cmd.getFailReason().trim());
        s.setScore(cmd.getScore());
        s.setNote(trimToNull(cmd.getNote()));
        stampUpdate(s);
        if (sampleRepository.update(s) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return passed
                ? "样品 " + s.getSampleNo() + " 验收合格：" + s.getName()
                : "样品 " + s.getSampleNo() + " 验收不合格：" + s.getFailReason() + "（可重新送检）";
    }

    // ==================== 动作：取消 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String cancel(PartnerSampleCancelCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("送检记录 id 不能为空");
        }
        FePartnerSampleCheck s = requireExists(cmd.getId());
        List<String> errors = new ArrayList<>();
        if (!PartnerSampleStatusEnum.SUBMITTED.getCode().equals(s.getStatus())
                && !PartnerSampleStatusEnum.TESTING.getCode().equals(s.getStatus())) {
            errors.add("仅待验收/验证中记录可取消");
        }
        if (StringUtils.isBlank(cmd.getOperator())) {
            errors.add("请填写操作人");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            errors.add("请填写取消原因");
        }
        if (!errors.isEmpty()) {
            throw new ServiceException("取消被拦截：" + String.join("；", errors));
        }
        s.setStatus(PartnerSampleStatusEnum.CANCELLED.getCode());
        s.setCancelOperator(cmd.getOperator().trim());
        s.setCancelledAt(LocalDate.now().toString());
        s.setCancelReason(cmd.getReason().trim());
        stampUpdate(s);
        if (sampleRepository.update(s) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "送检 " + s.getSampleNo() + " 已取消：" + s.getCancelReason();
    }

    // ==================== 派生视图 ====================

    @Override
    public PartnerSampleMetricsDTO metrics(String scope) {
        FePartnerSampleCheckQuery query = new FePartnerSampleCheckQuery();
        query.setScope(scope);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        List<FePartnerSampleCheck> list = sampleRepository.selectByScope(query.getOwnerId(), query.getDeptId());
        return SampleCalc.metrics(list, LocalDate.now());
    }

    @Override
    public PartnerSampleStatsDTO stats(Long partnerId) {
        if (partnerId == null) {
            throw new ServiceException("伙伴 id 不能为空");
        }
        // 全量读该伙伴样品（不做 owner 收敛）：准入终审/档案/绩效需要完整合格率画像
        List<FePartnerSampleCheck> all = sampleRepository.selectByScope(null, null);
        List<FePartnerSampleCheck> list = new ArrayList<>();
        for (FePartnerSampleCheck s : all) {
            if (partnerId.equals(s.getPartnerId())) {
                list.add(s);
            }
        }
        return SampleCalc.stats(list);
    }

    @Override
    public List<PartnerSampleRankDTO> rank(String scope) {
        FePartnerSampleCheckQuery query = new FePartnerSampleCheckQuery();
        query.setScope(scope);
        PartnerDataScopeResolver.resolve(query.getScope(), query::getOwnerId, query::setOwnerId,
                query::getDeptId, query::setDeptId);
        List<FePartnerSampleCheck> list = sampleRepository.selectByScope(query.getOwnerId(), query.getDeptId());
        return SampleCalc.rank(list);
    }

    // ==================== 私有辅助 ====================

    private FePartnerSampleCheck requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("送检记录 id 不能为空");
        }
        FePartnerSampleCheck s = sampleRepository.selectById(id);
        if (s == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(s.getId(), s.getOwnerId(), s.getDeptId(), SCOPE_LABEL);
        return s;
    }

    /** 送检资格（demo canSubmitSample）：伙伴存在、非黑名单/退出、roles 含 supplier（不查角色 status） */
    private boolean canSubmitSample(Long partnerId) {
        FePartner partner = partnerRepository.selectById(partnerId);
        if (partner == null) {
            return false;
        }
        if (PartnerStatusEnum.BLACKLISTED.getCode().equals(partner.getStatus())
                || PartnerStatusEnum.EXITED.getCode().equals(partner.getStatus())) {
            return false;
        }
        for (PartnerRoleItem role : readRoles(partner.getRoles())) {
            if (PartnerRoleTypeEnum.SUPPLIER.getCode().equals(role.getType())) {
                return true;
            }
        }
        return false;
    }

    private List<PartnerRoleItem> readRoles(String rolesJson) {
        if (StringUtils.isBlank(rolesJson)) {
            return new ArrayList<>();
        }
        try {
            PartnerRoleItem[] items = objectMapper.readValue(rolesJson, PartnerRoleItem[].class);
            return items == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(items));
        } catch (Exception e) {
            log.warn("[伙伴·样品] 主档 roles JSON 解析失败，按空角色处理: {}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /** 结论双命名兼容：pass(Boolean) 优先，其次 result=passed/failed；皆无返回 null */
    private Boolean resolvePass(PartnerSampleConcludeCmd cmd) {
        if (cmd.getPass() != null) {
            return cmd.getPass();
        }
        String result = cmd.getResult() == null ? "" : cmd.getResult().trim();
        if (PartnerSampleStatusEnum.PASSED.getCode().equals(result)) {
            return Boolean.TRUE;
        }
        if (PartnerSampleStatusEnum.FAILED.getCode().equals(result)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private String trimToNull(String value) {
        return StringUtils.isBlank(value) ? null : value.trim();
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private void fillOwner(FePartnerSampleCheck e, Long ownerId, String ownerName, Long deptId, String deptName) {
        e.setOwnerId(ownerId != null ? ownerId : PartnerAudit.userId());
        e.setDeptId(deptId != null ? deptId : PartnerAudit.deptId());
        e.setOwnerName(StringUtils.isNotBlank(ownerName) ? ownerName : PartnerAudit.nickName());
        e.setDeptName(StringUtils.isNotBlank(deptName) ? deptName : PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerSampleCheck e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerSampleCheck e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}