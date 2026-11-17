package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrTalentCmd;
import org.flowengine.hr.application.core.query.HrTalentQuery;
import org.flowengine.hr.application.core.service.HrTalentApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.repository.HrTalentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人才应用服务实现。
 * 20261117-chenweihua：source 必须 internal/candidate，internal 必带 userId；
 * source/userId 身份字段创建后不可迁移；tags JSON 整块透传；跟进记录子表 B0 无写端点。
 */
@Service("hrTalentApplicationService")
@RequiredArgsConstructor
public class HrTalentApplicationServiceImpl implements HrTalentApplicationService {

    private final HrTalentRepository talentRepository;

    private static final String FLAG_OFF = "0";
    private static final String SOURCE_INTERNAL = "internal";
    private static final String SOURCE_CANDIDATE = "candidate";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "人才不存在或已删除";

    @Override
    public PageResult<HrTalent> page(int pageNum, int pageSize, HrTalentQuery query) {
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
        return talentRepository.selectPage(num, size, condition);
    }

    @Override
    public HrTalent detail(Long id) {
        return requireExists(id);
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
        if (cmd.getRevision() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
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
        exist.setRevision(cmd.getRevision());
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