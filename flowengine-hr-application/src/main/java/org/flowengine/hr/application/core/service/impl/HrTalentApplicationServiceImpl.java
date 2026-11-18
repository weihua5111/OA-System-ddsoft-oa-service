package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrTalentCmd;
import org.flowengine.hr.application.core.cmd.HrTalentFollowCmd;
import org.flowengine.hr.application.core.query.HrTalentQuery;
import org.flowengine.hr.application.core.service.HrTalentApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.core.vo.HrTalentVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;
import org.flowengine.hr.domain.core.repository.HrTalentFollowRepository;
import org.flowengine.hr.domain.core.repository.HrTalentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 人才应用服务实现。
 * 20261117-chenweihua：source 必须 internal/candidate，internal 必带 userId；
 * source/userId 身份字段创建后不可迁移；tags JSON 整块透传。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 * 20261117-chenweihua B4-T4：list/detail 出参 HrTalentVo 聚合 follows——list 按 talentId 集合一次查分组防 N+1，detail 单查装配。
 * 20261117-chenweihua B4-T4 Important-1：跟进追加专用 addFollow——通用 update 的 HrTalentCmd 无 follows 字段，
 * 前端经通用 PUT 提交跟进会静默丢失；本方法 INSERT hr_talent_follow，time/by 服务端赋值（审计防伪造）。
 */
@Service("hrTalentApplicationService")
@RequiredArgsConstructor
public class HrTalentApplicationServiceImpl implements HrTalentApplicationService {

    private final HrTalentRepository talentRepository;
    private final HrTalentFollowRepository talentFollowRepository;

    private static final String FLAG_OFF = "0";
    private static final String SOURCE_INTERNAL = "internal";
    private static final String SOURCE_CANDIDATE = "candidate";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "人才不存在或已删除";

    @Override
    public PageResult<HrTalentVo> page(int pageNum, int pageSize, HrTalentQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrTalent condition = new HrTalent();
        if (query != null) {
            condition.setName(query.getName());
            condition.setSource(query.getSource());
            condition.setUserId(query.getUserId());
            condition.setPerformance(query.getPerformance());
            condition.setPotential(query.getPotential());
        }
        PageResult<HrTalent> result = talentRepository.selectPage(num, size, condition);
        // B4-T4：follows 批量装配——按本页 talentId 集合一次查分组，防 N+1；无跟进出空数组
        List<Long> talentIds = result.getRows().stream().map(HrTalent::getId).toList();
        Map<Long, List<HrTalentFollow>> followMap = talentFollowRepository.selectByTalentIds(talentIds).stream()
                .collect(Collectors.groupingBy(HrTalentFollow::getTalentId));
        List<HrTalentVo> rows = result.getRows().stream()
                .map(e -> HrTalentVo.from(e, followMap.getOrDefault(e.getId(), List.of())))
                .toList();
        return PageResult.of(rows, result.getTotal(), num, size);
    }

    @Override
    public HrTalentVo detail(Long id) {
        HrTalent exist = requireExists(id);
        return HrTalentVo.from(exist, talentFollowRepository.selectByTalentIds(List.of(id)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrTalentCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("人才信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写人才姓名");
        }
        String source = StringUtils.isBlank(cmd.getSource()) ? SOURCE_CANDIDATE : cmd.getSource();
        validateSource(source, cmd.getUserId());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrTalent entity = new HrTalent();
        entity.setName(cmd.getName().trim());
        entity.setSource(source);
        entity.setUserId(cmd.getUserId());
        entity.setTags(cmd.getTags());
        entity.setPerformance(cmd.getPerformance());
        entity.setPotential(cmd.getPotential());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return talentRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrTalentCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("人才 id 不能为空");
        }
        HrTalent exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写人才姓名");
        }
        // 先读后改：不碰 source/userId（身份字段）
        exist.setName(cmd.getName().trim());
        if (cmd.getTags() != null) {
            exist.setTags(cmd.getTags());
        }
        if (cmd.getPerformance() != null) {
            exist.setPerformance(cmd.getPerformance());
        }
        if (cmd.getPotential() != null) {
            exist.setPotential(cmd.getPotential());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (talentRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的人才");
        }
        talentRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addFollow(Long id, HrTalentFollowCmd cmd) {
        // 存在校验先行（selectById 只查未删除，del_flag 过滤在仓储口径）
        requireExists(id);
        if (cmd == null || StringUtils.isBlank(cmd.getText())) {
            throw new ServiceException("请填写跟进内容");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrTalentFollow follow = new HrTalentFollow();
        follow.setTalentId(id);
        // 审计防伪造：time/by 服务端赋值（照 OfferEffectServiceImpl 沉淀口径），不取客户端携带值
        follow.setFollowTime(now);
        follow.setContent(cmd.getText().trim());
        follow.setFollowBy(HrAudit.nickName());
        follow.setDelFlag(FLAG_OFF);
        follow.setRevision(0);
        follow.setCreateBy(operator);
        follow.setCreateTime(now);
        follow.setUpdateBy(operator);
        follow.setUpdateTime(now);
        talentFollowRepository.insert(follow);
    }

    private HrTalent requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("人才 id 不能为空");
        }
        HrTalent exist = talentRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateSource(String source, Long userId) {
        if (!SOURCE_INTERNAL.equals(source) && !SOURCE_CANDIDATE.equals(source)) {
            throw new ServiceException("人才来源非法，应为 internal 或 candidate");
        }
        if (SOURCE_INTERNAL.equals(source) && userId == null) {
            throw new ServiceException("内部人才必须关联员工");
        }
    }
}