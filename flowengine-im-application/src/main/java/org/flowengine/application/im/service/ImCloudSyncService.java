package org.flowengine.application.im.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.im.application.dto.CloudSyncRequestDTO;
import org.flowengine.im.application.dto.CloudSyncResponseDTO;
import org.flowengine.im.application.dto.UserPublicKeyDTO;
import org.flowengine.infrastructure.im.mapper.ImSyncRecordMapper;
import org.flowengine.infrastructure.im.mapper.ImUserPublicKeyMapper;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;
import org.flowengine.infrastructure.im.po.ImUserPublicKeyPO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * IM云同步服务 (org.flowengine.application.im)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImCloudSyncService {

    private final ImSyncRecordMapper syncRecordMapper;

    private final ImUserPublicKeyMapper userPublicKeyMapper;

    /**
     * 保存用户公钥（写入 im_user_public_key）。
     *
     * <p>20261016-chenweihua：原实现把公钥塞进 im_sync_record 的 device_id、
     * 密钥类型塞进 sync_status，让「同步记录」和「用户公钥」两种语义混写同一张表，
     * 读回来的真实同步记录里会夹着公钥行。现按语义拆回各自的表。</p>
     *
     * <p>upsert：同一租户下的同一 user_id 命中已有行就更新，否则插入。</p>
     *
     * <p>20261017-chenweihua-修正：V20261017_05 已把唯一约束从 UNIQUE(user_id) 放宽为
     * UNIQUE(tenant_id, user_id)，但这里三处查询仍只按 user_id 过滤，两者口径不一致：
     * 同名 user_id 在两个租户下各有一行时，selectOne 会命中 2 行抛 TooManyResultsException。
     * 之所以有登录态时没暴露，是因为 MP 租户拦截器会自动补 tenant_id 条件；
     * 但无登录态场景下非 strict-tables 会被 ignoreTable 放行、拦截器不补条件，
     * 正好落在最不该出错的地方露出来。显式加租户条件，查询口径与唯一约束保持一致。
     */
    public UserPublicKeyDTO savePublicKey(UserPublicKeyDTO dto) {
        // 为什么只按 user_id + tenant_id 查、不加 is_deleted = 0：
        // 唯一约束建在这两列上而不含 is_deleted，若把逻辑删除的旧行过滤掉，
        // 后面走插入就会撞唯一键，报 duplicate key。
        ImUserPublicKeyPO po = userPublicKeyMapper.selectOne(
                new LambdaQueryWrapper<ImUserPublicKeyPO>()
                        .eq(ImUserPublicKeyPO::getUserId, dto.getUserId())
                        .eq(ImUserPublicKeyPO::getTenantId, currentTenantId()));
        if (po == null) {
            po = new ImUserPublicKeyPO();
            po.setUserId(dto.getUserId());
            po.setPublicKey(dto.getPublicKey());
            po.setIsActive(dto.getEnabled());
            // tenant_id 是 NOT NULL，必须显式赋值：
            // 实体里已含该列时租户拦截器按 ignoreInsert 约定放行，不再兜底追加
            po.setTenantId(currentTenantId());
            po.preInsert();
            userPublicKeyMapper.insert(po);
            return dto;
        }
        // 已有行则原地更新，避免重复保存产生重复行
        po.setPublicKey(dto.getPublicKey());
        if (dto.getEnabled() != null) {
            po.setIsActive(dto.getEnabled());
        }
        po.setIsDeleted(0);
        po.setUpdateTime(LocalDateTime.now());
        userPublicKeyMapper.updateById(po);
        return dto;
    }

    /**
     * 获取用户公钥
     */
    public UserPublicKeyDTO getPublicKey(String userId) {
        return toPublicKeyDTO(userPublicKeyMapper.selectOne(
                new LambdaQueryWrapper<ImUserPublicKeyPO>()
                        .eq(ImUserPublicKeyPO::getUserId, userId)
                        .eq(ImUserPublicKeyPO::getTenantId, currentTenantId())));
    }

    /**
     * 批量获取用户公钥
     */
    public List<UserPublicKeyDTO> getPublicKeys(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        return userPublicKeyMapper.selectList(new LambdaQueryWrapper<ImUserPublicKeyPO>()
                        .in(ImUserPublicKeyPO::getUserId, userIds)
                        .eq(ImUserPublicKeyPO::getTenantId, currentTenantId()))
                .stream()
                .map(this::toPublicKeyDTO)
                .toList();
    }

    private UserPublicKeyDTO toPublicKeyDTO(ImUserPublicKeyPO po) {
        if (po == null) {
            return null;
        }
        UserPublicKeyDTO dto = new UserPublicKeyDTO();
        dto.setUserId(po.getUserId());
        dto.setPublicKey(po.getPublicKey());
        dto.setEnabled(po.getIsActive());
        // 原 keyType 已随 DTO 一起删除：表里没有该列，也没有真实需求，保留只会是恒 null 的噪声
        return dto;
    }

    /**
     * 取当前租户编号：优先登录态租户，无登录态时兜底到默认租户。
     *
     * <p>20261016-chenweihua：与 PlusTenantLineHandler.getTenantId 的兜底口径保持一致，
     * 否则实体显式写入的租户与拦截器追加的租户可能不是同一个，查询随即查不到自己刚写的数据。</p>
     */
    private String currentTenantId() {
        String tenantId = TenantHelper.getTenantId();
        if (StringUtils.isBlank(tenantId)) {
            // 读的是同一份配置项（tenant.default-tenant-id），不另立常量，
            // 免得多租户部署改环境变量时这里漏改
            tenantId = SpringUtils.getProperty("tenant.default-tenant-id", "000000");
        }
        return tenantId;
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
     * <p>20261016-chenweihua：本表回归「只存同步记录」的单一语义，故此处不再需要
     * 过滤掉公钥行——公钥已不再写入 im_sync_record。</p>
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
