package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineCompareVO;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineItemVO;
import org.flowengine.oaproject.task.application.dto.OaTaskBaselineVO;
import org.flowengine.oaproject.task.application.service.OaTaskBaselineService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTaskBaseline;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.repository.CollabTaskBaselineStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 多版本基线服务实现（B-P2-05）
 *
 * <p>保存任务快照为 JSON，支持版本化保存、切换当前、字段级对比与删除。
 *
 */
@Service
public class OaTaskBaselineServiceImpl implements OaTaskBaselineService {

    private final CollabTaskBaselineStorePort baselinePort;
    private final CollabTaskStorePort taskPort;
    private final ObjectMapper objectMapper;

    public OaTaskBaselineServiceImpl(CollabTaskBaselineStorePort baselinePort,
                                     CollabTaskStorePort taskPort,
                                     ObjectMapper objectMapper) {
        this.baselinePort = baselinePort;
        this.taskPort = taskPort;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaTaskBaselineCreateDTO dto, Long userId) {
        // 计算同范围内最大版本号
        List<CollabTaskBaseline> siblings = listPo(dto.projectId());
        int nextVersion = siblings.stream()
                .mapToInt(CollabTaskBaseline::getVersion)
                .max().orElse(0) + 1;

        List<CollabTask> tasks = taskPort.selectList(Wrappers.<CollabTask>query()
                .eq(dto.projectId() != null, "project_id", dto.projectId()));
        List<OaTaskBaselineItemVO> items = tasks.stream()
                .map(this::toItem)
                .collect(Collectors.toList());
        String snapshot = writeJson(items);

        // 同范围旧的当前基线置 0
        for (CollabTaskBaseline b : siblings) {
            if (Objects.equals(b.getIsCurrent(), 1)) {
                b.setIsCurrent(0);
                baselinePort.updateById(b);
            }
        }

        CollabTaskBaseline po = baselinePort.create();
        po.setName(dto.name());
        po.setProjectId(dto.projectId());
        po.setSnapshot(snapshot);
        po.setVersion(nextVersion);
        po.setIsCurrent(1);
        po.setCreateBy(userId);
        baselinePort.insert(po);
        return po.getId();
    }

    @Override
    public List<OaTaskBaselineVO> list(Long projectId) {
        return listPo(projectId).stream()
                .map(b -> new OaTaskBaselineVO(b.getId(), b.getName(), b.getProjectId(),
                        b.getVersion(), b.getIsCurrent(), b.getCreateTime()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void switchTo(Long id) {
        CollabTaskBaseline target = getExisting(id);
        List<CollabTaskBaseline> siblings = listPo(target.getProjectId());
        for (CollabTaskBaseline b : siblings) {
            int current = Objects.equals(b.getId(), id) ? 1 : 0;
            if (!Objects.equals(b.getIsCurrent(), current)) {
                b.setIsCurrent(current);
                baselinePort.updateById(b);
            }
        }
    }

    @Override
    public List<OaTaskBaselineItemVO> items(Long baselineId) {
        CollabTaskBaseline po = getExisting(baselineId);
        return new ArrayList<>(parseItems(po.getSnapshot()).values());
    }

    @Override
    public List<OaTaskBaselineCompareVO> compare(Long baseId, Long targetId) {
        CollabTaskBaseline base = getExisting(baseId);
        CollabTaskBaseline target = getExisting(targetId);
        Map<Long, OaTaskBaselineItemVO> baseMap = parseItems(base.getSnapshot());
        Map<Long, OaTaskBaselineItemVO> targetMap = parseItems(target.getSnapshot());

        List<OaTaskBaselineCompareVO> diffs = new ArrayList<>();
        for (Map.Entry<Long, OaTaskBaselineItemVO> e : targetMap.entrySet()) {
            OaTaskBaselineItemVO tv = e.getValue();
            OaTaskBaselineItemVO bv = baseMap.get(e.getKey());
            if (bv == null) {
                diffs.add(diff(base, target, tv, null, "任务新增", "-", "-"));
                continue;
            }
            diffField(diffs, base, target, tv, bv, "planStart", str(bv.planStart()), str(tv.planStart()));
            diffField(diffs, base, target, tv, bv, "planEnd", str(bv.planEnd()), str(tv.planEnd()));
            diffField(diffs, base, target, tv, bv, "progress",
                    String.valueOf(bv.progress()), String.valueOf(tv.progress()));
            diffField(diffs, base, target, tv, bv, "status",
                    OaTaskStatus.nameOf(bv.status()), OaTaskStatus.nameOf(tv.status()));
        }
        for (Map.Entry<Long, OaTaskBaselineItemVO> e : baseMap.entrySet()) {
            if (!targetMap.containsKey(e.getKey())) {
                diffs.add(diff(base, target, e.getValue(), e.getValue(), "任务删除", "-", "-"));
            }
        }
        return diffs;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        CollabTaskBaseline po = getExisting(id);
        baselinePort.deleteById(po.getId());
    }

    // ==================== 内部工具 ====================

    private void diffField(List<OaTaskBaselineCompareVO> out, CollabTaskBaseline base,
                           CollabTaskBaseline target, OaTaskBaselineItemVO tv,
                           OaTaskBaselineItemVO bv, String field, String baseVal, String targetVal) {
        if (!Objects.equals(baseVal, targetVal)) {
            out.add(diff(base, target, tv, bv, field, baseVal, targetVal));
        }
    }

    private OaTaskBaselineCompareVO diff(CollabTaskBaseline base, CollabTaskBaseline target,
                                         OaTaskBaselineItemVO tv, OaTaskBaselineItemVO bv,
                                         String field, String baseVal, String targetVal) {
        OaTaskBaselineItemVO anchor = tv != null ? tv : bv;
        return new OaTaskBaselineCompareVO(base.getId(), base.getName(), target.getId(), target.getName(),
                anchor.taskId(), anchor.taskNo(), anchor.title(), field, baseVal, targetVal);
    }

    private OaTaskBaselineItemVO toItem(CollabTask po) {
        return new OaTaskBaselineItemVO(po.getId(), po.getTaskNo(), po.getTitle(),
                po.getPlanStart(), po.getPlanEnd(), po.getProgress(), po.getStatus());
    }

    private List<CollabTaskBaseline> listPo(Long projectId) {
        return baselinePort.selectList(Wrappers.<CollabTaskBaseline>query()
                .eq(projectId != null, "project_id", projectId));
    }

    private CollabTaskBaseline getExisting(Long id) {
        CollabTaskBaseline po = baselinePort.selectById(id);
        if (po == null) {
            throw new MybatisPlusException("基线不存在: id=" + id);
        }
        return po;
    }

    private String writeJson(List<OaTaskBaselineItemVO> items) {
        try {
            return objectMapper.writeValueAsString(items);
        } catch (Exception e) {
            throw new MybatisPlusException("基线快照序列化失败", e);
        }
    }

    private Map<Long, OaTaskBaselineItemVO> parseItems(String snapshot) {
        if (snapshot == null || snapshot.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            List<OaTaskBaselineItemVO> items = objectMapper.readValue(snapshot,
                    new TypeReference<List<OaTaskBaselineItemVO>>() {
                    });
            Map<Long, OaTaskBaselineItemVO> map = new LinkedHashMap<>();
            for (OaTaskBaselineItemVO it : items) {
                map.put(it.taskId(), it);
            }
            return map;
        } catch (Exception e) {
            throw new MybatisPlusException("基线快照解析失败", e);
        }
    }

    private static String str(java.time.LocalDateTime v) {
        return v == null ? "" : v.toString();
    }
}