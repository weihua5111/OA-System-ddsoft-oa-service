package org.flowengine.community.application.community.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.community.dto.PointsAccountVO;
import org.flowengine.community.application.community.dto.PointsRecordVO;
import org.flowengine.community.infrastructure.community.mapper.PointsAccountMapper;
import org.flowengine.community.infrastructure.community.mapper.PointsRecordMapper;
import org.flowengine.community.infrastructure.community.persistence.PointsAccountPO;
import org.flowengine.community.infrastructure.community.persistence.PointsRecordPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 积分系统业务服务
 *
 * <p>对外提供账户查询/流水查询；对外业务方法（冻结/结算/退还/发放/扣回）由 Service 间调用完成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PointsService {

    private final PointsAccountMapper pointsAccountMapper;
    private final PointsRecordMapper pointsRecordMapper;

    // ==================== 查询 ====================

    public PointsAccountVO getAccount(Long userId) {
        PointsAccountPO po = pointsAccountMapper.selectOne(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, userId));
        if (po == null) {
            PointsAccountVO vo = new PointsAccountVO();
            vo.setUserId(userId);
            vo.setTotalPoints(0);
            vo.setFrozenPoints(0);
            vo.setAvailablePoints(0);
            return vo;
        }
        return toAccountVO(po);
    }

    public Map<String, Object> pageRecords(Long userId, int pageNo, int pageSize) {
        int offset = Math.max(0, (pageNo - 1) * pageSize);
        List<Map<String, Object>> list = pointsRecordMapper.selectByUserId(userId, offset, pageSize);
        int total = pointsRecordMapper.countByUserId(userId);
        for (Map<String, Object> m : list) {
            m.put("bizTypeName", toBizName((String) m.get("biz_type")));
        }
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        return result;
    }

    // ==================== 写入（事务） ====================

    /**
     * 提问者悬赏冻结积分：
     *  1. 校验可用积分
     *  2. 扣减可用、加冻结
     *  3. 写 REWARD_FREEZE 流水
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean freezeReward(Long userId, Long questionId, int amount, String userName) {
        if (amount <= 0) return true;
        ensureAccount(userId, userName);
        int affected = pointsAccountMapper.freezePoints(userId, amount);
        if (affected == 0) {
            throw new IllegalStateException("积分不足，无法悬赏 " + amount + " 积分");
        }
        PointsAccountPO after = pointsAccountMapper.selectOne(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, userId));
        writeRecord(userId, "REWARD_FREEZE", questionId, -amount, after.getAvailablePoints(),
                "提问悬赏冻结 qid=" + questionId, userName);
        return true;
    }

    /**
     * 采纳回答：解冻 → 答主到账
     *  1. 提问者 frozen - amount（不退 total）
     *  2. 答主 total + amount, available + amount
     *  3. 写两条流水（提问者 REWARD_SETTLE、答主 ANSWER_REWARD）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean settleAnswer(Long askerUserId, Long answererUserId, Long questionId, Long answerId,
                                int amount, String askerName, String answererName) {
        if (amount <= 0) return true;
        // 提问者
        int askerAffected = pointsAccountMapper.debitFromFrozen(askerUserId, amount);
        if (askerAffected == 0) {
            log.warn("[PointsService] 提问者 frozen 不足, askerUserId={}, amount={}", askerUserId, amount);
        }
        PointsAccountPO askerAfter = pointsAccountMapper.selectOne(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, askerUserId));
        writeRecord(askerUserId, "REWARD_SETTLE", questionId, 0, askerAfter == null ? 0 : askerAfter.getAvailablePoints(),
                "采纳回答支出悬赏 qid=" + questionId + ", aid=" + answerId, askerName);

        // 答主
        ensureAccount(answererUserId, answererName);
        pointsAccountMapper.creditToTotal(answererUserId, amount);
        PointsAccountPO answererAfter = pointsAccountMapper.selectOne(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, answererUserId));
        writeRecord(answererUserId, "ANSWER_REWARD", answerId, amount, answererAfter.getAvailablePoints(),
                "回答被采纳获得悬赏 qid=" + questionId + ", aid=" + answerId, answererName);
        return true;
    }

    /**
     * 关闭/超时/删除问题 → 退还冻结积分（frozen → available，total 不变）。
     *
     * <p>20261127-chenweihua：退还必须用 settleFrozen；此前误用 debitFromFrozen（frozen 与 total 同减）
     * 会把冻结积分销毁而可用余额不回升，E2E 实测 total 随退还下降 20 积分。
     * 影响 0 行即 frozen 不足，返回 false 由调用方决定回滚。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean refundReward(Long askerUserId, Long questionId, int amount, String userName) {
        if (amount <= 0) return true;
        int affected = pointsAccountMapper.settleFrozen(askerUserId, amount);
        if (affected == 0) return false;
        PointsAccountPO after = pointsAccountMapper.selectOne(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, askerUserId));
        writeRecord(askerUserId, "REWARD_REFUND", questionId, 0, after == null ? 0 : after.getAvailablePoints(),
                "悬赏退还 qid=" + questionId, userName);
        return true;
    }

    /**
     * 发放积分（问答奖励等正向场景）：
     *  1. 确保账户存在
     *  2. total + amount, available + amount
     *  3. 写 bizType 流水（正 delta）
     * 20261126-chenweihua
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean grantReward(Long userId, String userName, String bizType, Long refId, int amount, String remark) {
        if (amount <= 0) return true;
        ensureAccount(userId, userName);
        pointsAccountMapper.creditToTotal(userId, amount);
        PointsAccountPO after = pointsAccountMapper.selectOne(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, userId));
        writeRecord(userId, bizType, refId, amount, after == null ? 0 : after.getAvailablePoints(), remark, userName);
        return true;
    }

    /**
     * 采纳更换扣回已结算悬赏（转移策略，允许扣成负数，无余额充足守卫）：
     *  1. 确保账户存在
     *  2. total - amount, available - amount（可为负，设计书 §4.4 已确认）
     *  3. 写 QA_REVOKE 流水（负 delta）
     * 20261126-chenweihua
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean revokeSettle(Long userId, String userName, Long refId, int amount, String remark) {
        if (amount <= 0) return true;
        ensureAccount(userId, userName);
        int affected = pointsAccountMapper.debitAvailable(userId, amount);
        if (affected == 0) {
            log.warn("[PointsService] 扣回未命中账户, userId={}, amount={}", userId, amount);
        }
        PointsAccountPO after = pointsAccountMapper.selectOne(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, userId));
        writeRecord(userId, "QA_REVOKE", refId, -amount, after == null ? 0 : after.getAvailablePoints(), remark, userName);
        return true;
    }

    // ==================== 内部 ====================

    private void ensureAccount(Long userId, String userName) {
        Long count = pointsAccountMapper.selectCount(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, userId));
        if (count != null && count > 0) return;
        PointsAccountPO po = new PointsAccountPO();
        po.setUserId(userId);
        po.setUserName(userName);
        po.setTotalPoints(0);
        po.setFrozenPoints(0);
        po.setAvailablePoints(0);
        po.setVersion(0);
        po.setDelFlag("0");
        po.setCreateBy(String.valueOf(userId));
        pointsAccountMapper.insert(po);
    }

    private void writeRecord(Long userId, String bizType, Long refId, int delta, int afterPoints, String remark, String userName) {
        PointsRecordPO rec = new PointsRecordPO();
        rec.setUserId(userId);
        rec.setBizType(bizType);
        rec.setRefId(refId);
        rec.setDelta(delta);
        rec.setBeforePoints(afterPoints - delta);
        rec.setAfterPoints(afterPoints);
        rec.setRemark(remark);
        rec.setDelFlag("0");
        rec.setCreateBy(userName);
        pointsRecordMapper.insert(rec);
    }

    private PointsAccountVO toAccountVO(PointsAccountPO po) {
        PointsAccountVO vo = new PointsAccountVO();
        vo.setId(po.getId());
        vo.setUserId(po.getUserId());
        vo.setUserName(po.getUserName());
        vo.setTotalPoints(po.getTotalPoints());
        vo.setFrozenPoints(po.getFrozenPoints());
        vo.setAvailablePoints(po.getAvailablePoints());
        vo.setUpdateTime(po.getUpdateTime() == null ? null : po.getUpdateTime().toString());
        return vo;
    }

    private String toBizName(String bizType) {
        if (bizType == null) return "";
        return switch (bizType) {
            case "REWARD_FREEZE"  -> "悬赏冻结";
            case "REWARD_SETTLE"  -> "悬赏结算";
            case "REWARD_REFUND"  -> "悬赏退还";
            case "ANSWER_REWARD"  -> "回答奖励";
            case "DAILY_SIGN"     -> "每日签到";
            case "ADMIN_ADJUST"   -> "管理员调整";
            // 问答重构积分口径 20261126-chenweihua
            case "QA_ASK"         -> "发布提问";
            case "QA_ANSWER"      -> "发布回答";
            case "QA_ACCEPTED"    -> "回答被采纳";
            case "QA_BOUNTY"      -> "悬赏结算";
            case "QA_REVOKE"      -> "采纳更换扣回";
            default -> bizType;
        };
    }
}
