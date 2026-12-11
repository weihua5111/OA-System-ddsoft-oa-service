package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.application.dto.CloudSyncRequestDTO;
import org.flowengine.im.application.dto.CloudSyncResponseDTO;
import org.flowengine.im.application.dto.UserPublicKeyDTO;
import org.flowengine.im.domain.model.value.ImUserPublicKey;
import org.flowengine.im.domain.repository.ImUserPublicKeyRepository;
import org.flowengine.infrastructure.im.mapper.ImSyncRecordMapper;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * IM云同步服务 (org.flowengine.application.im)
 *
 * <p>20261212 R6-7：公钥读写改注入 domain 端口 ImUserPublicKeyRepository，
 * 租户口径与 upsert 语义原样平移至 ImUserPublicKeyRepositoryImpl，零改动。
 * 同步记录侧保留 Mapper 直连：getSyncSessions 把 ImSyncRecordPO 直接作为 REST
 * 响应返回给 api 面，domain 无 api 依赖、PO 不得进端口（§2.6），留待后续批次
 * 连同 PO 响应面一起处理；deleteSyncRecord 与其同数据区一并保留。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImCloudSyncService {

    private final ImSyncRecordMapper syncRecordMapper;

    private final ImUserPublicKeyRepository publicKeyRepository;

    /**
     * 保存用户公钥（写入 im_user_public_key）。
     *
     * <p>upsert 与租户口径的完整说明见 ImUserPublicKeyRepositoryImpl#upsertPublicKey
     * （R6-7 自本类原样平移）。两个分支都返回入参 DTO 原实例，口径不变。</p>
     */
    public UserPublicKeyDTO savePublicKey(UserPublicKeyDTO dto) {
        publicKeyRepository.upsertPublicKey(dto.getUserId(), dto.getPublicKey(), dto.getEnabled());
        return dto;
    }

    /**
     * 获取用户公钥
     */
    public UserPublicKeyDTO getPublicKey(String userId) {
        return toPublicKeyDTO(publicKeyRepository.findByUserId(userId));
    }

    /**
     * 批量获取用户公钥
     */
    public List<UserPublicKeyDTO> getPublicKeys(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return publicKeyRepository.findByUserIds(userIds)
                .stream()
                .map(this::toPublicKeyDTO)
                .toList();
    }

    private UserPublicKeyDTO toPublicKeyDTO(ImUserPublicKey key) {
        if (key == null) {
            return null;
        }
        UserPublicKeyDTO dto = new UserPublicKeyDTO();
        dto.setUserId(key.userId());
        dto.setPublicKey(key.publicKey());
        dto.setEnabled(key.isActive());
        // 原 keyType 已随 DTO 一起删除：表里没有该列，也没有真实需求，保留只会是恒 null 的噪声
        return dto;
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
     *
     * <p>：本表回归「只存同步记录」的单一语义，故此处不再需要
     * 过滤掉公钥行——公钥已不再写入 im_sync_record。</p>
     *
     * <p>20261212 R6-7 保留 Mapper 直连：ImSyncRecordPO 直接作为 REST 响应返回，
     * PO 属 api 响应面，domain 无 api 依赖、不得进端口（§2.6）。</p>
     */
    public List<ImSyncRecordPO> getSyncSessions(String userId) {
        return syncRecordMapper.selectByUserId(Long.parseLong(userId));
    }

    /**
     * 删除同步记录
     *
     * <p>20261212 R6-7 保留 Mapper 直连：与 getSyncSessions 同数据区，
     * 留待 PO 响应面处理时一并端口化。</p>
     */
    public void deleteSyncRecord(String userId, String deviceId) {
        syncRecordMapper.deleteByUserIdAndDeviceId(userId, deviceId);
    }
}