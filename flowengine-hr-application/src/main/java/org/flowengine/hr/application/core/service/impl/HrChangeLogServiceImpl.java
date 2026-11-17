package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.query.HrChangeLogQuery;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.flowengine.hr.domain.core.repository.HrChangeLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 变更留痕应用服务实现（只增不改不删）。
 * 20261117-chenweihua：operator 取登录人展示名、IP 取 ServletUtils.getClientIP()、时间取当前时刻，
 * 全部服务端赋值不接受客户端入参（防伪造留痕）；无请求上下文（定时任务/系统副作用）IP 兜底 null。
 * before/after 映射实体 beforeValue/afterValue 列；page 按 entityId+时间倒序（仓储排序口径）。
 */
@Service("hrChangeLogService")
@RequiredArgsConstructor
public class HrChangeLogServiceImpl implements HrChangeLogService {

    private final HrChangeLogRepository changeLogRepository;

    private static final String FLAG_OFF = "0";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long append(HrChangeLogCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("变更留痕信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getEntity())) {
            throw new ServiceException("请填写实体类型");
        }
        if (cmd.getEntityId() == null) {
            throw new ServiceException("请填写实体 id");
        }
        LocalDateTime now = LocalDateTime.now();
        String auditUser = HrAudit.userIdStr();
        HrChangeLog entity = new HrChangeLog();
        entity.setEntity(cmd.getEntity().trim());
        entity.setEntityId(cmd.getEntityId());
        entity.setEntityName(cmd.getEntityName());
        entity.setField(cmd.getField());
        entity.setBeforeValue(cmd.getBefore());
        entity.setAfterValue(cmd.getAfter());
        entity.setSourceDoc(cmd.getSourceDoc());
        entity.setRemark(cmd.getRemark());
        entity.setOperator(HrAudit.nickName());
        entity.setIp(currentIp());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(auditUser);
        entity.setCreateTime(now);
        entity.setUpdateBy(auditUser);
        entity.setUpdateTime(now);
        return changeLogRepository.append(entity);
    }

    @Override
    public PageResult<HrChangeLog> page(int pageNum, int pageSize, HrChangeLogQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrChangeLog condition = new HrChangeLog();
        if (query != null) {
            condition.setEntity(query.getEntity());
            condition.setEntityId(query.getEntityId());
            condition.setEntityName(query.getEntityName());
            condition.setField(query.getField());
            condition.setSourceDoc(query.getSourceDoc());
            condition.setOperator(query.getOperator());
        }
        return changeLogRepository.selectPage(num, size, condition);
    }

    /** 无请求上下文时 getClientIP 会抛异常，留痕不应因此失败，兜底 null */
    private String currentIp() {
        try {
            return ServletUtils.getClientIP();
        } catch (Exception e) {
            return null;
        }
    }
}