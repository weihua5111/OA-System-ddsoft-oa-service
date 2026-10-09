package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPortalPO;

/**
 * 门户配置 Mapper。
 * 20261009-chenweihua：fe_rsv_portal 有 9 个 jsonb 列，原先 insert/update/按 portal_key 查询
 * 都靠手写 XML（九个 {@code ::jsonb} cast 漏一个整条语句就失败）。现改为：
 * <ul>
 *   <li>jsonb 列的写与读统一由 PO 上的 {@code @TableField(typeHandler = JsonbTypeHandler.class)}
 *       承担（handler 以 {@code setObject(i, v, Types.OTHER)} 绑定，已在本机 PG 18 实测通过）；</li>
 *   <li>查询改用 LambdaQueryWrapper，不再需要手写 resultMap。</li>
 * </ul>
 * 本接口因此不再声明任何手写方法，BaseMapper 即已覆盖。
 */
@Mapper
public interface FeRsvPortalMapper extends BaseMapper<FeRsvPortalPO> {
}
