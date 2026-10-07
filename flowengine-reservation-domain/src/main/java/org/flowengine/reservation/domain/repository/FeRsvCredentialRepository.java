package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvCredential;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 数字凭证仓储。
 * 20261007-chenweihua：P5。凭证的三个高频写路径（换码、核销、过期）全部是
 * 「条件更新」语义，放在仓储端口而不是让应用层拼 Wrapper——
 * 防重复核销/防旧码覆盖新码这类并发正确性规则属于领域知识。
 */
public interface FeRsvCredentialRepository {

    /** 按主键查（未删除） */
    FeRsvCredential selectById(Long id);

    /** 按订单查有效凭证（一个订单同时只有一张在用凭证，按创建倒序取第一张） */
    FeRsvCredential selectByOrder(Long orderId);

    /** 按 token 查（uk） */
    FeRsvCredential selectByToken(String token);

    /** 按动态令牌查（uk，扫码核验最高频路径） */
    FeRsvCredential selectByDynamicToken(String dynamicToken);

    /** 新增 */
    int insert(FeRsvCredential credential);

    /**
     * 换动态令牌（乐观锁）：只允许把「未过期旧码」换成「新码」。
     * 影响行数 0 表示并发窗口内凭证已被撤销/核销/换过码，调用方必须重读最新状态，
     * 不允许无条件 UPDATE——旧码覆盖新码会让截屏的旧码复活。
     *
     * @return 影响行数
     */
    int rotateDynamicToken(Long id, Integer oldVersion, String newDynamicToken,
                           String newQrUrl, LocalDateTime newExpireAt);

    /**
     * 一次性核销（乐观锁 + 状态谓词）：仅 active 且未核销的凭证可核销。
     * 影响行数 0 即「已被核销/已失效」，调用方据此返回 reused。
     *
     * @return 影响行数
     */
    int consumeOnce(Long id, Long gateId, Integer version);

    /**
     * 撤销（取消/改约/人工），乐观锁 + 状态谓词。
     *
     * <p><b>必须带 version 谓词并递增 version</b>：三个写路径里只有撤销不带，
     * 会让凭证的 version 停在核销前的那一版——而核销已经把 version 推前了。
     * 后果是「先核销再撤销」时撤销拿着旧 version 也照样成功，
     * 且一旦给撤销补上谓词（为了并发正确性必然要补），调用方手里的 version 就已过期、撤不掉。
     *
     * <p>影响行数 0 的两种含义无法区分（已撤销 / version 过期），
     * 调用方一律按「幂等成功」处理——重复撤销本就该是成功的。
     *
     * @param id     凭证主键
     * @param reason 撤销原因
     * @param updateBy 操作人
     * @param version 期望的乐观锁版本
     * @return 影响行数
     */
    int revoke(Long id, String reason, Long updateBy, Integer version);

    /** 把过了 validTo 的 issued/active 凭证批量置 expired，返回影响行数 */
    int expireOverdue(LocalDateTime now);

    /** 更新（通用，走 jsonb 手写 SQL） */
    int update(FeRsvCredential credential);

    /** 分页筛选（管理端） */
    List<FeRsvCredential> listByOrder(Long orderId);
}
