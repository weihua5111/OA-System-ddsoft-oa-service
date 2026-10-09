package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPayChannel;

import java.util.List;

/**
 * 支付渠道配置仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 *
 * <p><b>本端口返回的实体含明文敏感字段</b>（TypeHandler 在基础设施层透明解密）。
 * 调用方拿到后<b>不得</b>直接回给前端——必须经 VO 转换抹掉，
 * 详见 {@code PayChannelVO} 的脱敏约定。
 */
public interface FeRsvPayChannelRepository {

    /**
     * 按主键查渠道（只查未删除）。
     *
     * @param id 渠道主键
     * @return 渠道实体，不存在返回 null
     */
    FeRsvPayChannel selectById(Long id);

    /**
     * 列出全部启用渠道，按优先级升序。
     *
     * <p>排序带 id 次序：同一优先级下（如两条都是 0）必须有确定顺序，
     * 否则每次查询返回的顺序可能不同，前端渠道列表会自己跳位。
     *
     * @return 渠道列表
     */
    List<FeRsvPayChannel> listEnabled();

    /**
     * 查某渠道类型下的启用渠道，按优先级升序。
     *
     * @param channel 渠道类型
     * @return 渠道列表
     */
    List<FeRsvPayChannel> listEnabledByChannel(String channel);

    /**
     * 分页查渠道。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param channel 渠道类型，为空则不限
     * @param enabled 启用状态，为空则不限
     * @param keyword 名称模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvPayChannel> selectPage(int pageNum, int pageSize, String channel, String enabled, String keyword);

    /**
     * 新增渠道。
     *
     * @param channel 渠道实体
     * @return 渠道主键
     */
    Long insert(FeRsvPayChannel channel);

    /**
     * 整行更新渠道。
     *
     * @param channel 渠道实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvPayChannel channel);

    /**
     * 逻辑删除渠道，带 del_flag='0' 谓词。
     *
     * @param id 渠道主键
     * @return 影响行数
     */
    int deleteById(Long id);
}