package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImSyncRecord;
import org.flowengine.im.domain.repository.ImSyncRecordRepository;
import org.flowengine.infrastructure.im.mapper.ImSyncRecordMapper;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Synchronization record repository implementation
 *
 * <p>2026-12-13 第二十波 im9 修复登记：12-09 归位批（f11c4a012）按「实现类零外部引用」
 * 删除了本类旧包版本，但 ImSyncApplicationServiceImpl 注入的是端口接口本身，删除后
 * ImSyncRecordRepository 在全仓无任何实现 Bean；因 application.yml 开着
 * spring.main.lazy-initialization: true，缺 Bean 不在启动期暴露，而是首次命中
 * /fe/im/sync/* 时抛 UnsatisfiedDependencyException。本类按被删版本逐字平移，
 * 仅把 Mapper/PO 引用切到归位后仍在用的 org.flowengine.infrastructure.im 套系
 * （两套 PO 字段集 11/11 对齐、fromDomain/toDomain/preInsert/preUpdate 同名同语义）。</p>
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImSyncRecordRepositoryImpl implements ImSyncRecordRepository {

    private final ImSyncRecordMapper mapper;

    @Override
    public ImSyncRecord save(ImSyncRecord record) {
        ImSyncRecordPO po = ImSyncRecordPO.fromDomain(record);
        if (record.getSyncId() == null) {
            po.preInsert();
            mapper.insert(po);
        } else {
            po.preUpdate();
            mapper.updateById(po);
        }
        return po.toDomain();
    }

    @Override
    public Optional<ImSyncRecord> findById(Long syncId) {
        ImSyncRecordPO po = mapper.selectById(syncId);
        return Optional.ofNullable(po).map(ImSyncRecordPO::toDomain);
    }

    @Override
    public Optional<ImSyncRecord> findLatestByUserIdAndDeviceId(Long userId, String deviceId) {
        ImSyncRecordPO po = mapper.selectLatestByUserIdAndDeviceId(userId, deviceId);
        return Optional.ofNullable(po).map(ImSyncRecordPO::toDomain);
    }

    @Override
    public List<ImSyncRecord> findByUserId(Long userId) {
        return mapper.selectByUserId(userId).stream()
                .map(ImSyncRecordPO::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ImSyncRecord> findByUserIdAndSyncType(Long userId, String syncType) {
        return mapper.selectByUserIdAndSyncType(userId, syncType).stream()
                .map(ImSyncRecordPO::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ImSyncRecord> findByUserIdAndDeviceId(Long userId, String deviceId) {
        return mapper.selectByUserIdAndDeviceId(userId, deviceId).stream()
                .map(ImSyncRecordPO::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(Long syncId) {
        mapper.deleteById(syncId);
    }

    @Override
    public void deleteByUserIdAndDeviceId(String userId, String deviceId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        Long numericUserId;
        try {
            numericUserId = Long.valueOf(userId.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("同步记录用户ID非法: " + userId, e);
        }
        mapper.deleteByUserIdAndDeviceId(numericUserId, deviceId);
    }

    @Override
    public int deleteOldRecords(int retentionDays) {
        return mapper.deleteOldRecords(retentionDays);
    }
}
