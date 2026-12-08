package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.dto.OaTaskLoadVO;
import org.flowengine.oaproject.task.application.service.OaTaskLoadService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 资源负载统计服务实现（B-P2-05）
 *
 * <p>统计未终结任务（已完成/已取消/已结束除外）按负责人聚合的数量与工时，
 * 供甘特/统计页人力资源直方图与热力图消费。
 *
 */
@Service
public class OaTaskLoadServiceImpl implements OaTaskLoadService {

    private final CollabTaskStorePort taskPort;

    public OaTaskLoadServiceImpl(CollabTaskStorePort taskPort) {
        this.taskPort = taskPort;
    }

    @Override
    public List<OaTaskLoadVO> load(Long projectId, Long deptId) {
        List<CollabTask> active = taskPort.selectList(Wrappers.<CollabTask>query()
                .eq(projectId != null, "project_id", projectId)
                .eq(deptId != null, "dept_id", deptId)
                .notIn("status",
                        OaTaskStatus.COMPLETED, OaTaskStatus.CANCELLED, OaTaskStatus.CLOSED));

        // 按负责人聚合
        Map<Long, MutableLoad> agg = new LinkedHashMap<>();
        for (CollabTask po : active) {
            if (po.getOwnerId() == null) {
                continue;
            }
            MutableLoad m = agg.computeIfAbsent(po.getOwnerId(), k -> new MutableLoad());
            m.count++;
            if (po.getEstHours() != null) {
                m.est += po.getEstHours();
            }
            if (po.getActualHours() != null) {
                m.actual += po.getActualHours();
            }
        }
        List<OaTaskLoadVO> result = new ArrayList<>();
        for (Map.Entry<Long, MutableLoad> e : agg.entrySet()) {
            result.add(new OaTaskLoadVO(e.getKey(), null, e.getValue().count,
                    e.getValue().est, e.getValue().actual, List.of()));
        }
        return result;
    }

    private static final class MutableLoad {
        int count;
        int est;
        int actual;
    }
}