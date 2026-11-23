package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysIcon;
import org.flowengine.admin.domain.model.business.entity.SysIconCollection;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface SysIconService {

    List<SysIcon> listAll();

    List<SysIcon> listSystemIcons();

    List<SysIcon> listByOperation(String operation);

    List<SysIcon> listMyCollection(Long userId);

    SysIcon getById(Long id);

    boolean save(SysIcon icon);

    boolean deleteById(Long id);

    boolean addCollection(Long userId, String userName, Long iconId);

    boolean removeCollection(Long userId, Long iconId);

    List<String> listCategories();

    /**
     * 20261123-chenweihua：登记图标（文件已由统一入口上传）。
     *
     * <p>本方法不再接收 multipart：字节流只允许从 {@code /admin/file_upload/direct} 进入，
     * 这里只校验 fileHref 归属 avatar 模块并写 sys_icon 记录。</p>
     *
     * @param fileName 原始文件名（展示用，来自统一入口返回的 fileName）
     * @param fileHref 统一入口返回的 fileHref
     * @param userId   上传人
     * @param userName 上传人姓名
     * @param category 图标分类
     */
    SysIcon registerIcon(String fileName, String fileHref, Long userId, String userName, String category);
}
