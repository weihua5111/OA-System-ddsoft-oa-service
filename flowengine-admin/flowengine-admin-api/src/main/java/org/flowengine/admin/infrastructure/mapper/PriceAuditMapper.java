package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.market.entity.PriceAuditEntity;

import java.util.List;

/**
 * 价格审核 Mapper 接口
 */
@Mapper
public interface PriceAuditMapper extends BaseMapper<PriceAuditEntity> {

    /**
     * 根据价格ID查询审核记录
     */
    @Select("SELECT * FROM fe_price_audit WHERE price_id = #{priceId} AND del_flag = 0 ORDER BY create_time DESC")
    List<PriceAuditEntity> selectByPriceId(@Param("priceId") String priceId);

    /**
     * 查询待审核的价格
     */
    @Select("SELECT * FROM fe_price_audit WHERE audit_status = 'pending' AND del_flag = 0 ORDER BY create_time DESC")
    List<PriceAuditEntity> selectPendingAudit();

    /**
     * 更新审核状态
     */
    @Update("UPDATE fe_price_audit SET audit_status = #{status}, audit_time = NOW(), auditor = #{auditor} WHERE id = #{id}")
    int updateAuditStatus(@Param("id") String id, @Param("status") String status, @Param("auditor") String auditor);
}
