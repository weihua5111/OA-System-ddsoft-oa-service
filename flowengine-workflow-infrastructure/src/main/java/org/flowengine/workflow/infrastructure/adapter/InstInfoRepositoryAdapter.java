package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 流程实例信息仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 InstInfoMapper 操作 fe_wf_inst_info 表，
 * 为 application 层提供统计查询端口。
 *
 * @author Devin
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class InstInfoRepositoryAdapter implements InstInfoRepository {

    private final InstInfoMapper instInfoMapper;

    @Override
    public long countNotDeleted() {
        return instInfoMapper.selectCount(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getDeleteStatus, 0)
        );
    }

    @Override
    public List<Map<String, Object>> countActiveByStarterGroupedByCategory(String userId) {
        return instInfoMapper.countActiveByStarterGroupedByCategory(userId);
    }
}
