package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.attendance.cmd.HrPunchRecordCmd;
import org.flowengine.hr.application.attendance.query.HrPunchRecordQuery;
import org.flowengine.hr.application.attendance.service.HrPunchRecordApplicationService;
import org.flowengine.hr.application.attendance.support.AttendanceRules;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrPunchRecord;
import org.flowengine.hr.domain.attendance.repository.HrPunchRecordRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 打卡记录应用服务实现。
 * 20261117-chenweihua：契约 time 映射 punchTime 列；时刻经 AttendanceRules.normalizeDatetime 归一
 * （秒可选补 :00，历法不存在日期拦截——attendance-effects.ts L53-61 口径）；
 * source 白名单 manual/import/device（缺省 manual，页面手工补登口径）；userId 归属不可迁移；
 * 先读后改/审计/乐观锁照 B0。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrPunchRecordApplicationService")
@RequiredArgsConstructor
public class HrPunchRecordApplicationServiceImpl implements HrPunchRecordApplicationService {

    private final HrPunchRecordRepository punchRecordRepository;

    private static final String FLAG_OFF = "0";
    private static final String SOURCE_MANUAL = "manual";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "打卡记录不存在或已删除";
    private static final String TIME_FORMAT_MSG = "打卡时间须为 YYYY-MM-DD HH:mm 格式";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 20261117-chenweihua：打卡来源三值白名单（与前端 attendance.ts source union 同口径） */
    private static final List<String> PUNCH_SOURCES = List.of("manual", "import", "device");

    @Override
    public PageResult<HrPunchRecord> page(int pageNum, int pageSize, HrPunchRecordQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrPunchRecord condition = new HrPunchRecord();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setSource(query.getSource());
        }
        return punchRecordRepository.selectPage(num, size, condition);
    }

    @Override
    public HrPunchRecord detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrPunchRecordCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("打卡记录信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        LocalDateTime punchTime = parseTime(cmd.getTime());
        String source = StringUtils.isBlank(cmd.getSource()) ? SOURCE_MANUAL : cmd.getSource();
        validateSource(source);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrPunchRecord entity = new HrPunchRecord();
        entity.setUserId(cmd.getUserId());
        entity.setPunchTime(punchTime);
        entity.setSource(source);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return punchRecordRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrPunchRecordCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("打卡记录 id 不能为空");
        }
        HrPunchRecord exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId（归属不可迁移）
        if (cmd.getTime() != null) {
            exist.setPunchTime(parseTime(cmd.getTime()));
        }
        if (StringUtils.isNotBlank(cmd.getSource())) {
            validateSource(cmd.getSource());
            exist.setSource(cmd.getSource());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (punchRecordRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的打卡记录");
        }
        punchRecordRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrPunchRecord requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("打卡记录 id 不能为空");
        }
        HrPunchRecord exist = punchRecordRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 归一化后解析 LocalDateTime（normalizeDatetime 已拦截历法非法日期，此处解析必成功） */
    private LocalDateTime parseTime(String raw) {
        String normalized = AttendanceRules.normalizeDatetime(raw);
        if (normalized.isEmpty()) {
            throw new ServiceException(TIME_FORMAT_MSG);
        }
        return LocalDateTime.parse(normalized, DATETIME);
    }

    /** 20261117-chenweihua：照 B0 validateContractStatus 口径，非白名单值拒绝落库 */
    private void validateSource(String source) {
        if (!PUNCH_SOURCES.contains(source)) {
            throw new ServiceException("打卡来源非法，应为 manual/import/device");
        }
    }
}
