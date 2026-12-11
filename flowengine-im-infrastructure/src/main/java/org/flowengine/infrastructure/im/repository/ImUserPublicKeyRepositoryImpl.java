package org.flowengine.infrastructure.im.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.im.domain.model.value.ImUserPublicKey;
import org.flowengine.im.domain.repository.ImUserPublicKeyRepository;
import org.flowengine.infrastructure.im.mapper.ImUserPublicKeyMapper;
import org.flowengine.infrastructure.im.po.ImUserPublicKeyPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * IM 用户公钥适配器（PostgreSQL / MyBatis → im_user_public_key）。
 *
 * <p>20261212 R6-7：自 ImCloudSyncService 的 Mapper 直连原样平移，
 * 租户口径、upsert 语义与 preInsert 缺省零改动。</p>
 */
@Repository
@RequiredArgsConstructor
public class ImUserPublicKeyRepositoryImpl implements ImUserPublicKeyRepository {

    private final ImUserPublicKeyMapper userPublicKeyMapper;

    /**
     * upsert 公钥（原 ImCloudSyncService.savePublicKey 的写路径，逐字平移）。
     *
     * <p>：原实现把公钥塞进 im_sync_record 的 device_id、
     * 密钥类型塞进 sync_status，让「同步记录」和「用户公钥」两种语义混写同一张表，
     * 读回来的真实同步记录里会夹着公钥行。现按语义拆回各自的表。</p>
     *
     * <p>upsert：同一租户下的同一 user_id 命中已有行就更新，否则插入。</p>
     *
     * <p>：V20261017_05 已把唯一约束从 UNIQUE(user_id) 放宽为
     * UNIQUE(tenant_id, user_id)，但这里三处查询仍只按 user_id 过滤，两者口径不一致：
     * 同名 user_id 在两个租户下各有一行时，selectOne 会命中 2 行抛 TooManyResultsException。
     * 之所以有登录态时没暴露，是因为 MP 租户拦截器会自动补 tenant_id 条件；
     * 但无登录态场景下非 strict-tables 会被 ignoreTable 放行、拦截器不补条件，
     * 正好落在最不该出错的地方露出来。显式加租户条件，查询口径与唯一约束保持一致。</p>
     */
    @Override
    public void upsertPublicKey(String userId, String publicKey, Boolean enabled) {
        // 为什么只按 user_id + tenant_id 查、不加 is_deleted = 0：
        // 唯一约束建在这两列上而不含 is_deleted，若把逻辑删除的旧行过滤掉，
        // 后面走插入就会撞唯一键，报 duplicate key。
        ImUserPublicKeyPO po = userPublicKeyMapper.selectOne(
                new LambdaQueryWrapper<ImUserPublicKeyPO>()
                        .eq(ImUserPublicKeyPO::getUserId, userId)
                        .eq(ImUserPublicKeyPO::getTenantId, currentTenantId()));
        if (po == null) {
            po = new ImUserPublicKeyPO();
            po.setUserId(userId);
            po.setPublicKey(publicKey);
            po.setIsActive(enabled);
            // tenant_id 是 NOT NULL，必须显式赋值：
            // 实体里已含该列时租户拦截器按 ignoreInsert 约定放行，不再兜底追加
            po.setTenantId(currentTenantId());
            po.preInsert();
            userPublicKeyMapper.insert(po);
            return;
        }
        // 已有行则原地更新，避免重复保存产生重复行
        po.setPublicKey(publicKey);
        if (enabled != null) {
            po.setIsActive(enabled);
        }
        po.setIsDeleted(0);
        po.setUpdateTime(LocalDateTime.now());
        userPublicKeyMapper.updateById(po);
    }

    @Override
    public ImUserPublicKey findByUserId(String userId) {
        return toValue(userPublicKeyMapper.selectOne(
                new LambdaQueryWrapper<ImUserPublicKeyPO>()
                        .eq(ImUserPublicKeyPO::getUserId, userId)
                        .eq(ImUserPublicKeyPO::getTenantId, currentTenantId())));
    }

    @Override
    public List<ImUserPublicKey> findByUserIds(List<String> userIds) {
        return userPublicKeyMapper.selectList(new LambdaQueryWrapper<ImUserPublicKeyPO>()
                        .in(ImUserPublicKeyPO::getUserId, userIds)
                        .eq(ImUserPublicKeyPO::getTenantId, currentTenantId()))
                .stream()
                .map(this::toValue)
                .toList();
    }

    private ImUserPublicKey toValue(ImUserPublicKeyPO po) {
        if (po == null) {
            return null;
        }
        return new ImUserPublicKey(po.getUserId(), po.getPublicKey(), po.getIsActive());
    }

    /**
     * 取当前租户编号：优先登录态租户，无登录态时兜底到默认租户。
     *
     * <p>：与 PlusTenantLineHandler.getTenantId 的兜底口径保持一致，
     * 否则实体显式写入的租户与拦截器追加的租户可能不是同一个，查询随即查不到自己刚写的数据。</p>
     *
     * <p>：这段兜底逻辑原本在 ImCloudSyncService 里私有一份，后来 IM 的群成员、
     * 监控关系也各自需要同样口径，已抽到
     * {@code TenantHelper.getTenantIdOrDefault()} 统一提供，避免第三份复制粘贴。</p>
     */
    private String currentTenantId() {
        return TenantHelper.getTenantIdOrDefault();
    }
}