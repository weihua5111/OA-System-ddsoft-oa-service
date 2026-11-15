package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileStorageObjectPO;

/**
 * 20261115-chenweihua：P1-08 内容寻址存储对象 Mapper。
 * 引用计数增减用原子 SQL，避免并发 read-modify-write 覆盖。
 */
@Mapper
public interface FeFileStorageObjectMapper extends BaseMapper<FeFileStorageObjectPO> {

    @Update("UPDATE fe_file_storage_object SET ref_count = ref_count + 1, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int incrementRef(@Param("id") Long id);

    @Update("UPDATE fe_file_storage_object SET ref_count = ref_count - 1, update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND ref_count > 0")
    int decrementRef(@Param("id") Long id);
}