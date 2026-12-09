package org.flowengine.infrastructure.im.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.im.po.ImAssistantSettingPO;

@Mapper
public interface ImAssistantMapper extends BaseMapper<ImAssistantSettingPO> {
}
