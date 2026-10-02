package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.business.entity.BusinessEntranceEntity;

import java.util.List;

/**
 * 业务新建入口 Mapper（sys_business_entrance）
 * 承载 add-business-setting.vue 的业务入口配置，真实落库、保存结果可判定
 *
 * @author ChenWeihua
 */
@Mapper
public interface BusinessEntranceMapper {

    /** 查询全部未删除入口（按排序） */
    @Select("SELECT id, title, color, font_size AS fontSize, blurb, blurb_color AS blurbColor, "
            + "flow_name AS flowName, flow_list AS flowList, column_list AS columnList, img_list AS imgList, "
            + "style, rotation_program AS rotationProgram, information_column AS informationColumn, "
            + "application_classification AS applicationClassification, sort, status "
            + "FROM sys_business_entrance WHERE del_flag = '0' ORDER BY sort ASC, id ASC")
    List<BusinessEntranceEntity> selectList();

    /** 新增入口，返回影响行数 */
    @Insert("INSERT INTO sys_business_entrance (title, color, font_size, blurb, blurb_color, flow_name, flow_list, "
            + "column_list, img_list, style, rotation_program, information_column, application_classification, "
            + "sort, status, create_by, create_time, update_by, update_time, del_flag) "
            + "VALUES (#{title}, #{color}, #{fontSize}, #{blurb}, #{blurbColor}, #{flowName}, #{flowList}, "
            + "#{columnList}, #{imgList}, #{style}, #{rotationProgram}, #{informationColumn}, "
            + "#{applicationClassification}, #{sort}, #{status}, #{createBy}, CURRENT_TIMESTAMP, #{updateBy}, CURRENT_TIMESTAMP, '0')")
    int insert(BusinessEntranceEntity entity);

    /** 更新入口，返回影响行数 */
    @Update("UPDATE sys_business_entrance SET title = #{title}, color = #{color}, font_size = #{fontSize}, "
            + "blurb = #{blurb}, blurb_color = #{blurbColor}, flow_name = #{flowName}, flow_list = #{flowList}, "
            + "column_list = #{columnList}, img_list = #{imgList}, style = #{style}, "
            + "rotation_program = #{rotationProgram}, information_column = #{informationColumn}, "
            + "application_classification = #{applicationClassification}, sort = #{sort}, status = #{status}, "
            + "update_by = #{updateBy}, update_time = CURRENT_TIMESTAMP "
            + "WHERE id = #{id} AND del_flag = '0'")
    int update(BusinessEntranceEntity entity);

    /** 逻辑删除入口，返回影响行数 */
    @Update("UPDATE sys_business_entrance SET del_flag = '1', update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND del_flag = '0'")
    int logicDelete(@Param("id") Long id);
}