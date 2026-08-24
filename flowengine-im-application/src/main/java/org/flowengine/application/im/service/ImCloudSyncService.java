package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.application.dto.CloudSyncRequestDTO;
import org.flowengine.im.application.dto.CloudSyncResponseDTO;
import org.flowengine.im.application.dto.UserPublicKeyDTO;
import org.flowengine.infrastructure.im.mapper.ImSyncRecordMapper;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * IM云同步服务 (org.flowengine.application.im)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImCloudSyncService {

    private final ImSyncRecordMapper syncRecordMapper;

    /**
     * 保存用户公钥
     */
    public UserPublicKeyDTO savePublicKey(UserPublicKeyDTO dto) {
        ImSyncRecordPO po = new ImSyncRecordPO();
        po.setUserId(Long.parseLong(dto.getUserId()));
        po.setDeviceId(dto.getPublicKey());
        po.setSyncStatus(String.valueOf(dto.getKeyType()));
        po.preInsert();
        syncRecordMapper.insert(po);
        return dto;
    }

    /**
     * 获取用户公钥
     */
    public UserPublicKeyDTO getPublicKey(String userId) {
        ImSyncRecordPO po = syncRecordMapper.selectPublicKeyByUserId(userId);
        if (po == null) {
            return null;
        }
        UserPublicKeyDTO dto = new UserPublicKeyDTO();
        dto.setUserId(String.valueOf(po.getUserId()));
        dto.setPublicKey(po.getDeviceId());
        dto.setKeyType(po.getSyncStatus() != null ? Integer.parseInt(po.getSyncStatus()) : null);
        return dto;
    }

    /**
     * 批量获取用户公钥
     */
    public List<UserPublicKeyDTO> getPublicKeys(List<String> userIds) {
        List<ImSyncRecordPO> list = syncRecordMapper.selectPublicKeysByUserIds(userIds);
        return list.stream().map(po -> {
            UserPublicKeyDTO dto = new UserPublicKeyDTO();
            dto.setUserId(String.valueOf(po.getUserId()));
            dto.setPublicKey(po.getDeviceId());
            dto.setKeyType(po.getSyncStatus() != null ? Integer.parseInt(po.getSyncStatus()) : null);
            return dto;
        }).toList();
    }

    /**
     * 云同步
     */
    public CloudSyncResponseDTO sync(CloudSyncRequestDTO request) {
        log.info("[CloudSync] 同步请求: userId={}, deviceId={}, sessionId={}",
                request.getUserId(), request.getDeviceId(), request.getSessionId());
        return CloudSyncResponseDTO.success(List.of(), 0, 0, request.getLastMsgId());
    }

    /**
     * 获取同步会话列表
     */
    public List<ImSyncRecordPO> getSyncSessions(String userId) {
        return syncRecordMapper.selectByUserId(Long.parseLong(userId));
    }

    /**
     * 删除同步记录
     */
    public void deleteSyncRecord(String userId, String deviceId) {
        syncRecordMapper.deleteByUserIdAndDeviceId(userId, deviceId);
    }
}
