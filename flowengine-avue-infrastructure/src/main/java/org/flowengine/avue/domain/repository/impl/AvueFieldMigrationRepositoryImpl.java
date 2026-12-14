package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.avue.domain.model.entity.AvueFieldMigration;
import org.flowengine.avue.domain.repository.AvueFieldMigrationRepository;
import org.flowengine.infrastructure.avue.mapper.AvueFieldMigrationMapper;
import org.flowengine.infrastructure.avue.persistence.AvueFieldMigrationPO;
import org.flowengine.infrastructure.avue.persistence.converter.AvueFieldMigrationConverter;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * G1 迁移执行记录仓储实现
 * <p>
 * 口径对齐同模块仓储：LambdaWrapper 全参数化 + 显式逻辑删除条件。
 * 历史列表不返回 forward_sql/rollback_sql 之外的大字段——这里两者都是审计本体，
 * 列表查询直接裁剪掉脚本正文，避免每行带几 KB SQL 文本拖慢列表页。
 * <p>
 * M4 avue 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经转换器全字段转换，SQL 条件逐字不变；
 * insert 后回写雪花 ID，保持纯化前"实体.id 就地生成"语义（调用方在 plan 视图中读 id）。
 */
@RequiredArgsConstructor
@Repository
public class AvueFieldMigrationRepositoryImpl implements AvueFieldMigrationRepository {

    private static final String NOT_DELETED = "0";

    private final AvueFieldMigrationMapper mapper;

    @Override
    public int insert(AvueFieldMigration entity) {
        AvueFieldMigrationPO po = AvueFieldMigrationConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(AvueFieldMigration entity) {
        return mapper.updateById(AvueFieldMigrationConverter.toPO(entity));
    }

    @Override
    public AvueFieldMigration selectById(Long id) {
        LambdaQueryWrapper<AvueFieldMigrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AvueFieldMigrationPO::getId, id).eq(AvueFieldMigrationPO::getDelFlag, NOT_DELETED);
        return AvueFieldMigrationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<AvueFieldMigration> selectByFormKey(String formKey) {
        LambdaQueryWrapper<AvueFieldMigrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(AvueFieldMigrationPO::getId, AvueFieldMigrationPO::getFormKey,
                        AvueFieldMigrationPO::getTableName, AvueFieldMigrationPO::getFormVersion,
                        AvueFieldMigrationPO::getChangeKind, AvueFieldMigrationPO::getOldField,
                        AvueFieldMigrationPO::getNewField, AvueFieldMigrationPO::getOldColumn,
                        AvueFieldMigrationPO::getNewColumn, AvueFieldMigrationPO::getOldType,
                        AvueFieldMigrationPO::getNewType, AvueFieldMigrationPO::getStatus,
                        AvueFieldMigrationPO::getCreateBy, AvueFieldMigrationPO::getCreateTime,
                        AvueFieldMigrationPO::getExecutedBy, AvueFieldMigrationPO::getExecutedAt)
                .eq(AvueFieldMigrationPO::getFormKey, formKey)
                .eq(AvueFieldMigrationPO::getDelFlag, NOT_DELETED)
                .orderByDesc(AvueFieldMigrationPO::getCreateTime);
        return AvueFieldMigrationConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int deletePendingByFormKey(String formKey) {
        LambdaUpdateWrapper<AvueFieldMigrationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueFieldMigrationPO::getFormKey, formKey)
                .eq(AvueFieldMigrationPO::getStatus, "pending")
                .eq(AvueFieldMigrationPO::getDelFlag, NOT_DELETED)
                .set(AvueFieldMigrationPO::getDelFlag, "1");
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean transition(Long id, String from, String to, String actor, java.time.LocalDateTime at) {
        LambdaUpdateWrapper<AvueFieldMigrationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueFieldMigrationPO::getId, id)
                .eq(AvueFieldMigrationPO::getStatus, from)
                .eq(AvueFieldMigrationPO::getDelFlag, NOT_DELETED)
                .set(AvueFieldMigrationPO::getStatus, to);
        // 执行/回滚都要留人留时间，审计口径一致
        if (at != null) {
            wrapper.set(AvueFieldMigrationPO::getExecutedBy, actor)
                    .set(AvueFieldMigrationPO::getExecutedAt, at);
        }
        return mapper.update(null, wrapper) > 0;
    }
}
