package org.flowengine.app.web.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.entity.EcUserLock;
import org.flowengine.app.web.domain.vo.EcUserLockVo;
import org.flowengine.app.web.mapper.EcUserLockMapper;
import org.flowengine.app.web.service.IEcUserLockService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 用户锁屏服务实现
 * <p>密码以 BCrypt 哈希入库（04 手册硬约束），接口永不回显哈希；
 * 连续失败达到阈值后临时锁定校验，抵御在线暴力破解。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EcUserLockServiceImpl extends ServiceImpl<EcUserLockMapper, EcUserLock>
        implements IEcUserLockService {

    /** 连续失败达到该次数后进入锁定期 */
    private static final int MAX_FAIL_COUNT = 5;

    /** 锁定期时长 */
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    @Override
    public EcUserLockVo getStatus() {
        EcUserLock entity = selectByCurrentUser();
        EcUserLockVo vo = new EcUserLockVo();
        // 无记录 = 从未设置锁屏，返回未锁而未设密码，而非报错
        vo.setIsLock(entity != null && Integer.valueOf(1).equals(entity.getIsLock()));
        vo.setHasPassword(entity != null && entity.getPasswordHash() != null
                && !entity.getPasswordHash().isBlank());
        return vo;
    }

    @Override
    public boolean setPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new ServiceException("锁屏密码不能为空");
        }
        Long userId = LoginHelper.getUserId();
        EcUserLock entity = selectByCurrentUser();
        String hash = BCrypt.hashpw(password);
        if (entity == null) {
            EcUserLock created = new EcUserLock();
            created.setUserId(userId);
            created.setPasswordHash(hash);
            created.setIsLock(0);
            created.setFailCount(0);
            created.setCreateTime(LocalDateTime.now());
            created.setUpdateTime(LocalDateTime.now());
            return baseMapper.insert(created) > 0;
        }
        entity.setPasswordHash(hash);
        // 换密码视为风控重置
        entity.setFailCount(0);
        entity.setLastFailTime(null);
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean verify(String password) {
        EcUserLock entity = selectByCurrentUser();
        if (entity == null || entity.getPasswordHash() == null || entity.getPasswordHash().isBlank()) {
            // 未设密码时不视为锁屏，前端可直接解锁
            return true;
        }
        if (isCoolingDown(entity)) {
            log.warn("锁屏校验被拒：用户 {} 连续失败达阈值，处于锁定期", entity.getUserId());
            return false;
        }
        if (password == null || !BCrypt.checkpw(password, entity.getPasswordHash())) {
            entity.setFailCount((entity.getFailCount() == null ? 0 : entity.getFailCount()) + 1);
            entity.setLastFailTime(LocalDateTime.now());
            baseMapper.updateById(entity);
            return false;
        }
        if (Integer.valueOf(0).equals(entity.getFailCount())) {
            return true;
        }
        // 校验通过清空失败计数
        entity.setFailCount(0);
        entity.setLastFailTime(null);
        baseMapper.updateById(entity);
        return true;
    }

    @Override
    public boolean setLock(boolean isLock) {
        Long userId = LoginHelper.getUserId();
        EcUserLock entity = selectByCurrentUser();
        if (entity == null) {
            // 未设密码也允许切换锁屏态（仅锁定当前会话显示），但不能解锁他人设过的锁
            EcUserLock created = new EcUserLock();
            created.setUserId(userId);
            created.setIsLock(isLock ? 1 : 0);
            created.setFailCount(0);
            return baseMapper.insert(created) > 0;
        }
        entity.setIsLock(isLock ? 1 : 0);
            entity.setUpdateTime(LocalDateTime.now());
        return baseMapper.updateById(entity) > 0;
    }

    /** 失败达阈值且距最近失败未满锁定期时，拒绝继续校验 */
    private boolean isCoolingDown(EcUserLock entity) {
        if (entity.getFailCount() == null || entity.getFailCount() < MAX_FAIL_COUNT) {
            return false;
        }
        if (entity.getLastFailTime() == null) {
            return false;
        }
        return Duration.between(entity.getLastFailTime(), LocalDateTime.now()).compareTo(LOCK_DURATION) < 0;
    }

    private EcUserLock selectByCurrentUser() {
        Long userId = LoginHelper.getUserId();
        return baseMapper.selectOne(new LambdaQueryWrapper<EcUserLock>()
                .eq(EcUserLock::getUserId, userId)
                .last("LIMIT 1"));
    }
}
