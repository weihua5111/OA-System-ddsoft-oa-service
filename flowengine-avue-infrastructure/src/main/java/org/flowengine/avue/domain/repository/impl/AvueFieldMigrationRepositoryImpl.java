package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.avue.domain.model.entity.AvueFieldMigration;
import org.flowengine.avue.domain.repository.AvueFieldMigrationRepository;
import org.flowengine.infrastructure.avue.mapper.AvueFieldMigrationMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261003-chenweihua：G1 迁移执行记录仓储实现
 * <p>
 * 口径对齐同模块仓储：LambdaWrapper 全参数化 + 显式逻辑删除条件。
 * 历史列表不返回 forward_sql/rollback_sql 之外的大字段——这里两者都是审计本体，
 * 列表查询直接裁剪掉脚本正文，避免每行带几 KB SQL 文本拖慢列表页。
 */
@RequiredArgsConstructor
@Repository
public class AvueFieldMigrationRepositoryImpl implements AvueFieldMigrationRepository {

    private static final String NOT_DELETED = "0";

    private final AvueFieldMigrationMapper mapper;

    @Override
    public int insert(AvueFieldMigration entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(AvueFieldMigration entity) {
        return mapper.updateById(entity);
    }

    @Override
    public AvueFieldMigration selectById(Long id) {
        LambdaQueryWrapper<AvueFieldMigration> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AvueFieldMigration::getId, id).eq(AvueFieldMigration::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<AvueFieldMigration> selectByFormKey(String formKey) {
        LambdaQueryWrapper<AvueFieldMigration> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(AvueFieldMigration::getId, AvueFieldMigration::getFormKey,
                        AvueFieldMigration::getTableName, AvueFieldMigration::getFormVersion,
                        AvueFieldMigration::getChangeKind, AvueFieldMigration::getOldField,
                        AvueFieldMigration::getNewField, AvueFieldMigration::getOldColumn,
                        AvueFieldMigration::getNewColumn, AvueFieldMigration::getOldType,
                        AvueFieldMigration::getNewType, AvueFieldMigration::getStatus,
                        AvueFieldMigration::getCreateBy, AvueFieldMigration::getCreateTime,
                        AvueFieldMigration::getExecutedBy, AvueFieldMigration::getExecutedAt)
                .eq(AvueFieldMigration::getFormKey, formKey)
                .eq(AvueFieldMigration::getDelFlag, NOT_DELETED)
                .orderByDesc(AvueFieldMigration::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public int deletePendingByFormKey(String formKey) {
        LambdaUpdateWrapper<AvueFieldMigration> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueFieldMigration::getFormKey, formKey)
                .eq(AvueFieldMigration::getStatus, "pending")
                .eq(AvueFieldMigration::getDelFlag, NOT_DELETED)
                .set(AvueFieldMigration::getDelFlag, "1");
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean transition(Long id, String from, String to, String actor, java.time.LocalDateTime at) {
        LambdaUpdateWrapper<AvueFieldMigration> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueFieldMigration::getId, id)
                .eq(AvueFieldMigration::getStatus, from)
                .eq(AvueFieldMigration::getDelFlag, NOT_DELETED)
                .set(AvueFieldMigration::getStatus, to);
        // 执行/回滚都要留人留时间，审计口径一致
        if (at != null) {
            wrapper.set(AvueFieldMigration::getExecutedBy, actor)
                    .set(AvueFieldMigration::getExecutedAt, at);
        }
        return mapper.update(null, wrapper) > 0;
    }
}
