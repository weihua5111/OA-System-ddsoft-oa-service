package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.oaproject.task.application.dto.OaTaskLogVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskLogPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskLogMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务操作日志服务实现（B-P2-03）
 *
 * <p>审计级只读，不提供任何删除方法。diff 通过对比 beforeValue/afterValue 得出。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskLogServiceImpl implements OaTaskLogService {

    private final CollabTaskLogMapper logMapper;

    public OaTaskLogServiceImpl(CollabTaskLogMapper logMapper) {
        this.logMapper = logMapper;
    }

    @Override
    public IPage<OaTaskLogVO> pageLog(Long taskId, Long operatorId, String actionType,
                                      long pageNo, long pageSize) {
        long current = Math.max(1, pageNo);
        long size = Math.max(1, Math.min(200, pageSize));
        Page<CollabTaskLogPO> page = new Page<>(current, size);
        logMapper.selectPage(page, Wrappers.<CollabTaskLogPO>lambdaQuery()
                .eq(taskId != null, CollabTaskLogPO::getTaskId, taskId)
                .eq(operatorId != null, CollabTaskLogPO::getOperatorId, operatorId)
                .eq(actionType != null && !actionType.isBlank(), CollabTaskLogPO::getActionType, actionType)
                .orderByDesc(CollabTaskLogPO::getId));
        Page<OaTaskLogVO> result = new Page<>(current, size, page.getTotal());
        result.setRecords(page.getRecords().stream()
                .map(OaTaskLogServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public List<OaTaskLogVO> listByTask(Long taskId) {
        List<CollabTaskLogPO> rows = logMapper.selectList(Wrappers.<CollabTaskLogPO>lambdaQuery()
                .eq(taskId != null, CollabTaskLogPO::getTaskId, taskId)
                .orderByAsc(CollabTaskLogPO::getId));
        return rows.stream().map(OaTaskLogServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public String exportCsv(Long taskId, Long operatorId, String actionType) {
        List<CollabTaskLogPO> rows = logMapper.selectList(Wrappers.<CollabTaskLogPO>lambdaQuery()
                .eq(taskId != null, CollabTaskLogPO::getTaskId, taskId)
                .eq(operatorId != null, CollabTaskLogPO::getOperatorId, operatorId)
                .eq(actionType != null && !actionType.isBlank(), CollabTaskLogPO::getActionType, actionType)
                .orderByAsc(CollabTaskLogPO::getId));
        StringBuilder csv = new StringBuilder("id,taskId,actionType,actionDesc,beforeValue,afterValue,"
                + "operatorId,operatorName,createTime\n");
        for (CollabTaskLogPO po : rows) {
            csv.append(po.getId()).append(',')
                    .append(po.getTaskId()).append(',')
                    .append(csvCell(po.getActionType())).append(',')
                    .append(csvCell(po.getActionDesc())).append(',')
                    .append(csvCell(po.getBeforeValue())).append(',')
                    .append(csvCell(po.getAfterValue())).append(',')
                    .append(po.getOperatorId()).append(',')
                    .append(csvCell(po.getOperatorName())).append(',')
                    .append(po.getCreateTime()).append('\n');
        }
        return csv.toString();
    }

    /** CSV 单元格转义：逗号/引号/换行统一加双引号。 */
    private static String csvCell(String v) {
        if (v == null) {
            return "";
        }
        String escaped = v.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ");
        if (escaped.indexOf(',') >= 0 || escaped.indexOf('"') >= 0 || escaped.indexOf(' ') >= 0) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }

    private static OaTaskLogVO toVO(CollabTaskLogPO po) {
        boolean changed = !Objects.equals(po.getBeforeValue(), po.getAfterValue());
        return new OaTaskLogVO(po.getId(), po.getTaskId(), po.getActionType(), po.getActionDesc(),
                po.getBeforeValue(), po.getAfterValue(), po.getOperatorId(), po.getOperatorName(),
                po.getCreateTime(), changed);
    }
}