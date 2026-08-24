package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImSyncRecord;
import org.flowengine.im.domain.repository.ImSyncRecordRepository;
import org.flowengine.im.infrastructure.mapper.ImSyncRecordMapper;
import org.flowengine.im.infrastructure.persistence.po.ImSyncRecordPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Synchronization record repository implementation
 *
 * @author 陈伟华
 * @date 2026-05-10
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
    public int deleteOldRecords(int retentionDays) {
        return mapper.deleteOldRecords(retentionDays);
    }
}
