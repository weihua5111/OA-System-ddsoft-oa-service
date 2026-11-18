package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrFamilyCmd;
import org.flowengine.hr.application.core.query.HrFamilyQuery;
import org.flowengine.hr.application.core.service.HrFamilyApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrFamily;
import org.flowengine.hr.domain.core.repository.HrFamilyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 家庭成员应用服务实现。
 * 20261117-chenweihua：userId 归属不可迁移；name/relation 必填。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrFamilyApplicationService")
@RequiredArgsConstructor
public class HrFamilyApplicationServiceImpl implements HrFamilyApplicationService {

    private final HrFamilyRepository familyRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "家庭成员不存在或已删除";

    @Override
    public PageResult<HrFamily> page(int pageNum, int pageSize, HrFamilyQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrFamily condition = new HrFamily();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setName(query.getName());
            condition.setRelation(query.getRelation());
        }
        return familyRepository.selectPage(num, size, condition);
    }

    @Override
    public HrFamily detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrFamilyCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("家庭成员信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        validateRequired(cmd);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrFamily entity = new HrFamily();
        entity.setUserId(cmd.getUserId());
        entity.setName(cmd.getName().trim());
        entity.setRelation(cmd.getRelation().trim());
        entity.setPhone(cmd.getPhone());
        entity.setWorkUnit(cmd.getWorkUnit());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return familyRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrFamilyCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("家庭成员 id 不能为空");
        }
        HrFamily exist = requireExists(cmd.getId());
        validateRequired(cmd);
        // 先读后改：不碰 userId
        exist.setName(cmd.getName().trim());
        exist.setRelation(cmd.getRelation().trim());
        if (cmd.getPhone() != null) {
            exist.setPhone(cmd.getPhone());
        }
        if (cmd.getWorkUnit() != null) {
            exist.setWorkUnit(cmd.getWorkUnit());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (familyRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的家庭成员");
        }
        familyRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrFamily requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("家庭成员 id 不能为空");
        }
        HrFamily exist = familyRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateRequired(HrFamilyCmd cmd) {
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写成员姓名");
        }
        if (StringUtils.isBlank(cmd.getRelation())) {
            throw new ServiceException("请填写与本人关系");
        }
    }
}