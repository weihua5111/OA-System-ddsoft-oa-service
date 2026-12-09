package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImGroupQuickAppPO;

import java.util.List;

@Mapper
public interface ImGroupQuickAppMapper extends BaseMapper<ImGroupQuickAppPO> {
    List<ImGroupQuickAppPO> selectEnabledByGroupId(@Param("groupId") String groupId);
    int checkAppExists(@Param("groupId") String groupId, @Param("appName") String appName);
}
