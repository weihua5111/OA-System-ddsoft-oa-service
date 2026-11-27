package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.talent.cmd.HrCandidateCmd;
import org.flowengine.hr.application.talent.query.HrCandidateQuery;
import org.flowengine.hr.application.talent.service.HrCandidateApplicationService;
import org.flowengine.hr.application.talent.vo.HrCandidateVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrBlacklist;
import org.flowengine.hr.domain.core.repository.HrBlacklistRepository;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 候选人应用服务实现。
 * 20261117-chenweihua：字段门照 candidate.vue candidateFieldsError（姓名必填/11 位大陆手机号/
 * 邮箱格式/渠道白名单）；去重门照 candidateDupError（手机/邮箱全库唯一，编辑排除自身——
 * 重复档案会分裂面试/评价时间线）；blacklistHit 服务端按当前 P0 hr_blacklist 手机精确比对即时计算
 * （logic.ts blacklistHit L100-102 口径，resolveCandidate「不吃模型残留旧标记」），命中不拦截保存
 * （种子 CA1 即存量命中档案；命中提示/原因门控 BLACKLIST_VIEW 由前端承担）。
 *
 * <p>talentId 沉淀人才库归 T5 专用端点（deposit 联动），通用 CRUD 不写（创建落 null，修改不碰）；
 * createTime 落公共列由审计承接；resumeUrl 空串原样存取不转 null（schema COMMENT 口径）。
 * remove 被面试或 Offer 引用禁删（removeCandidate 同口径）。
 *
 * <p>邮箱去重查询口径：T2 仓储 selectPage 过滤集无 email 列（name/phone/channel），本层按
 * 500/页翻页扫描比对（演示量级候选人档案；不改仓储——需求说明禁改；如需根治后续任务扩仓储过滤维度）。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrCandidateApplicationService")
@RequiredArgsConstructor
public class HrCandidateApplicationServiceImpl implements HrCandidateApplicationService {

    private final HrCandidateRepository candidateRepository;
    private final HrInterviewRepository interviewRepository;
    private final HrOfferRepository offerRepository;
    private final HrBlacklistRepository blacklistRepository;

    private static final String FLAG_OFF = "0";
    private static final String EMPTY_JSON_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "候选人不存在或已删除";
    /** 手机号门（candidateFieldsError：/^1\d{10}$/） */
    private static final Pattern PHONE = Pattern.compile("^1\\d{10}$");
    /** 邮箱门（candidateFieldsError：/^[^\s@]+@[^\s@]+\.[^\s@]+$/） */
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    /** 渠道白名单（种子中文枚举逐字，candidate.vue CHANNELS） */
    private static final List<String> CHANNELS = List.of("内推", "猎头", "招聘网站", "校园招聘");

    @Override
    public PageResult<HrCandidateVo> page(int pageNum, int pageSize, HrCandidateQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrCandidate condition = new HrCandidate();
        if (query != null) {
            condition.setName(query.getName());
            condition.setPhone(query.getPhone());
            condition.setChannel(query.getChannel());
            condition.setTalentId(query.getTalentId());
            condition.setBlacklistHit(query.getBlacklistHit());
        }
        // Minor-4（照 B2 HrPayrollRunApplicationServiceImpl）：公共列 @JsonIgnore，出参经 VO 显式回填
        PageResult<HrCandidate> page = candidateRepository.selectPage(num, size, condition);
        return PageResult.of(page.getRows().stream().map(HrCandidateVo::from).toList(),
                page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    @Override
    public HrCandidateVo detail(Long id) {
        return HrCandidateVo.from(requireExists(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrCandidateCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("候选人信息不能为空");
        }
        String name = requireName(cmd.getName());
        String phone = requirePhone(cmd.getPhone());
        String email = requireEmail(cmd.getEmail());
        requireChannel(cmd.getChannel());
        requireNoDuplicate(phone, email, null);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrCandidate entity = new HrCandidate();
        entity.setName(name);
        entity.setPhone(phone);
        entity.setEmail(email);
        entity.setChannel(cmd.getChannel());
        entity.setTags(StringUtils.isBlank(cmd.getTags()) ? EMPTY_JSON_ARRAY : cmd.getTags());
        entity.setResumeUrl(cmd.getResumeUrl() == null ? "" : cmd.getResumeUrl());
        // 黑名单标记按当前名单即时计算（命中不拦截保存，前端警示谨慎推进）
        entity.setBlacklistHit(blacklistHit(phone));
        // 沉淀人才库归 T5：未沉淀落 null（DTO 空串↔null 应用层互映射）
        entity.setTalentId(null);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：沉淀/留痕归 T5 专用端点
        return candidateRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrCandidateCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("候选人 id 不能为空");
        }
        HrCandidate exist = requireExists(cmd.getId());
        // 先读后改：合并入参与现值后重校字段门/去重门；不碰 talentId/createTime（沉淀归 T5）
        String name = cmd.getName() != null ? requireName(cmd.getName()) : exist.getName();
        String phone = cmd.getPhone() != null ? requirePhone(cmd.getPhone()) : exist.getPhone();
        String email = cmd.getEmail() != null ? requireEmail(cmd.getEmail()) : exist.getEmail();
        String channel = cmd.getChannel() != null ? cmd.getChannel() : exist.getChannel();
        requireChannel(channel);
        requireNoDuplicate(phone, email, exist.getId());
        exist.setName(name);
        exist.setPhone(phone);
        exist.setEmail(email);
        exist.setChannel(channel);
        if (cmd.getTags() != null) {
            exist.setTags(StringUtils.isBlank(cmd.getTags()) ? EMPTY_JSON_ARRAY : cmd.getTags());
        }
        if (cmd.getResumeUrl() != null) {
            exist.setResumeUrl(cmd.getResumeUrl());
        }
        // 黑名单标记按当前名单重算（resolveCandidate：不吃模型残留旧标记）
        exist.setBlacklistHit(blacklistHit(phone));
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (candidateRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的候选人");
        }
        // 引用禁删先于删（candidate.vue removeCandidate）：被面试/Offer 引用即整批拒绝（同一事务零写入）
        for (Long id : ids) {
            HrCandidate exist = requireExists(id);
            HrInterview ivCond = new HrInterview();
            ivCond.setCandidateId(exist.getId());
            long ivRefs = interviewRepository.selectPage(1, 1, ivCond).getTotal();
            long offerRefs = offerRepository.selectByCandidateId(exist.getId()).size();
            long refs = ivRefs + offerRefs;
            if (refs > 0) {
                throw new ServiceException("候选人被 " + refs + " 条面试或 Offer 记录引用，禁止删除");
            }
        }
        candidateRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrCandidate requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("候选人 id 不能为空");
        }
        HrCandidate exist = candidateRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private String requireName(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("姓名必填");
        }
        return raw.trim();
    }

    private String requirePhone(String raw) {
        String phone = raw == null ? "" : raw.trim();
        if (!PHONE.matcher(phone).matches()) {
            throw new ServiceException("手机号须为 11 位大陆手机号");
        }
        return phone;
    }

    private String requireEmail(String raw) {
        String email = raw == null ? "" : raw.trim();
        if (!EMAIL.matcher(email).matches()) {
            throw new ServiceException("邮箱格式不正确");
        }
        return email;
    }

    private void requireChannel(String channel) {
        if (!CHANNELS.contains(channel)) {
            throw new ServiceException("渠道无效");
        }
    }

    /** 去重门（candidateDupError：手机/邮箱唯一，编辑排除自身）；手机走仓储精确过滤，邮箱翻页扫描（见类注释） */
    private void requireNoDuplicate(String phone, String email, Long selfId) {
        HrCandidate phoneCond = new HrCandidate();
        phoneCond.setPhone(phone);
        for (HrCandidate c : candidateRepository.selectPage(1, HrPages.MAX_PAGE_SIZE, phoneCond).getRows()) {
            if (!c.getId().equals(selfId)) {
                throw new ServiceException("该手机号已存在候选人档案，请勿重复录入");
            }
        }
        int pageNum = 1;
        while (true) {
            PageResult<HrCandidate> page = candidateRepository.selectPage(pageNum, HrPages.MAX_PAGE_SIZE, null);
            for (HrCandidate c : page.getRows()) {
                if (!c.getId().equals(selfId) && email.equals(c.getEmail())) {
                    throw new ServiceException("该邮箱已存在候选人档案，请勿重复录入");
                }
            }
            if (page.getRows().isEmpty() || (long) pageNum * HrPages.MAX_PAGE_SIZE >= page.getTotal()) {
                return;
            }
            pageNum += 1;
        }
    }

    /** 黑名单命中（logic.ts blacklistHit：手机精确比对 P0 hr_blacklist，仓储 phone eq 过滤） */
    private boolean blacklistHit(String phone) {
        HrBlacklist cond = new HrBlacklist();
        cond.setPhone(phone);
        return blacklistRepository.selectPage(1, 1, cond).getTotal() > 0;
    }
}
