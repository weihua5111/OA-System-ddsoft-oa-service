package org.flowengine.okr.infrastructure.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.okr.domain.gateway.OkrProjectBriefDTO;
import org.flowengine.okr.domain.gateway.OkrProjectGateway;
import org.flowengine.okr.infrastructure.integration.mapper.OaProjectReadMapper;
import org.flowengine.okr.infrastructure.integration.po.OaProjectReadPO;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 项目域网关实现（跨域只读通道）。
 *
 * <p>20261010-chenweihua：方案 v3.1 §1.2 P3 —— OKR 只读直连 fe_oa_project，不经 Controller。
 *
 * <p><b>为什么直连表也不走项目域的 Service</b>：项目域存在两条并行路径
 * （/oa/project 空壳与 /fe/oa-c/project），契约未收敛。若现在依赖其中一条，
 * 项目域收敛时 OKR 要跟着改。直连表把耦合压到「一张表的列名」这一最稳定的层次，
 * 且<u>只读</u>，不会对项目数据产生副作用。
 *
 * <p><b>本类刻意不做的事</b>：不修复项目域的路径断裂、不代建项目、不改项目进度。
 * 那是项目域治理专项的范围。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OkrProjectGatewayImpl implements OkrProjectGateway {

    /** 选择器返回上限保护：防前端传超大 limit 把整表拉进内存 */
    private static final int MAX_LIMIT = 200;

    private final OaProjectReadMapper oaProjectReadMapper;

    @Override
    public Map<Long, OkrProjectBriefDTO> mapProjects(Collection<Long> projectIds) {
        if (CollectionUtils.isEmpty(projectIds)) {
            return Map.of();
        }
        List<Long> ids = projectIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        // del_flag 实测为 varchar，'0' 为未删；类型与 OKR 自身表一致但与外域 collab_task 的 int 不同
        LambdaQueryWrapper<OaProjectReadPO> wrapper = new LambdaQueryWrapper<OaProjectReadPO>()
                .in(OaProjectReadPO::getId, ids)
                .eq(OaProjectReadPO::getDelFlag, "0");
        List<OaProjectReadPO> rows = oaProjectReadMapper.selectList(wrapper);
        if (CollectionUtils.isEmpty(rows)) {
            return Map.of();
        }
        Map<Long, OkrProjectBriefDTO> result = new HashMap<>(rows.size());
        for (OaProjectReadPO po : rows) {
            result.put(po.getId(), toBrief(po));
        }
        return result;
    }

    @Override
    public List<OkrProjectBriefDTO> listSelectable(String keyword, int limit) {
        int safeLimit = limit <= 0 ? 50 : Math.min(limit, MAX_LIMIT);
        LambdaQueryWrapper<OaProjectReadPO> wrapper = new LambdaQueryWrapper<OaProjectReadPO>()
                .eq(OaProjectReadPO::getDelFlag, "0");
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            // 名称或编号模糊匹配，二者取并集（只匹配名称会让用户按编号搜不到，很反直觉）
            wrapper.and(w -> w.like(OaProjectReadPO::getProjectName, kw)
                    .or().like(OaProjectReadPO::getProjectNo, kw));
        } else {
            // 无关键词时给「最新的」，比按 id 升序返回几十个历史项目更有用
            wrapper.orderByDesc(OaProjectReadPO::getCreateTime);
        }
        wrapper.last("limit " + safeLimit);
        List<OaProjectReadPO> rows = oaProjectReadMapper.selectList(wrapper);
        if (CollectionUtils.isEmpty(rows)) {
            return List.of();
        }
        return rows.stream().map(this::toBrief).toList();
    }

    /**
     * PO → 只读投影。
     *
     * <p>20261010-chenweihua：managerId 在项目域是 varchar，这里转 Long。
     * 转换放在网关内是刻意的——类型不规范是项目域的问题，
     * 不该让 OKR 的领域模型跟着用 String 传人员 id。
     * 非数字内容记 debug 后置空：宁可丢一个展示用的负责人，也不要因此让整个列表报错。
     */
    private OkrProjectBriefDTO toBrief(OaProjectReadPO po) {
        OkrProjectBriefDTO dto = new OkrProjectBriefDTO();
        dto.setProjectId(po.getId());
        dto.setProjectNo(po.getProjectNo());
        dto.setProjectName(po.getProjectName());
        dto.setProgress(po.getProgress());
        dto.setStatus(po.getStatus());
        dto.setStatusLabel(projectStatusLabel(po.getStatus()));
        dto.setManagerId(parseLongSafely(po.getManagerId()));
        dto.setStartDate(po.getStartDate());
        dto.setEndDate(po.getEndDate());
        dto.setBudget(po.getBudget());
        return dto;
    }

    /** 项目状态中文名。项目域状态为自由字符串，未知值原样返回，不臆造映射 */
    private String projectStatusLabel(String status) {
        if (!StringUtils.hasText(status)) {
            return "未知";
        }
        return switch (status) {
            case "0" -> "未开始";
            case "1" -> "进行中";
            case "2" -> "已完成";
            case "3" -> "已暂停";
            case "4" -> "已取消";
            case "draft" -> "草稿";
            case "running", "in_progress" -> "进行中";
            case "done", "finished", "completed" -> "已完成";
            case "paused" -> "已暂停";
            case "cancelled", "canceled" -> "已取消";
            default -> status;
        };
    }

    /**
     * 宽松解析 Long。
     * 20261010-chenweihua：项目域 manager_id 是 varchar，历史数据可能混入空串或非数字。
     * 抛异常会让「项目选择器」整页不可用，而负责人只是展示字段，故降级为 null + debug 日志。
     */
    private Long parseLongSafely(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            log.debug("项目负责人 id 非数字，已置空：{}", raw);
            return null;
        }
    }
}
