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
 * <p>20261128-chenweihua：旧项目表 fe_oa_project 已随旧项目管理模块下线，
 * 本网关改读新 PM 模块的 pm_project，仍保持「只读直连表、不经 Controller」的方式：
 * 项目域接口仍在演进，直连表把耦合压到「一张表的列名」这一最稳定的层次，
 * 且<u>只读</u>，不会对项目数据产生副作用。
 *
 * <p><b>本类刻意不做的事</b>：不代建项目、不改项目进度，那是项目域的范围。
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
        // pm_project.del_flag 为 char(1)，'0' 为未删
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
     * pm_project 的 manager_id 本身就是 bigint，无需再做字符串解析。
     */
    private OkrProjectBriefDTO toBrief(OaProjectReadPO po) {
        OkrProjectBriefDTO dto = new OkrProjectBriefDTO();
        dto.setProjectId(po.getId());
        dto.setProjectNo(po.getProjectNo());
        dto.setProjectName(po.getProjectName());
        dto.setProgress(po.getProgress());
        dto.setStatus(po.getStatus());
        dto.setStatusLabel(projectStatusLabel(po.getStatus()));
        dto.setManagerId(po.getManagerId());
        dto.setStartDate(po.getStartDate());
        dto.setEndDate(po.getEndDate());
        dto.setBudget(po.getBudget());
        return dto;
    }

    /** 项目状态中文名。PM 状态是固定的英文码，未知值原样返回，不臆造映射 */
    private String projectStatusLabel(String status) {
        if (!StringUtils.hasText(status)) {
            return "未知";
        }
        return switch (status) {
            case "draft" -> "草稿";
            case "pending_review" -> "待评审";
            case "reviewing" -> "评审中";
            case "approved" -> "已立项";
            case "rejected" -> "已驳回";
            case "active" -> "进行中";
            case "archived" -> "已归档";
            case "cancelled" -> "已取消";
            default -> status;
        };
    }
}
