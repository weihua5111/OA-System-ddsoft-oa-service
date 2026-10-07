package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.domain.entity.FeRsvPortal;

/**
 * 门户配置 Mapper。
 * 20261007-chenweihua：BaseMapper 提供单表能力；jsonb 列的新增与修改走
 * {@link #insertWithJsonb} / {@link #updateWithJsonb}，原因见其注释。
 */
@Mapper
public interface FeRsvPortalMapper extends BaseMapper<FeRsvPortal> {

    /**
     * 带 jsonb 显式转换的新增。
     * 20261007-chenweihua：PG 不接受 varchar 参数直接写 jsonb 列，会报
     * "column color_tokens is of type jsonb but expression is of type character varying"（已实测确认）。
     * MyBatis-Plus 自动生成的 insert 走 JdbcType.VARCHAR，必然踩这个坑，
     * 故 jsonb 列必须手写 SQL 加 ::jsonb cast 让数据库自己做类型转换。
     *
     * @param portal 门户实体，jsonb 字段以 JSON 字符串传入
     * @return 影响行数
     */
    int insertWithJsonb(@Param("p") FeRsvPortal portal);

    /**
     * 带 jsonb 显式转换的整行更新。
     * 同样因上述 PG 类型限制而手写；字段全量覆盖，
     * 增量语义由应用层先读出原记录再逐字段判空合并后调用本方法实现。
     *
     * @param portal 门户实体，必须带 id
     * @return 影响行数
     */
    int updateWithJsonb(@Param("p") FeRsvPortal portal);

    /**
     * 按 portal_key 查门户。
     * 20261007-chenweihua：这是最高频路径（外部人员每次打开门户都要走一遍），
     * 单独声明而非用 MP 自动生成，一是便于在 XML 里显式指定 resultMap
     * （PG 的 jsonb 读出来是 PGobject，自动映射时列名到属性名的推导不总可靠），
     * 二是能与 selectOne 语义区分：本方法固定只取一条，避免调用方误用 selectList。
     *
     * @param portalKey 门户标识
     * @return 门户实体，不存在或已删除返回 null
     */
    FeRsvPortal selectByPortalKey(@Param("portalKey") String portalKey);
}
