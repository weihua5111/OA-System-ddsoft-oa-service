package org.flowengine.reservation.domain.exception;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 预约领域业务异常工厂
 * 20261007-chenweihua：领域规则校验失败时统一从这里取异常实例。
 *
 * <p>用静态工厂而不是自定义异常子类，原因有二：
 * <ul>
 *   <li>项目既有的 {@code ServiceException} 是 final 类，不可继承；</li>
 *   <li>接口层已统一按 ServiceException 兜底捕获，新增异常类型反而可能落到裸抛分支，
 *       让错误响应体与其他模块不一致。</li>
 * </ul>
 *
 * <p>集中在此处而不是散落各服务类，是为了把「用户看得懂的话」统一口径——
 * message 会原样透出到前端 toast，不能出现 status transition illegal 这类给开发看的描述。
 */
public final class ReservationDomainException {

    private ReservationDomainException() {
    }

    /** 状态流转非法：最常见的领域异常，单独给出便于日志区分 */
    public static ServiceException illegalTransition(String fromStatus, String actionLabel) {
        return new ServiceException("当前状态为「" + fromStatus + "」，不能执行「" + actionLabel + "」操作");
    }

    /** 时段被抢完：影响行数为 0 时抛出，必须让用户看到具体原因而不是「系统繁忙」 */
    public static ServiceException slotFull() {
        return new ServiceException("该时段已被约满，请选择其他时段或加入候补");
    }

    /** 乐观锁冲突：并发更新同一单时抛出，提示刷新而不是静默覆盖 */
    public static ServiceException concurrentModified() {
        return new ServiceException("该预约单已被其他人操作，请刷新后重试");
    }

    /** 抢单已被他人拿走 */
    public static ServiceException grabbedByOther() {
        return new ServiceException("该单已被其他同事抢走");
    }

    /** 二维码已过期：防截屏短时效失效时的提示，核验端直接显示 */
    public static ServiceException qrExpired() {
        return new ServiceException("二维码已过期，请刷新后重新出示");
    }

    /** 凭证已撤销：取消或改约后旧码立即失效 */
    public static ServiceException credentialRevoked() {
        return new ServiceException("该通行凭证已失效");
    }

    /** 凭证已核销：一次性核销后重复扫码 */
    public static ServiceException credentialUsed() {
        return new ServiceException("该凭证已使用，不可重复通行");
    }
}