package org.flowengine.admin.application.community.service.impl;

import org.flowengine.common.satoken.utils.LoginHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.community.service.IPointsService;
import org.flowengine.admin.application.community.vo.PointsAccountVO;
import org.flowengine.admin.application.community.vo.PointsRecordVO;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.admin.domain.model.community.entity.PointsAccountEntity;
import org.flowengine.admin.domain.model.community.entity.PointsRecordEntity;
import org.flowengine.admin.domain.model.community.repository.PointsAccountRepository;
import org.flowengine.admin.domain.model.community.repository.PointsRecordRepository;
import org.flowengine.admin.infrastructure.community.mapper.PointsRecordMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import java.util.Map;

/**
 * 积分服务实现
 *
 * 余额模型：
 *   total_points     - 累计获得积分
 *   frozen_points    - 已发出悬赏但未结算的冻结积分
 *   available_points - 可用积分 = total - frozen
 *
 * 关键事务边界：积分账户扣减 + 流水插入必须在同一事务
 *
 * @author 陈伟华
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PointsServiceImpl implements IPointsService {

    private final PointsAccountRepository pointsAccountRepository;
    private final PointsRecordRepository pointsRecordRepository;
    private final SysUserMapper sysUserMapper;

    private static final Map<String, String> BIZ_TYPE_NAMES = new HashMap<>();
    static {
        BIZ_TYPE_NAMES.put(PointsRecordEntity.BIZ_REWARD_FREEZE, "悬赏冻结");
        BIZ_TYPE_NAMES.put(PointsRecordEntity.BIZ_REWARD_SETTLE, "悬赏结算");
        BIZ_TYPE_NAMES.put(PointsRecordEntity.BIZ_REWARD_REFUND, "悬赏退回");
        BIZ_TYPE_NAMES.put(PointsRecordEntity.BIZ_ANSWER_REWARD, "回答奖励");
        BIZ_TYPE_NAMES.put(PointsRecordEntity.BIZ_DAILY_SIGN, "每日签到");
        BIZ_TYPE_NAMES.put(PointsRecordEntity.BIZ_ADMIN_ADJUST, "管理员调整");
    }

    // ==================== 对外查询 ====================

    @Override
    public PointsAccountVO getMyAccount() {
        Long userId = LoginHelper.getUserId();
        return toAccountVO(getOrCreateAccount(userId));
    }

    @Override
    public IPage<PointsRecordVO> listMyRecords(int pageNo, int pageSize) {
        Long userId = LoginHelper.getUserId();
        Page<PointsRecordEntity> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<PointsRecordEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PointsRecordEntity::getUserId, userId)
               .orderByDesc(PointsRecordEntity::getCreateTime);
        // TODO: 需要在Repository中添加分页查询方法
        // 暂时使用Mapper，后续重构
        IPage<PointsRecordEntity> result = pointsRecordMapper.selectPage(page, wrapper);

        return result.convert(this::toRecordVO);
    }

    // ==================== 内部流水动作 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void freezeReward(Long userId, Long questionId, int points) {
        if (points <= 0) return;

        PointsAccountEntity account = getOrCreateAccount(userId);
        if (account.getAvailablePoints() < points) {
            throw new ServiceException("可用积分不足，无法发起 " + points + " 积分的悬赏");
        }

        int rows = pointsAccountRepository.freezePoints(userId, points, account.getVersion());
        if (rows == 0) {
            throw new ServiceException("悬赏冻结失败，请重试");
        }

        PointsAccountEntity after = pointsAccountRepository.findByUserId(userId)
            .orElseThrow(() -> new ServiceException("积分账户不存在"));
        recordFlow(userId, PointsRecordEntity.BIZ_REWARD_FREEZE, questionId, -points,
                after.getAvailablePoints() + points, after.getAvailablePoints(),
                "悬赏冻结 " + points + " 积分");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void settleReward(Long askerId, Long answererId, Long questionId, int points) {
        if (points <= 0) return;
        if (askerId == null || answererId == null) return;

        // 答主结算：答主账户 +points
        PointsAccountEntity answererAccount = getOrCreateAccount(answererId);
        int addRows = pointsAccountRepository.settleToAnswerer(answererId, points, answererAccount.getVersion());
        if (addRows == 0) {
            throw new ServiceException("答主积分结算失败");
        }
        PointsAccountEntity afterAnswerer = pointsAccountRepository.findByUserId(answererId)
            .orElseThrow(() -> new ServiceException("答主积分账户不存在"));
        recordFlow(answererId, PointsRecordEntity.BIZ_REWARD_SETTLE, questionId, points,
                afterAnswerer.getAvailablePoints() - points, afterAnswerer.getAvailablePoints(),
                "采纳答案获得 " + points + " 积分悬赏");

        // 提问者：解冻（frozen 减少、total 减少，但 available 不变）
        // 仅在 asker != answerer 时执行（自答自赏场景跳过）
        if (!askerId.equals(answererId)) {
            PointsAccountEntity askerAccount = getOrCreateAccount(askerId);
            int unfreezeRows = pointsAccountRepository.unfreezeAndDeduct(askerId, points, askerAccount.getVersion());
            if (unfreezeRows == 0) {
                throw new ServiceException("提问者悬赏解冻失败");
            }
            // 不写流水（总额已扣，只是 frozen -> 0 转移给答主）；也可以写一笔 REFUND 流水供追溯
            recordFlow(askerId, PointsRecordEntity.BIZ_REWARD_REFUND, questionId, 0,
                    askerAccount.getAvailablePoints(), askerAccount.getAvailablePoints(),
                    "悬赏 " + points + " 积分已结算给答主");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refundReward(Long askerId, Long questionId, int points) {
        if (points <= 0) return;

        PointsAccountEntity account = getOrCreateAccount(askerId);
        // 退冻结：frozen 减少、total 减少，available 不变
        int rows = pointsAccountRepository.unfreezeAndDeduct(askerId, points, account.getVersion());
        if (rows == 0) {
            // 余额不足就忽略（极端情况下冻结被清空过），不抛异常阻断主流程
            log.warn("提问者 {} 悬赏解冻失败，questionId={}, points={}", askerId, questionId, points);
            return;
        }
        recordFlow(askerId, PointsRecordEntity.BIZ_REWARD_REFUND, questionId, 0,
                account.getAvailablePoints(), account.getAvailablePoints(),
                "问题删除/撤回，悬赏 " + points + " 积分已退回");
    }

    // ==================== 辅助方法 ====================

    /**
     * 获取或创建账户（自动建账户，确保有行可更新）
     */
    private PointsAccountEntity getOrCreateAccount(Long userId) {
        if (userId == null) {
            throw new ServiceException("无法获取当前登录用户，请退出后重新登录");
        }

        var account = pointsAccountRepository.findByUserId(userId);
        if (account.isPresent()) {
            return account.get();
        }

        // 只查询社区展示需要的基础字段，避免 SysUserEntity 的历史扩展字段与当前表结构不一致。
        SysUserEntity user = sysUserMapper.selectCommunityProfileById(userId);
        if (user == null) {
            throw new ServiceException("当前登录用户不存在或已被删除");
        }

        // 使用显式 SQL 写入 user_id，并通过 ON CONFLICT 处理页面并行初始化账户的竞争。
        pointsAccountRepository.insertIfAbsent(IdWorker.getId(), userId, user.getUserName(), "default");
        account = pointsAccountRepository.findByUserId(userId);
        if (account.isEmpty()) {
            throw new ServiceException("积分账户初始化失败，请稍后重试");
        }
        return account.get();
    }

    private void recordFlow(Long userId, String bizType, Long refId, int delta,
                            int beforePoints, int afterPoints, String remark) {
        PointsRecordEntity record = new PointsRecordEntity()
                .setUserId(userId)
                .setBizType(bizType)
                .setRefId(refId)
                .setDelta(delta)
                .setBeforePoints(beforePoints)
                .setAfterPoints(afterPoints)
                .setRemark(remark)
                .setDelFlag("0")
                .setTenantCode("default")
                .setCreateTime(LocalDateTime.now())
                .setUpdateTime(LocalDateTime.now());
        pointsRecordRepository.save(record);
    }

    /**
     * Entity → VO 转换：屏蔽 version / delFlag / tenantCode 等持久化字段，
     * 仅向调用方暴露查询关心的积分数据。
     */
    private PointsAccountVO toAccountVO(PointsAccountEntity entity) {
        if (entity == null) return null;
        PointsAccountVO vo = new PointsAccountVO();
        vo.setId(entity.getId());
        vo.setUserId(entity.getUserId());
        vo.setUserName(entity.getUserName());
        vo.setTotalPoints(entity.getTotalPoints());
        vo.setFrozenPoints(entity.getFrozenPoints());
        vo.setAvailablePoints(entity.getAvailablePoints());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private PointsRecordVO toRecordVO(PointsRecordEntity entity) {
        if (entity == null) return null;
        PointsRecordVO vo = new PointsRecordVO();
        vo.setId(entity.getId());
        vo.setUserId(entity.getUserId());
        vo.setBizType(entity.getBizType());
        vo.setBizTypeName(BIZ_TYPE_NAMES.getOrDefault(entity.getBizType(), entity.getBizType()));
        vo.setRefId(entity.getRefId());
        vo.setDelta(entity.getDelta());
        vo.setBeforePoints(entity.getBeforePoints());
        vo.setAfterPoints(entity.getAfterPoints());
        vo.setRemark(entity.getRemark());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }
}