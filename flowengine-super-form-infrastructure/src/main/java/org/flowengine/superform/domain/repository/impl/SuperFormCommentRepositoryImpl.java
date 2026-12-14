package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormCommentMapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormCommentPO;
import org.flowengine.infrastructure.superform.persistence.converter.SuperFormCommentConverter;
import org.flowengine.superform.domain.model.entity.SuperFormComment;
import org.flowengine.superform.domain.repository.SuperFormCommentRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 超级表单实例评论仓储实现（DDD Infrastructure 层）
 * <p>
 * 新增评论仓储实现。M4 super-form 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经转换器
 * 全字段转换，SQL 条件逐字不变；insert 后回写雪花 ID（应用层写日志要用 comment.getId()）。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormCommentRepositoryImpl implements SuperFormCommentRepository {

    private final SuperFormCommentMapper superFormCommentMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<SuperFormComment> selectByInstanceId(Long instanceId) {
        LambdaQueryWrapper<SuperFormCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormCommentPO::getInstanceId, instanceId)
               .eq(SuperFormCommentPO::getDelFlag, NOT_DELETED)
               .orderByAsc(SuperFormCommentPO::getCreateTime);
        return SuperFormCommentConverter.toDomainList(superFormCommentMapper.selectList(wrapper));
    }

    @Override
    public SuperFormComment selectById(Long id) {
        LambdaQueryWrapper<SuperFormCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormCommentPO::getId, id)
               .eq(SuperFormCommentPO::getDelFlag, NOT_DELETED);
        return SuperFormCommentConverter.toDomain(superFormCommentMapper.selectOne(wrapper));
    }

    @Override
    public int insert(SuperFormComment entity) {
        SuperFormCommentPO po = SuperFormCommentConverter.toPO(entity);
        int rows = superFormCommentMapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<SuperFormCommentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SuperFormCommentPO::getId, id)
               .eq(SuperFormCommentPO::getDelFlag, NOT_DELETED)
               .set(SuperFormCommentPO::getDelFlag, DELETED);
        return superFormCommentMapper.update(null, wrapper);
    }
}
