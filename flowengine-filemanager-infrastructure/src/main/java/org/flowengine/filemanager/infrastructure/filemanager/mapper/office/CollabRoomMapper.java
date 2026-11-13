package org.flowengine.filemanager.infrastructure.filemanager.mapper.office;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.office.CollabRoomPO;

/** 20261113-chenweihua：协同房间快照 Mapper，仅按主键读写，无自定义 statement */
@Mapper
public interface CollabRoomMapper extends BaseMapper<CollabRoomPO> {
}