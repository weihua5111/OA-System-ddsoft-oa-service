package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImSyncDevice;
import org.flowengine.im.domain.repository.ImSyncDeviceRepository;
import org.flowengine.im.infrastructure.mapper.ImSyncDeviceMapper;
import org.flowengine.im.infrastructure.persistence.po.ImSyncDevicePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Synchronization device repository implementation
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImSyncDeviceRepositoryImpl implements ImSyncDeviceRepository {

    private final ImSyncDeviceMapper mapper;

    @Override
    public ImSyncDevice save(ImSyncDevice device) {
        ImSyncDevicePO po = ImSyncDevicePO.fromDomain(device);
        if (device.getId() == null) {
            ImSyncDevicePO existing = mapper.selectByDeviceId(device.getDeviceId());
            if (existing != null) {
                po.setId(existing.getId());
                po.preUpdate();
                mapper.updateById(po);
            } else {
                po.preInsert();
                mapper.insert(po);
            }
        } else {
            po.preUpdate();
            mapper.updateById(po);
        }
        return po.toDomain();
    }

    @Override
    public Optional<ImSyncDevice> findByDeviceId(String deviceId) {
        ImSyncDevicePO po = mapper.selectByDeviceId(deviceId);
        return Optional.ofNullable(po).map(ImSyncDevicePO::toDomain);
    }

    @Override
    public List<ImSyncDevice> findByUserId(Long userId) {
        return mapper.selectByUserId(userId).stream()
                .map(ImSyncDevicePO::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<ImSyncDevice> findByUserIdAndDeviceId(Long userId, String deviceId) {
        ImSyncDevicePO po = mapper.selectByUserIdAndDeviceId(userId, deviceId);
        return Optional.ofNullable(po).map(ImSyncDevicePO::toDomain);
    }

    @Override
    public void updateHeartbeat(String deviceId) {
        mapper.updateHeartbeat(deviceId);
    }

    @Override
    public void markOffline(String deviceId) {
        mapper.markOffline(deviceId);
    }

    @Override
    public void deleteByDeviceId(String deviceId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ImSyncDevicePO>();
        wrapper.eq(ImSyncDevicePO::getDeviceId, deviceId);
        mapper.delete(wrapper);
    }

    @Override
    public int countOnlineByUserId(Long userId) {
        return mapper.countOnlineByUserId(userId);
    }

    @Override
    public void markAllOffline(Long userId) {
        mapper.markAllOffline(userId);
    }
}
