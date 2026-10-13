package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.ProcessDefinitionQueryRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;

import java.util.List;

/**
 * 流程定义查询端口适配器（读侧）
 *
 * 开发时间：2026-10-13
 * 作者：chenweihua
 * 说明：{@link ProcessDefinitionQueryRepository} 的 infrastructure 实现，通过 ProcessDefinitionMapper
 * 操作 {@code fe_wf_process_definition} 表。
 *
 * <p><b>刻意不加 {@code @Primary}</b>：本仓同时存在 {@link ProcessDefinitionRepositoryAdapter}（落
 * {@code fe_wf_workflow_model}），两者是不同表的查询端口，加 @Primary 只会造成主 bean 争夺，
 * 按接口类型注入即可被 Spring 唯一匹配。
 *
 * <p><b>行为等价是本适配器的第一约束</b>：查询条件从迁移前的 application 层调用点逐字搬移，
 * 迁移前的原始形态见 {@code CategoryApplicationService#deleteCategory} 改造前的注释。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ProcessDefinitionQueryAdapter implements ProcessDefinitionQueryRepository {

    private static final Logger log = LoggerFactory.getLogger(ProcessDefinitionQueryAdapter.class);

    private final ProcessDefinitionMapper processDefinitionMapper;

    /**
     * 判断某分类下是否存在有效的流程定义（未删除）。
     * <p>条件与迁移前一致：{@code category_id = ? AND del_flag = 0}（不追加 OR IS NULL）。
     */
    @Override
    public boolean existsActiveByCategory(String categoryId) {
        List<ProcessDefinitionPO> relatedProcess = processDefinitionMapper.selectList(
                Wrappers.<ProcessDefinitionPO>lambdaQuery()
                        .eq(ProcessDefinitionPO::getCategoryId, categoryId)
                        .eq(ProcessDefinitionPO::getDelFlag, 0));
        return relatedProcess != null && !relatedProcess.isEmpty();
    }
}
