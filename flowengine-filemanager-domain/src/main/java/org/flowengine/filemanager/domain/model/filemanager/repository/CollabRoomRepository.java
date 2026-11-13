package org.flowengine.filemanager.domain.model.filemanager.repository;

/**
 * 20261113-chenweihua：oa-office 协同房间快照仓储。
 * CRDT 合并在 Node relay 侧完成，后端只持久化压实后的快照字节，
 * 供 relay 重启/换机后恢复房间；接口在领域层，实现在基础设施层。
 */
public interface CollabRoomRepository {

    /** 房间无快照时返回 null */
    byte[] loadSnapshot(String room);

    void saveSnapshot(String room, long fileId, byte[] snapshot);
}