package org.flowengine.admin.infrastructure.business.special.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.special.entity.SpecialBannerPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 专题轮播图 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SpecialBannerMapper extends BaseMapper<SpecialBannerPO> {

    @Select("<script>" +
            "SELECT id, title, image_url, link_url, special_id, special_type, sort_order, " +
            "position, status, link_type, target, start_time, end_time, remark, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code " +
            "FROM oa_special_banner " +
            "WHERE del_flag = '0' AND status = '1' " +
            "<if test='position != null'> AND position = #{position} </if> " +
            "AND (start_time IS NULL OR start_time &lt;= #{now}) " +
            "AND (end_time IS NULL OR end_time &gt;= #{now}) " +
            "ORDER BY sort_order, create_time DESC" +
            "</script>")
    List<SpecialBannerPO> selectActiveBanners(@Param("position") String position, @Param("now") LocalDateTime now);

    @Select("<script>" +
            "SELECT id, title, image_url, link_url, special_id, special_type, sort_order, " +
            "position, status, link_type, target, start_time, end_time, remark, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code " +
            "FROM oa_special_banner " +
            "WHERE del_flag = '0' " +
            "<if test='position != null'> AND position = #{position} </if> " +
            "ORDER BY sort_order, create_time DESC" +
            "</script>")
    List<SpecialBannerPO> selectAllByPosition(@Param("position") String position);
}
