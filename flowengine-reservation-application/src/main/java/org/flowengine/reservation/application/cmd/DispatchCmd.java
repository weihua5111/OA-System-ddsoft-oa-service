package org.flowengine.reservation.application.cmd;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * 人工派单入参。
 * 20261007-chenweihua：P3-7。resourceId 与 toUserId 二选一，前者是「派给哪个资源」，
 * 后者是「派给哪个人」——资源可能是一个人（医生）、也可能是一间会议室，
 * 而会议室没有 userId，所以两者都要能表达，由应用层归一成同一个受约人。
 *
 * <p>{@code toUserId} 同时接受手册 §1.4 的 {@code providerUserId}：两个名字表达的是
 * 同一个事实（受约人），让前端按手册写即可，服务端不为此多要一个字段。
 *
 * @param orderId    订单主键
 * @param resourceId 目标资源主键
 * @param toUserId   目标受约人用户主键，兼容 providerUserId
 * @param reason     派单说明
 */
public record DispatchCmd(Long orderId, Long resourceId,
                          @JsonAlias("providerUserId") Long toUserId, String reason) {
}
