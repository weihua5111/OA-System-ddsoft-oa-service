package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.cmd.HrHeadcountCmd;
import org.flowengine.hr.application.core.query.HrHeadcountQuery;
import org.flowengine.hr.application.core.service.HrHeadcountApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcount;
import org.flowengine.hr.domain.core.repository.HrHeadcountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 编制应用服务实现。
 * 20261117-chenweihua：同 (deptId,postId,year) 重复校验走仓储 selectByDeptPostYear（部分唯一索引兜底）；
 * 部门×岗位×年度是编制身份，update 不迁移；调整流水（hr_headcount_log）由调用方/生效服务追加。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrHeadcountApplicationService")
@RequiredArgsConstructor
public class HrHeadcountApplicationServiceImpl implements HrHeadcountApplicationService {

    private final HrHeadcountRepository headcountRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "编制记录不存在或已删除";

    @Override
    public PageResult<HrHeadcount> page(int pageNum, int pageSize, HrHeadcountQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrHeadcount condition = new HrHeadcount();
        if (query != null) {
            condition.setDeptId(query.getDeptId());
            condition.setPostId(query.getPostId());
            condition.setYear(query.getYear());
        }
        return headcountRepository.selectPage(num, size, condition);
    }

    @Override
    public HrHeadcount detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrHeadcountCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("编制信息不能为空");
        }
        if (cmd.getDeptId() == null) {
            throw new ServiceException("请选择部门");
        }
        if (cmd.getPostId() == null) {
            throw new ServiceException("请选择岗位");
        }
        if (cmd.getYear() == null) {
            throw new ServiceException("请填写编制年度");
        }
        validateCount(cmd.getCount());
        HrHeadcount duplicate = headcountRepository.selectByDeptPostYear(cmd.getDeptId(), cmd.getPostId(), cmd.getYear());
        if (duplicate != null) {
            throw new ServiceException("该部门×岗位×年度已有编制记录，请直接修改");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrHeadcount entity = new HrHeadcount();
        entity.setDeptId(cmd.getDeptId());
        entity.setPostId(cmd.getPostId());
        entity.setYear(cmd.getYear());
        entity.setCount(cmd.getCount());
        entity.setReason(cmd.getReason());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return headcountRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrHeadcountCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("编制 id 不能为空");
        }
        HrHeadcount exist = requireExists(cmd.getId());
        // 先读后改：只改 count/reason/remark；deptId/postId/year 是身份字段不迁移
        if (cmd.getCount() != null) {
            validateCount(cmd.getCount());
            exist.setCount(cmd.getCount());
        }
        if (cmd.getReason() != null) {
            exist.setReason(cmd.getReason());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (headcountRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的编制记录");
        }
        headcountRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrHeadcount requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("编制 id 不能为空");
        }
        HrHeadcount exist = headcountRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateCount(Integer count) {
        if (count == null) {
            throw new ServiceException("请填写编制人数");
        }
        if (count < 0) {
            throw new ServiceException("编制人数不能为负数");
        }
    }
}