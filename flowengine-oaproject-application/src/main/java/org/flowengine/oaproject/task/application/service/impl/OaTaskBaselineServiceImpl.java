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
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskBaselinePO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskBaselineMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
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
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskBaselineServiceImpl implements OaTaskBaselineService {

    private final CollabTaskBaselineMapper baselineMapper;
    private final CollabTaskMapper taskMapper;
    private final ObjectMapper objectMapper;

    public OaTaskBaselineServiceImpl(CollabTaskBaselineMapper baselineMapper,
                                     CollabTaskMapper taskMapper,
                                     ObjectMapper objectMapper) {
        this.baselineMapper = baselineMapper;
        this.taskMapper = taskMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaTaskBaselineCreateDTO dto, Long userId) {
        // 计算同范围内最大版本号
        List<CollabTaskBaselinePO> siblings = listPo(dto.projectId());
        int nextVersion = siblings.stream()
                .mapToInt(CollabTaskBaselinePO::getVersion)
                .max().orElse(0) + 1;

        List<CollabTaskPO> tasks = taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                .eq(dto.projectId() != null, CollabTaskPO::getProjectId, dto.projectId()));
        List<OaTaskBaselineItemVO> items = tasks.stream()
                .map(this::toItem)
                .collect(Collectors.toList());
        String snapshot = writeJson(items);

        // 同范围旧的当前基线置 0
        for (CollabTaskBaselinePO b : siblings) {
            if (Objects.equals(b.getIsCurrent(), 1)) {
                b.setIsCurrent(0);
                baselineMapper.updateById(b);
            }
        }

        CollabTaskBaselinePO po = new CollabTaskBaselinePO();
        po.setName(dto.name());
        po.setProjectId(dto.projectId());
        po.setSnapshot(snapshot);
        po.setVersion(nextVersion);
        po.setIsCurrent(1);
        po.setCreateBy(userId);
        baselineMapper.insert(po);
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
        CollabTaskBaselinePO target = getExisting(id);
        List<CollabTaskBaselinePO> siblings = listPo(target.getProjectId());
        for (CollabTaskBaselinePO b : siblings) {
            int current = Objects.equals(b.getId(), id) ? 1 : 0;
            if (!Objects.equals(b.getIsCurrent(), current)) {
                b.setIsCurrent(current);
                baselineMapper.updateById(b);
            }
        }
    }

    @Override
    public List<OaTaskBaselineItemVO> items(Long baselineId) {
        CollabTaskBaselinePO po = getExisting(baselineId);
        return new ArrayList<>(parseItems(po.getSnapshot()).values());
    }

    @Override
    public List<OaTaskBaselineCompareVO> compare(Long baseId, Long targetId) {
        CollabTaskBaselinePO base = getExisting(baseId);
        CollabTaskBaselinePO target = getExisting(targetId);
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
        CollabTaskBaselinePO po = getExisting(id);
        baselineMapper.deleteById(po.getId());
    }

    // ==================== 内部工具 ====================

    private void diffField(List<OaTaskBaselineCompareVO> out, CollabTaskBaselinePO base,
                           CollabTaskBaselinePO target, OaTaskBaselineItemVO tv,
                           OaTaskBaselineItemVO bv, String field, String baseVal, String targetVal) {
        if (!Objects.equals(baseVal, targetVal)) {
            out.add(diff(base, target, tv, bv, field, baseVal, targetVal));
        }
    }

    private OaTaskBaselineCompareVO diff(CollabTaskBaselinePO base, CollabTaskBaselinePO target,
                                         OaTaskBaselineItemVO tv, OaTaskBaselineItemVO bv,
                                         String field, String baseVal, String targetVal) {
        OaTaskBaselineItemVO anchor = tv != null ? tv : bv;
        return new OaTaskBaselineCompareVO(base.getId(), base.getName(), target.getId(), target.getName(),
                anchor.taskId(), anchor.taskNo(), anchor.title(), field, baseVal, targetVal);
    }

    private OaTaskBaselineItemVO toItem(CollabTaskPO po) {
        return new OaTaskBaselineItemVO(po.getId(), po.getTaskNo(), po.getTitle(),
                po.getPlanStart(), po.getPlanEnd(), po.getProgress(), po.getStatus());
    }

    private List<CollabTaskBaselinePO> listPo(Long projectId) {
        return baselineMapper.selectList(Wrappers.<CollabTaskBaselinePO>lambdaQuery()
                .eq(projectId != null, CollabTaskBaselinePO::getProjectId, projectId));
    }

    private CollabTaskBaselinePO getExisting(Long id) {
        CollabTaskBaselinePO po = baselineMapper.selectById(id);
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