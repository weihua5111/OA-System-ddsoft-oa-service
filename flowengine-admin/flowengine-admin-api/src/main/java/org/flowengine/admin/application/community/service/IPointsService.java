package org.flowengine.admin.application.community.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.vo.PointsAccountVO;
import org.flowengine.admin.application.community.vo.PointsRecordVO;

/**
 * 积分服务接口
 *
 * @author 陈伟华
 */
public interface IPointsService {

    /**
     * 获取当前登录用户的积分账户（无账户则视为 0）
     */
    PointsAccountVO getMyAccount();

    /**
     * 获取当前登录用户的积分流水分页
     */
    IPage<PointsRecordVO> listMyRecords(int pageNo, int pageSize);

    /**
     * 内部调用：提问者发起悬赏时，冻结积分。
     * 积分不足或乐观锁冲突抛 ServiceException，事务回滚。
     */
    void freezeReward(Long userId, Long questionId, int points);

    /**
     * 内部调用：采纳答案时，把悬赏结算给答主。
     * 同时给答主加积分、给提问者减冻结。
     */
    void settleReward(Long askerId, Long answererId, Long questionId, int points);

    /**
     * 内部调用：提问者删除问题且没有采纳答案，退回冻结的悬赏。
     */
    void refundReward(Long askerId, Long questionId, int points);
}