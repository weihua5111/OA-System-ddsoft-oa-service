package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.entity.SysDictTypeEntity;
import org.flowengine.admin.domain.entity.SysDictDataEntity;

import java.util.List;

/**
 * 系统字典Mapper接口
 */
@Mapper
public interface SysDictMapper extends BaseMapper<Object> {

    // ==================== 字典类型操作 ====================

    /**
     * 分页查询字典类型
     */
    @Select("""
        SELECT * FROM sys_dict_type 
        WHERE del_flag = '0'
        <if test='dictName != null and dictName != ""'>
            AND dict_name LIKE CONCAT('%', #{dictName}, '%')
        </if>
        <if test='dictType != null and dictType != ""'>
            AND dict_type LIKE CONCAT('%', #{dictType}, '%')
        </if>
        <if test='status != null and status != ""'>
            AND status = #{status}
        </if>
        ORDER BY dict_id
        """)
    IPage<SysDictTypeEntity> selectDictTypePage(Page<SysDictTypeEntity> page,
                                           @Param("dictName") String dictName,
                                           @Param("dictType") String dictType,
                                           @Param("status") String status);

    /**
     * 根据字典类型查询字典类型
     */
    @Select("SELECT * FROM sys_dict_type WHERE dict_type = #{dictType} AND del_flag = '0' LIMIT 1")
    SysDictTypeEntity selectDictTypeByType(@Param("dictType") String dictType);

    /**
     * 查询所有字典类型
     */
    @Select("SELECT * FROM sys_dict_type WHERE del_flag = '0' AND status = '0' ORDER BY dict_id")
    List<SysDictTypeEntity> selectAllDictTypes();

    /**
     * 检查字典类型唯一性
     */
    @Select("SELECT COUNT(1) FROM sys_dict_type WHERE dict_type = #{dictType} AND del_flag = '0' AND dict_id != #{excludeDictId}")
    int checkDictTypeUnique(@Param("dictType") String dictType, @Param("excludeDictId") Long excludeDictId);

    // ==================== 字典数据操作 ====================

    /**
     * 分页查询字典数据
     */
    @Select("""
        SELECT * FROM sys_dict_data 
        WHERE del_flag = '0'
        <if test='dictType != null and dictType != ""'>
            AND dict_type = #{dictType}
        </if>
        <if test='dictLabel != null and dictLabel != ""'>
            AND dict_label LIKE CONCAT('%', #{dictLabel}, '%')
        </if>
        <if test='status != null and status != ""'>
            AND status = #{status}
        </if>
        ORDER BY dict_sort
        """)
    IPage<SysDictDataEntity> selectDictDataPage(Page<SysDictDataEntity> page,
                                           @Param("dictType") String dictType,
                                           @Param("dictLabel") String dictLabel,
                                           @Param("status") String status);

    /**
     * 根据字典类型查询字典数据列表
     */
    @Select("SELECT * FROM sys_dict_data WHERE dict_type = #{dictType} AND del_flag = '0' AND status = '0' ORDER BY dict_sort")
    List<SysDictDataEntity> selectDictDataByType(@Param("dictType") String dictType);

    /**
     * 根据字典标签和类型查询字典数据
     */
    @Select("SELECT * FROM sys_dict_data WHERE dict_type = #{dictType} AND dict_label = #{dictLabel} AND del_flag = '0' LIMIT 1")
    SysDictDataEntity selectDictDataByLabel(@Param("dictType") String dictType, @Param("dictLabel") String dictLabel);

    /**
     * 根据字典值和类型查询字典数据
     */
    @Select("SELECT * FROM sys_dict_data WHERE dict_type = #{dictType} AND dict_value = #{dictValue} AND del_flag = '0' LIMIT 1")
    SysDictDataEntity selectDictDataByValue(@Param("dictType") String dictType, @Param("dictValue") String dictValue);

    /**
     * 检查字典标签唯一性（同一字典类型下）
     */
    @Select("""
        SELECT COUNT(1) FROM sys_dict_data 
        WHERE dict_type = #{dictType} 
        AND dict_label = #{dictLabel} 
        AND del_flag = '0' 
        AND dict_code != #{excludeDictCode}
        """)
    int checkDictLabelUnique(@Param("dictType") String dictType, @Param("dictLabel") String dictLabel, 
                              @Param("excludeDictCode") Long excludeDictCode);

    /**
     * 删除字典类型（逻辑删除）
     */
    @Update("UPDATE sys_dict_type SET del_flag = '1' WHERE dict_id = #{dictId}")
    int deleteDictTypeById(@Param("dictId") Long dictId);

    /**
     * 删除字典数据（逻辑删除）
     */
    @Update("UPDATE sys_dict_data SET del_flag = '1' WHERE dict_code = #{dictCode}")
    int deleteDictDataByCode(@Param("dictCode") Long dictCode);

    /**
     * 根据字典类型删除字典数据
     */
    @Update("UPDATE sys_dict_data SET del_flag = '1' WHERE dict_type = #{dictType}")
    int deleteDictDataByType(@Param("dictType") String dictType);
}
