package org.flowengine.infrastructure.im.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImUserPublicKeyPO;

@Mapper
public interface ImUserPublicKeyMapper extends BaseMapper<ImUserPublicKeyPO> {
    ImUserPublicKeyPO selectActiveByUserId(@Param("userId") Long userId);
    void deactivateOldKeys(@Param("userId") Long userId);
}