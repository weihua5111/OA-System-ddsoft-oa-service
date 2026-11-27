package org.flowengine.pm.application.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 项目内业务单号序号分配器（20261127-chenweihua）。
 * <p>
 * 风险/问题/变更此前用「当前未删行数 + 1」生成单号：删掉一条再新建就会重号，
 * 恢复回收站时还会与新建单号撞唯一索引。序号落 pm_project（与 task_seq 同口径），
 * 用乐观锁自增：删行不回退序号，恢复旧单号也不会与后续新号冲突。
 */
@Component
@RequiredArgsConstructor
public class PmBizSeqAllocator {

    public enum Kind { RISK, ISSUE, CHANGE }

    private static final int MAX_RETRY = 3;

    private final PmProjectRepository projectRepository;

    /** 返回分配到的序号（从 1 开始）；并发撞版本时重读重试，仍失败按 409 返回 */
    public int next(Long projectId, Kind kind) {
        for (int i = 0; i < MAX_RETRY; i++) {
            PmProject p = projectRepository.selectById(projectId);
            if (p == null) {
                throw new ServiceException("项目不存在或已被删除");
            }
            int cur = curr(p, kind);
            PmProject patch = new PmProject();
            patch.setId(projectId);
            apply(patch, kind, cur + 1);
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            if (projectRepository.updateWithVersion(patch, p.getVersion()) == 1) {
                return cur + 1;
            }
        }
        throw new ServiceException("业务编号分配冲突，请重试", 409);
    }

    /** 业务单号：R-001 / I-001 / C-001 */
    public String nextCode(Long projectId, Kind kind) {
        String prefix = switch (kind) {
            case RISK -> "R-";
            case ISSUE -> "I-";
            case CHANGE -> "C-";
        };
        return prefix + String.format("%03d", next(projectId, kind));
    }

    private static int curr(PmProject p, Kind kind) {
        Integer v = switch (kind) {
            case RISK -> p.getRiskSeq();
            case ISSUE -> p.getIssueSeq();
            case CHANGE -> p.getChangeSeq();
        };
        return v == null ? 0 : v;
    }

    private static void apply(PmProject patch, Kind kind, int value) {
        switch (kind) {
            case RISK -> patch.setRiskSeq(value);
            case ISSUE -> patch.setIssueSeq(value);
            case CHANGE -> patch.setChangeSeq(value);
        }
    }
}