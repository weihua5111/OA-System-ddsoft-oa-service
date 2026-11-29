package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.domain.model.filemanager.value.FileSearchQuery;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-文件管理 Mapper
 * 
 * 注意：XML 中已定义大部分方法，请使用 XML 版本
 */
@Mapper
public interface FeFileManagerMapper {

    /**
     * 20260330-根据ID查询（使用 XML 定义）
     */
    FeFileManagerPO selectById(@Param("id") Long id);

    /** 20261129 P1：批量按 ID 查询（XML 定义），用于消除 N+1。 */
    List<FeFileManagerPO> selectByIds(@Param("ids") List<Long> ids);

    /** 按统一文件访问路径查询最新有效记录，供图片在线预览使用。 */
    @org.apache.ibatis.annotations.Select("""
        SELECT * FROM fe_file_manager
        WHERE file_href = #{fileHref} AND del_flag = '0'
        ORDER BY id DESC LIMIT 1
        """)
    FeFileManagerPO selectLatestByFileHref(@Param("fileHref") String fileHref);

    /**
     * 标签聚合：把逗号分隔的 tags 拆开后按用户统计每个标签的文件数。
     * tags 是普通字符串列（无独立标签表），聚合只能在此展开；
     * 行数受用户文件量约束，且外层 LIMIT 封顶，不会全表放大。
     */
    @org.apache.ibatis.annotations.Select("""
        SELECT trim(t.tag) AS tag, count(*) AS cnt
        FROM fe_file_manager m,
             unnest(string_to_array(m.tags, ',')) AS t(tag)
        WHERE m.del_flag = '0' AND m.recycle_flag = '0'
          AND m.create_by = #{userId}
          AND m.tags IS NOT NULL AND m.tags <> ''
          AND trim(t.tag) <> ''
        GROUP BY trim(t.tag)
        ORDER BY count(*) DESC, trim(t.tag)
        LIMIT 500
        """)
    List<Map<String, Object>> selectTagsWithCount(@Param("userId") String userId);

    /**
     * 20261017-安全整改（F-03）：按物理路径反查文件中心记录，用于 Office 下载的归属校验。
     */
    @org.apache.ibatis.annotations.Select("""
        SELECT * FROM fe_file_manager
        WHERE file_path = #{filePath} AND del_flag = '0'
        ORDER BY id DESC LIMIT 1
        """)
    FeFileManagerPO selectLatestByFilePath(@Param("filePath") String filePath);

    /**
     * 20260328-陈伟华-分页查询文件列表（使用 XML 定义）
     */
    List<Map<String, Object>> selectFileList(@Param("fileName") String fileName,
                                             @Param("fileType") String fileType,
                                             @Param("recycleFlag") String recycleFlag,
                                             @Param("createBy") String createBy,
                                             @Param("libraryId") Long libraryId,
                                             @Param("fileParentId") Long fileParentId,
                                             @Param("offset") int offset,
                                             @Param("limit") int limit);

    /**
     * 20260328-陈伟华-查询文件列表总数（使用 XML 定义）
     */
    Integer selectFileListCount(@Param("fileName") String fileName,
                                @Param("fileType") String fileType,
                                @Param("recycleFlag") String recycleFlag,
                                @Param("createBy") String createBy,
                                @Param("libraryId") Long libraryId,
                                @Param("fileParentId") Long fileParentId);

    /**
     * 20261005-陈伟华-按 MD5 查询文件（秒传去重，限定创建者，排除回收站）
     */
    List<Map<String, Object>> selectFileByMd5(@Param("fileMd5") String fileMd5,
                                              @Param("createBy") String createBy);

    /**
     * 20260328-陈伟华-查询根目录文件（使用 XML 定义）
     */
    List<Map<String, Object>> selectRootFiles(@Param("userId") String userId,
                                              @Param("recycleFlag") String recycleFlag);

    /**
     * 20261005-陈伟华-P1-根目录文件分页查询（SQL 分页下沉，ORDER BY 与 selectRootFiles 一致）
     */
    List<Map<String, Object>> selectRootFilesPage(@Param("userId") String userId,
                                                  @Param("recycleFlag") String recycleFlag,
                                                  @Param("offset") int offset,
                                                  @Param("limit") int limit);

    /**
     * 20261005-陈伟华-P1-根目录文件总数（与 selectRootFilesPage 同 WHERE，保证 total 口径一致）
     */
    Integer selectRootFilesCount(@Param("userId") String userId,
                                 @Param("recycleFlag") String recycleFlag);

    /**
     * 20261026-chenweihua：侧栏「全部文件」计数。
     * 权限条件与 selectRootFilesCount 相同，但跨所有目录（不加 file_parent_id 限制），
     * 否则数字只等于根目录条目数，用户进入子目录后与直觉不符。
     */
    Integer countVisibleFiles(@Param("userId") String userId);

    /**
     * 20260328-陈伟华-查询子目录文件（使用 XML 定义）
     */
    List<Map<String, Object>> selectChildFiles(@Param("parentId") Long parentId,
                                               @Param("userId") String userId,
                                               @Param("recycleFlag") String recycleFlag);

    /**
     * 20261005-陈伟华-P1-子目录文件分页查询（SQL 分页下沉，ORDER BY 与 selectChildFiles 一致）
     */
    List<Map<String, Object>> selectChildFilesPage(@Param("parentId") Long parentId,
                                                   @Param("userId") String userId,
                                                   @Param("recycleFlag") String recycleFlag,
                                                   @Param("offset") int offset,
                                                   @Param("limit") int limit);

    /**
     * 20261005-陈伟华-P1-子目录文件总数（与 selectChildFilesPage 同 WHERE，保证 total 口径一致）
     */
    Integer selectChildFilesCount(@Param("parentId") Long parentId,
                                  @Param("userId") String userId,
                                  @Param("recycleFlag") String recycleFlag);

    /**
     * 20261116-chenweihua：性能优化——递归查询文件夹下所有层级的文档（不含文件夹）。
     * 单条 WITH RECURSIVE SQL 替代前端逐文件夹 BFS 调 selectChildFilesPage 的请求瀑布，
     * 权限/物理缺失过滤口径与 selectChildFilesPage 一致，按层级浅→深排序，LIMIT 截断。
     */
    List<Map<String, Object>> selectDescendantFiles(@Param("parentId") Long parentId,
                                                    @Param("userId") String userId,
                                                    @Param("limit") int limit);

    /**
     * 20261109-chenweihua：群文件列表（不做单个文件的权限过滤）。
     * <p>群文件的可访问性由 IM 侧「是否群成员」统一控制，这里只按目录 + 关键字查询。
     *
     * @param parentId 群文件夹目录ID
     * @param keyword  文件名关键字（可空）
     * @param offset   偏移量
     * @param limit    每页条数
     * @return 当前页文件
     */
    List<Map<String, Object>> selectGroupFolderFiles(@Param("parentId") Long parentId,
                                                     @Param("keyword") String keyword,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit);

    /**
     * 20261109-chenweihua：群文件总数（与列表同 WHERE）
     */
    Integer selectGroupFolderFilesCount(@Param("parentId") Long parentId,
                                        @Param("keyword") String keyword);

    /**
     * 20261109-chenweihua：查询目录下已有文件的访问地址，供历史群文件回填去重。
     */
    List<String> selectHrefsByParent(@Param("parentId") Long parentId);

    /**
     * 20260328-陈伟华-根据文件编号查询（使用 XML 定义）
     */
    FeFileManagerPO selectByFileNum(@Param("fileNum") String fileNum);

    /**
     * 20260328-陈伟华-根据原路径查询（使用 XML 定义）
     */
    FeFileManagerPO selectByOrigUrl(@Param("origUrl") String origUrl);

    /** 按 file_path 或 file_href 查文件ID，供预览缓存写入真实 fileId */
    @org.apache.ibatis.annotations.Select("""
        SELECT id FROM fe_file_manager
        WHERE (file_path = #{path} OR file_href = #{path} OR file_orig_url = #{path})
          AND del_flag = '0'
        ORDER BY id DESC LIMIT 1
        """)
    Long selectIdByPathOrHref(@Param("path") String path);

    /**
     * 20260604-根据文件访问路径查询文件ID
     */
    FeFileManagerPO selectByFileHref(@Param("fileHref") String fileHref);

    /**
     * 2026-10-05-chenweihua：按访问路径批量查文件。
     * 批量删除移入回收站时，原本对每个路径单独查一次会按选择的文件数线性打库，这里一次取回。
     */
    List<FeFileManagerPO> selectByFileHrefs(@Param("fileHrefs") List<String> fileHrefs);

    /**
     * 20260604-根据文件路径查询文件ID（用于delToRecycle）
     */
    Long selectIdByPath(@Param("path") String path, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-插入文件（使用 XML 定义）
     */
    int insert(FeFileManagerPO po);

    /**
     * 20260328-陈伟华-更新文件（使用 XML 定义）
     */
    int updateById(FeFileManagerPO po);

    /**
     * 20260328-陈伟华-逻辑删除（使用 XML 定义）
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-批量删除文件（清空回收站用）
     */
    int batchDeleteByIds(@Param("ids") List<Long> ids);

    /**
     * 20260328-陈伟华-批量更新回收标识（使用 XML 定义）
     */
    int batchUpdateRecycleFlag(@Param("ids") List<Long> ids, @Param("recycleFlag") String recycleFlag);

    /**
     * 20260328-陈伟华-查询所有文件夹（使用 XML 定义）
     */
    List<Map<String, Object>> selectAllFolders(@Param("userId") String userId);

    /**
     * 20261114-chenweihua-查询侧栏目录树用的可见文件扁平列表（使用 XML 定义）
     * 只取树渲染需要的最小列，且不做物理文件存在性检查（全量逐条 stat 会拖慢侧栏）。
     */
    List<Map<String, Object>> selectAllTreeFiles(@Param("userId") String userId);

    /**
     * 20260328-陈伟华-统计文件数量（使用 XML 定义）
     */
    long countByCreateBy(@Param("createBy") String createBy);

    // ==================== 20260407 新增方法 ====================

    /**
     * 20260407-查询子文件夹列表（使用 XML 定义）
     */
    List<Map<String, Object>> selectChildFolders(@Param("parentId") Long parentId, @Param("userId") String userId);

    /**
     * 20260407-查询最近访问文件（使用 XML 定义）
     */
    List<Map<String, Object>> selectRecentFiles(@Param("userId") String userId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260407-查询最近访问文件总数（使用 XML 定义）
     */
    Integer selectRecentFilesCount(@Param("userId") String userId);

    /**
     * 20260407-查询收藏/常用文件（使用 XML 定义）
     */
    List<Map<String, Object>> selectFavoriteFiles(@Param("userId") String userId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260407-查询收藏/常用文件总数（使用 XML 定义）
     */
    Integer selectFavoriteFilesCount(@Param("userId") String userId);

    /**
     * 20260407-记录最近访问（使用 XML 定义）
     */
    int insertRecentAccess(@Param("userId") String userId, @Param("fileId") Long fileId);

    /**
     * 20260407-在文库中按名称搜索文件（使用 XML 定义）
     */
    List<Map<String, Object>> selectFilesInLibraryByName(@Param("libraryId") Long libraryId, @Param("fileName") String fileName, @Param("userId") String userId);

    /**
     * 20260407-查询文库列表（使用 XML 定义）
     */
    List<Map<String, Object>> selectLibraryList(@Param("userId") String userId);

    /**
     * 20260407-查询栏目列表（文库下的文件夹）（使用 XML 定义）
     */
    List<Map<String, Object>> selectColumnList(@Param("libraryId") Long libraryId, @Param("userId") String userId);

    /**
     * 20260428-在文库中搜索文件（分页）（使用 XML 定义）
     */
    List<Map<String, Object>> searchFilesInLibrary(@Param("libraryId") Long libraryId,
                                                  @Param("keyword") String keyword,
                                                  @Param("userId") String userId,
                                                  @Param("offset") int offset,
                                                  @Param("limit") int limit);

    /**
     * 20260428-在文库中搜索文件总数（使用 XML 定义）
     */
    Integer searchFilesInLibraryCount(@Param("libraryId") Long libraryId,
                                       @Param("keyword") String keyword,
                                       @Param("userId") String userId);

    /**
     * 20260428-获取树形目录（递归获取子目录）（使用 XML 定义）
     */
    List<Map<String, Object>> selectFileTree(@Param("parentId") Long parentId,
                                             @Param("userId") String userId);

    // ==================== 20260428 新增方法 ====================

    /**
     * 20260428-更新文件置顶状态（使用 XML 定义）
     */
    int updateFileTop(@Param("fileId") Long fileId, @Param("isTop") String isTop, @Param("updateBy") String updateBy);

    /**
     * 20260428-增加文件下载次数（使用 XML 定义）
     */
    int incrementDownloadCount(@Param("fileId") Long fileId);

    /**
     * 定向更新标签列。
     * 不走整行 update：覆盖保存/标签编辑并发时，整行更新会把另一路刚写的
     * size、time 等字段冲回旧值，单列更新没有这个问题。
     */
    @org.apache.ibatis.annotations.Update("""
        UPDATE fe_file_manager
        SET tags = #{tags}, update_by = #{updateBy}, update_time = CURRENT_TIMESTAMP
        WHERE id = #{fileId} AND del_flag = '0'
        """)
    int updateTags(@Param("fileId") Long fileId, @Param("tags") String tags, @Param("updateBy") String updateBy);

    /**
     * 覆盖保存后的内容列定向更新（路径/大小/md5/版本号）。
     * 不走整行 updateById：那个语句不含 file_md5/file_exists 列，
     * 且整行覆盖会把并发链路刚写的字段冲回旧值。
     */
    @org.apache.ibatis.annotations.Update("""
        UPDATE fe_file_manager
        SET file_href = #{fileHref},
            file_path = #{filePath},
            file_size = #{fileSize},
            file_md5 = #{fileMd5},
            version_num = #{versionNum},
            file_exists = 1,
            update_by = #{updateBy},
            update_time = CURRENT_TIMESTAMP
        WHERE id = #{fileId} AND del_flag = '0'
        """)
    int updateContent(@Param("fileId") Long fileId, @Param("fileHref") String fileHref,
                      @Param("filePath") String filePath, @Param("fileSize") Long fileSize,
                      @Param("fileMd5") String fileMd5, @Param("versionNum") Integer versionNum,
                      @Param("updateBy") String updateBy);

    /**
     * 20260428-更新文件版本号（使用 XML 定义）
     */
    int updateVersionNum(@Param("fileId") Long fileId, @Param("versionNum") Integer versionNum, @Param("updateBy") String updateBy);

    /**
     * 20260603-获取文件物理路径（使用 XML 定义）
     */
    String selectFilePath(@Param("fileId") Long fileId);

    // ==================== 20260603 全局文件搜索 ====================

    /**
     * 20260603-全局搜索文件（分页）
     * 支持按文件名、文件类型、文件后缀搜索
     * 返回用户有权限访问的文件（自己创建的、公共的、已授权的）
     *
     * 20261115-chenweihua：P1-10 高级筛选改为单查询对象入参（MyBatis 单 POJO 直接按属性取值，
     * XML 里 #{keyword} 等写法不用变），避免 11 个散参逐层透传。
     */
    List<Map<String, Object>> searchAllFiles(FileSearchQuery query);

    /**
     * 20260603-全局搜索文件总数
     * 20261115-chenweihua：P1-10 与 searchAllFiles 共用查询对象，保证 count 与列表筛选口径一致
     */
    Integer searchAllFilesCount(FileSearchQuery query);

    // ==================== 20260603 浏览次数统计 ====================

    /**
     * 20260603-增加文件浏览次数
     */
    int incrementBrowseCount(@Param("fileId") Long fileId);

    /**
     * 20260603-获取文件浏览次数
     */
    Integer getBrowseCount(@Param("fileId") Long fileId);

    /**
     * 20260603-重置文件浏览次数
     */
    int resetBrowseCount(@Param("fileId") Long fileId);

    /**
     * 20260603-获取热门文件列表（按浏览次数排序）
     * @param limit 返回数量限制
     * @param offset 偏移量（分页用）
     */
    List<Map<String, Object>> selectHotFiles(@Param("limit") int limit, @Param("offset") int offset);

    /**
     * 20260910-陈伟华：获取热门文件列表（重命名，适配Repository接口）
     * @param offset 偏移量
     * @param limit 每页大小
     */
    List<Map<String, Object>> getHotFiles(@Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260603-获取热门文件总数
     */
    Integer selectHotFilesCount();

    // ==================== 20260909 文件存在状态检查 ====================

    /**
     * 20260909-查询所有文件（用于定时任务全量检查）
     */
    List<Map<String, Object>> selectAllFiles();

    /**
     * 20260909-更新文件存在状态
     */
    int updateFileExists(@Param("fileId") Long fileId, 
                        @Param("fileExists") int fileExists, 
                        @Param("checkTime") java.time.LocalDateTime checkTime);

    /**
     * 20260910-批量更新文件存在状态
     */
    int batchUpdateFileExists(@Param("list") List<Map<String, Object>> updates);

    /**
     * 20260910-分批查询文件
     */
    List<Map<String, Object>> selectFilesBatch(@Param("offset") int offset, @Param("batchSize") int batchSize);

    /**
     * 仅更新排序字段
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    @org.apache.ibatis.annotations.Update("""
        UPDATE fe_file_manager
        SET sort_order = #{sortOrder},
            update_by = #{updateBy},
            update_time = #{updateTime}
        WHERE id = #{fileId} AND del_flag = '0'
        """)
    int updateSortOrder(@Param("fileId") Long fileId,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("updateBy") String updateBy,
                        @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 20261115-chenweihua：P0-01/P0-07 递归取子树全部节点ID（含根）
     */
    List<Long> selectDescendantIds(@Param("rootId") Long rootId);

    /**
     * 20261115-chenweihua：P0-07 递归取子树节点最小落位字段（含根）
     */
    List<Map<String, Object>> selectTreeNodesByRoot(@Param("rootId") Long rootId);

    /**
     * 20261115-chenweihua：P0-01 批量取物理路径（到期清理联动删磁盘文件）
     */
    List<Map<String, Object>> selectPhysicalPathsByIds(@Param("ids") List<Long> ids);

    /**
     * 20261115-chenweihua：P0-07 定向更新落位派生列（层级/父路径）
     */
    int updatePlacement(@Param("fileId") Long fileId,
                        @Param("fileFloor") Integer fileFloor,
                        @Param("fileParentPath") String fileParentPath,
                        @Param("updateBy") String updateBy,
                        @Param("updateTime") java.time.LocalDateTime updateTime);

    /**
     * 20261115-chenweihua：P1-03 用户已用容量（不含回收站/已删除/文件夹）
     */
    Long sumFileSizeByCreateBy(@Param("createBy") String createBy);

    /**
     * 20261115-chenweihua：P2-12 存储总览（文件数/总大小/文件夹数/用户数）
     */
    java.util.Map<String, Object> selectStorageOverview();

    /**
     * 20261115-chenweihua：P2-12 按用户容量排行（前 N）
     */
    java.util.List<java.util.Map<String, Object>> selectCapacityByUser(@Param("limit") int limit);

    // ==================== 20261123 统一上传入口临时态 ====================

    /**
     * 20261123-chenweihua：把统一入口上传的文件标记为临时态（temp=1）。
     * 只认 id，避免按 href 更新时误伤同名的历史行。
     */
    @org.apache.ibatis.annotations.Update("""
        UPDATE fe_file_manager SET temp = 1 WHERE id = #{id}
        """)
    int markTempById(@Param("id") Long id);

    /**
     * 20261123-chenweihua：业务登记成功后退出临时态（temp=0）。
     * 入参是同一路径的两种写法（带前导斜杠 / 不带），一次更新覆盖调用方的口径差异。
     */
    @org.apache.ibatis.annotations.Update("""
        UPDATE fe_file_manager
        SET temp = 0
        WHERE temp = 1 AND del_flag = '0' AND file_href IN (#{hrefA}, #{hrefB})
        """)
    int markReferencedByHref(@Param("hrefA") String hrefA, @Param("hrefB") String hrefB);

    /**
     * 20261123-chenweihua：取出到期未登记的临时态文件，供定时任务删除物理文件 + 回收台账行。
     * 带 del_flag 过滤：已被逻辑删除的行不再参与回收，避免重复命中。
     */
    @org.apache.ibatis.annotations.Select("""
        SELECT * FROM fe_file_manager
        WHERE temp = 1 AND del_flag = '0' AND create_time < #{before}
        ORDER BY id ASC
        LIMIT #{limit}
        """)
    java.util.List<FeFileManagerPO> selectExpiredTemp(@Param("before") java.time.LocalDateTime before,
                                                     @Param("limit") int limit);
}
