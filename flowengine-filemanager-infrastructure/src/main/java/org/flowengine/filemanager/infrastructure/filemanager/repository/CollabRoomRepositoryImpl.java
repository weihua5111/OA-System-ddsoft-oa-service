package org.flowengine.filemanager.infrastructure.filemanager.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.CollabRoomRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.office.CollabRoomMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.office.CollabRoomPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/** 20261113-chenweihua：协同房间快照仓储实现。relay 每房间单线程 debounce 写回，无并发 upsert 竞争 */
@Repository
@RequiredArgsConstructor
public class CollabRoomRepositoryImpl implements CollabRoomRepository {

    private final CollabRoomMapper collabRoomMapper;

    @Override
    public byte[] loadSnapshot(String room) {
        CollabRoomPO po = collabRoomMapper.selectById(room);
        return po == null ? null : po.getSnapshot();
    }

    @Override
    public void saveSnapshot(String room, long fileId, byte[] snapshot) {
        CollabRoomPO po = new CollabRoomPO();
        po.setRoom(room);
        po.setFileId(fileId);
        po.setSnapshot(snapshot);
        po.setUpdatedAt(LocalDateTime.now());
        if (collabRoomMapper.selectById(room) == null) {
            collabRoomMapper.insert(po);
        } else {
            collabRoomMapper.updateById(po);
        }
    }
}