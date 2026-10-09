package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFormDefPO;

/**
 * 表单定义 Mapper。
 * 20261007-chenweihua：jsonb 列（formContent/formOption）由实体上的
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，无需手写 XML。
 */
public interface FeRsvFormDefMapper extends BaseMapper<FeRsvFormDefPO> {

    /**
     * 取某服务某类型的当前最大版本号。
     * 20261007-chenweihua：max 在 PG 下对空集返回 null，用 IFNULL 兜成 0，
     * 否则 Java 侧拆箱 NPE，而「该服务还没有这个表单」是完全正常的状态。
     *
     * @param serviceId 服务主键
     * @param formType  表单类型
     * @return 最大版本号，无记录返回 0
     */
    @Select("SELECT IFNULL(MAX(version), 0) FROM fe_rsv_form_def "
            + "WHERE service_id = #{serviceId} AND form_type = #{formType}")
    int maxVersion(@Param("serviceId") Long serviceId, @Param("formType") String formType);
}
