package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.cmd.HrHeadcountLogCmd;
import org.flowengine.hr.application.core.query.HrHeadcountLogQuery;
import org.flowengine.hr.application.core.service.HrHeadcountLogApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcountLog;
import org.flowengine.hr.domain.core.repository.HrHeadcountLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 编制调整流水应用服务实现（只增不改不删）。
 * 20261117-chenweihua：operator 服务端取登录人展示名（防伪造）；调整时间映射 create_time 列；
 * 仓储端口无 update/delete，本服务只建 create+page。
 */
@Service("hrHeadcountLogApplicationService")
@RequiredArgsConstructor
public class HrHeadcountLogApplicationServiceImpl implements HrHeadcountLogApplicationService {

    private final HrHeadcountLogRepository headcountLogRepository;

    private static final String FLAG_OFF = "0";

    @Override
    public PageResult<HrHeadcountLog> page(int pageNum, int pageSize, HrHeadcountLogQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrHeadcountLog condition = new HrHeadcountLog();
        if (query != null) {
            condition.setHeadcountId(query.getHeadcountId());
            condition.setDeptId(query.getDeptId());
            condition.setPostId(query.getPostId());
            condition.setYear(query.getYear());
        }
        return headcountLogRepository.selectPage(num, size, condition);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrHeadcountLogCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("编制调整流水不能为空");
        }
        if (cmd.getBeforeCount() == null || cmd.getAfterCount() == null) {
            throw new ServiceException("请填写调整前后人数");
        }
        LocalDateTime now = LocalDateTime.now();
        String auditUser = HrAudit.userIdStr();
        HrHeadcountLog entity = new HrHeadcountLog();
        entity.setHeadcountId(cmd.getHeadcountId());
        entity.setDeptId(cmd.getDeptId());
        entity.setPostId(cmd.getPostId());
        entity.setYear(cmd.getYear());
        entity.setBeforeCount(cmd.getBeforeCount());
        entity.setAfterCount(cmd.getAfterCount());
        entity.setReason(cmd.getReason());
        entity.setRemark(cmd.getRemark());
        entity.setOperator(HrAudit.nickName());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(auditUser);
        entity.setCreateTime(now);
        entity.setUpdateBy(auditUser);
        entity.setUpdateTime(now);
        return headcountLogRepository.append(entity);
    }
}